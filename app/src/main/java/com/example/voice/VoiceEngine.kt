package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.SonicLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val id: String,
    val displayLabel: String,
    val localeTag: String,
    val isFemaleHint: Boolean
)

class VoiceEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    var onFinalTranscript: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                refreshVoices()
            } else {
                ttsReady = false
                _lastError.value = "Text-to-Speech engine failed to initialize on this device."
            }
        }
    }

    fun refreshVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val mapped = voices
            .filter { !it.isNetworkConnectionRequired }
            .sortedWith(
                compareByDescending<Voice> { isLikelyFemale(it.name) }
                    .thenBy { it.locale.language }
                    .thenBy { it.name }
            )
            .take(40)
            .map { voice ->
                val female = isLikelyFemale(voice.name)
                val genderTag = if (female) "Female" else "Standard"
                TtsVoiceOption(
                    id = voice.name,
                    displayLabel = "${voice.locale.displayLanguage} (${voice.locale.country.ifBlank { voice.locale.language.uppercase() }}) • $genderTag • ${voice.name.substringAfterLast('-')}",
                    localeTag = voice.locale.toLanguageTag(),
                    isFemaleHint = female
                )
            }
        _availableVoices.value = mapped
    }

    private fun isLikelyFemale(name: String): Boolean {
        val lower = name.lowercase()
        return listOf("female", "f0", "sfg", "tpd", "iom", "iog", "ene", "hia", "mrf").any { it in lower }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening(language: SonicLanguage, bargeIn: Boolean = true) {
        mainHandler.post {
            if (bargeIn && _isSpeaking.value) {
                stopSpeaking()
            }
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                val msg = "Speech recognition service is not available on this device."
                _lastError.value = msg
                onError?.invoke(msg)
                return@post
            }

            _lastError.value = null
            _partialTranscript.value = ""

            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createRecognitionListener())
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            }

            runCatching {
                speechRecognizer?.startListening(intent)
                _isListening.value = true
            }.onFailure { err ->
                _isListening.value = false
                val msg = "Could not start microphone listener: ${err.localizedMessage ?: "unknown error"}"
                _lastError.value = msg
                onError?.invoke(msg)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            _isListening.value = false
            _audioLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun speak(
        text: String,
        language: SonicLanguage,
        voiceName: String,
        rate: Float,
        pitch: Float
    ) {
        val cleaned = cleanTextForSpeech(text)
        if (cleaned.isBlank()) return
        mainHandler.post {
            val engine = tts
            if (!ttsReady || engine == null) return@post

            engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
            engine.setPitch(pitch.coerceIn(0.6f, 1.6f))

            val locale = Locale.Builder()
                .setLanguage(language.ttsLang)
                .setRegion(language.ttsCountry)
                .build()
            engine.language = locale

            if (voiceName.isNotBlank()) {
                val chosen = runCatching { engine.voices.orEmpty().firstOrNull { it.name == voiceName } }
                    .getOrNull()
                if (chosen != null) {
                    engine.voice = chosen
                }
            } else {
                val femaleMatch = runCatching {
                    engine.voices.orEmpty().firstOrNull {
                        it.locale.language == language.ttsLang &&
                            !it.isNetworkConnectionRequired &&
                            isLikelyFemale(it.name)
                    }
                }.getOrNull()
                if (femaleMatch != null) {
                    engine.voice = femaleMatch
                }
            }

            engine.speak(
                cleaned.take(3500),
                TextToSpeech.QUEUE_FLUSH,
                null,
                "sonic-${UUID.randomUUID()}"
            )
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            runCatching { tts?.stop() }
            _isSpeaking.value = false
        }
    }

    private fun cleanTextForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Code block displayed on screen. ")
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
            _lastError.value = null
        }

        override fun onBeginningOfSpeech() {
            if (_isSpeaking.value) stopSpeaking()
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _audioLevel.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _isListening.value = false
            _audioLevel.value = 0f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _audioLevel.value = 0f
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Speech recognition requires a stable internet connection."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that clearly. Please try again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone recognizer is busy. Wait a moment."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the orb to speak again."
                SpeechRecognizer.ERROR_CLIENT -> return
                else -> "Speech recognition error (code $error)."
            }
            _lastError.value = message
            onError?.invoke(message)
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _audioLevel.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull().orEmpty().trim()
            _partialTranscript.value = ""
            if (best.isNotBlank()) {
                onFinalTranscript?.invoke(best)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            _partialTranscript.value = partial
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching { tts?.stop(); tts?.shutdown() }
            tts = null
            ttsReady = false
            _isListening.value = false
            _isSpeaking.value = false
        }
    }
}
