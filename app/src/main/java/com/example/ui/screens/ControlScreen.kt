package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.automation.SonicAccessibilityService
import com.example.core.DeviceUtils
import com.example.ui.SonicViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicBorder
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSurfaceElevated

@Composable
fun ControlScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val contactResults by viewModel.contactResults.collectAsStateWithLifecycle()
    val flashlightOn by viewModel.flashlightOn.collectAsStateWithLifecycle()
    val isA11yOn by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val screenResult by viewModel.screenAnalysisResult.collectAsStateWithLifecycle()
    val actionLogs by viewModel.actionLogs.collectAsStateWithLifecycle()

    var appSearch by remember { mutableStateOf("") }
    var contactQuery by remember { mutableStateOf("") }
    var waRecipient by remember { mutableStateOf("") }
    var waPhone by remember { mutableStateOf("") }
    var waSpoken by remember { mutableStateOf("") }
    var mediaQuery by remember { mutableStateOf("") }
    var mapsQuery by remember { mutableStateOf("") }
    var screenTapText by remember { mutableStateOf("") }
    var screenTypeText by remember { mutableStateOf("") }
    var volumeSlider by remember(telemetry.mediaVolume, telemetry.maxMediaVolume) {
        mutableFloatStateOf((telemetry.mediaVolume.toFloat() / telemetry.maxMediaVolume.coerceAtLeast(1)) * 100f)
    }
    var brightnessSlider by remember(telemetry.brightnessPercent) {
        mutableFloatStateOf(telemetry.brightnessPercent.toFloat())
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.searchContacts(contactQuery)
    }

    val screenshotPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { bmp ->
                viewModel.analyzeAttachedImage(bmp, "Extract text (OCR) and explain the controls shown in this screenshot.")
            }
        }
    }

    val filteredApps = remember(installedApps, appSearch) {
        if (appSearch.isBlank()) installedApps.take(12)
        else installedApps.filter { appSearch.lowercase() in it.label.lowercase() }.take(16)
    }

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
                Text("Device Control Hub", style = MaterialTheme.typography.headlineMedium, color = SonicCyan)
                Text(
                    "Real Android Intents, Accessibility actions, WhatsApp drafts & media controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Telemetry & System Controls
        item {
            HudCard {
                SectionHeader(
                    title = "Hardware & System",
                    subtitle = "${telemetry.manufacturer} ${telemetry.deviceModel} • Android ${telemetry.androidVersion}",
                    icon = Icons.Rounded.BatteryChargingFull,
                    tint = SonicEmerald
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = "${telemetry.batteryPercent}% ${if (telemetry.isCharging) "Charging" else "Battery"}",
                        dotColor = if (telemetry.batteryPercent > 20) SonicEmerald else SonicAmber
                    )
                    StatusPill(
                        label = if (isA11yOn) "Screen Control ON" else "Screen Control OFF",
                        dotColor = if (isA11yOn) SonicCyan else SonicAmber
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Text("Media Volume: ${volumeSlider.toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = volumeSlider,
                    onValueChange = { volumeSlider = it },
                    onValueChangeFinished = { viewModel.setVolume(volumeSlider.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = SonicCyan, activeTrackColor = SonicCyan)
                )

                Text(
                    "Brightness: ${brightnessSlider.toInt()}%${if (!telemetry.canWriteSettings) " (permission needed)" else ""}",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = brightnessSlider,
                    onValueChange = { brightnessSlider = it },
                    onValueChangeFinished = { viewModel.setBrightness(brightnessSlider.toInt()) },
                    valueRange = 1f..100f,
                    colors = SliderDefaults.colors(thumbColor = SonicEmerald, activeTrackColor = SonicEmerald)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickTile("Flash ${if (flashlightOn) "ON" else "OFF"}", Icons.Rounded.FlashlightOn, Modifier.weight(1f)) {
                        viewModel.toggleFlashlight()
                    }
                    QuickTile("Wi-Fi", Icons.Rounded.Wifi, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("open wifi", "Wi-Fi Settings")
                    }
                    QuickTile("Bluetooth", Icons.Rounded.Bluetooth, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("open bluetooth", "Bluetooth Settings")
                    }
                    QuickTile("Hotspot", Icons.Rounded.Wifi, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("open hotspot", "Hotspot Settings")
                    }
                }
            }
        }

        // Quick App Launcher + Search
        item {
            HudCard {
                SectionHeader(
                    title = "App Launcher & Camera",
                    subtitle = "Launch popular apps or search installed apps",
                    icon = Icons.Rounded.Apps
                )
                Spacer(modifier = Modifier.height(10.dp))
                val quickApps = listOf(
                    "WhatsApp" to "open whatsapp",
                    "Instagram" to "open instagram",
                    "YouTube" to "open youtube",
                    "Facebook" to "open facebook",
                    "Spotify" to "open spotify",
                    "Chrome" to "open chrome",
                    "Play Store" to "open play store",
                    "Gallery" to "open gallery"
                )
                quickApps.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { (label, cmd) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SonicSurfaceElevated,
                                border = BorderStroke(1.dp, SonicBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.runDirectCommand(cmd, "Open $label") }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Camera Photo", viewModel.commandExecutor.openCamera(false)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Video Camera", viewModel.commandExecutor.openCamera(true)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Record Video")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    label = { Text("Search installed apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (appSearch.isNotBlank() && filteredApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    filteredApps.take(6).forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.executeActionOutcome(
                                        "Launch ${app.label}",
                                        viewModel.commandExecutor.launchPackage(app.packageName, app.label)
                                    )
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(app.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text("Open", color = SonicCyan, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Contacts & Safe Call Manager
        item {
            HudCard {
                SectionHeader(
                    title = "Calls & Contacts",
                    subtitle = "Duplicate-safe lookup • Always confirms before calling",
                    icon = Icons.Rounded.Call,
                    tint = SonicEmerald
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = contactQuery,
                        onValueChange = { contactQuery = it },
                        label = { Text("Search name or number") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) viewModel.searchContacts(contactQuery)
                            else contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SonicCyan, contentColor = SonicObsidian)
                    ) {
                        Text("Find")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Dialer", viewModel.commandExecutor.openDialer(contactQuery)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Open Dialer") }
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Answer Call", viewModel.commandExecutor.answerIncomingCall()) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Answer Call") }
                }
                contactResults.take(5).forEach { contact ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SonicSurfaceElevated,
                        border = BorderStroke(1.dp, SonicBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clickable { viewModel.requestCallConfirmation(contact) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                                Text("${contact.phoneNumber} • ${contact.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = SonicEmerald, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // WhatsApp Roman-Letter Composer
        item {
            HudCard {
                SectionHeader(
                    title = "WhatsApp Automation Draft",
                    subtitle = "Converts spoken Hindi / Marathi to Roman-letter text & confirms before opening WhatsApp",
                    icon = Icons.Rounded.Chat,
                    tint = SonicEmerald
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = waRecipient,
                        onValueChange = { waRecipient = it },
                        label = { Text("Recipient name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = waPhone,
                        onValueChange = { waPhone = it },
                        label = { Text("Phone (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = waSpoken,
                    onValueChange = { waSpoken = it },
                    label = { Text("Message (Hindi, Marathi, Hinglish or English)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (waSpoken.isNotBlank()) {
                            viewModel.draftWhatsAppWithRomanization(waRecipient, waSpoken, waPhone.ifBlank { null })
                        }
                    },
                    enabled = waSpoken.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prepare_whatsapp_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SonicEmerald, contentColor = SonicObsidian)
                ) {
                    Text("Prepare Roman-Letter Draft & Confirm")
                }
            }
        }

        // Screen Control & Deep Analyze
        item {
            HudCard {
                SectionHeader(
                    title = "Screen Control & Deep Analyze",
                    subtitle = "Accessibility text tree, taps, scrolls, typing & screenshot OCR",
                    icon = Icons.Rounded.AccessibilityNew,
                    tint = SonicCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickTile("Home", Icons.Rounded.Home, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("go home", "Navigate Home")
                    }
                    QuickTile("Back", Icons.AutoMirrored.Rounded.ArrowBack, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("go back", "Navigate Back")
                    }
                    QuickTile("Lock", Icons.Rounded.Lock, Modifier.weight(1f)) {
                        viewModel.runDirectCommand("lock screen", "Lock Screen")
                    }
                    QuickTile("Settings", Icons.Rounded.AccessibilityNew, Modifier.weight(1f)) {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = screenTapText,
                        onValueChange = { screenTapText = it },
                        label = { Text("Button text to tap") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.runDirectCommand("tap $screenTapText", "Tap $screenTapText") },
                        enabled = screenTapText.isNotBlank()
                    ) { Text("Tap") }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = screenTypeText,
                        onValueChange = { screenTypeText = it },
                        label = { Text("Type into active field") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val ok = SonicAccessibilityService.getInstance()?.typeIntoFocusedOrFirstInput(screenTypeText) ?: false
                            viewModel.executeActionOutcome(
                                "Type Text",
                                com.example.automation.CommandOutcome.Handled(
                                    if (ok) "Typed text into active input field." else "No editable field found (enable Accessibility).",
                                    ok
                                )
                            )
                        },
                        enabled = screenTypeText.isNotBlank()
                    ) { Text("Type") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.readAccessibilitySnapshotOnly() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Read Screen Text") }
                    OutlinedButton(
                        onClick = { viewModel.captureAndAnalyzeCurrentScreen() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Analyze")
                    }
                }
                OutlinedButton(
                    onClick = {
                        screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Screenshot for Cloud Vision OCR")
                }
                if (screenResult.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SonicObsidian,
                        border = BorderStroke(1.dp, SonicBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = screenResult,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Media, Alarms, Timers & Maps
        item {
            HudCard {
                SectionHeader(
                    title = "Media, Clock & Maps",
                    subtitle = "Spotify, YouTube, playback keys, alarms, timers & navigation",
                    icon = Icons.Rounded.MusicNote,
                    tint = SonicAmber
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = SonicCyan)
                    }
                    IconButton(onClick = { DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play or pause", tint = SonicEmerald)
                    }
                    IconButton(onClick = { DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE) }) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = SonicAmber)
                    }
                    IconButton(onClick = { DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = SonicCyan)
                    }
                }
                OutlinedTextField(
                    value = mediaQuery,
                    onValueChange = { mediaQuery = it },
                    label = { Text("Song or video query") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Spotify", viewModel.commandExecutor.searchSpotify(mediaQuery.ifBlank { "lofi focus" })) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Spotify") }
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("YouTube", viewModel.commandExecutor.searchYouTube(mediaQuery.ifBlank { "Kotlin Compose" })) },
                        modifier = Modifier.weight(1f)
                    ) { Text("YouTube") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Alarm", viewModel.commandExecutor.setAlarm(7, 30, "SONIC Alarm")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Alarm 7:30")
                    }
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Timer", viewModel.commandExecutor.setTimer(300, "SONIC 5m Timer")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("5m Timer")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = mapsQuery,
                        onValueChange = { mapsQuery = it },
                        label = { Text("Destination or nearby place") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { viewModel.executeActionOutcome("Maps", viewModel.commandExecutor.openMapsSearch(mapsQuery.ifBlank { "coffee nearby" })) }
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Recent Action Logs
        if (actionLogs.isNotEmpty()) {
            item {
                Text("Recent Automation Logs", style = MaterialTheme.typography.titleSmall, color = SonicCyan)
            }
            items(actionLogs.take(6), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SonicSurfaceElevated,
                    border = BorderStroke(1.dp, if (log.success) SonicEmerald.copy(alpha = 0.4f) else SonicAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(log.command, style = MaterialTheme.typography.labelMedium, color = SonicCyan)
                        Text(log.resultSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SonicSurfaceElevated,
        border = BorderStroke(1.dp, SonicBorder),
        modifier = modifier
            .height(54.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = SonicCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
