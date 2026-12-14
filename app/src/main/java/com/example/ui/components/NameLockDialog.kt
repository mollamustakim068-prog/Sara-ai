package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssistantIdentityState

@Composable
fun OneTimeNameLockDialog(
    currentName: String,
    isAlreadyLocked: Boolean,
    onDismiss: () -> Unit,
    onConfirmPermanentName: (String) -> Unit
) {
    var draftName by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isAlreadyLocked) Icons.Filled.Lock else Icons.Filled.VerifiedUser,
                contentDescription = "Identity Seal",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isAlreadyLocked) "Identity Permanently Sealed" else "One-Time Identity Binding",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isAlreadyLocked) {
                    Text(
                        text = "$currentName has already completed its single allowed customization. Its cryptographic identity lock is now permanent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "You may customize ${AssistantIdentityState.DEFAULT_NAME}'s name ONLY ONCE. After confirmation, the assistant permanently adopts that name and locks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { if (it.length <= 24) draftName = it },
                        singleLine = true,
                        label = { Text("Permanent Assistant Name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("name_lock_input")
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = "AES-256-GCM irreversible seal on confirm",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isAlreadyLocked) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("name_lock_close_button")
                ) {
                    Text("Understood")
                }
            } else {
                Button(
                    onClick = { onConfirmPermanentName(draftName) },
                    enabled = draftName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("name_lock_confirm_button")
                ) {
                    Text("Lock Name Permanently")
                }
            }
        },
        dismissButton = {
            if (!isAlreadyLocked) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("name_lock_cancel_button")
                ) {
                    Text("Keep Unlocked")
                }
            }
        }
    )
}
