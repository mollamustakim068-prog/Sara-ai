package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssistantIdentityState
import com.example.device.PermissionMatrixStatus
import com.example.ui.theme.AmberShield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun PermissionActivationGateScreen(
    identity: AssistantIdentityState,
    userEmail: String,
    permissions: PermissionMatrixStatus,
    onRequestAllRuntimePermissions: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onInitializeAiCore: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completedRequired = listOf(
        permissions.allRuntimeGranted,
        permissions.deviceAdminActive,
        permissions.accessibilityActive
    ).count { it }
    val totalRequired = 3
    val progress = completedRequired.toFloat() / totalRequired.toFloat()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid))
            )
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Jarvis Pre-Flight Header
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ElectricCyan.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SYSTEM CLEARANCE PROTOCOL",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan
                            )
                            Text(
                                text = "${identity.assistantName} Activation Gate",
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Signed in as ${userEmail.ifBlank { "Google Account" }}. Grant all device & Assistant UI permissions below to unlock full offline control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "AUTHORIZATION: $completedRequired / $totalRequired REQUIRED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (permissions.isActivationGateSatisfied) EmeraldVault else AmberShield
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0.05f, 1f) },
                        color = if (permissions.isActivationGateSatisfied) EmeraldVault else ElectricCyan,
                        trackColor = ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }

            // Step 1: Core Runtime Permissions
            ClearanceStepCard(
                stepLabel = "CLEARANCE 01",
                title = "Core Runtime Permissions (Audio & Sentinel)",
                description = "Grants offline microphone capture for TensorFlow Lite voice recognition and persistent Always-Active foreground alerts.",
                icon = Icons.Filled.Mic,
                isGranted = permissions.allRuntimeGranted,
                buttonLabel = "Allow All Permissions",
                testTag = "gate_allow_runtime_button",
                onAction = onRequestAllRuntimePermissions
            )

            // Step 2: Device Admin Protection in Mobile Settings
            ClearanceStepCard(
                stepLabel = "CLEARANCE 02",
                title = "Settings Uninstall Shield & Lock Control",
                description = "Registers ${identity.assistantName} inside Mobile Settings -> Device Admin Apps. Blocks normal uninstallation while active (can only be deactivated/disabled via Settings) and enables full lock/unlock automation.",
                icon = Icons.Filled.AdminPanelSettings,
                isGranted = permissions.deviceAdminActive,
                buttonLabel = "Activate Device Admin Shield",
                testTag = "gate_device_admin_button",
                onAction = onRequestDeviceAdmin,
                secondaryAction = {
                    TextButton(
                        onClick = onOpenAppDetailsSettings,
                        modifier = Modifier.testTag("gate_app_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Inspect Mobile Settings")
                    }
                }
            )

            // Step 3: Assistant UI & Full System Automation
            ClearanceStepCard(
                stepLabel = "CLEARANCE 03",
                title = "Assistant UI & Full Mobile Automation",
                description = "Enables hands-free Assistant UI navigation, quick settings, notifications, and cross-app control offline.",
                icon = Icons.Filled.AccessibilityNew,
                isGranted = permissions.accessibilityActive,
                buttonLabel = "Enable Assistant UI Permissions",
                testTag = "gate_accessibility_button",
                onAction = onOpenAccessibilitySettings,
                secondaryAction = {
                    OutlinedButton(
                        onClick = onRequestAssistantRole,
                        modifier = Modifier.testTag("gate_assistant_role_button")
                    ) {
                        Icon(Icons.Filled.Assistant, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (permissions.assistantRoleHeld) "Default Assistant Role Active"
                            else "Set as Default Assistant App"
                        )
                    }
                }
            )

            // Zero-Leak Offline Firewall Banner
            Surface(
                color = ObsidianElevated,
                border = BorderStroke(1.dp, EmeraldVault.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = EmeraldVault,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Zero-Leak Offline Guarantee: Full phone memories & commands stay AES-256-GCM encrypted locally. AI cannot upload personal user data online without explicit permission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Final Activation Button
            Button(
                onClick = onInitializeAiCore,
                enabled = permissions.isActivationGateSatisfied,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (permissions.isActivationGateSatisfied) ElectricCyan else ObsidianElevated,
                    contentColor = ObsidianVoid,
                    disabledContainerColor = ObsidianElevated,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("gate_initialize_jarvis_button")
            ) {
                Icon(Icons.Filled.RocketLaunch, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (permissions.isActivationGateSatisfied) {
                        "Initialize J.A.R.V.I.S. AI Core"
                    } else {
                        "Complete Clearances 01–03 to Activate AI"
                    }
                )
            }

            TextButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("gate_auth_sign_out")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                Spacer(Modifier.width(6.dp))
                Text("Sign Out / Switch Google Account", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun ClearanceStepCard(
    stepLabel: String,
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    buttonLabel: String,
    testTag: String,
    onAction: () -> Unit,
    secondaryAction: (@Composable () -> Unit)? = null
) {
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (isGranted) EmeraldVault.copy(alpha = 0.65f) else ObsidianBorder
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isGranted) EmeraldVault else AmberShield,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$stepLabel • ${if (isGranted) "VERIFIED" else "REQUIRED"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGranted) EmeraldVault else AmberShield
                    )
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            if (!isGranted) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                ) {
                    Text(buttonLabel)
                }
            }
            if (secondaryAction != null) {
                Spacer(Modifier.height(6.dp))
                secondaryAction()
            }
        }
    }
}
