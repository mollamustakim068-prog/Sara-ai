package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.AssistantStateStore
import com.example.data.SaraVaultDatabase
import com.example.data.SaraVaultRepository
import com.example.data.TrialLicenseState
import com.example.device.DeviceController
import com.example.device.PermissionMatrixStatus
import com.example.ml.DevSecurityGenerator
import com.example.ml.IntentClass
import com.example.ml.LiteRtIntentClassifier
import com.example.ml.OfflineAcousticRecognizer
import com.example.ml.SaraNluEngine
import com.example.security.LocalVaultCrypto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun app_name_matches_sara_ai() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Sara AI", context.getString(R.string.app_name))
    }

    @Test
    fun one_time_name_customization_locks_permanently() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        val initial = store.getCurrentSnapshot()
        assertEquals(AssistantIdentityState.DEFAULT_NAME, initial.assistantName)
        assertFalse(initial.isNameLocked)

        val firstAttempt = store.lockAssistantNameOnce("NovaCore")
        assertTrue(firstAttempt)

        val lockedSnapshot = store.getCurrentSnapshot()
        assertEquals("NovaCore", lockedSnapshot.assistantName)
        assertTrue(lockedSnapshot.isNameLocked)

        val secondAttempt = store.lockAssistantNameOnce("OtherName")
        assertFalse(secondAttempt)
        assertEquals("NovaCore", store.getCurrentSnapshot().assistantName)
    }

    @Test
    fun offline_neural_classifier_routes_core_intents() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classifier = LiteRtIntentClassifier(context)
        val acoustic = OfflineAcousticRecognizer(context)
        try {
            acoustic.initialize()

            val lockRes = classifier.classify("lock my phone screen now")
            assertEquals(IntentClass.LOCK_SECURITY, lockRes.intent)

            val devRes = classifier.classify("write kotlin jetpack compose code")
            assertEquals(IntentClass.CODING_DEV, devRes.intent)

            val secRes = classifier.classify("run security audit on installed apps")
            assertEquals(IntentClass.ETHICAL_HACK_SEC, secRes.intent)

            val emoRes = classifier.classify("i feel stressed overwhelmed tired today")
            assertEquals(IntentClass.EMOTIONAL_CHAT, emoRes.intent)
        } finally {
            classifier.close()
            acoustic.close()
        }
    }

    @Test
    fun vault_crypto_roundtrip_and_entropy_work() {
        val secret = "Sarajivkon offline private note #42"
        val cipher = LocalVaultCrypto.encrypt(secret)
        assertNotEquals(secret, cipher)
        assertTrue(cipher.startsWith("v1:"))
        assertEquals(secret, LocalVaultCrypto.decrypt(cipher))

        val (bits, rating, _) = DevSecurityGenerator.analyzePasswordEntropy("CorrectHorse#99!Battery")
        assertTrue(bits > 80.0)
        assertEquals("Hardened", rating)
    }

    @Test
    fun trial_quota_and_promo_code_validation_work() = runTest {
        val now = System.currentTimeMillis()
        val activeTrial = TrialLicenseState(
            isProUnlocked = false,
            trialStartEpochMs = now,
            dailyUsedSeconds = 120L
        )
        assertEquals(1, activeTrial.trialDayNumber)
        assertEquals(480L, activeTrial.secondsRemainingToday)
        assertFalse(activeTrial.isDailyQuotaExhausted)

        val exhaustedDaily = activeTrial.copy(dailyUsedSeconds = 600L)
        assertTrue(exhaustedDaily.isDailyQuotaExhausted)

        val expiredWindow = TrialLicenseState(
            isProUnlocked = false,
            trialStartEpochMs = now - (4L * 24L * 60L * 60L * 1000L + 1000L),
            dailyUsedSeconds = 0L
        )
        assertTrue(expiredWindow.isTrialWindowExpired)
        assertTrue(expiredWindow.isDailyQuotaExhausted)

        // En-dash promo code (exact prompt format) and standard hyphen
        assertTrue(TrialLicenseState.isValidPromoCode("mustakim\u2013853742"))
        assertTrue(TrialLicenseState.isValidPromoCode("mustakim-853742"))
        assertFalse(TrialLicenseState.isValidPromoCode("wrong-000000"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AssistantStateStore(context)
        assertFalse(store.unlockProWithPromo("bad-code"))
        assertTrue(store.unlockProWithPromo("mustakim\u2013853742"))
        assertTrue(store.getCurrentSnapshot().license.isProUnlocked)
        assertFalse(store.getCurrentSnapshot().license.isDailyQuotaExhausted)

        assertTrue(AiVoicePersona.SARA.basePitch > AiVoicePersona.VENOM.basePitch)
    }

    @Test
    fun memory_toggle_controls_parameter_retention_and_gate_checks_permissions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = SaraVaultDatabase.getInstance(context)
        val repo = SaraVaultRepository(db.vaultDao())
        repo.clearMemories()
        val classifier = LiteRtIntentClassifier(context)
        val controller = DeviceController(context)
        val nlu = SaraNluEngine(classifier, controller, repo)
        try {
            // Memory OFF -> does NOT store parameters
            val offIdentity = AssistantIdentityState(memoryRetentionEnabled = false)
            assertFalse(offIdentity.allowCloudUploadPersonalData)
            nlu.processInput("remember my secret code 9911", offIdentity) {}
            assertEquals(0, repo.memories.first().size)

            // Memory ON -> retains parameter encrypted locally
            val onIdentity = AssistantIdentityState(memoryRetentionEnabled = true)
            nlu.processInput("remember my secret code 9911", onIdentity) {}
            assertEquals(1, repo.memories.first().size)
        } finally {
            classifier.close()
        }

        val incomplete = PermissionMatrixStatus(
            microphoneGranted = true,
            notificationsGranted = true,
            deviceAdminActive = false,
            accessibilityActive = true,
            assistantRoleHeld = false,
            alwaysActiveRunning = false,
            torchOn = false
        )
        assertFalse(incomplete.isActivationGateSatisfied)

        val complete = incomplete.copy(deviceAdminActive = true)
        assertTrue(complete.isActivationGateSatisfied)
    }
}
