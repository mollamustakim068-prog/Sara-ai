package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiVoicePersona
import com.example.data.AssistantIdentityState
import com.example.data.DecryptedMemory
import com.example.data.DecryptedVoiceCommand
import com.example.data.TrialLicenseState
import com.example.data.VoiceActionType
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

@Composable
fun MemoryVaultScreen(
    identity: AssistantIdentityState,
    userEmail: String,
    memories: List<DecryptedMemory>,
    voiceCommands: List<DecryptedVoiceCommand>,
    onToggleMemoryRetention: (Boolean) -> Unit,
    onToggleCloudUploadFirewall: (Boolean) -> Unit,
    onSelectVoicePersona: (AiVoicePersona) -> Unit,
    onTestVoicePersona: (AiVoicePersona) -> Unit,
    onOpenTrialPromoDialog: () -> Unit,
    onSignOut: () -> Unit,
    onOpenNameLockDialog: () -> Unit,
    onAddVoiceCommand: (String, VoiceActionType, String, String) -> Unit,
    onToggleVoiceCommand: (Long, Boolean) -> Unit,
    onDeleteVoiceCommand: (Long) -> Unit,
    onSaveMemory: (String, String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onWipeVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    var triggerDraft by remember { mutableStateOf("") }
    var actionArgDraft by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(VoiceActionType.LOCK_DEVICE) }

    var memTitle by remember { mutableStateOf("") }
    var memContent by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Vault Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_banner_1797239562665),
                    contentDescription = "Encrypted local neural vault artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.92f))
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Text(
                            text = "AES-256-GCM Encrypted Vault",
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldVault
                        )
                        Text(
                            text = "Hardware Keystore sealed • Zero cloud telemetry",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // One-Time Identity Binding Card
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (identity.isNameLocked) Icons.Filled.Lock else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (identity.isNameLocked) EmeraldVault else ElectricCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(identity.assistantName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (identity.isNameLocked) {
                                "Permanent identity sealed (1-time customization used)"
                            } else {
                                "1-time name customization available before permanent lock"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenNameLockDialog,
                        modifier = Modifier.testTag("vault_identity_button")
                    ) {
                        Icon(
                            imageVector = if (identity.isNameLocked) Icons.Filled.Lock else Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (identity.isNameLocked) "Sealed" else "Customize")
                    }
                }
            }
        }

        // Memory Engine & Zero-Leak Upload Firewall Card
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Memory Engine & Privacy Firewall",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remember Full Device & User Context", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (identity.memoryRetentionEnabled) {
                                    "ON: Saving all commands, mood history, and personal parameters locally in AES-256-GCM."
                                } else {
                                    "OFF: Incognito zero-retention active. AI will not remember any memory parameters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (identity.memoryRetentionEnabled) EmeraldVault else RoseEmpathy
                            )
                        }
                        Switch(
                            checked = identity.memoryRetentionEnabled,
                            onCheckedChange = onToggleMemoryRetention,
                            modifier = Modifier.testTag("vault_memory_retention_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Zero-Leak Offline Firewall", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (!identity.allowCloudUploadPersonalData) {
                                    "PROTECTED: Personal data is strictly blocked from uploading online."
                                } else {
                                    "Cloud export permission granted by user."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!identity.allowCloudUploadPersonalData) EmeraldVault else AmberShield
                            )
                        }
                        Switch(
                            checked = !identity.allowCloudUploadPersonalData,
                            onCheckedChange = { blockUploads -> onToggleCloudUploadFirewall(!blockUploads) },
                            modifier = Modifier.testTag("vault_zero_leak_switch")
                        )
                    }
                }
            }
        }

        // Dual AI Voice Persona Card (Sara vs Venom)
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("AI Voice Persona Engine", style = MaterialTheme.typography.titleMedium)
                    }
                    AiVoicePersona.entries.forEach { persona ->
                        val isSelected = identity.voicePersona == persona
                        Surface(
                            color = if (isSelected) ObsidianElevated else ObsidianVoid,
                            border = BorderStroke(1.dp, if (isSelected) ElectricCyan else ObsidianBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${persona.displayName} ${if (isSelected) "• Active" else ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = persona.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onTestVoicePersona(persona) },
                                    modifier = Modifier.testTag("test_voice_${persona.name.lowercase()}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Test")
                                }
                                Spacer(Modifier.width(6.dp))
                                Button(
                                    onClick = { onSelectVoicePersona(persona) },
                                    enabled = !isSelected,
                                    modifier = Modifier.testTag("select_voice_${persona.name.lowercase()}")
                                ) {
                                    Text(if (isSelected) "Active" else "Use")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Account & Free Trial / Promo License Card
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (identity.license.isProUnlocked) Icons.Filled.Verified else Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = if (identity.license.isProUnlocked) EmeraldVault else AmberShield
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userEmail.ifBlank { "Google Account Connected" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val rem = identity.license.secondsRemainingToday
                            Text(
                                text = if (identity.license.isProUnlocked) {
                                    "Pro Version Unlocked • Unlimited Offline Access"
                                } else {
                                    "Free Trial Day ${identity.license.trialDayNumber}/${TrialLicenseState.MAX_TRIAL_DAYS} • %02d:%02d left today".format(rem / 60L, rem % 60L)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (identity.license.isProUnlocked) EmeraldVault else AmberShield
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenTrialPromoDialog,
                            modifier = Modifier.weight(1f).testTag("vault_promo_button")
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (identity.license.isProUnlocked) "License Info" else "Enter Promo Code")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseEmpathy),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        // Custom Offline Voice Commands Studio
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Custom Voice Commands Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = triggerDraft,
                        onValueChange = { triggerDraft = it },
                        label = { Text("Voice trigger phrase (e.g. stealth mode)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("voice_trigger_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceActionType.entries.forEach { actionType ->
                            FilterChip(
                                selected = selectedAction == actionType,
                                onClick = { selectedAction = actionType },
                                label = { Text(actionType.label, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                    if (selectedAction == VoiceActionType.OPEN_APP) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = actionArgDraft,
                            onValueChange = { actionArgDraft = it },
                            label = { Text("App name or package") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (triggerDraft.isNotBlank()) {
                                onAddVoiceCommand(triggerDraft, selectedAction, actionArgDraft, "")
                                triggerDraft = ""
                                actionArgDraft = ""
                            }
                        },
                        enabled = triggerDraft.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("add_voice_command_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bind Encrypted Voice Command")
                    }
                }
            }
        }

        items(voiceCommands, key = { "cmd_${it.id}" }) { cmd ->
            Surface(
                color = ObsidianElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("\"${cmd.triggerPhrase}\"", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text(
                            text = "${cmd.actionType.label} • Used ${cmd.executionCount}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = cmd.isEnabled,
                        onCheckedChange = { onToggleVoiceCommand(cmd.id, it) }
                    )
                    IconButton(onClick = { onDeleteVoiceCommand(cmd.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete voice command", tint = TextMuted)
                    }
                }
            }
        }

        // Add Encrypted Memory Form
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Store New Encrypted Memory", style = MaterialTheme.typography.titleMedium, color = EmeraldVault)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = memTitle,
                        onValueChange = { memTitle = it },
                        label = { Text("Memory title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("memory_title_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = memContent,
                        onValueChange = { memContent = it },
                        label = { Text("Private detail to retain offline") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("memory_content_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (memTitle.isNotBlank() && memContent.isNotBlank()) {
                                    onSaveMemory(memTitle, memContent, "Personal")
                                    memTitle = ""
                                    memContent = ""
                                }
                            },
                            enabled = memTitle.isNotBlank() && memContent.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("save_memory_button")
                        ) {
                            Text("Seal Memory")
                        }
                        OutlinedButton(
                            onClick = onWipeVault,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseEmpathy),
                            modifier = Modifier.testTag("wipe_vault_button")
                        ) {
                            Text("Wipe All")
                        }
                    }
                }
            }
        }

        items(memories, key = { "mem_${it.id}" }) { mem ->
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mem.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${mem.category} • Mood: ${mem.emotionTag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVault
                        )
                    }
                    IconButton(onClick = { onDeleteMemory(mem.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete memory", tint = TextMuted)
                    }
                }
            }
        }
    }
}
