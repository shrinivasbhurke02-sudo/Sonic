package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SonicLanguage
import com.example.ui.SonicViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicBorder
import com.example.ui.theme.SonicCoral
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSurfaceElevated
import com.example.voice.SonicListeningService

@Composable
fun SettingsScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val isA11yOn by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isNotifListenerOn by viewModel.isNotificationListenerConnected.collectAsStateWithLifecycle()
    val apiKeyHint by viewModel.apiKeyHint.collectAsStateWithLifecycle()
    val apiTestStatus by viewModel.apiTestStatus.collectAsStateWithLifecycle()
    val isTestingApi by viewModel.isTestingApi.collectAsStateWithLifecycle()

    var apiKeyInput by remember { mutableStateOf("") }
    var permRefreshTick by remember { mutableStateOf(0) }

    val singlePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permRefreshTick++
    }

    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    val micGranted = remember(permRefreshTick) { isGranted(Manifest.permission.RECORD_AUDIO) }
    val contactsGranted = remember(permRefreshTick) { isGranted(Manifest.permission.READ_CONTACTS) }
    val callGranted = remember(permRefreshTick) { isGranted(Manifest.permission.CALL_PHONE) }
    val answerGranted = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) isGranted(Manifest.permission.ANSWER_PHONE_CALLS) else false
    }
    val cameraGranted = remember(permRefreshTick) { isGranted(Manifest.permission.CAMERA) }
    val notifGranted = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) isGranted(Manifest.permission.POST_NOTIFICATIONS) else true
    }
    val writeSettingsGranted = remember(permRefreshTick) { Settings.System.canWrite(context) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(SonicObsidian)
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Settings & Security", style = MaterialTheme.typography.headlineMedium, color = SonicCyan)
                Text(
                    "AI credentials, voice engine, wake word, permissions & privacy controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // AI Engine & Keystore Encrypted API Vault
        item {
            HudCard(borderColor = SonicCyan.copy(alpha = 0.5f)) {
                SectionHeader(
                    title = "Gemini AI Engine & Security",
                    subtitle = "Default uses keyless Firebase AI Logic (App Check). Optional custom key is encrypted in Android Keystore.",
                    icon = Icons.Rounded.Key
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = if (prefs.useCustomApiKey && apiKeyHint != null) "Custom Key Active" else "Firebase AI Logic (Keyless)",
                        dotColor = SonicEmerald
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use optional custom Gemini API key", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            apiKeyHint?.let { "Stored encrypted: $it" } ?: "No custom key stored (recommended keyless mode active)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.useCustomApiKey,
                        onCheckedChange = { viewModel.setUseCustomApiKey(it) },
                        enabled = apiKeyHint != null
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Enter Gemini API key (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveCustomApiKey(apiKeyInput)
                            apiKeyInput = ""
                        },
                        enabled = apiKeyInput.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SonicCyan, contentColor = SonicObsidian)
                    ) { Text("Encrypt & Save") }
                    OutlinedButton(
                        onClick = { viewModel.removeCustomApiKey() },
                        enabled = apiKeyHint != null,
                        modifier = Modifier.weight(1f)
                    ) { Text("Remove Key") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.testApiConnection() },
                    enabled = !isTestingApi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_api_button")
                ) {
                    if (isTestingApi) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SonicCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Test AI Connection")
                }
                if (!apiTestStatus.isNullOrBlank()) {
                    Text(
                        text = apiTestStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if ("failed" in apiTestStatus.orEmpty().lowercase()) SonicCoral else SonicEmerald,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // Language & Roman-Letter Support
        item {
            HudCard {
                SectionHeader(
                    title = "Languages & Transliteration",
                    subtitle = "10 supported Indian & English languages",
                    icon = Icons.Rounded.Language
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SonicLanguage.entries) { lang ->
                        val selected = prefs.language == lang
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text("${lang.displayName} (${lang.nativeName})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SonicCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SonicCyan
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SonicBorder,
                                selectedBorderColor = SonicCyan
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Roman-letter Hindi / Marathi drafts",
                    subtitle = "Preserve original spoken language in Roman script without translating",
                    checked = prefs.romanTransliteration,
                    onCheckedChange = { viewModel.setRomanTransliteration(it) }
                )
            }
        }

        // Voice Engine Controls
        item {
            HudCard {
                SectionHeader(
                    title = "Voice Engine & Speech",
                    subtitle = "Selectable natural voices, speed, pitch & interruption",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    tint = SonicEmerald
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Speak AI replies automatically",
                    subtitle = "Reads responses aloud using Text-to-Speech",
                    checked = prefs.autoSpeakReplies,
                    onCheckedChange = { viewModel.setAutoSpeakReplies(it) }
                )
                SettingSwitchRow(
                    title = "Barge-in / Interruption support",
                    subtitle = "Stops SONIC speaking immediately when you tap mic or speak",
                    checked = prefs.bargeInEnabled,
                    onCheckedChange = { viewModel.setBargeInEnabled(it) }
                )
                Text("Voice Speed: ${"%.2f".format(prefs.speechRate)}x", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = prefs.speechRate,
                    onValueChange = { viewModel.setSpeechRate(it) },
                    valueRange = 0.6f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = SonicCyan, activeTrackColor = SonicCyan)
                )
                Text("Voice Pitch: ${"%.2f".format(prefs.speechPitch)}x", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = prefs.speechPitch,
                    onValueChange = { viewModel.setSpeechPitch(it) },
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = SonicEmerald, activeTrackColor = SonicEmerald)
                )
                if (voices.isNotEmpty()) {
                    Text("Installed Voices (Female prioritized):", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(voices.take(10), key = { it.id }) { voice ->
                            val selected = prefs.voiceName == voice.id
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setVoiceName(voice.id) },
                                label = { Text(voice.displayLabel.take(28)) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.testVoice() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Test Selected Voice")
                }
            }
        }

        // Wake Word & Background Foreground Service
        item {
            HudCard {
                SectionHeader(
                    title = "Wake Word & Background Service",
                    subtitle = "Custom wake phrase: \"Hey Sonic\" • Never activates when microphone is disabled",
                    icon = Icons.Rounded.Mic,
                    tint = SonicAmber
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Require wake word (\"Hey Sonic\")",
                    subtitle = "In continuous mode, respond only after hearing your wake phrase",
                    checked = prefs.wakeWordEnabled,
                    onCheckedChange = { viewModel.setWakeWordEnabled(it) }
                )
                SettingSwitchRow(
                    title = "Continuous listening loop",
                    subtitle = "Automatically resume listening after speaking finishes",
                    checked = prefs.continuousListening,
                    onCheckedChange = { viewModel.setContinuousListening(it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (micGranted) SonicListeningService.start(context, prefs.wakeWordEnabled)
                            else singlePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        enabled = !isServiceRunning,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SonicEmerald, contentColor = SonicObsidian)
                    ) { Text("Start Service") }
                    OutlinedButton(
                        onClick = { SonicListeningService.stop(context) },
                        enabled = isServiceRunning,
                        modifier = Modifier.weight(1f)
                    ) { Text("Stop Service") }
                }
                Text(
                    text = if (isServiceRunning) "Foreground service active with persistent notification." else "Background listening service is stopped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isServiceRunning) SonicEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        // Individual Permissions Center
        item {
            HudCard {
                SectionHeader(
                    title = "Permissions Center",
                    subtitle = "Granted individually with clear purpose — zero broad storage access used",
                    icon = Icons.Rounded.Shield
                )
                Spacer(modifier = Modifier.height(8.dp))
                PermissionRow("Microphone", "Voice commands & speech recognition", micGranted) {
                    singlePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                PermissionRow("Contacts", "Search saved names safely before calls", contactsGranted) {
                    singlePermLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
                PermissionRow("Phone Call", "Direct calling after explicit confirmation", callGranted) {
                    singlePermLauncher.launch(Manifest.permission.CALL_PHONE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    PermissionRow("Answer Calls", "Accept incoming calls where supported", answerGranted) {
                        singlePermLauncher.launch(Manifest.permission.ANSWER_PHONE_CALLS)
                    }
                }
                PermissionRow("Camera", "Flashlight hardware & camera handoff", cameraGranted) {
                    singlePermLauncher.launch(Manifest.permission.CAMERA)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow("Notifications", "Visible foreground microphone status", notifGranted) {
                        singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                PermissionRow("Modify System Settings", "Adjust screen brightness directly", writeSettingsGranted) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
                PermissionRow("Accessibility Service", "Read screen text, tap, scroll & type", isA11yOn) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                PermissionRow("Notification Listener", "Read incoming message alerts when requested", isNotifListenerOn) {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }

        // Privacy & History Controls
        item {
            HudCard(borderColor = SonicCoral.copy(alpha = 0.4f)) {
                SectionHeader(
                    title = "Privacy & Storage Controls",
                    subtitle = "All history stays local in SQLite Room unless sent to cloud AI",
                    icon = Icons.Rounded.Security,
                    tint = SonicCoral
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Show Cloud AI indicator pill",
                    subtitle = "Displays visibly when prompts or images are sent to Gemini",
                    checked = prefs.showCloudBadge,
                    onCheckedChange = { viewModel.setShowCloudBadge(it) }
                )
                SettingSwitchRow(
                    title = "Confirm before calls & WhatsApp drafts",
                    subtitle = "Recommended safety protection for outbound actions",
                    checked = prefs.confirmBeforeSend,
                    onCheckedChange = { viewModel.setConfirmBeforeSend(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.clearAllHistory() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = SonicCoral, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Local Conversation History", color = SonicCoral)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Platform honesty note: Android prevents apps from silently bypassing paywalls/unskippable ads, sending WhatsApp messages without authorized UI interaction, or building APKs inside an unprivileged app sandbox. Use Android Studio or Termux for compiling generated code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    name: String,
    purpose: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SonicSurfaceElevated,
        border = BorderStroke(1.dp, if (granted) SonicEmerald.copy(alpha = 0.45f) else SonicBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onAction)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = SonicEmerald, modifier = Modifier.size(22.dp))
            } else {
                Text("Enable", color = SonicCyan, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
