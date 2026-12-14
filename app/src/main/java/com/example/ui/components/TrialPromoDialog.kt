package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TrialLicenseState
import com.example.ui.theme.AmberShield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVault
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseEmpathy
import com.example.ui.theme.TextSecondary

@Composable
fun TrialPromoDialog(
    license: TrialLicenseState,
    isBlockingGate: Boolean,
    promoError: String?,
    onDismiss: () -> Unit,
    onRedeemPromo: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var promoDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBlockingGate) onDismiss() },
        icon = {
            Icon(
                imageVector = if (license.isProUnlocked) Icons.Filled.Verified else Icons.Filled.Key,
                contentDescription = "License status",
                tint = if (license.isProUnlocked) EmeraldVault else AmberShield
            )
        },
        title = {
            Text(
                text = when {
                    license.isProUnlocked -> "Pro License Active"
                    license.isTrialWindowExpired -> "4-Day Free Trial Completed"
                    license.isDailyQuotaExhausted -> "Daily 10-Minute Limit Reached"
                    else -> "Free Trial & Promo Unlock"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (license.isProUnlocked) EmeraldVault else AmberShield),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (license.isProUnlocked) {
                            Text(
                                text = "Unlimited offline access unlocked permanently via promo code.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldVault
                            )
                        } else {
                            val remMin = license.secondsRemainingToday / 60L
                            val remSec = license.secondsRemainingToday % 60L
                            Text(
                                text = "Free Plan: Day ${license.trialDayNumber} of ${TrialLicenseState.MAX_TRIAL_DAYS}",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberShield
                            )
                            Text(
                                text = "Remaining today: %02d:%02d / 10:00 min".format(remMin, remSec),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }

                if (!license.isProUnlocked) {
                    Text(
                        text = "Enter your promo code to unlock the unlimited Pro version immediately:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = promoDraft,
                        onValueChange = { promoDraft = it },
                        label = { Text("Promo Code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("promo_code_input")
                    )
                    if (!promoError.isNullOrBlank()) {
                        Text(
                            text = promoError,
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseEmpathy
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!license.isProUnlocked) {
                Button(
                    onClick = { onRedeemPromo(promoDraft) },
                    enabled = promoDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("redeem_promo_button")
                ) {
                    Text("Activate Pro")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Continue")
                }
            }
        },
        dismissButton = {
            if (isBlockingGate) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("gate_sign_out_button")
                ) {
                    Text("Switch Account")
                }
            } else {
                OutlinedButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}
