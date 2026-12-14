package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.AiVoicePersona
import com.example.data.TrialLicenseState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LicenseAndProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeLicense(userId: String): Flow<LicenseEntitlementDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        emitAll(
            db.collection("users").document(userId)
                .collection("entitlements").document("license")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            LicenseEntitlementDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        )
    }

    suspend fun ensureUserInitialized(
        email: String,
        displayName: String,
        assistantName: String,
        nameLocked: Boolean,
        voicePersona: AiVoicePersona
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val safeEmail = email.take(200)
                val safeDisplay = displayName.ifBlank { "Sara User" }.take(100)
                val safeAssistant = assistantName.ifBlank { "Sarajivkon" }.take(30)
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to safeEmail,
                        "displayName" to safeDisplay,
                        "voicePersona" to voicePersona.name,
                        "assistantName" to safeAssistant,
                        "nameLocked" to nameLocked,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val licRef = userRef.collection("entitlements").document("license")
            path = licRef.path
            val licSnap = licRef.get().await()
            if (!licSnap.exists()) {
                licRef.set(
                    mapOf(
                        "userId" to uid,
                        "planTier" to "FREE_TRIAL",
                        "promoCodeHash" to "",
                        "trialStartAt" to FieldValue.serverTimestamp(),
                        "dailyDate" to TrialLicenseState.todayDateString(),
                        "dailyUsedSeconds" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVoicePersona(persona: AiVoicePersona): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "voicePersona" to persona.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lockAssistantName(newName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "assistantName" to newName.trim().take(30),
                    "nameLocked" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDailyUsage(date: String, usedSeconds: Long): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("entitlements").document("license")
            path = ref.path
            ref.update(
                mapOf(
                    "dailyDate" to date.take(10),
                    "dailyUsedSeconds" to usedSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemPromoUnlock(rawCode: String, date: String, usedSeconds: Long): Result<Unit> {
        if (!TrialLicenseState.isValidPromoCode(rawCode)) {
            return Result.failure(IllegalArgumentException("Invalid promo code."))
        }
        val hash = TrialLicenseState.normalizeAndHashPromo(rawCode)
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("entitlements").document("license")
            path = ref.path
            ref.update(
                mapOf(
                    "planTier" to "PRO_PROMO",
                    "promoCodeHash" to hash,
                    "dailyDate" to date.take(10),
                    "dailyUsedSeconds" to usedSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
