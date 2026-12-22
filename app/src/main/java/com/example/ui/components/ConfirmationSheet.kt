package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ContactMatch
import com.example.data.PendingConfirmation
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicBorder
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSurface
import com.example.ui.theme.SonicSurfaceElevated

@Composable
fun ConfirmationDialog(
    confirmation: PendingConfirmation,
    onConfirm: (editedText: String?, chosenContact: ContactMatch?) -> Unit,
    onDismiss: () -> Unit
) {
    when (confirmation) {
        is PendingConfirmation.PlaceCall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SonicSurface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = SonicEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confirm Phone Call", color = MaterialTheme.colorScheme.onSurface)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Place a call to ${confirmation.contact.displayName}?",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SonicSurfaceElevated,
                            border = BorderStroke(1.dp, SonicBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(confirmation.contact.phoneNumber, style = MaterialTheme.typography.titleMedium, color = SonicCyan)
                                Text(confirmation.contact.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "SONIC AI never places calls without your confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirm(null, null) },
                        modifier = Modifier.testTag("confirm_call_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SonicEmerald, contentColor = SonicObsidian)
                    ) {
                        Text("Call Now")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            )
        }

        is PendingConfirmation.ChooseContactForCall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SonicSurface,
                title = {
                    Text("Multiple Matches Found", color = SonicAmber)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Found ${confirmation.matches.size} contacts for \"${confirmation.query}\". Pick the exact contact safely:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        confirmation.matches.take(6).forEach { match ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SonicSurfaceElevated,
                                border = BorderStroke(1.dp, SonicBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConfirm(null, match) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = SonicCyan, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(match.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("${match.phoneNumber} • ${match.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            )
        }

        is PendingConfirmation.SendWhatsApp -> {
            var draft by remember(confirmation.messageText) { mutableStateOf(confirmation.messageText) }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = SonicSurface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = SonicCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confirm WhatsApp Draft")
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Recipient: ${confirmation.recipientName}", style = MaterialTheme.typography.titleSmall, color = SonicCyan)
                        if (!confirmation.phoneNumber.isNullOrBlank()) {
                            Text(confirmation.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            label = { Text("Roman-letter message draft") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "Opens WhatsApp with this draft ready. You must verify the recipient and tap Send inside WhatsApp — delivery is never assumed automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirm(draft, null) },
                        modifier = Modifier.testTag("confirm_whatsapp_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SonicCyan, contentColor = SonicObsidian)
                    ) {
                        Text("Open Draft")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
