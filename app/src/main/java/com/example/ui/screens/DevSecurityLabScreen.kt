package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppSummary
import com.example.ml.CodeGenerationOutput
import com.example.ml.DevSecurityGenerator
import com.example.ui.theme.AmberShield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.SoftIndigo
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun DevSecurityLabScreen(
    telemetry: DeviceTelemetry,
    apps: List<InstalledAppSummary>,
    codeOutput: CodeGenerationOutput,
    onGenerateCode: (String) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var codePrompt by remember { mutableStateOf("") }
    var entropyInput by remember { mutableStateOf("") }
    val entropyResult = remember(entropyInput) {
        DevSecurityGenerator.analyzePasswordEntropy(entropyInput)
    }
    val hashes = remember(entropyInput) {
        if (entropyInput.isEmpty()) emptyMap() else DevSecurityGenerator.computeHashes(entropyInput)
    }
    val flaggedApps = remember(apps) {
        apps.filter { it.isDebuggable || it.requestedPermissionsCount >= 12 }.take(12)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dev & Security Workbench",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Offline coding synthesizer, ethical security audit, and system diagnostics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefreshDiagnostics,
                    modifier = Modifier.testTag("refresh_lab_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh system audit", tint = ElectricCyan)
                }
            }
        }

        // System & Storage Optimization Telemetry
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Hardware & Minimal Storage Profile", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    MetricRow("Device", "${telemetry.deviceModel} • ${telemetry.androidVersion}")
                    MetricRow("CPU & RAM", "${telemetry.cpuCores} cores • ${telemetry.availableRamMb}/${telemetry.totalRamMb} MB free")
                    MetricRow("Disk & Battery", "${"%.1f".format(telemetry.freeStorageGb)} GB free • ${telemetry.batteryPercent}%")
                    MetricRow("Offline Footprint", "11.5 KB .tflite model • ${telemetry.appFootprintKb} KB local vault")
                }
            }
        }

        // Offline App Dev & Code Synthesis
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = SoftIndigo)
                        Spacer(Modifier.width(8.dp))
                        Text("Offline App Dev & Script Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Compose UI", "Python TFLite", "Bash Audit", "AES Vault").forEach { topic ->
                            FilterChip(
                                selected = codeOutput.language.equals(
                                    when (topic) {
                                        "Python TFLite" -> "python"
                                        "Bash Audit" -> "bash"
                                        else -> "kotlin"
                                    },
                                    ignoreCase = true
                                ),
                                onClick = { onGenerateCode(topic) },
                                label = { Text(topic, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = codePrompt,
                            onValueChange = { codePrompt = it },
                            placeholder = { Text("Describe code or script to synthesize…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lab_code_prompt")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onGenerateCode(codePrompt.ifBlank { "kotlin" }) },
                            modifier = Modifier.height(52.dp).testTag("lab_generate_code_button")
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = "Generate code")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${codeOutput.language.uppercase()} • OFFLINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(codeOutput.code)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "Copy synthesized code",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = codeOutput.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldVault
                            )
                        }
                    }
                }
            }
        }

        // Ethical Cryptographic & Entropy Analyzer
        item {
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = AmberShield)
                        Spacer(Modifier.width(8.dp))
                        Text("Offline Hash & Password Entropy Audit", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = entropyInput,
                        onValueChange = { entropyInput = it },
                        label = { Text("Local string or passphrase to inspect") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lab_entropy_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Strength: ${entropyResult.second} (${"%.1f".format(entropyResult.first)} bits entropy)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (entropyResult.second) {
                            "Hardened", "Strong" -> EmeraldVault
                            "Moderate" -> AmberShield
                            else -> TextSecondary
                        }
                    )
                    hashes.forEach { (alg, digest) ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$alg: $digest",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Package Attack Surface Inspector
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                Text(
                    text = "Installed App Attack Surface (${flaggedApps.size} elevated / ${apps.size} total)",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberShield
                )
            }
        }

        items(flaggedApps, key = { it.packageName }) { app ->
            Surface(
                color = ObsidianElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (app.isDebuggable) RoseEmpathy else AmberShield,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${app.packageName} • ${app.requestedPermissionsCount} perms" +
                                if (app.isDebuggable) " • DEBUGGABLE" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
