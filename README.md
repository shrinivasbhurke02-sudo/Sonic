# SONIC AI — Android Voice Assistant

A futuristic, Jarvis-inspired Android AI voice assistant built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Firebase AI Logic (Gemini)**, **Room**, **DataStore**, and **Android Accessibility / Voice APIs**.

## Key Features
- **AI Brain & Multilingual Chat**: Powered by **Firebase AI Logic** (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and automatic failover to `gemini-3.5-flash-lite`), streaming replies, multi-turn local history, and multimodal image/screenshot OCR analysis.
- **8 Conversation Modes**: Normal, Coding, Caring, Professional, Fun, Learning, Phone Control, and Research.
- **10 Languages & Roman-Letter Transliteration**: English, Hindi, Marathi, Hinglish, Gujarati, Bengali, Tamil, Telugu, Punjabi, and Urdu. Preserves spoken Hindi/Marathi in natural Roman-letter drafts for WhatsApp without translating into English.
- **Voice Engine & Wake Word**: Android `SpeechRecognizer` (with real-time audio level driving the glowing animated orb), `TextToSpeech` (selectable voices with female priority, speed/pitch sliders), instant barge-in interruption, and a visible foreground microphone service for `"Hey Sonic"` wake-word mode.
- **Phone Control Hub**: Open WhatsApp, Instagram, YouTube, Facebook, Spotify, Chrome, Play Store, Camera, Gallery, or search installed apps; flashlight toggle; media volume; brightness (with `WRITE_SETTINGS`); real battery & device info; Wi-Fi, Bluetooth, and Hotspot settings.
- **Calls & Safe WhatsApp Automation**: Duplicate-safe contact search, confirmation dialog before calling or opening WhatsApp drafts, dialer handoff, and `ANSWER_PHONE_CALLS` support where Android allows.
- **Screen Control & Deep Analyze**: User-authorized `AccessibilityService` to read visible screen text/controls, tap buttons by text, scroll, type into active inputs, navigate Home/Back/Lock Screen, and capture/analyze screenshots (Android 11+).
- **Media, Clock & Maps**: Play/pause/next/previous media keys, Spotify & YouTube search intents, alarms, timers, and Google Maps navigation/nearby searches.
- **AI Coding Engine Workspace**: Local Room-backed project/file explorer, `JetBrains Mono` code editor, Gemini generate/explain/debug/APK-guide actions, and Gradle/compiler error analyzer.
- **Security & Privacy**: Default keyless **Firebase AI Logic** authenticated by App Check. Optional user-entered Gemini API key vault encrypted with **Android Keystore (AES-256-GCM)**. Clear Cloud AI active badge, local-only Room history with delete controls, and zero broad storage permissions (uses Android Photo Picker).

## Build Instructions (Android Studio / Termux)
1. Open the project folder in **Android Studio** (or clone into Termux with JDK 17+ and Android SDK configured).
2. Ensure `app/google-services.json` is present (already provisioned for Firebase AI Logic).
3. Build a debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
4. Output APK path:
   `app/build/outputs/apk/debug/app-debug.apk`

## Permissions & Platform Limitations
- Permissions are requested individually inside **Settings → Permissions Center** with clear explanations.
- **Accessibility Service** and **Notification Listener** must be enabled manually by the user in Android Settings.
- **Android security limits respected**: The app does not silently activate a disabled microphone, never sends WhatsApp messages or places calls without confirmation, never bypasses paywalls/subscriptions/unskippable ads, and never claims an external app completed an action unless verified.
- Full APK compilation runs externally via Android Studio or Termux Gradle rather than inside the sandboxed assistant app.
