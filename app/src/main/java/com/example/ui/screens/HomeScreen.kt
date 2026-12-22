package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MessageEntity
import com.example.data.SonicMode
import com.example.data.VoiceUiState
import com.example.ui.SonicViewModel
import com.example.ui.components.HudCard
import com.example.ui.components.SonicOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SonicBorder
import com.example.ui.theme.SonicCoral
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSurface
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicSurfaceHigh

@Composable
fun HomeScreen(
    viewModel: SonicViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceUiState.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val cloudCallActive by viewModel.cloudCallActive.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceInput()
        } else {
            Toast.makeText(
                context,
                "Microphone permission denied. Grant it in Settings to use voice commands.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bitmap ->
                val prompt = inputText.trim().ifBlank {
                    "Analyze this image, extract all visible text (OCR), and explain what is displayed."
                }
                inputText = ""
                viewModel.analyzeAttachedImage(bitmap, prompt)
            } ?: Toast.makeText(context, "Could not read selected image.", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerVoiceToggle() {
        when {
            isSpeaking -> viewModel.interruptSpeech()
            isListening -> viewModel.stopVoiceInput()
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) viewModel.startVoiceInput()
                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(messages.size, streamingReply.length) {
        if (messages.isNotEmpty() || streamingReply.isNotBlank()) {
            val target = (messages.size + if (streamingReply.isNotBlank()) 1 else 0).coerceAtLeast(1) - 1
            listState.animateScrollToItem(target)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SonicObsidian)
    ) {
        // Subtle top waveform artwork backdrop
        Image(
            painter = painterResource(id = R.drawable.img_sonic_header_bg),
            contentDescription = stringResource(R.string.cd_header_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, SonicObsidian)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Command Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SONIC AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = prefs.mode.accentColor
                    )
                    Text(
                        text = "${prefs.mode.label} • ${prefs.language.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { viewModel.startNewSession() },
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New conversation", tint = SonicCyan)
                }
                IconButton(
                    onClick = { showHistoryDialog = true },
                    modifier = Modifier.testTag("open_history_button")
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = stringResource(R.string.cd_open_history),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("header_settings_button")
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Live Status Pills Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    StatusPill(
                        label = if (isListening) "Listening ON" else if (isServiceRunning) "Wake Ready" else "Mic OFF",
                        dotColor = if (isListening) SonicEmerald else if (isServiceRunning) SonicCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = if (isListening || isServiceRunning) Icons.Rounded.Mic else Icons.Rounded.MicOff
                    )
                }
                if (prefs.showCloudBadge) {
                    item {
                        StatusPill(
                            label = if (cloudCallActive) "Cloud AI Sending..." else stringResource(R.string.cloud_privacy_badge),
                            dotColor = if (cloudCallActive) Color(0xFFFFD54F) else SonicCyan,
                            icon = Icons.Rounded.CloudDone
                        )
                    }
                }
                if (prefs.wakeWordEnabled) {
                    item {
                        StatusPill(
                            label = "\"${prefs.wakePhrase}\"",
                            dotColor = SonicEmerald
                        )
                    }
                }
            }

            // Centerpiece Animated Jarvis Orb
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SonicOrb(
                    voiceState = voiceState,
                    audioLevel = audioLevel,
                    accentColor = prefs.mode.accentColor,
                    onClick = { triggerVoiceToggle() },
                    size = 162.dp
                )

                val statusLabel = when (val s = voiceState) {
                    VoiceUiState.Listening -> partialTranscript.ifBlank { "Listening in ${prefs.language.displayName}..." }
                    VoiceUiState.Processing -> "Thinking with Gemini..."
                    VoiceUiState.Speaking -> "Speaking • Tap orb to interrupt"
                    is VoiceUiState.Error -> s.message
                    VoiceUiState.Idle -> "Tap orb to speak or type below"
                }

                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (voiceState is VoiceUiState.Error) SonicCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                AnimatedVisibility(visible = isSpeaking || voiceState is VoiceUiState.Processing) {
                    TextButton(
                        onClick = { viewModel.interruptSpeech() },
                        modifier = Modifier.testTag("interrupt_speech_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = SonicCoral, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Interrupt", color = SonicCoral)
                    }
                }
            }

            // 8 Conversation Modes Selector
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SonicMode.entries) { mode ->
                    val selected = prefs.mode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setMode(mode) },
                        label = {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = mode.accentColor.copy(alpha = 0.22f),
                            selectedLabelColor = mode.accentColor,
                            containerColor = SonicSurface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SonicBorder,
                            selectedBorderColor = mode.accentColor
                        )
                    )
                }
            }

            // Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && streamingReply.isBlank()) {
                    item {
                        EmptyAssistantCard(
                            onSuggestionClick = { viewModel.sendMessage(it) }
                        )
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        accentColor = prefs.mode.accentColor,
                        onSpeak = { viewModel.speakMessage(msg.content) },
                        onCopy = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("SONIC AI", msg.content))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                if (streamingReply.isNotBlank()) {
                    item(key = "streaming") {
                        ChatMessageBubble(
                            message = MessageEntity(
                                id = -1L,
                                sessionId = -1L,
                                role = "assistant",
                                content = streamingReply,
                                modeId = prefs.mode.id,
                                languageCode = prefs.language.code,
                                actionStatus = "Streaming"
                            ),
                            accentColor = prefs.mode.accentColor,
                            onSpeak = {},
                            onCopy = {}
                        )
                    }
                }
            }

            // Bottom Input Dock
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                color = SonicSurface,
                border = BorderStroke(1.dp, SonicBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("attach_image_button")
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = stringResource(R.string.cd_attach_image),
                            tint = SonicCyan
                        )
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                "Ask SONIC or give a command...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = SonicCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )
                    IconButton(
                        onClick = { triggerVoiceToggle() },
                        modifier = Modifier.testTag("input_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_voice_toggle),
                            tint = if (isListening) SonicCoral else prefs.mode.accentColor
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (inputText.isNotBlank()) prefs.mode.accentColor else SonicSurfaceHigh,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("send_message_button")
                            .clickable(enabled = inputText.isNotBlank()) {
                                val text = inputText.trim()
                                inputText = ""
                                viewModel.sendMessage(text)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = if (inputText.isNotBlank()) SonicObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = SonicSurface,
            title = { Text("Conversation History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sessions.isEmpty()) {
                        Text(
                            "No saved conversations yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(sessions, key = { it.id }) { session ->
                                val active = session.id == activeSessionId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) SonicSurfaceElevated else SonicObsidian,
                                    border = BorderStroke(1.dp, if (active) SonicCyan else SonicBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectSession(session.id)
                                            showHistoryDialog = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                session.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${SonicMode.fromId(session.modeId).shortLabel} • ${session.languageCode.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteSession(session.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete conversation",
                                                tint = SonicCoral,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllHistory()
                        showHistoryDialog = false
                    }
                ) {
                    Text("Clear All", color = SonicCoral)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showHistoryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun EmptyAssistantCard(
    onSuggestionClick: (String) -> Unit
) {
    val suggestions = listOf(
        "Check battery percentage",
        "Write a Kotlin Compose card",
        "Open YouTube",
        "Explain quantum computing simply"
    )
    HudCard(borderColor = SonicCyan.copy(alpha = 0.4f)) {
        Text(
            text = "ONLINE & READY",
            style = MaterialTheme.typography.labelSmall,
            color = SonicCyan
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Ask anything in Hindi, Marathi, Hinglish, English, or 6 other Indian languages — or speak commands to control apps, calls, WhatsApp drafts, and code.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        suggestions.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SonicSurfaceElevated,
                        border = BorderStroke(1.dp, SonicBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSuggestionClick(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    accentColor: Color,
    onSpeak: () -> Unit,
    onCopy: () -> Unit
) {
    val isUser = message.role == "user"
    val isAction = message.role == "action"

    val bg = when {
        isUser -> SonicSurfaceElevated
        isAction -> SonicEmerald.copy(alpha = 0.12f)
        else -> SonicSurface
    }
    val border = when {
        isUser -> accentColor.copy(alpha = 0.55f)
        isAction -> SonicEmerald.copy(alpha = 0.55f)
        else -> SonicBorder
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            isUser -> "YOU"
                            isAction -> "SYSTEM ACTION"
                            else -> "SONIC AI"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAction) SonicEmerald else if (isUser) accentColor else SonicCyan,
                        fontWeight = FontWeight.Bold
                    )
                    if (!message.actionStatus.isNullOrBlank()) {
                        Text(
                            text = "• ${message.actionStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.content,
                    style = if ("```" in message.content) {
                        MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!isUser && message.id > 0L) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = onSpeak) {
                            Icon(
                                Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak reply",
                                tint = SonicCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_code),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
