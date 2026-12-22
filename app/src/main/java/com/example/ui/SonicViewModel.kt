package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SonicAiEngine
import com.example.automation.CommandOutcome
import com.example.automation.NotificationPreview
import com.example.automation.PhoneCommandExecutor
import com.example.automation.SonicAccessibilityService
import com.example.automation.SonicNotificationListenerService
import com.example.core.DeviceTelemetry
import com.example.core.DeviceUtils
import com.example.core.InstalledAppInfo
import com.example.core.KeystoreVault
import com.example.data.ActionLogEntity
import com.example.data.AppPreferences
import com.example.data.CodeFileEntity
import com.example.data.CodeProjectEntity
import com.example.data.ContactMatch
import com.example.data.MessageEntity
import com.example.data.PendingConfirmation
import com.example.data.PreferencesRepository
import com.example.data.ScreenSnapshot
import com.example.data.SessionEntity
import com.example.data.SonicDatabase
import com.example.data.SonicLanguage
import com.example.data.SonicMode
import com.example.data.SonicRepository
import com.example.data.VoiceUiState
import com.example.voice.SonicListeningService
import com.example.voice.TtsVoiceOption
import com.example.voice.VoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SonicViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class SonicViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = SonicDatabase.getInstance(appContext)
    private val repository = SonicRepository(
        dao = database.sonicDao(),
        preferences = PreferencesRepository(appContext)
    )
    private val aiEngine = SonicAiEngine()
    val voiceEngine = VoiceEngine(appContext)
    val commandExecutor = PhoneCommandExecutor(appContext)
    private val keystoreVault = KeystoreVault(appContext)

    val preferences: StateFlow<AppPreferences> = repository.preferences.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences()
    )

    val sessions: StateFlow<List<SessionEntity>> = repository.sessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<CodeProjectEntity>> = repository.projects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeProjectId = MutableStateFlow<Long?>(null)
    val activeProjectId: StateFlow<Long?> = _activeProjectId.asStateFlow()

    val projectFiles: StateFlow<List<CodeFileEntity>> = _activeProjectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeFiles(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val actionLogs: StateFlow<List<ActionLogEntity>> = repository.actionLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val availableVoices: StateFlow<List<TtsVoiceOption>> = voiceEngine.availableVoices
    val isServiceRunning: StateFlow<Boolean> = SonicListeningService.isRunning
    val isAccessibilityConnected: StateFlow<Boolean> = SonicAccessibilityService.isConnected
    val latestSnapshot: StateFlow<ScreenSnapshot?> = SonicAccessibilityService.latestSnapshot
    val isNotificationListenerConnected: StateFlow<Boolean> = SonicNotificationListenerService.isConnected
    val recentNotifications: StateFlow<List<NotificationPreview>> = SonicNotificationListenerService.recentNotifications

    private val _voiceUiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val voiceUiState: StateFlow<VoiceUiState> = _voiceUiState.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _cloudCallActive = MutableStateFlow(false)
    val cloudCallActive: StateFlow<Boolean> = _cloudCallActive.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _telemetry = MutableStateFlow(DeviceUtils.getTelemetry(appContext))
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _contactResults = MutableStateFlow<List<ContactMatch>>(emptyList())
    val contactResults: StateFlow<List<ContactMatch>> = _contactResults.asStateFlow()

    private val _flashlightOn = MutableStateFlow(false)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _screenAnalysisResult = MutableStateFlow("")
    val screenAnalysisResult: StateFlow<String> = _screenAnalysisResult.asStateFlow()

    private val _codingOutput = MutableStateFlow("")
    val codingOutput: StateFlow<String> = _codingOutput.asStateFlow()

    private val _isCodingBusy = MutableStateFlow(false)
    val isCodingBusy: StateFlow<Boolean> = _isCodingBusy.asStateFlow()

    private val _whatsappDraftRoman = MutableStateFlow("")
    val whatsappDraftRoman: StateFlow<String> = _whatsappDraftRoman.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _apiKeyHint = MutableStateFlow(keystoreVault.getMaskedHint())
    val apiKeyHint: StateFlow<String?> = _apiKeyHint.asStateFlow()

    private val _apiTestStatus = MutableStateFlow<String?>(null)
    val apiTestStatus: StateFlow<String?> = _apiTestStatus.asStateFlow()

    private val _isTestingApi = MutableStateFlow(false)
    val isTestingApi: StateFlow<Boolean> = _isTestingApi.asStateFlow()

    private var activeAiJob: Job? = null

    init {
        voiceEngine.onFinalTranscript = { spoken ->
            handleSpokenTranscript(spoken)
        }
        voiceEngine.onError = { err ->
            _voiceUiState.value = VoiceUiState.Error(err)
            _statusBanner.value = err
        }

        viewModelScope.launch {
            voiceEngine.isListening.collect { listening ->
                if (listening) _voiceUiState.value = VoiceUiState.Listening
                else if (_voiceUiState.value is VoiceUiState.Listening && activeAiJob?.isActive != true) {
                    _voiceUiState.value = VoiceUiState.Idle
                }
            }
        }
        viewModelScope.launch {
            voiceEngine.isSpeaking.collect { speaking ->
                if (speaking) _voiceUiState.value = VoiceUiState.Speaking
                else if (_voiceUiState.value is VoiceUiState.Speaking) {
                    _voiceUiState.value = VoiceUiState.Idle
                    if (preferences.value.continuousListening && SonicListeningService.isRunning.value) {
                        voiceEngine.startListening(preferences.value.language, preferences.value.bargeInEnabled)
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.sessions.collect { list ->
                if (_activeSessionId.value == null && list.isNotEmpty()) {
                    _activeSessionId.value = list.first().id
                }
            }
        }

        viewModelScope.launch {
            repository.projects.collect { list ->
                if (list.isEmpty()) {
                    val starterId = repository.createProject("SonicStarterApp", "Kotlin Android")
                    _activeProjectId.value = starterId
                } else if (_activeProjectId.value == null) {
                    _activeProjectId.value = list.first().id
                }
            }
        }

        refreshTelemetry()
        loadInstalledApps()
    }

    private fun activeCustomKey(): String? {
        return if (preferences.value.useCustomApiKey) keystoreVault.getApiKey() else null
    }

    private fun handleSpokenTranscript(spoken: String) {
        val prefs = preferences.value
        val trimmed = spoken.trim()
        if (trimmed.isBlank()) return

        if (prefs.wakeWordEnabled && prefs.continuousListening) {
            val wake = prefs.wakePhrase.lowercase()
            val lower = trimmed.lowercase()
            if (lower.startsWith(wake)) {
                val remainder = trimmed.substring(wake.length).trim(' ', ',', '.', ':')
                if (remainder.isBlank()) {
                    voiceEngine.speak("Yes, I'm listening.", prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
                    return
                }
                sendMessage(remainder)
                return
            }
        }
        sendMessage(trimmed)
    }

    fun startVoiceInput() {
        val prefs = preferences.value
        if (prefs.bargeInEnabled && voiceEngine.isSpeaking.value) {
            voiceEngine.stopSpeaking()
        }
        voiceEngine.startListening(prefs.language, prefs.bargeInEnabled)
    }

    fun stopVoiceInput() {
        voiceEngine.stopListening()
        if (_voiceUiState.value is VoiceUiState.Listening) {
            _voiceUiState.value = VoiceUiState.Idle
        }
    }

    fun interruptSpeech() {
        activeAiJob?.cancel()
        voiceEngine.stopSpeaking()
        voiceEngine.cancelListening()
        _streamingReply.value = ""
        _cloudCallActive.value = false
        _voiceUiState.value = VoiceUiState.Idle
    }

    fun startNewSession() {
        viewModelScope.launch {
            val prefs = preferences.value
            val newId = repository.createSession("New Chat", prefs.mode, prefs.language)
            _activeSessionId.value = newId
            _streamingReply.value = ""
        }
    }

    fun selectSession(sessionId: Long) {
        _activeSessionId.value = sessionId
        _streamingReply.value = ""
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _activeSessionId.value = null
            _streamingReply.value = ""
            _statusBanner.value = "Local conversation history cleared."
        }
    }

    fun sendMessage(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank()) return
        val prefs = preferences.value

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val sessionId = _activeSessionId.value ?: repository.createSession(
                title = text.take(40),
                mode = prefs.mode,
                language = prefs.language
            ).also { _activeSessionId.value = it }

            val existing = repository.getMessagesOnce(sessionId)
            if (existing.isEmpty()) {
                repository.updateSessionTitle(sessionId, text.take(42))
            }

            repository.addMessage(
                sessionId = sessionId,
                role = "user",
                content = text,
                mode = prefs.mode,
                language = prefs.language
            )

            // Check direct Android device automation commands first
            val outcome = commandExecutor.tryHandleCommand(text)
            when (outcome) {
                is CommandOutcome.NeedsConfirmation -> {
                    _pendingConfirmation.value = outcome.confirmation
                    repository.addMessage(
                        sessionId = sessionId,
                        role = "action",
                        content = outcome.prompt,
                        mode = prefs.mode,
                        language = prefs.language,
                        actionStatus = "Awaiting Confirmation"
                    )
                    if (prefs.autoSpeakReplies) {
                        voiceEngine.speak(outcome.prompt, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
                    }
                    return@launch
                }
                is CommandOutcome.Handled -> {
                    repository.logAction(text, outcome.summary, outcome.success)
                    repository.addMessage(
                        sessionId = sessionId,
                        role = "action",
                        content = outcome.summary,
                        mode = prefs.mode,
                        language = prefs.language,
                        actionStatus = if (outcome.success) "Executed" else "Attention Needed"
                    )
                    refreshTelemetry()
                    if (prefs.autoSpeakReplies) {
                        voiceEngine.speak(outcome.summary, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
                    }
                    return@launch
                }
                CommandOutcome.NotDeviceCommand -> Unit
            }

            if (!DeviceUtils.isNetworkConnected(appContext)) {
                val msg = "No internet connection detected. Cloud AI responses require connectivity, while on-device controls remain available."
                _voiceUiState.value = VoiceUiState.Error(msg)
                repository.addMessage(sessionId, "assistant", msg, prefs.mode, prefs.language, "Offline")
                return@launch
            }

            // Stream Gemini response
            _voiceUiState.value = VoiceUiState.Processing
            _cloudCallActive.value = true
            _streamingReply.value = ""

            try {
                var finalReply = ""
                aiEngine.streamChat(
                    prompt = text,
                    history = existing,
                    mode = prefs.mode,
                    language = prefs.language,
                    romanTransliteration = prefs.romanTransliteration,
                    customApiKey = activeCustomKey()
                ).collect { accumulated ->
                    finalReply = accumulated
                    _streamingReply.value = accumulated
                }

                _cloudCallActive.value = false
                _streamingReply.value = ""
                if (finalReply.isNotBlank()) {
                    repository.addMessage(
                        sessionId = sessionId,
                        role = "assistant",
                        content = finalReply,
                        mode = prefs.mode,
                        language = prefs.language
                    )
                    _voiceUiState.value = VoiceUiState.Idle
                    if (prefs.autoSpeakReplies) {
                        voiceEngine.speak(finalReply, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
                    }
                } else {
                    val emptyMsg = "AI returned an empty response. Please try rephrasing."
                    _voiceUiState.value = VoiceUiState.Error(emptyMsg)
                }
            } catch (e: CancellationException) {
                _cloudCallActive.value = false
                _streamingReply.value = ""
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _cloudCallActive.value = false
                _streamingReply.value = ""
                val friendly = mapFriendlyAiError(e)
                _voiceUiState.value = VoiceUiState.Error(friendly)
                repository.addMessage(sessionId, "assistant", friendly, prefs.mode, prefs.language, "Error")
            }
        }
    }

    fun analyzeAttachedImage(bitmap: Bitmap, prompt: String) {
        val prefs = preferences.value
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val sessionId = _activeSessionId.value ?: repository.createSession(
                title = "Image Analysis",
                mode = prefs.mode,
                language = prefs.language
            ).also { _activeSessionId.value = it }

            repository.addMessage(sessionId, "user", "Analyzed image: $prompt", prefs.mode, prefs.language)
            _voiceUiState.value = VoiceUiState.Processing
            _cloudCallActive.value = true
            try {
                val result = aiEngine.analyzeImage(
                    bitmap = bitmap,
                    prompt = prompt,
                    language = prefs.language,
                    customApiKey = activeCustomKey()
                )
                _screenAnalysisResult.value = result
                repository.addMessage(sessionId, "assistant", result, prefs.mode, prefs.language, "Vision Analysis")
                _voiceUiState.value = VoiceUiState.Idle
                if (prefs.autoSpeakReplies) {
                    voiceEngine.speak(result, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                val friendly = mapFriendlyAiError(e)
                _voiceUiState.value = VoiceUiState.Error(friendly)
                _screenAnalysisResult.value = friendly
            } finally {
                _cloudCallActive.value = false
            }
        }
    }

    fun captureAndAnalyzeCurrentScreen() {
        val service = SonicAccessibilityService.getInstance()
        if (service == null) {
            _screenAnalysisResult.value = "Accessibility Service is not enabled. Enable SONIC AI Screen Control in Android Settings first."
            return
        }
        val snapshot = service.captureSnapshot()
        if (snapshot != null) {
            _screenAnalysisResult.value = snapshot.summaryText
        }
        service.captureScreenshotBitmap { res ->
            res.onSuccess { bmp ->
                analyzeAttachedImage(bmp, "Explain what is currently displayed on this Android screen, extract visible text, and list key buttons.")
            }.onFailure { err ->
                viewModelScope.launch {
                    val base = snapshot?.summaryText ?: "No screen text available."
                    _screenAnalysisResult.value = "$base\n\nScreenshot note: ${err.localizedMessage}"
                }
            }
        }
    }

    fun readAccessibilitySnapshotOnly() {
        val service = SonicAccessibilityService.getInstance()
        if (service == null) {
            _screenAnalysisResult.value = "Accessibility Service is disconnected. Enable it in Settings."
            return
        }
        val snap = service.captureSnapshot()
        _screenAnalysisResult.value = snap?.summaryText ?: "No accessible window content found."
    }

    fun draftWhatsAppWithRomanization(recipient: String, rawMessage: String, phone: String?) {
        val prefs = preferences.value
        viewModelScope.launch {
            _cloudCallActive.value = true
            try {
                val finalMessage = if (prefs.romanTransliteration) {
                    aiEngine.transliterateToRoman(rawMessage, prefs.language, activeCustomKey())
                } else {
                    rawMessage
                }
                _whatsappDraftRoman.value = finalMessage
                _pendingConfirmation.value = PendingConfirmation.SendWhatsApp(
                    recipientName = recipient.ifBlank { "Selected contact" },
                    phoneNumber = phone,
                    messageText = finalMessage,
                    originalSpoken = rawMessage
                )
            } catch (e: Exception) {
                _whatsappDraftRoman.value = rawMessage
                _pendingConfirmation.value = PendingConfirmation.SendWhatsApp(
                    recipientName = recipient.ifBlank { "Selected contact" },
                    phoneNumber = phone,
                    messageText = rawMessage,
                    originalSpoken = rawMessage
                )
                _statusBanner.value = "Used original text because Romanization was unavailable."
            } finally {
                _cloudCallActive.value = false
            }
        }
    }

    fun confirmPendingAction(editedText: String? = null, chosenContact: ContactMatch? = null) {
        val current = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val outcome = when (current) {
                is PendingConfirmation.PlaceCall -> commandExecutor.placeConfirmedCall(current.contact.phoneNumber)
                is PendingConfirmation.ChooseContactForCall -> {
                    val target = chosenContact ?: return@launch
                    _pendingConfirmation.value = PendingConfirmation.PlaceCall(target)
                    return@launch
                }
                is PendingConfirmation.SendWhatsApp -> {
                    commandExecutor.openWhatsAppDraft(
                        phoneNumber = current.phoneNumber,
                        messageText = editedText?.ifBlank { current.messageText } ?: current.messageText
                    )
                }
            }
            if (outcome is CommandOutcome.Handled) {
                repository.logAction("Confirmed action", outcome.summary, outcome.success)
                _statusBanner.value = outcome.summary
                _activeSessionId.value?.let { sid ->
                    repository.addMessage(sid, "action", outcome.summary, preferences.value.mode, preferences.value.language, "Submitted")
                }
            }
        }
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun searchContacts(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val matches = commandExecutor.searchContacts(query)
            _contactResults.value = matches
        }
    }

    fun requestCallConfirmation(contact: ContactMatch) {
        _pendingConfirmation.value = PendingConfirmation.PlaceCall(contact)
    }

    fun runDirectCommand(command: String, label: String = command) {
        val outcome = commandExecutor.tryHandleCommand(command)
        if (outcome is CommandOutcome.Handled) {
            viewModelScope.launch {
                repository.logAction(label, outcome.summary, outcome.success)
            }
            _statusBanner.value = outcome.summary
            refreshTelemetry()
        } else if (outcome is CommandOutcome.NeedsConfirmation) {
            _pendingConfirmation.value = outcome.confirmation
        }
    }

    fun executeActionOutcome(label: String, outcome: CommandOutcome) {
        if (outcome is CommandOutcome.Handled) {
            viewModelScope.launch {
                repository.logAction(label, outcome.summary, outcome.success)
            }
            _statusBanner.value = outcome.summary
            refreshTelemetry()
        }
    }

    fun toggleFlashlight() {
        val next = !_flashlightOn.value
        val result = DeviceUtils.setFlashlight(appContext, next)
        result.onSuccess {
            _flashlightOn.value = next
            _statusBanner.value = it
        }.onFailure {
            _statusBanner.value = it.localizedMessage ?: "Flashlight not supported on this device."
        }
    }

    fun setVolume(percent: Int) {
        _statusBanner.value = DeviceUtils.setMediaVolume(appContext, percent)
        refreshTelemetry()
    }

    fun setBrightness(percent: Int) {
        DeviceUtils.setBrightness(appContext, percent)
            .onSuccess { _statusBanner.value = it }
            .onFailure { _statusBanner.value = it.localizedMessage }
        refreshTelemetry()
    }

    fun refreshTelemetry() {
        _telemetry.value = DeviceUtils.getTelemetry(appContext)
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = DeviceUtils.queryInstalledApps(appContext)
        }
    }

    // Coding Workspace actions
    fun selectProject(projectId: Long) {
        _activeProjectId.value = projectId
    }

    fun createProject(name: String, templateType: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createProject(name, templateType)
            _activeProjectId.value = id
            _statusBanner.value = "Created project \"$name\"."
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_activeProjectId.value == projectId) _activeProjectId.value = null
        }
    }

    fun createCodeFile(path: String, language: String) {
        val projectId = _activeProjectId.value ?: return
        if (path.isBlank()) return
        viewModelScope.launch {
            repository.createOrReplaceFile(projectId, path, language, "// Created in SONIC AI\n")
        }
    }

    fun saveCodeFileContent(fileId: Long, content: String) {
        viewModelScope.launch {
            repository.updateFileContent(fileId, content)
            _statusBanner.value = "Saved file changes locally."
        }
    }

    fun deleteCodeFile(fileId: Long) {
        viewModelScope.launch { repository.deleteCodeFile(fileId) }
    }

    fun runCodingTask(taskTitle: String, prompt: String) {
        viewModelScope.launch {
            _isCodingBusy.value = true
            _cloudCallActive.value = true
            _codingOutput.value = ""
            try {
                val reply = aiEngine.generateSingle(
                    prompt = prompt,
                    systemInstruction = SonicMode.CODING.systemInstruction,
                    customApiKey = activeCustomKey()
                )
                _codingOutput.value = reply
                repository.logAction("Code: $taskTitle", "Generated ${reply.length} chars", true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codingOutput.value = "Error: ${mapFriendlyAiError(e)}"
            } finally {
                _isCodingBusy.value = false
                _cloudCallActive.value = false
            }
        }
    }

    // Preferences & Security
    fun setMode(mode: SonicMode) = viewModelScope.launch { repository.preferences.setMode(mode) }
    fun setLanguage(lang: SonicLanguage) = viewModelScope.launch { repository.preferences.setLanguage(lang) }
    fun setVoiceName(name: String) = viewModelScope.launch { repository.preferences.setVoiceName(name) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { repository.preferences.setSpeechRate(rate) }
    fun setSpeechPitch(pitch: Float) = viewModelScope.launch { repository.preferences.setSpeechPitch(pitch) }
    fun setWakeWordEnabled(enabled: Boolean) = viewModelScope.launch { repository.preferences.setWakeWordEnabled(enabled) }
    fun setContinuousListening(enabled: Boolean) = viewModelScope.launch { repository.preferences.setContinuousListening(enabled) }
    fun setBargeInEnabled(enabled: Boolean) = viewModelScope.launch { repository.preferences.setBargeInEnabled(enabled) }
    fun setAutoSpeakReplies(enabled: Boolean) = viewModelScope.launch { repository.preferences.setAutoSpeakReplies(enabled) }
    fun setRomanTransliteration(enabled: Boolean) = viewModelScope.launch { repository.preferences.setRomanTransliteration(enabled) }
    fun setConfirmBeforeSend(enabled: Boolean) = viewModelScope.launch { repository.preferences.setConfirmBeforeSend(enabled) }
    fun setShowCloudBadge(enabled: Boolean) = viewModelScope.launch { repository.preferences.setShowCloudBadge(enabled) }
    fun setUseCustomApiKey(enabled: Boolean) = viewModelScope.launch { repository.preferences.setUseCustomApiKey(enabled) }

    fun testVoice() {
        val prefs = preferences.value
        val sample = when (prefs.language) {
            SonicLanguage.HINDI -> "Namaste, main SONIC AI hoon. Main aapki kya madad karoon?"
            SonicLanguage.MARATHI -> "Namaskar, mi SONIC AI aahe. Mi tumchi kay madat karu?"
            else -> "Hello! I am SONIC AI, online and ready to assist you."
        }
        voiceEngine.speak(sample, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
    }

    fun saveCustomApiKey(rawKey: String) {
        val ok = keystoreVault.saveApiKey(rawKey)
        if (ok) {
            _apiKeyHint.value = keystoreVault.getMaskedHint()
            _apiTestStatus.value = "Encrypted and stored securely in Android Keystore."
        } else {
            _apiTestStatus.value = "Failed to save key. Make sure it is not blank."
        }
    }

    fun removeCustomApiKey() {
        keystoreVault.removeApiKey()
        _apiKeyHint.value = null
        viewModelScope.launch { repository.preferences.setUseCustomApiKey(false) }
        _apiTestStatus.value = "Custom key removed. Using keyless Firebase AI Logic."
    }

    fun testApiConnection() {
        viewModelScope.launch {
            _isTestingApi.value = true
            _apiTestStatus.value = "Testing connection..."
            val res = withContext(Dispatchers.IO) {
                aiEngine.testConnection(activeCustomKey())
            }
            res.onSuccess { _apiTestStatus.value = it }
                .onFailure { _apiTestStatus.value = "Connection failed: ${it.localizedMessage}" }
            _isTestingApi.value = false
        }
    }

    fun clearNotifications() = SonicNotificationListenerService.clearPreviews()

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun speakMessage(text: String) {
        val prefs = preferences.value
        voiceEngine.speak(text, prefs.language, prefs.voiceName, prefs.speechRate, prefs.speechPitch)
    }

    private fun mapFriendlyAiError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "403" in lower || "app check" in lower ->
                "AI verification failed (App Check / 403). Check network/backend configuration."
            "429" in lower || "quota" in lower || "resource exhausted" in lower ->
                "Gemini quota limit reached. Wait a moment and try again."
            "timeout" in lower ->
                "Request timed out. Check your internet connection and retry."
            else -> raw.ifBlank { "Unable to reach Gemini AI right now." }
        }
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}
