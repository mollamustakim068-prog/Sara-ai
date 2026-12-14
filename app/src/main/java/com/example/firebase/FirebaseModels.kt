package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val voicePersona: String = "SARA",
    val assistantName: String = "Sarajivkon",
    val nameLocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LicenseEntitlementDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planTier: String = "FREE_TRIAL",
    val promoCodeHash: String = "",
    @ServerTimestamp val trialStartAt: Timestamp? = null,
    val dailyDate: String = "",
    val dailyUsedSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
