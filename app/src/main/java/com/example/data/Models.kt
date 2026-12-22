package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicAqua
import com.example.ui.theme.SonicBlueLight
import com.example.ui.theme.SonicCyan
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.SonicIndigo
import com.example.ui.theme.SonicPlasma
import com.example.ui.theme.SonicRose

enum class SonicMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val accentColor: Color,
    val systemInstruction: String
) {
    NORMAL(
        id = "normal",
        label = "Normal Mode",
        shortLabel = "Normal",
        description = "Everyday smart assistant conversations",
        accentColor = SonicCyan,
        systemInstruction = "You are SONIC AI, an intelligent, crisp, Jarvis-inspired Android personal voice assistant. Be natural, direct, accurate, and conversational. Keep voice replies concise unless the user asks for depth."
    ),
    CODING(
        id = "coding",
        label = "Coding Mode",
        shortLabel = "Coding",
        description = "Kotlin, Java, Python, Web, Android & debugging",
        accentColor = SonicEmerald,
        systemInstruction = "You are SONIC AI in Coding Mode. Act as a senior Android, Kotlin, Java, Python, and full-stack software engineer. Produce clean, complete, compilable code, pinpoint root causes of Gradle/compiler errors, and provide clear build instructions. Never falsely claim an APK or build succeeded unless verified."
    ),
    CARING(
        id = "caring",
        label = "Caring Mode",
        shortLabel = "Caring",
        description = "Warm, friendly, supportive conversations",
        accentColor = SonicRose,
        systemInstruction = "You are SONIC AI in Caring Mode. Be warm, empathetic, calm, encouraging, and supportive like a trusted friend while still staying grounded and helpful."
    ),
    PROFESSIONAL(
        id = "professional",
        label = "Professional Mode",
        shortLabel = "Pro",
        description = "Executive productivity, emails & planning",
        accentColor = SonicBlueLight,
        systemInstruction = "You are SONIC AI in Professional Mode. Respond concisely with structured clarity, executive polish, actionable checklists, and crisp business-ready drafting."
    ),
    FUN(
        id = "fun",
        label = "Fun Mode",
        shortLabel = "Fun",
        description = "Witty, playful, entertaining banter",
        accentColor = SonicAmber,
        systemInstruction = "You are SONIC AI in Fun Mode. Be witty, lighthearted, playful, and energetic while staying respectful and genuinely helpful."
    ),
    LEARNING(
        id = "learning",
        label = "Learning Mode",
        shortLabel = "Learn",
        description = "Step-by-step tutoring & clear explanations",
        accentColor = SonicIndigo,
        systemInstruction = "You are SONIC AI in Learning Mode. Explain concepts clearly from first principles using analogies, examples, and quick check-in questions to reinforce understanding."
    ),
    PHONE_CONTROL(
        id = "phone_control",
        label = "Phone Control Mode",
        shortLabel = "Control",
        description = "Android apps, calls, WhatsApp, media & settings",
        accentColor = SonicAqua,
        systemInstruction = "You are SONIC AI in Phone Control Mode. Help the user trigger supported Android commands safely with explicit permission. Confirm before placing calls or sending WhatsApp messages, and never claim an external app completed an action unless verified."
    ),
    RESEARCH(
        id = "research",
        label = "Research Mode",
        shortLabel = "Research",
        description = "Deep analysis, comparisons & structured briefs",
        accentColor = SonicPlasma,
        systemInstruction = "You are SONIC AI in Research Mode. Provide balanced, deeply reasoned analysis with structured sections, pros/cons, assumptions, and clear caveats when live real-time verification isn't available."
    );

    companion object {
        fun fromId(id: String): SonicMode = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class SonicLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val speechLocale: String,
    val ttsLang: String,
    val ttsCountry: String
) {
    ENGLISH("en", "English", "English", "en-IN", "en", "IN"),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN", "hi", "IN"),
    MARATHI("mr", "Marathi", "मराठी", "mr-IN", "mr", "IN"),
    HINGLISH("hi-Latn", "Hinglish", "Hinglish", "en-IN", "en", "IN"),
    GUJARATI("gu", "Gujarati", "ગુજરાતી", "gu-IN", "gu", "IN"),
    BENGALI("bn", "Bengali", "বাংলা", "bn-IN", "bn", "IN"),
    TAMIL("ta", "Tamil", "தமிழ்", "ta-IN", "ta", "IN"),
    TELUGU("te", "Telugu", "తెలుగు", "te-IN", "te", "IN"),
    PUNJABI("pa", "Punjabi", "ਪੰਜਾਬੀ", "pa-IN", "pa", "IN"),
    URDU("ur", "Urdu", "اردو", "ur-IN", "ur", "IN");

    companion object {
        fun fromCode(code: String): SonicLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class AppPreferences(
    val mode: SonicMode = SonicMode.NORMAL,
    val language: SonicLanguage = SonicLanguage.ENGLISH,
    val voiceName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.02f,
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hey Sonic",
    val continuousListening: Boolean = false,
    val bargeInEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val romanTransliteration: Boolean = true,
    val confirmBeforeSend: Boolean = true,
    val showCloudBadge: Boolean = true,
    val useCustomApiKey: Boolean = false
)

data class ContactMatch(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val label: String
)

sealed interface PendingConfirmation {
    data class PlaceCall(
        val contact: ContactMatch
    ) : PendingConfirmation

    data class ChooseContactForCall(
        val query: String,
        val matches: List<ContactMatch>
    ) : PendingConfirmation

    data class SendWhatsApp(
        val recipientName: String,
        val phoneNumber: String?,
        val messageText: String,
        val originalSpoken: String
    ) : PendingConfirmation
}

data class ScreenElement(
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val viewId: String
)

data class ScreenSnapshot(
    val packageName: String,
    val windowTitle: String,
    val elements: List<ScreenElement>,
    val capturedAt: Long = System.currentTimeMillis()
) {
    val summaryText: String
        get() = buildString {
            appendLine("Active app: $packageName")
            if (windowTitle.isNotBlank()) appendLine("Window: $windowTitle")
            val readable = elements.filter { it.text.isNotBlank() || it.contentDescription.isNotBlank() }
            appendLine("Visible items (${readable.size}):")
            readable.take(60).forEach { el ->
                val tag = buildString {
                    if (el.isClickable) append("[Button] ")
                    if (el.isEditable) append("[Input] ")
                }
                val label = listOf(el.text, el.contentDescription)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                appendLine("- $tag$label")
            }
        }
}

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data object Listening : VoiceUiState
    data object Processing : VoiceUiState
    data object Speaking : VoiceUiState
    data class Error(val message: String) : VoiceUiState
}
