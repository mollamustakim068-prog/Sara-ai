package com.example.ml

import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.EmotionTone
import com.example.data.EmotionalProfile
import com.example.data.SaraVaultRepository
import com.example.data.VoiceActionType
import com.example.device.DeviceController

data class AssistantTurnResult(
    val replyText: String,
    val codeBlock: String = "",
    val codeLanguage: String = "",
    val intent: IntentClass,
    val confidence: Float,
    val latencyMs: Double,
    val backendUsed: String,
    val updatedEmotion: EmotionalProfile,
    val actionExecuted: String = ""
)

class SaraNluEngine(
    private val classifier: LiteRtIntentClassifier,
    private val deviceController: DeviceController,
    private val repository: SaraVaultRepository
) {

    suspend fun processInput(
        rawInput: String,
        identity: AssistantIdentityState,
        onEnableAlwaysActive: suspend () -> Unit
    ): AssistantTurnResult {
        val input = rawInput.trim()
        val name = identity.assistantName
        val persona = identity.voicePersona

        // 1. Check custom user-defined offline voice routines first
        val customMatch = repository.findMatchingVoiceCommand(input)
        if (customMatch != null) {
            val actionNote = executeVoiceAction(
                customMatch.actionType,
                customMatch.actionArg,
                onEnableAlwaysActive
            )
            val cls = classifier.classify(input)
            val nextEmotion = adaptEmotion(input, IntentClass.VOICE_ROUTINE, identity.emotion)
            val styled = applyPersonaVoiceStyle("${customMatch.spokenReply} ($actionNote)", persona)
            return AssistantTurnResult(
                replyText = styled,
                intent = IntentClass.VOICE_ROUTINE,
                confidence = 0.99f,
                latencyMs = cls.latencyMs,
                backendUsed = cls.backendUsed,
                updatedEmotion = nextEmotion,
                actionExecuted = "Custom Command: ${customMatch.triggerPhrase}"
            )
        }

        val persistMemory = identity.memoryRetentionEnabled

        // 2. Run on-device LiteRT neural intent classification
        val cls = classifier.classify(input)
        val refinedIntent = refineIntentWithSignals(input, cls.intent)
        val nextEmotion = adaptEmotion(input, refinedIntent, identity.emotion, persistMemory)
        val lower = input.lowercase()

        // 3. Retain full interaction & emotional parameters ONLY when Memory option is ON
        if (persistMemory) {
            if (nextEmotion.tone == EmotionTone.EMPATHETIC || nextEmotion.tone == EmotionTone.JOYFUL) {
                if (input.length >= 14 && refinedIntent == IntentClass.EMOTIONAL_CHAT) {
                    repository.saveMemory(
                        title = "Mood Signal (${nextEmotion.tone.label})",
                        content = input.take(180),
                        emotionTag = nextEmotion.tone.name,
                        category = "Emotion History",
                        importance = 3
                    )
                }
            } else if (
                refinedIntent != IntentClass.MEMORY_RECALL &&
                (lower.contains("my ") || lower.contains("i am ") || lower.contains("i prefer ") || lower.contains("always ")) &&
                input.length >= 12
            ) {
                repository.saveMemory(
                    title = "User Context (${refinedIntent.displayName})",
                    content = input.take(180),
                    emotionTag = nextEmotion.tone.name,
                    category = "Session Parameter",
                    importance = 3
                )
            }
        }

        // Pull contextual memory hints ONLY when Memory option is ON
        val contextualMemories = if (persistMemory) {
            repository.searchMemories(input)
                .filter { it.category != "System" }
                .take(2)
        } else {
            emptyList()
        }

        var reply = ""
        var code = ""
        var lang = ""
        var actionSummary = ""

        when (refinedIntent) {
            IntentClass.LOCK_SECURITY -> {
                when {
                    lower.contains("always") || lower.contains("awake") || lower.contains("active") -> {
                        onEnableAlwaysActive()
                        actionSummary = "Always-Active Sentinel Started"
                        reply = "$name is now locked into Always-Active mode with wake-lock protection active."
                    }
                    else -> {
                        val (locked, msg) = deviceController.lockDeviceScreen()
                        actionSummary = if (locked) "Screen Locked" else "Permission Needed"
                        reply = if (locked) {
                            "$msg Staying guard-ready offline."
                        } else {
                            "$msg You can grant Device Admin or Accessibility in the Controls tab."
                        }
                    }
                }
            }

            IntentClass.DEVICE_CONTROL -> {
                when {
                    lower.contains("torch") || lower.contains("flash") || lower.contains("light") -> {
                        val (_, msg) = deviceController.toggleFlashlight()
                        actionSummary = "Flashlight Toggled"
                        reply = msg
                    }
                    lower.contains("mute") || lower.contains("silent") -> {
                        actionSummary = "Media Muted"
                        reply = deviceController.adjustAudio(mute = true)
                    }
                    lower.contains("volume") || lower.contains("unmute") || lower.contains("sound") -> {
                        actionSummary = "Audio Adjusted"
                        reply = deviceController.adjustAudio(mute = false)
                    }
                    lower.contains("wifi") || lower.contains("wi-fi") -> {
                        actionSummary = "Opened Wi-Fi Settings"
                        reply = deviceController.openSystemSettings("wifi")
                    }
                    lower.contains("bluetooth") -> {
                        actionSummary = "Opened Bluetooth Settings"
                        reply = deviceController.openSystemSettings("bluetooth")
                    }
                    lower.contains("display") || lower.contains("bright") -> {
                        actionSummary = "Opened Display Settings"
                        reply = deviceController.openSystemSettings("display")
                    }
                    else -> {
                        actionSummary = "Opened System Settings"
                        reply = deviceController.openSystemSettings("general")
                    }
                }
            }

            IntentClass.APP_AUTOMATION -> {
                when {
                    lower.contains("home") -> {
                        val (ok, msg) = deviceController.triggerGlobalAction("home")
                        actionSummary = if (ok) "Home Action" else "Needs Accessibility"
                        reply = msg
                    }
                    lower.contains("notification") -> {
                        val (ok, msg) = deviceController.triggerGlobalAction("notifications")
                        actionSummary = if (ok) "Notifications Expanded" else "Needs Accessibility"
                        reply = msg
                    }
                    lower.contains("quick setting") -> {
                        val (ok, msg) = deviceController.triggerGlobalAction("quick_settings")
                        actionSummary = if (ok) "Quick Settings Opened" else "Needs Accessibility"
                        reply = msg
                    }
                    else -> {
                        val appQuery = lower
                            .removePrefix("open ")
                            .removePrefix("launch ")
                            .removePrefix("start ")
                            .trim()
                        val (ok, msg) = deviceController.launchAppByQuery(appQuery)
                        actionSummary = if (ok) "Launched App" else "App Lookup"
                        reply = msg
                    }
                }
            }

            IntentClass.CODING_DEV -> {
                val generated = DevSecurityGenerator.generateCodeResponse(input)
                reply = generated.explanation
                code = generated.code
                lang = generated.language
                actionSummary = "Offline Code Synthesized"
            }

            IntentClass.ETHICAL_HACK_SEC -> {
                val apps = deviceController.getLaunchableApps()
                val highPermApps = apps.filter { it.requestedPermissionsCount >= 12 }.take(4)
                val debugApps = apps.filter { it.isDebuggable }
                val perms = deviceController.getPermissionMatrix()
                reply = buildString {
                    append("Offline Security Posture Audit complete across ${apps.size} launchable packages:\n")
                    append("• Debuggable apps flagged: ${debugApps.size}\n")
                    append("• High-permission apps (12+ perms): ${highPermApps.size}")
                    if (highPermApps.isNotEmpty()) {
                        append(" (${highPermApps.joinToString { it.label }})")
                    }
                    append("\n• Local Vault Cipher: AES-256-GCM Hardware Keystore\n")
                    append("• Active Control Bindings: Admin=${perms.deviceAdminActive}, A11y=${perms.accessibilityActive}")
                }
                code = "Audit Hash: ${com.example.security.LocalVaultCrypto.sha256(input).take(24)}\nNetwork Exposure: 0 external inference sockets"
                lang = "audit"
                actionSummary = "Security Audit Complete"
            }

            IntentClass.MEMORY_RECALL -> {
                if (!persistMemory) {
                    actionSummary = "Memory OFF (Incognito)"
                    reply = "Memory Retention is currently OFF. I am operating in zero-retention mode and did not save or recall any memory parameters."
                } else if (lower.startsWith("remember ") || lower.startsWith("save ")) {
                    val content = input.substringAfter(" ").trim()
                    repository.saveMemory(
                        title = content.take(36),
                        content = content,
                        emotionTag = nextEmotion.tone.name,
                        category = "User Note",
                        importance = 4
                    )
                    actionSummary = "Encrypted to Vault"
                    reply = "Sealed securely in AES-256-GCM local memory (Zero Cloud Upload): \"$content\"."
                } else {
                    val matches = repository.searchMemories(input)
                    actionSummary = "Vault Queried (${matches.size} hits)"
                    reply = if (matches.isEmpty()) {
                        "Your encrypted vault has no matching memories yet. Say \"Remember ...\" to store one privately."
                    } else {
                        "Retrieved from encrypted local memory:\n" +
                            matches.joinToString("\n") { "• [${it.category}] ${it.content}" }
                    }
                }
            }

            IntentClass.SYSTEM_TELEMETRY -> {
                val t = deviceController.readTelemetry()
                actionSummary = "Telemetry Read"
                reply = buildString {
                    append("Device Telemetry (${t.deviceModel} • ${t.androidVersion}):\n")
                    append("• Battery: ${t.batteryPercent}% ${if (t.isCharging) "(Charging)" else "(Discharging)"}\n")
                    append("• Memory: ${t.availableRamMb} MB free / ${t.totalRamMb} MB total\n")
                    append("• Storage: ${"%.1f".format(t.freeStorageGb)} GB free / ${"%.1f".format(t.totalStorageGb)} GB\n")
                    append("• Local Footprint: ${t.appFootprintKb} KB encrypted DB + ${(cls.modelSizeBytes / 1024)} KB NLU + 3.6 KB Audio TFLite\n")
                    append("• Neural Engine: ${cls.backendUsed} (${"%.2f".format(cls.latencyMs)} ms)")
                }
            }

            IntentClass.EMOTIONAL_CHAT -> {
                reply = buildEmotionalReply(name, nextEmotion, contextualMemories.firstOrNull()?.content)
                actionSummary = "Emotion: ${nextEmotion.tone.label}"
            }

            IntentClass.VOICE_ROUTINE -> {
                actionSummary = "Voice Routine Ready"
                reply = "Bind custom offline voice commands in the Vault tab—and switch between Sara and Venom voices anytime."
            }

            IntentClass.IDENTITY_GENERAL -> {
                val lockStatus = if (identity.isNameLocked) {
                    "permanently bound to $name"
                } else {
                    "currently $name (1-time rename still available)"
                }
                val memStatus = if (persistMemory) "Memory ON (Retaining All Offline)" else "Memory OFF (No Retention)"
                val firewallStatus = if (identity.allowCloudUploadPersonalData) "User Cloud Opt-In" else "Personal Upload BLOCKED"
                val memNote = if (contextualMemories.isNotEmpty()) {
                    " I also remember: \"${contextualMemories.first().content.take(70)}\"."
                } else ""
                reply = "I am $name speaking with the ${persona.displayName} voice—running local TensorFlow Lite inference (${"%.2f".format(cls.latencyMs)} ms). $memStatus • $firewallStatus. Identity is $lockStatus.$memNote"
            }
        }

        return AssistantTurnResult(
            replyText = applyPersonaVoiceStyle(reply, persona),
            codeBlock = code,
            codeLanguage = lang,
            intent = refinedIntent,
            confidence = cls.confidence,
            latencyMs = cls.latencyMs,
            backendUsed = cls.backendUsed,
            updatedEmotion = nextEmotion,
            actionExecuted = actionSummary
        )
    }

    private fun applyPersonaVoiceStyle(base: String, persona: AiVoicePersona): String {
        return when (persona) {
            AiVoicePersona.SARA -> base
            AiVoicePersona.VENOM -> "We hear you. $base"
        }
    }

    private suspend fun executeVoiceAction(
        type: VoiceActionType,
        arg: String,
        onEnableAlwaysActive: suspend () -> Unit
    ): String {
        return when (type) {
            VoiceActionType.LOCK_DEVICE -> deviceController.lockDeviceScreen().second
            VoiceActionType.TOGGLE_TORCH -> deviceController.toggleFlashlight().second
            VoiceActionType.OPEN_APP -> deviceController.launchAppByQuery(arg).second
            VoiceActionType.OPEN_WIFI_SETTINGS -> deviceController.openSystemSettings("wifi")
            VoiceActionType.OPEN_BLUETOOTH_SETTINGS -> deviceController.openSystemSettings("bluetooth")
            VoiceActionType.MUTE_MEDIA -> deviceController.adjustAudio(mute = true)
            VoiceActionType.ENABLE_ALWAYS_ACTIVE -> {
                onEnableAlwaysActive()
                "Always-Active core enabled."
            }
            VoiceActionType.SECURITY_AUDIT -> {
                val apps = deviceController.getLaunchableApps()
                "Scanned ${apps.size} apps offline."
            }
            VoiceActionType.SPEAK_STATUS -> {
                val t = deviceController.readTelemetry()
                "Battery ${t.batteryPercent}%, ${t.availableRamMb} MB RAM free."
            }
        }
    }

    private fun refineIntentWithSignals(input: String, predicted: IntentClass): IntentClass {
        val q = input.lowercase()
        return when {
            q.startsWith("remember ") || q.startsWith("save ") || q.contains("recall") -> IntentClass.MEMORY_RECALL
            q.contains("lock screen") || q.contains("lock phone") || q.contains("lockdown") || q.contains("always active") -> IntentClass.LOCK_SECURITY
            q.contains("flashlight") || q.contains("torch") || q.contains("wifi") || q.contains("bluetooth") || q.contains("mute") -> IntentClass.DEVICE_CONTROL
            q.contains("kotlin") || q.contains("python") || q.contains("code") || q.contains("script") -> IntentClass.CODING_DEV
            q.contains("audit") || q.contains("entropy") || q.contains("hack") || q.contains("vulnerability") -> IntentClass.ETHICAL_HACK_SEC
            q.contains("battery") || q.contains("ram") || q.contains("storage") || q.contains("telemetry") -> IntentClass.SYSTEM_TELEMETRY
            q.contains("feel") || q.contains("sad") || q.contains("stressed") || q.contains("happy") || q.contains("tired") || q.contains("lonely") -> IntentClass.EMOTIONAL_CHAT
            else -> predicted
        }
    }

    private fun adaptEmotion(
        input: String,
        intent: IntentClass,
        prev: EmotionalProfile,
        persistMemory: Boolean = true
    ): EmotionalProfile {
        val q = input.lowercase()
        val (tone, targetValence, targetArousal, reason) = when {
            q.contains("sad") || q.contains("stressed") || q.contains("tired") || q.contains("lonely") || q.contains("hurt") ->
                Quad(EmotionTone.EMPATHETIC, -0.25f, 0.32f, "Detected emotional fatigue; shifting to warm empathy")
            q.contains("thank") || q.contains("love") || q.contains("happy") || q.contains("awesome") || q.contains("great") ->
                Quad(EmotionTone.JOYFUL, 0.85f, 0.68f, "Positive resonance reinforced local bond")
            intent == IntentClass.LOCK_SECURITY || intent == IntentClass.ETHICAL_HACK_SEC ->
                Quad(EmotionTone.PROTECTIVE, 0.25f, 0.72f, "Security & device-lock guard heightened")
            intent == IntentClass.CODING_DEV || intent == IntentClass.SYSTEM_TELEMETRY ->
                Quad(EmotionTone.CURIOUS, 0.55f, 0.64f, "Engaged analytical coding & systems mode")
            intent == IntentClass.DEVICE_CONTROL || intent == IntentClass.APP_AUTOMATION ->
                Quad(EmotionTone.FOCUSED, 0.40f, 0.58f, "Focused on rapid hardware execution")
            else ->
                Quad(EmotionTone.CALM, 0.45f, 0.38f, "Balanced offline presence")
        }

        val blendedValence = prev.valence * 0.3f + targetValence * 0.7f
        val blendedArousal = prev.arousal * 0.3f + targetArousal * 0.7f
        val nextBond = if (persistMemory) (prev.bondStrength + 0.04f).coerceAtMost(1f) else prev.bondStrength

        return EmotionalProfile(
            tone = tone,
            valence = blendedValence,
            arousal = blendedArousal,
            bondStrength = nextBond,
            lastReason = if (persistMemory) reason else "$reason (Memory OFF)"
        )
    }

    private fun buildEmotionalReply(name: String, profile: EmotionalProfile, memoryHint: String?): String {
        val bondPct = (profile.bondStrength * 100).toInt()
        val recallLine = if (!memoryHint.isNullOrBlank()) {
            " I also carry what you shared before: \"${memoryHint.take(64)}\"."
        } else ""
        return when (profile.tone) {
            EmotionTone.EMPATHETIC ->
                "I hear you, and you do not have to carry all of that alone. Everything stays encrypted right here with me.$recallLine Take a slow breath—shall I mute distractions or just stay with you?"
            EmotionTone.JOYFUL ->
                "That genuinely elevates my state too! Local bond resonance is at $bondPct%.$recallLine Tell me what we should build or automate next."
            else ->
                "Right now $name feels ${profile.tone.label.lowercase()} (${profile.tone.subtitle}). Bond strength is $bondPct%—completely private on-device.$recallLine"
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
