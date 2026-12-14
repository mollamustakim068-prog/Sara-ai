package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.DecryptedMessage
import com.example.data.TrialLicenseState
import com.example.device.DeviceTelemetry
import com.example.device.PermissionMatrixStatus
import com.example.ui.components.NeuralEmotionOrb
import com.example.ui.theme.AmberShield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.accentColor

@Composable
fun AssistantHomeScreen(
    identity: AssistantIdentityState,
    telemetry: DeviceTelemetry,
    permissions: PermissionMatrixStatus,
    messages: List<DecryptedMessage>,
    isListening: Boolean,
    isAcousticListening: Boolean,
    isSpeaking: Boolean,
    isProcessing: Boolean,
    audioLevel: Float,
    partialTranscript: String,
    voiceError: String?,
    onToggleVoice: () -> Unit,
    onTriggerAcousticTflite: () -> Unit,
    onToggleTts: () -> Unit,
    onSelectVoicePersona: (AiVoicePersona) -> Unit,
    onToggleMemoryRetention: (Boolean) -> Unit,
    onToggleCloudUploadFirewall: (Boolean) -> Unit,
    onOpenTrialPromoDialog: () -> Unit,
    onOpenNameLockDialog: () -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val accent = identity.emotion.tone.accentColor()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, ObsidianSurface.copy(alpha = 0.82f), ObsidianVoid)
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // J.A.R.V.I.S. Top Command & Security HUD Bar
        Surface(
            color = ObsidianSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .hudCornerBrackets(accent)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (permissions.isActivationGateSatisfied) EmeraldVault else AmberShield)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "J.A.R.V.I.S. // ${identity.assistantName.uppercase()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (identity.isNameLocked) Icons.Filled.Lock else Icons.Filled.Edit,
                                contentDescription = "Identity lock status",
                                tint = if (identity.isNameLocked) EmeraldVault else accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = "SYS.CORE • ${identity.emotion.tone.label.uppercase()} • ${if (permissions.deviceAdminActive) "ADMIN SHIELDED" else "STANDARD"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onOpenNameLockDialog,
                        modifier = Modifier.testTag("identity_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Assistant identity settings",
                            tint = accent
                        )
                    }
                    IconButton(
                        onClick = onToggleTts,
                        modifier = Modifier.testTag("toggle_tts_button")
                    ) {
                        Icon(
                            imageVector = if (identity.ttsEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = "Toggle spoken voice replies",
                            tint = if (identity.ttsEnabled) accent else TextMuted
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Interactive HUD Control Chips: Memory ON/OFF, Zero-Leak Firewall, Trial, Voice Persona
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = identity.memoryRetentionEnabled,
                        onClick = { onToggleMemoryRetention(!identity.memoryRetentionEnabled) },
                        label = {
                            Text(
                                text = if (identity.memoryRetentionEnabled) "MEM: ON (ALL)" else "MEM: OFF",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldVault.copy(alpha = 0.16f),
                            selectedLabelColor = EmeraldVault,
                            selectedLeadingIconColor = EmeraldVault,
                            containerColor = RoseEmpathy.copy(alpha = 0.14f),
                            labelColor = RoseEmpathy,
                            iconColor = RoseEmpathy
                        ),
                        modifier = Modifier.testTag("hud_memory_toggle")
                    )

                    FilterChip(
                        selected = !identity.allowCloudUploadPersonalData,
                        onClick = { onToggleCloudUploadFirewall(!identity.allowCloudUploadPersonalData) },
                        label = {
                            Text(
                                text = if (!identity.allowCloudUploadPersonalData) "NO-LEAK FIREWALL" else "CLOUD OPT-IN",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianElevated,
                            selectedLabelColor = ElectricCyan,
                            selectedLeadingIconColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("hud_firewall_toggle")
                    )

                    val licenseLabel = if (identity.license.isProUnlocked) {
                        "PRO"
                    } else {
                        val rem = identity.license.secondsRemainingToday
                        "D${identity.license.trialDayNumber}/${TrialLicenseState.MAX_TRIAL_DAYS} • %02d:%02d".format(rem / 60L, rem % 60L)
                    }
                    AssistChip(
                        onClick = onOpenTrialPromoDialog,
                        label = {
                            Text(
                                text = licenseLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (identity.license.isProUnlocked) EmeraldVault else AmberShield
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (identity.license.isProUnlocked) Icons.Filled.Verified else Icons.Filled.Key,
                                contentDescription = "License & promo status",
                                tint = if (identity.license.isProUnlocked) EmeraldVault else AmberShield,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        modifier = Modifier.testTag("trial_status_badge")
                    )

                    AiVoicePersona.entries.forEach { persona ->
                        val active = identity.voicePersona == persona
                        FilterChip(
                            selected = active,
                            onClick = { onSelectVoicePersona(persona) },
                            label = {
                                Text(
                                    text = "VOICE: ${persona.displayName.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianElevated,
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            ),
                            modifier = Modifier.testTag("voice_chip_${persona.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // J.A.R.V.I.S. Arc Reactor + Holographic Telemetry Matrix Card
        Surface(
            color = ObsidianSurface.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, ObsidianBorder),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .hudCornerBrackets(accent.copy(alpha = 0.65f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                NeuralEmotionOrb(
                    emotion = identity.emotion,
                    isListening = isListening || isAcousticListening,
                    isSpeaking = isSpeaking,
                    audioLevel = if (isAcousticListening) 0.78f else audioLevel,
                    onClick = onToggleVoice,
                    size = 128.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = when {
                            isAcousticListening -> "TFLITE ACOUSTIC SCAN…"
                            isListening -> "VOICE LINK ACTIVE…"
                            isSpeaking -> "TRANSMITTING (${identity.voicePersona.displayName.uppercase()})…"
                            else -> "NEURAL CORE STANDBY"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = accent
                    )
                    Text(
                        text = identity.emotion.lastReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "PWR ${telemetry.batteryPercent}% • RAM ${telemetry.availableRamMb}MB • CPU ${telemetry.cpuCores}C",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = "BOND ${(identity.emotion.bondStrength * 100).toInt()}% • ${if (identity.memoryRetentionEnabled) "VAULT SAVING ALL" else "INCOGNITO NO-SAVE"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (identity.memoryRetentionEnabled) EmeraldVault else RoseEmpathy
                    )
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { identity.emotion.bondStrength.coerceIn(0.05f, 1f) },
                        color = accent,
                        trackColor = ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Tactical Quick-Command HUD Chips
        val quickPrompts = remember {
            listOf(
                "Lock screen",
                "Check battery & RAM",
                "Run security audit",
                "Write Kotlin Compose code",
                "Toggle flashlight",
                "How are you feeling?"
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { onSendMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = accent
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = ObsidianElevated,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
                )
            }
        }

        // Live Partial Transcript / Acoustic Notice
        AnimatedVisibility(
            visible = partialTranscript.isNotBlank() || !voiceError.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = ObsidianElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    text = partialTranscript.ifBlank { voiceError.orEmpty() },
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Holographic Comms Stream
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyJarvisGreetingCard(
                        assistantName = identity.assistantName,
                        memoryEnabled = identity.memoryRetentionEnabled,
                        isNameLocked = identity.isNameLocked,
                        onOpenNameLockDialog = onOpenNameLockDialog
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                NeuralMessageBubble(message = msg, accent = accent)
            }
        }

        // Command Input Dock
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isListening) accent.copy(alpha = 0.22f) else ObsidianElevated)
                        .testTag("mic_voice_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start offline voice command",
                        tint = if (isListening) accent else MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onTriggerAcousticTflite,
                    enabled = !isAcousticListening && !isProcessing,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isAcousticListening) EmeraldVault.copy(alpha = 0.25f) else ObsidianElevated)
                        .testTag("tflite_acoustic_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Offline TFLite raw audio voice command",
                        tint = if (isAcousticListening) EmeraldVault else TextSecondary
                    )
                }
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = {
                        Text(
                            "Direct ${identity.assistantName} offline…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ObsidianBorder,
                        unfocusedBorderColor = ObsidianSurface,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_command_input")
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendMessage(draft)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank() && !isProcessing,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (draft.isNotBlank()) accent else ObsidianElevated)
                        .testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send offline prompt",
                        tint = if (draft.isNotBlank()) ObsidianVoid else TextMuted
                    )
                }
            }
        }
    }
}

private fun Modifier.hudCornerBrackets(color: Color): Modifier = drawBehind {
    val len = 14.dp.toPx()
    val stroke = 2.dp.toPx()
    val inset = 2.dp.toPx()
    val w = size.width
    val h = size.height
    // Top-left
    drawLine(color, Offset(inset, inset), Offset(inset + len, inset), strokeWidth = stroke)
    drawLine(color, Offset(inset, inset), Offset(inset, inset + len), strokeWidth = stroke)
    // Top-right
    drawLine(color, Offset(w - inset, inset), Offset(w - inset - len, inset), strokeWidth = stroke)
    drawLine(color, Offset(w - inset, inset), Offset(w - inset, inset + len), strokeWidth = stroke)
    // Bottom-left
    drawLine(color, Offset(inset, h - inset), Offset(inset + len, h - inset), strokeWidth = stroke)
    drawLine(color, Offset(inset, h - inset), Offset(inset, h - inset - len), strokeWidth = stroke)
    // Bottom-right
    drawLine(color, Offset(w - inset, h - inset), Offset(w - inset - len, h - inset), strokeWidth = stroke)
    drawLine(color, Offset(w - inset, h - inset), Offset(w - inset, h - inset - len), strokeWidth = stroke)
}

@Composable
private fun EmptyJarvisGreetingCard(
    assistantName: String,
    memoryEnabled: Boolean,
    isNameLocked: Boolean,
    onOpenNameLockDialog: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "J.A.R.V.I.S. PROTOCOL // $assistantName ONLINE",
                style = MaterialTheme.typography.titleMedium,
                color = ElectricCyan
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (memoryEnabled) {
                    "Memory Engine is ON: Full local context, device commands, and adaptive emotions are sealed in AES-256-GCM storage with Zero Cloud Upload."
                } else {
                    "Memory Engine is OFF: Incognito zero-retention mode active. No conversation or personal parameters will be stored."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (!isNameLocked) {
                Spacer(Modifier.height(10.dp))
                AssistChip(
                    onClick = onOpenNameLockDialog,
                    label = { Text("Customize AI Name Once (Before Permanent Lock)") },
                    leadingIcon = {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("empty_customize_name_chip")
                )
            }
        }
    }
}

@Composable
private fun NeuralMessageBubble(message: DecryptedMessage, accent: Color) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.isUser

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) ObsidianElevated else ObsidianSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            border = BorderStroke(1.dp, if (isUser) ObsidianBorder else accent.copy(alpha = 0.32f)),
            modifier = Modifier.widthIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (message.codeBlock.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = message.codeLanguage.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(message.codeBlock)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = message.codeBlock,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldVault
                            )
                        }
                    }
                }

                if (!isUser && (message.intentLabel.isNotBlank() || message.actionExecuted.isNotBlank())) {
                    Spacer(Modifier.height(8.dp))
                    val meta = buildString {
                        if (message.intentLabel.isNotBlank()) append(message.intentLabel)
                        if (message.latencyMs > 0) append(" • ${"%.1f".format(message.latencyMs)}ms")
                        if (message.actionExecuted.isNotBlank()) append(" • ${message.actionExecuted}")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
