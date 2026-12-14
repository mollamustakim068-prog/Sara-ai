package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantIdentityState
import com.example.device.InstalledAppSummary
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
fun DeviceControlScreen(
    identity: AssistantIdentityState,
    permissions: PermissionMatrixStatus,
    apps: List<InstalledAppSummary>,
    onLockScreen: () -> Unit,
    onToggleAlwaysActive: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleFlashlight: () -> Unit,
    onMuteAudio: (Boolean) -> Unit,
    onOpenSettings: (String) -> Unit,
    onTriggerGlobalAction: (String) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotifPermission: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onLaunchApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var appFilter by remember { mutableStateOf("") }
    val filteredApps = remember(apps, appFilter) {
        if (appFilter.isBlank()) apps.take(16)
        else apps.filter {
            it.label.contains(appFilter, ignoreCase = true) ||
                it.packageName.contains(appFilter, ignoreCase = true)
        }.take(20)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                Text(
                    text = "Device & Automation Matrix",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Full offline hardware, lock/unlock, keep-awake, and system control for ${identity.assistantName}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Power, Lock & Always-Active Sentinel Card
        item {
            SectionCard(title = "Lock, Always-Active & Keep-Awake") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onLockScreen,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberShield, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("lock_screen_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock Device")
                    }
                    OutlinedButton(
                        onClick = onToggleFlashlight,
                        border = BorderStroke(1.dp, if (permissions.torchOn) ElectricCyan else ObsidianBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("toggle_torch_button")
                    ) {
                        Icon(
                            Icons.Filled.FlashlightOn,
                            contentDescription = null,
                            tint = if (permissions.torchOn) ElectricCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (permissions.torchOn) "Torch ON" else "Torch OFF")
                    }
                }

                Spacer(Modifier.height(12.dp))
                ToggleSettingRow(
                    title = "Always-Active Sentinel Service",
                    subtitle = "Runs persistent offline wake-lock core in background",
                    checked = identity.alwaysActiveEnabled || permissions.alwaysActiveRunning,
                    onCheckedChange = onToggleAlwaysActive,
                    testTag = "always_active_switch"
                )
                Spacer(Modifier.height(8.dp))
                ToggleSettingRow(
                    title = "Keep Display Active",
                    subtitle = "Prevents screen timeout while interacting with ${identity.assistantName}",
                    checked = identity.keepScreenOn,
                    onCheckedChange = onToggleKeepScreenOn,
                    testTag = "keep_screen_on_switch"
                )
            }
        }

        // System Settings & Audio Automation
        item {
            SectionCard(title = "System Settings & Audio Controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickControlTile(
                        icon = Icons.Filled.Wifi,
                        label = "Wi-Fi",
                        onClick = { onOpenSettings("wifi") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.Filled.Bluetooth,
                        label = "Bluetooth",
                        onClick = { onOpenSettings("bluetooth") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.Filled.Brightness6,
                        label = "Display",
                        onClick = { onOpenSettings("display") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickControlTile(
                        icon = Icons.AutoMirrored.Filled.VolumeOff,
                        label = "Mute",
                        onClick = { onMuteAudio(true) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Restore",
                        onClick = { onMuteAudio(false) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.Filled.Security,
                        label = "Security",
                        onClick = { onOpenSettings("security") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickControlTile(
                        icon = Icons.Filled.Home,
                        label = "Home",
                        onClick = { onTriggerGlobalAction("home") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.Filled.Notifications,
                        label = "Alerts",
                        onClick = { onTriggerGlobalAction("notifications") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickControlTile(
                        icon = Icons.Filled.Tune,
                        label = "Quick",
                        onClick = { onTriggerGlobalAction("quick_settings") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Assistant Permissions & Privilege Hub
        item {
            SectionCard(title = "Assistant Permissions & Authority") {
                PermissionRow(
                    icon = Icons.Filled.PowerSettingsNew,
                    label = "Offline Microphone (Speech)",
                    granted = permissions.microphoneGranted,
                    actionLabel = "Grant",
                    onAction = onRequestMicPermission
                )
                PermissionRow(
                    icon = Icons.Filled.Notifications,
                    label = "Persistent Sentinel Notifications",
                    granted = permissions.notificationsGranted,
                    actionLabel = "Allow",
                    onAction = onRequestNotifPermission
                )
                PermissionRow(
                    icon = Icons.Filled.AdminPanelSettings,
                    label = "Device Admin (Instant Screen Lock)",
                    granted = permissions.deviceAdminActive,
                    actionLabel = "Activate",
                    onAction = onRequestDeviceAdmin
                )
                PermissionRow(
                    icon = Icons.Filled.AccessibilityNew,
                    label = "Accessibility Automation Service",
                    granted = permissions.accessibilityActive,
                    actionLabel = "Enable",
                    onAction = onOpenAccessibilitySettings
                )
                PermissionRow(
                    icon = Icons.Filled.Settings,
                    label = "Default Digital Assistant UI Role",
                    granted = permissions.assistantRoleHeld,
                    actionLabel = "Set Role",
                    onAction = onRequestAssistantRole
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onOpenAppDetailsSettings,
                    modifier = Modifier.fillMaxWidth().testTag("controls_open_app_settings")
                ) {
                    Text(
                        if (permissions.deviceAdminActive) {
                            "Mobile Settings (Device Admin Shield Active — Disable-Only)"
                        } else {
                            "Open Mobile App Settings"
                        }
                    )
                }
            }
        }

        // Installed App Launcher
        item {
            SectionCard(title = "Offline App Automation (${apps.size} apps)") {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    placeholder = { Text("Filter installed apps to launch…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(filteredApps, key = { it.packageName }) { app ->
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp),
                onClick = { onLaunchApp(app.packageName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${app.packageName} • ${app.requestedPermissionsCount} perms",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = "Launch ${app.label}",
                        tint = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ElectricCyan
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun QuickControlTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianElevated,
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(14.dp),
        onClick = onClick,
        modifier = modifier.height(64.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = ElectricCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) EmeraldVault else AmberShield,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "Active & Granted" else "Not Yet Enabled",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldVault else AmberShield
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
