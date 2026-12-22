package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.MessageEntity
import com.example.data.SonicLanguage
import com.example.data.SonicMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "SonicAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class SonicAiEngine {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private fun createFirebaseModel(
        modelName: String,
        level: ThinkingLevel,
        systemText: String? = null,
        maxTokens: Int? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            if (maxTokens != null) {
                maxOutputTokens = maxTokens
            }
        },
        systemInstruction = systemText?.let { content { text(it) } }
    )

    private val defaultPrimaryModel by lazy {
        createFirebaseModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val defaultFallbackModel by lazy {
        createFirebaseModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildSystemInstruction(
        mode: SonicMode,
        language: SonicLanguage,
        romanTransliteration: Boolean
    ): String = buildString {
        appendLine(mode.systemInstruction)
        appendLine("Language preference: ${language.displayName} (${language.nativeName}).")
        appendLine("Preserve the language spoken by the user rather than translating to English.")
        if (romanTransliteration && language in setOf(SonicLanguage.HINDI, SonicLanguage.MARATHI, SonicLanguage.HINGLISH)) {
            appendLine("When drafting WhatsApp/SMS messages in Hindi or Marathi, output natural Roman-letter text (e.g. 'Tu kasa aahes?' / 'Main abhi aa raha hoon') keeping the original language intact.")
        }
        appendLine("Format clearly and avoid unnecessary preamble so replies read smoothly when spoken aloud.")
    }

    fun streamChat(
        prompt: String,
        history: List<MessageEntity>,
        mode: SonicMode,
        language: SonicLanguage,
        romanTransliteration: Boolean,
        customApiKey: String? = null
    ): Flow<String> = flow {
        val systemText = buildSystemInstruction(mode, language, romanTransliteration)

        if (!customApiKey.isNullOrBlank()) {
            val reply = callCustomRestGemini(
                apiKey = customApiKey,
                systemInstruction = systemText,
                prompt = prompt,
                history = history
            )
            emit(reply)
            return@flow
        }

        val chatHistory: List<Content> = history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(14)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.content) }
            }

        val primary = createFirebaseModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemText)
        val fallback = createFirebaseModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemText)

        // Attempt primary stream first, failing over only on transient errors.
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primary.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            if (emittedAny) return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) return@flow
            Log.w(TAG, "Primary stream timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary stream transient failure; falling back", e)
        }

        withTimeout(FALLBACK_TIMEOUT_MS) {
            val chat = fallback.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
    }

    suspend fun generateSingle(
        prompt: String,
        systemInstruction: String? = null,
        customApiKey: String? = null
    ): String {
        if (!customApiKey.isNullOrBlank()) {
            return callCustomRestGemini(
                apiKey = customApiKey,
                systemInstruction = systemInstruction,
                prompt = prompt,
                history = emptyList()
            )
        }
        val primary = if (systemInstruction == null) defaultPrimaryModel
        else createFirebaseModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemInstruction)
        val fallback = if (systemInstruction == null) defaultFallbackModel
        else createFirebaseModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemInstruction)

        val response = runWithFallback(primary, fallback) { model ->
            model.generateContent(prompt)
        }
        return response.text?.trim().orEmpty()
            .ifBlank { error("Model returned an empty response.") }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        prompt: String,
        language: SonicLanguage,
        customApiKey: String? = null
    ): String {
        if (!customApiKey.isNullOrBlank()) {
            return generateSingle(
                prompt = "$prompt (Note: Multimodal bitmap attachment uses Firebase AI Logic mode.)",
                customApiKey = customApiKey
            )
        }
        val multimodalPrompt = content {
            image(bitmap)
            text(
                "$prompt\nRespond clearly in ${language.displayName}. " +
                    "Extract visible text (OCR), identify key UI buttons/elements, and explain what is shown."
            )
        }
        val response = runWithFallback(defaultPrimaryModel, defaultFallbackModel) { model ->
            model.generateContent(multimodalPrompt)
        }
        return response.text?.trim().orEmpty()
            .ifBlank { error("No analysis returned for this image.") }
    }

    suspend fun transliterateToRoman(
        spokenText: String,
        language: SonicLanguage,
        customApiKey: String? = null
    ): String {
        val instruction =
            "Convert the user's message into natural Roman-letter script WITHOUT translating it into English. " +
                "Preserve the exact ${language.displayName} words and tone (for example Hindi 'मैं अभी आ रहा हूँ' -> 'Main abhi aa raha hoon', " +
                "Marathi 'तू कसा आहेस' -> 'Tu kasa aahes'). Return ONLY the converted message text."
        return generateSingle(
            prompt = spokenText,
            systemInstruction = instruction,
            customApiKey = customApiKey
        )
    }

    suspend fun testConnection(customApiKey: String? = null): Result<String> {
        return runCatching {
            val reply = if (!customApiKey.isNullOrBlank()) {
                callCustomRestGemini(
                    apiKey = customApiKey,
                    systemInstruction = "Reply with only: SONIC ONLINE",
                    prompt = "Ping",
                    history = emptyList()
                )
            } else {
                generateSingle(
                    prompt = "Reply with only: SONIC ONLINE",
                    systemInstruction = "Health check."
                )
            }
            if (!customApiKey.isNullOrBlank()) {
                "Connected via custom encrypted Gemini API key. Response: ${reply.take(60)}"
            } else {
                "Connected via Firebase AI Logic (App Check keyless). Response: ${reply.take(60)}"
            }
        }
    }

    private suspend fun callCustomRestGemini(
        apiKey: String,
        systemInstruction: String?,
        prompt: String,
        history: List<MessageEntity>
    ): String = withContext(Dispatchers.IO) {
        val contentsArray = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }
            .takeLast(12)
            .forEach { msg ->
                val obj = JSONObject()
                    .put("role", if (msg.role == "user") "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                contentsArray.put(obj)
            }
        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        )

        val bodyJson = JSONObject().put("contents", contentsArray)
        if (!systemInstruction.isNullOrBlank()) {
            bodyJson.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$FALLBACK_MODEL:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .post(bodyJson.toString().toMediaTypeJson())
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).getJSONObject("error").getString("message")
                }.getOrDefault("HTTP ${response.code}")
                throw IllegalStateException("Custom API key error: $errMsg")
            }
            val parsed = JSONObject(raw)
            val candidates = parsed.optJSONArray("candidates")
            val text = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            text.ifBlank { throw IllegalStateException("Empty response from Gemini API.") }
        }
    }

    private fun String.toMediaTypeJson() =
        this.toRequestBody("application/json; charset=utf-8".toMediaType())
}
