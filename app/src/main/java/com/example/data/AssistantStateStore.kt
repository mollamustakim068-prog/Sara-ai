package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.LocalVaultCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.saraPrefs: DataStore<Preferences> by preferencesDataStore(name = "sara_identity_vault")

data class TrialLicenseState(
    val isProUnlocked: Boolean = false,
    val trialStartEpochMs: Long = 0L,
    val dailyDate: String = todayDateString(),
    val dailyUsedSeconds: Long = 0L
) {
    val daysElapsed: Int
        get() {
            if (trialStartEpochMs <= 0L) return 0
            val diffMs = (System.currentTimeMillis() - trialStartEpochMs).coerceAtLeast(0L)
            return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
        }

    val trialDayNumber: Int
        get() = (daysElapsed + 1).coerceIn(1, MAX_TRIAL_DAYS)

    val isTrialWindowExpired: Boolean
        get() = !isProUnlocked && daysElapsed >= MAX_TRIAL_DAYS

    val secondsRemainingToday: Long
        get() = if (isProUnlocked) Long.MAX_VALUE else (DAILY_LIMIT_SECONDS - dailyUsedSeconds).coerceAtLeast(0L)

    val isDailyQuotaExhausted: Boolean
        get() = !isProUnlocked && (dailyUsedSeconds >= DAILY_LIMIT_SECONDS || isTrialWindowExpired)

    companion object {
        const val MAX_TRIAL_DAYS = 4
        const val DAILY_LIMIT_SECONDS = 10L * 60L // 10 minutes per day
        private const val VALID_PROMO_SHA256 =
            "1d7c625f1601c4134ba3725de35d8eb9540b2fdde7e0494db80f1feedc812355"

        fun todayDateString(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun normalizeAndHashPromo(rawCode: String): String {
            val normalized = rawCode
                .trim()
                .lowercase(Locale.US)
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2212', '-')
                .replace(" ", "")
            return LocalVaultCrypto.sha256(normalized)
        }

        fun isValidPromoCode(rawCode: String): Boolean =
            normalizeAndHashPromo(rawCode) == VALID_PROMO_SHA256
    }
}

data class AssistantIdentityState(
    val assistantName: String = DEFAULT_NAME,
    val isNameLocked: Boolean = false,
    val voicePersona: AiVoicePersona = AiVoicePersona.SARA,
    val ttsEnabled: Boolean = true,
    val alwaysActiveEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,
    val memoryRetentionEnabled: Boolean = true,
    val allowCloudUploadPersonalData: Boolean = false,
    val assistantPermissionsConfirmed: Boolean = false,
    val emotion: EmotionalProfile = EmotionalProfile(),
    val license: TrialLicenseState = TrialLicenseState()
) {
    companion object {
        const val DEFAULT_NAME = "Sarajivkon"
    }
}

class AssistantStateStore(private val context: Context) {

    private object Keys {
        val ASSISTANT_NAME_ENC = stringPreferencesKey("assistant_name_enc")
        val NAME_LOCKED = booleanPreferencesKey("name_locked_once")
        val NAME_BINDING_HASH = stringPreferencesKey("name_binding_hash")
        val VOICE_PERSONA = stringPreferencesKey("voice_persona")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val ALWAYS_ACTIVE = booleanPreferencesKey("always_active_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val MEMORY_RETENTION = booleanPreferencesKey("memory_retention_enabled")
        val ALLOW_CLOUD_UPLOAD = booleanPreferencesKey("allow_cloud_upload_personal_data")
        val PERMISSIONS_CONFIRMED = booleanPreferencesKey("assistant_permissions_confirmed")
        val EMOTION_TONE = stringPreferencesKey("emotion_tone")
        val EMOTION_VALENCE = floatPreferencesKey("emotion_valence")
        val EMOTION_AROUSAL = floatPreferencesKey("emotion_arousal")
        val BOND_STRENGTH = floatPreferencesKey("bond_strength")
        val EMOTION_REASON = stringPreferencesKey("emotion_reason")
        val PRO_UNLOCKED_ENC = stringPreferencesKey("pro_unlocked_enc")
        val TRIAL_START_MS = longPreferencesKey("trial_start_ms")
        val DAILY_DATE = stringPreferencesKey("daily_quota_date")
        val DAILY_USED_SEC = longPreferencesKey("daily_used_seconds")
    }

    val stateFlow: Flow<AssistantIdentityState> = context.saraPrefs.data.map { prefs ->
        val encryptedName = prefs[Keys.ASSISTANT_NAME_ENC]
        val decodedName = if (encryptedName.isNullOrBlank()) {
            AssistantIdentityState.DEFAULT_NAME
        } else {
            LocalVaultCrypto.decrypt(encryptedName).ifBlank { AssistantIdentityState.DEFAULT_NAME }
        }
        val locked = prefs[Keys.NAME_LOCKED] ?: false
        val tone = runCatching {
            EmotionTone.valueOf(prefs[Keys.EMOTION_TONE] ?: EmotionTone.CALM.name)
        }.getOrDefault(EmotionTone.CALM)
        val persona = AiVoicePersona.fromNameSafe(prefs[Keys.VOICE_PERSONA])

        val proUnlocked = prefs[Keys.PRO_UNLOCKED_ENC]
            ?.let { LocalVaultCrypto.decrypt(it) == "PRO_ACTIVE" }
            ?: false
        val today = TrialLicenseState.todayDateString()
        val storedDate = prefs[Keys.DAILY_DATE] ?: today
        val usedSec = if (storedDate == today) (prefs[Keys.DAILY_USED_SEC] ?: 0L) else 0L
        val trialStart = prefs[Keys.TRIAL_START_MS] ?: 0L

        AssistantIdentityState(
            assistantName = decodedName,
            isNameLocked = locked,
            voicePersona = persona,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            alwaysActiveEnabled = prefs[Keys.ALWAYS_ACTIVE] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            memoryRetentionEnabled = prefs[Keys.MEMORY_RETENTION] ?: true,
            allowCloudUploadPersonalData = prefs[Keys.ALLOW_CLOUD_UPLOAD] ?: false,
            assistantPermissionsConfirmed = prefs[Keys.PERMISSIONS_CONFIRMED] ?: false,
            emotion = EmotionalProfile(
                tone = tone,
                valence = prefs[Keys.EMOTION_VALENCE] ?: 0.35f,
                arousal = prefs[Keys.EMOTION_AROUSAL] ?: 0.40f,
                bondStrength = prefs[Keys.BOND_STRENGTH] ?: 0.25f,
                lastReason = prefs[Keys.EMOTION_REASON] ?: "Idle baseline on local neural core"
            ),
            license = TrialLicenseState(
                isProUnlocked = proUnlocked,
                trialStartEpochMs = trialStart,
                dailyDate = today,
                dailyUsedSeconds = usedSec
            )
        )
    }

    suspend fun ensureTrialStarted() {
        val today = TrialLicenseState.todayDateString()
        context.saraPrefs.edit { prefs ->
            if ((prefs[Keys.TRIAL_START_MS] ?: 0L) == 0L) {
                prefs[Keys.TRIAL_START_MS] = System.currentTimeMillis()
            }
            if (prefs[Keys.DAILY_DATE] != today) {
                prefs[Keys.DAILY_DATE] = today
                prefs[Keys.DAILY_USED_SEC] = 0L
            }
        }
    }

    suspend fun incrementDailyUsageSecond() {
        val today = TrialLicenseState.todayDateString()
        context.saraPrefs.edit { prefs ->
            val currentDate = prefs[Keys.DAILY_DATE] ?: today
            val currentSec = if (currentDate == today) (prefs[Keys.DAILY_USED_SEC] ?: 0L) else 0L
            prefs[Keys.DAILY_DATE] = today
            prefs[Keys.DAILY_USED_SEC] = (currentSec + 1L).coerceAtMost(86400L)
        }
    }

    suspend fun syncLicenseFromCloud(
        isPro: Boolean,
        trialStartMs: Long,
        cloudDate: String,
        cloudUsedSeconds: Long
    ) {
        val today = TrialLicenseState.todayDateString()
        context.saraPrefs.edit { prefs ->
            if (isPro) {
                prefs[Keys.PRO_UNLOCKED_ENC] = LocalVaultCrypto.encrypt("PRO_ACTIVE")
            }
            if (trialStartMs > 0L) {
                val existing = prefs[Keys.TRIAL_START_MS] ?: 0L
                if (existing == 0L || trialStartMs < existing) {
                    prefs[Keys.TRIAL_START_MS] = trialStartMs
                }
            }
            if (cloudDate == today) {
                val localSec = if (prefs[Keys.DAILY_DATE] == today) (prefs[Keys.DAILY_USED_SEC] ?: 0L) else 0L
                prefs[Keys.DAILY_DATE] = today
                prefs[Keys.DAILY_USED_SEC] = maxOf(localSec, cloudUsedSeconds)
            }
        }
    }

    suspend fun unlockProWithPromo(rawCode: String): Boolean {
        if (!TrialLicenseState.isValidPromoCode(rawCode)) return false
        context.saraPrefs.edit { prefs ->
            prefs[Keys.PRO_UNLOCKED_ENC] = LocalVaultCrypto.encrypt("PRO_ACTIVE")
        }
        return true
    }

    suspend fun setVoicePersona(persona: AiVoicePersona) {
        context.saraPrefs.edit { it[Keys.VOICE_PERSONA] = persona.name }
    }

    suspend fun lockAssistantNameOnce(requestedName: String): Boolean {
        val trimmed = requestedName.trim().take(24)
        if (trimmed.isEmpty()) return false
        var succeeded = false
        context.saraPrefs.edit { prefs ->
            val alreadyLocked = prefs[Keys.NAME_LOCKED] ?: false
            if (!alreadyLocked) {
                prefs[Keys.ASSISTANT_NAME_ENC] = LocalVaultCrypto.encrypt(trimmed)
                prefs[Keys.NAME_LOCKED] = true
                prefs[Keys.NAME_BINDING_HASH] = LocalVaultCrypto.sha256(trimmed)
                succeeded = true
            }
        }
        return succeeded
    }

    suspend fun syncIdentityFromCloud(assistantName: String, nameLocked: Boolean, persona: AiVoicePersona) {
        context.saraPrefs.edit { prefs ->
            if (!(prefs[Keys.NAME_LOCKED] ?: false) && assistantName.isNotBlank()) {
                prefs[Keys.ASSISTANT_NAME_ENC] = LocalVaultCrypto.encrypt(assistantName.take(24))
                prefs[Keys.NAME_LOCKED] = nameLocked
            }
            prefs[Keys.VOICE_PERSONA] = persona.name
        }
    }

    suspend fun getCurrentSnapshot(): AssistantIdentityState = stateFlow.first()

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.saraPrefs.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setAlwaysActiveEnabled(enabled: Boolean) {
        context.saraPrefs.edit { it[Keys.ALWAYS_ACTIVE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.saraPrefs.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setMemoryRetentionEnabled(enabled: Boolean) {
        context.saraPrefs.edit { it[Keys.MEMORY_RETENTION] = enabled }
    }

    suspend fun setAllowCloudUploadPersonalData(enabled: Boolean) {
        context.saraPrefs.edit { it[Keys.ALLOW_CLOUD_UPLOAD] = enabled }
    }

    suspend fun setAssistantPermissionsConfirmed(confirmed: Boolean) {
        context.saraPrefs.edit { it[Keys.PERMISSIONS_CONFIRMED] = confirmed }
    }

    suspend fun updateEmotion(profile: EmotionalProfile) {
        context.saraPrefs.edit { prefs ->
            prefs[Keys.EMOTION_TONE] = profile.tone.name
            prefs[Keys.EMOTION_VALENCE] = profile.valence.coerceIn(-1f, 1f)
            prefs[Keys.EMOTION_AROUSAL] = profile.arousal.coerceIn(0f, 1f)
            prefs[Keys.BOND_STRENGTH] = profile.bondStrength.coerceIn(0f, 1f)
            prefs[Keys.EMOTION_REASON] = profile.lastReason
        }
    }
}
