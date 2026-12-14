package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.AssistantStateStore
import com.example.data.DecryptedMemory
import com.example.data.DecryptedMessage
import com.example.data.DecryptedVoiceCommand
import com.example.data.SaraVaultDatabase
import com.example.data.SaraVaultRepository
import com.example.data.TrialLicenseState
import com.example.data.VoiceActionType
import com.example.device.DeviceController
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppSummary
import com.example.device.PermissionMatrixStatus
import com.example.device.SaraAlwaysActiveService
import com.example.firebase.LicenseAndProfileRepository
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.ml.CodeGenerationOutput
import com.example.ml.DevSecurityGenerator
import com.example.ml.LiteRtIntentClassifier
import com.example.ml.OfflineAcousticRecognizer
import com.example.ml.SaraNluEngine
import com.example.voice.VoiceEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SaraViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val cloudRepo: LicenseAndProfileRepository,
    private val signedInEmail: String,
    private val signedInDisplayName: String
) : ViewModel() {

    private val stateStore = AssistantStateStore(appContext)
    private val database = SaraVaultDatabase.getInstance(appContext)
    private val repository = SaraVaultRepository(database.vaultDao())
    private val classifier = LiteRtIntentClassifier(appContext)
    private val acousticRecognizer = OfflineAcousticRecognizer(appContext)
    val deviceController = DeviceController(appContext)
    private val nluEngine = SaraNluEngine(classifier, deviceController, repository)

    private val voiceEngine = VoiceEngine(appContext) { spokenText ->
        sendUserMessage(spokenText, spokenOrigin = true)
    }

    val identityState: StateFlow<AssistantIdentityState> = stateStore.stateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantIdentityState())

    private val _ephemeralMessages = MutableStateFlow<List<DecryptedMessage>>(emptyList())
    private var ephemeralNextId = -1L

    val messages: StateFlow<List<DecryptedMessage>> = combine(
        identityState,
        repository.messages,
        _ephemeralMessages
    ) { idState, storedMsgs, transientMsgs ->
        if (idState.memoryRetentionEnabled) storedMsgs else transientMsgs
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<DecryptedMemory>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceCommands: StateFlow<List<DecryptedVoiceCommand>> = repository.voiceCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val voiceError: StateFlow<String?> = voiceEngine.voiceError

    private val _isAcousticListening = MutableStateFlow(false)
    val isAcousticListening: StateFlow<Boolean> = _isAcousticListening.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _permissionMatrix = MutableStateFlow(deviceController.getPermissionMatrix())
    val permissionMatrix: StateFlow<PermissionMatrixStatus> = _permissionMatrix.asStateFlow()

    private val _telemetry = MutableStateFlow(deviceController.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppSummary>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppSummary>> = _installedApps.asStateFlow()

    private val _labCodeOutput = MutableStateFlow(
        DevSecurityGenerator.generateCodeResponse("compose screen")
    )
    val labCodeOutput: StateFlow<CodeGenerationOutput> = _labCodeOutput.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _promoError = MutableStateFlow<String?>(null)
    val promoError: StateFlow<String?> = _promoError.asStateFlow()

    init {
        viewModelScope.launch {
            classifier.initialize()
            acousticRecognizer.initialize()
            repository.seedDefaultsIfNeeded()
            stateStore.ensureTrialStarted()
            refreshSystemSnapshot()

            val snap = stateStore.getCurrentSnapshot()
            cloudRepo.ensureUserInitialized(
                email = signedInEmail,
                displayName = signedInDisplayName,
                assistantName = snap.assistantName,
                nameLocked = snap.isNameLocked,
                voicePersona = snap.voicePersona
            )
        }

        // Sync license state from Firestore
        viewModelScope.launch {
            cloudRepo.observeLicense(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    val fsError = generateSequence(e) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    handleFirestoreError(fsError ?: e, OperationType.GET, "users/$currentUserId/entitlements/license")
                }
                .collect { lic ->
                    if (lic != null) {
                        stateStore.syncLicenseFromCloud(
                            isPro = lic.planTier == "PRO_PROMO",
                            trialStartMs = lic.trialStartAt?.toDate()?.time ?: 0L,
                            cloudDate = lic.dailyDate,
                            cloudUsedSeconds = lic.dailyUsedSeconds
                        )
                    }
                }
        }

        // Sync assistant name lock & persona from Firestore
        viewModelScope.launch {
            cloudRepo.observeProfile(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    val fsError = generateSequence(e) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    handleFirestoreError(fsError ?: e, OperationType.GET, "users/$currentUserId")
                }
                .collect { profile ->
                    if (profile != null) {
                        stateStore.syncIdentityFromCloud(
                            assistantName = profile.assistantName,
                            nameLocked = profile.nameLocked,
                            persona = AiVoicePersona.fromNameSafe(profile.voicePersona)
                        )
                    }
                }
        }

        // Daily 10-minute free trial usage meter (paused automatically once Pro unlocked)
        viewModelScope.launch {
            var tickCounter = 0
            while (isActive) {
                delay(1000L)
                val snap = stateStore.getCurrentSnapshot()
                if (!snap.license.isProUnlocked && !snap.license.isDailyQuotaExhausted) {
                    stateStore.incrementDailyUsageSecond()
                    tickCounter++
                    val updated = stateStore.getCurrentSnapshot()
                    if (tickCounter >= 30 || updated.license.isDailyQuotaExhausted) {
                        tickCounter = 0
                        cloudRepo.syncDailyUsage(
                            date = updated.license.dailyDate,
                            usedSeconds = updated.license.dailyUsedSeconds
                        )
                    }
                }
            }
        }
    }

    fun refreshSystemSnapshot() {
        viewModelScope.launch {
            _permissionMatrix.value = deviceController.getPermissionMatrix()
            _telemetry.value = withContext(Dispatchers.IO) { deviceController.readTelemetry() }
            if (_installedApps.value.isEmpty()) {
                _installedApps.value = withContext(Dispatchers.IO) {
                    deviceController.getLaunchableApps()
                }
            }
        }
    }

    fun refreshAppsAndSecurity() {
        viewModelScope.launch {
            _installedApps.value = withContext(Dispatchers.IO) {
                deviceController.getLaunchableApps()
            }
            _telemetry.value = withContext(Dispatchers.IO) { deviceController.readTelemetry() }
            _permissionMatrix.value = deviceController.getPermissionMatrix()
            _statusBanner.value = "Security & package inventory refreshed offline."
        }
    }

    fun sendUserMessage(text: String, spokenOrigin: Boolean = false) {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || _isProcessing.value) return

        viewModelScope.launch {
            val snapshot = stateStore.getCurrentSnapshot()
            if (snapshot.license.isDailyQuotaExhausted) {
                _statusBanner.value = "Daily 10-minute free trial limit reached. Enter promo code to unlock Pro."
                return@launch
            }
            _isProcessing.value = true
            try {
                if (snapshot.memoryRetentionEnabled) {
                    repository.appendMessage(isUser = true, text = cleaned)
                } else {
                    appendEphemeralMessage(isUser = true, text = cleaned)
                }

                val result = nluEngine.processInput(
                    rawInput = cleaned,
                    identity = snapshot,
                    onEnableAlwaysActive = { setAlwaysActive(true) }
                )

                if (snapshot.memoryRetentionEnabled) {
                    stateStore.updateEmotion(result.updatedEmotion)
                    repository.appendMessage(
                        isUser = false,
                        text = result.replyText,
                        codeBlock = result.codeBlock,
                        codeLanguage = result.codeLanguage,
                        intentLabel = result.intent.displayName,
                        emotionLabel = result.updatedEmotion.tone.label,
                        confidence = result.confidence,
                        latencyMs = result.latencyMs,
                        actionExecuted = result.actionExecuted
                    )
                    if (result.actionExecuted.isNotBlank()) {
                        repository.saveMemory(
                            title = "Action: ${result.actionExecuted}",
                            content = "Command \"$cleaned\" -> ${result.actionExecuted}",
                            emotionTag = result.updatedEmotion.tone.name,
                            category = "Device Activity",
                            importance = 2
                        )
                    }
                } else {
                    appendEphemeralMessage(
                        isUser = false,
                        text = result.replyText,
                        codeBlock = result.codeBlock,
                        codeLanguage = result.codeLanguage,
                        intentLabel = "${result.intent.displayName} • Memory OFF",
                        emotionLabel = result.updatedEmotion.tone.label,
                        confidence = result.confidence,
                        latencyMs = result.latencyMs,
                        actionExecuted = result.actionExecuted
                    )
                }

                if (snapshot.ttsEnabled || spokenOrigin) {
                    voiceEngine.speak(result.replyText, result.updatedEmotion.tone, snapshot.voicePersona)
                }
                refreshSystemSnapshot()
            } finally {
                _isProcessing.value = false
            }
        }
    }

    private fun appendEphemeralMessage(
        isUser: Boolean,
        text: String,
        codeBlock: String = "",
        codeLanguage: String = "",
        intentLabel: String = "",
        emotionLabel: String = "",
        confidence: Float = 0f,
        latencyMs: Double = 0.0,
        actionExecuted: String = ""
    ) {
        val next = DecryptedMessage(
            id = ephemeralNextId--,
            isUser = isUser,
            text = text,
            codeBlock = codeBlock,
            codeLanguage = codeLanguage,
            intentLabel = intentLabel,
            emotionLabel = emotionLabel,
            confidence = confidence,
            latencyMs = latencyMs,
            actionExecuted = actionExecuted,
            timestamp = System.currentTimeMillis()
        )
        _ephemeralMessages.value = _ephemeralMessages.value + next
    }

    fun startVoiceListening() {
        if (identityState.value.license.isDailyQuotaExhausted) {
            _statusBanner.value = "Free trial limit reached for today. Activate Pro with your promo code."
            return
        }
        voiceEngine.startListening()
    }

    fun stopVoiceListening() = voiceEngine.stopListening()

    fun startAcousticTfliteCommand() {
        if (_isAcousticListening.value || _isProcessing.value) return
        if (identityState.value.license.isDailyQuotaExhausted) {
            _statusBanner.value = "Free trial limit reached for today. Activate Pro with your promo code."
            return
        }
        viewModelScope.launch {
            _isAcousticListening.value = true
            try {
                val res = acousticRecognizer.captureAndClassify(1100L)
                val prompt = res.command.mappedPrompt
                if (prompt != null && res.confidence >= 0.35f) {
                    _statusBanner.value =
                        "TFLite Acoustic matched ${res.command.label} (${(res.confidence * 100).toInt()}%, ${"%.1f".format(res.latencyMs)}ms)"
                    sendUserMessage(prompt, spokenOrigin = true)
                } else {
                    _statusBanner.value =
                        "TFLite Acoustic (${res.backend}): ${res.command.label} (${(res.confidence * 100).toInt()}%). Speak louder or type/add a custom command."
                }
            } finally {
                _isAcousticListening.value = false
            }
        }
    }

    fun stopSpeaking() = voiceEngine.stopSpeaking()

    fun clearVoiceError() = voiceEngine.clearError()

    fun toggleTts(enabled: Boolean) {
        viewModelScope.launch {
            stateStore.setTtsEnabled(enabled)
            if (!enabled) voiceEngine.stopSpeaking()
        }
    }

    fun setVoicePersona(persona: AiVoicePersona) {
        viewModelScope.launch {
            stateStore.setVoicePersona(persona)
            cloudRepo.updateVoicePersona(persona)
            val snap = stateStore.getCurrentSnapshot()
            _statusBanner.value = "AI Voice switched to ${persona.displayName} (${persona.subtitle})."
            if (snap.ttsEnabled) {
                voiceEngine.testVoicePersona(persona, snap.assistantName)
            }
        }
    }

    fun testVoicePersona(persona: AiVoicePersona) {
        voiceEngine.testVoicePersona(persona, identityState.value.assistantName)
    }

    fun redeemPromoCode(rawCode: String) {
        viewModelScope.launch {
            val ok = stateStore.unlockProWithPromo(rawCode)
            if (!ok) {
                _promoError.value = "Invalid promo code. Please verify your code and try again."
                return@launch
            }
            _promoError.value = null
            val snap = stateStore.getCurrentSnapshot()
            cloudRepo.redeemPromoUnlock(
                rawCode = rawCode,
                date = snap.license.dailyDate,
                usedSeconds = snap.license.dailyUsedSeconds
            )
            _statusBanner.value = "Pro unlocked permanently! Unlimited offline usage active."
        }
    }

    fun clearPromoError() {
        _promoError.value = null
    }

    fun setAlwaysActive(enabled: Boolean) {
        viewModelScope.launch {
            val name = stateStore.getCurrentSnapshot().assistantName
            stateStore.setAlwaysActiveEnabled(enabled)
            if (enabled) {
                SaraAlwaysActiveService.start(appContext, name)
                _statusBanner.value = "$name Always-Active Sentinel running."
            } else {
                SaraAlwaysActiveService.stop(appContext)
                _statusBanner.value = "Always-Active Sentinel paused."
            }
            _permissionMatrix.value = deviceController.getPermissionMatrix()
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            stateStore.setKeepScreenOn(enabled)
            _statusBanner.value = if (enabled) {
                "Display keep-awake enabled while assistant is open."
            } else {
                "Display auto-sleep restored."
            }
        }
    }

    fun confirmOneTimeName(newName: String) {
        viewModelScope.launch {
            val ok = stateStore.lockAssistantNameOnce(newName)
            if (ok) {
                cloudRepo.lockAssistantName(newName)
                val snap = stateStore.getCurrentSnapshot()
                _statusBanner.value = "Identity permanently bound to ${snap.assistantName}."
                if (snap.ttsEnabled) {
                    voiceEngine.speak(
                        "My identity is now permanently set to ${snap.assistantName}.",
                        snap.emotion.tone,
                        snap.voicePersona
                    )
                }
            } else {
                _statusBanner.value = "Identity is already permanently locked."
            }
        }
    }

    fun lockScreenNow() {
        val (_, msg) = deviceController.lockDeviceScreen()
        _statusBanner.value = msg
        refreshSystemSnapshot()
    }

    fun toggleFlashlight() {
        val (_, msg) = deviceController.toggleFlashlight()
        _statusBanner.value = msg
        refreshSystemSnapshot()
    }

    fun adjustAudio(mute: Boolean) {
        _statusBanner.value = deviceController.adjustAudio(mute)
    }

    fun openSystemSettings(section: String) {
        _statusBanner.value = deviceController.openSystemSettings(section)
    }

    fun triggerGlobalAction(action: String) {
        val (_, msg) = deviceController.triggerGlobalAction(action)
        _statusBanner.value = msg
    }

    fun launchApp(query: String) {
        val (_, msg) = deviceController.launchAppByQuery(query)
        _statusBanner.value = msg
    }

    fun deviceAdminIntent(): Intent = deviceController.requestDeviceAdminIntent()

    fun openAccessibilitySettings() = deviceController.openAccessibilitySettings()

    fun requestAssistantRoleIntent(): Intent? = deviceController.requestAssistantRoleIntent()

    fun openAppDetailsSettings() = deviceController.openAppDetailsSettings()

    fun setMemoryRetentionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            stateStore.setMemoryRetentionEnabled(enabled)
            _ephemeralMessages.value = emptyList()
            _statusBanner.value = if (enabled) {
                "Memory Engine ON: All interactions & parameters will be retained in AES-256-GCM storage."
            } else {
                "Memory Engine OFF: Zero-retention incognito mode active. No memory parameters will be saved."
            }
        }
    }

    fun setAllowCloudUploadPersonalData(enabled: Boolean) {
        viewModelScope.launch {
            stateStore.setAllowCloudUploadPersonalData(enabled)
            _statusBanner.value = if (enabled) {
                "Personal data cloud export permission toggled ON by user."
            } else {
                "Zero-Leak Firewall ACTIVE: AI is strictly blocked from uploading personal data online."
            }
        }
    }

    fun confirmActivationGate() {
        viewModelScope.launch {
            refreshSystemSnapshot()
            val matrix = deviceController.getPermissionMatrix()
            if (!matrix.isActivationGateSatisfied) {
                _statusBanner.value =
                    "Grant Runtime Permissions, Device Admin Shield, and Accessibility Assistant UI to activate J.A.R.V.I.S. Core."
                return@launch
            }
            stateStore.setAssistantPermissionsConfirmed(true)
            setAlwaysActive(true)
            val name = stateStore.getCurrentSnapshot().assistantName
            _statusBanner.value = "$name J.A.R.V.I.S. Core Online. Device Admin Shield active in Settings."
        }
    }

    fun synthesizeCode(prompt: String) {
        _labCodeOutput.value = DevSecurityGenerator.generateCodeResponse(prompt)
    }

    fun addCustomVoiceCommand(trigger: String, actionType: VoiceActionType, arg: String, reply: String) {
        if (trigger.isBlank()) return
        viewModelScope.launch {
            repository.addVoiceCommand(trigger, actionType, arg, reply)
            _statusBanner.value = "Encrypted voice routine \"$trigger\" saved."
        }
    }

    fun toggleVoiceCommand(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.toggleVoiceCommand(id, enabled) }
    }

    fun deleteVoiceCommand(id: Long) {
        viewModelScope.launch { repository.deleteVoiceCommand(id) }
    }

    fun saveManualMemory(title: String, content: String, category: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            if (!identityState.value.memoryRetentionEnabled) {
                _statusBanner.value = "Memory Engine is OFF. Turn Memory ON to save parameters."
                return@launch
            }
            val tone = identityState.value.emotion.tone.name
            repository.saveMemory(title.trim(), content.trim(), tone, category.trim().ifBlank { "Note" }, 4)
            _statusBanner.value = "Memory sealed with AES-256-GCM."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun wipeAllVaultData() {
        viewModelScope.launch {
            repository.clearMemories()
            repository.clearConversation()
            _ephemeralMessages.value = emptyList()
            _statusBanner.value = "Local encrypted memory and conversation logs wiped."
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        voiceEngine.release()
        classifier.close()
        acousticRecognizer.close()
        super.onCleared()
    }
}
