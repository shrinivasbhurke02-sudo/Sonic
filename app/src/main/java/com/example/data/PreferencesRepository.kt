package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonicDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonic_preferences")

class PreferencesRepository(private val context: Context) {

    val preferences: Flow<AppPreferences> = context.sonicDataStore.data.map { prefs ->
        AppPreferences(
            mode = SonicMode.fromId(prefs[KEY_MODE] ?: SonicMode.NORMAL.id),
            language = SonicLanguage.fromCode(prefs[KEY_LANGUAGE] ?: SonicLanguage.ENGLISH.code),
            voiceName = prefs[KEY_VOICE_NAME] ?: "",
            speechRate = prefs[KEY_SPEECH_RATE] ?: 1.0f,
            speechPitch = prefs[KEY_SPEECH_PITCH] ?: 1.02f,
            wakeWordEnabled = prefs[KEY_WAKE_WORD] ?: false,
            wakePhrase = prefs[KEY_WAKE_PHRASE] ?: "Hey Sonic",
            continuousListening = prefs[KEY_CONTINUOUS] ?: false,
            bargeInEnabled = prefs[KEY_BARGE_IN] ?: true,
            autoSpeakReplies = prefs[KEY_AUTO_SPEAK] ?: true,
            romanTransliteration = prefs[KEY_ROMAN_TRANSLIT] ?: true,
            confirmBeforeSend = prefs[KEY_CONFIRM_SEND] ?: true,
            showCloudBadge = prefs[KEY_SHOW_CLOUD] ?: true,
            useCustomApiKey = prefs[KEY_USE_CUSTOM_API] ?: false
        )
    }

    suspend fun setMode(mode: SonicMode) {
        context.sonicDataStore.edit { it[KEY_MODE] = mode.id }
    }

    suspend fun setLanguage(language: SonicLanguage) {
        context.sonicDataStore.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setVoiceName(name: String) {
        context.sonicDataStore.edit { it[KEY_VOICE_NAME] = name }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.sonicDataStore.edit { it[KEY_SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.sonicDataStore.edit { it[KEY_SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_WAKE_WORD] = enabled }
    }

    suspend fun setContinuousListening(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_CONTINUOUS] = enabled }
    }

    suspend fun setBargeInEnabled(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_BARGE_IN] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_AUTO_SPEAK] = enabled }
    }

    suspend fun setRomanTransliteration(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_ROMAN_TRANSLIT] = enabled }
    }

    suspend fun setConfirmBeforeSend(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_CONFIRM_SEND] = enabled }
    }

    suspend fun setShowCloudBadge(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_SHOW_CLOUD] = enabled }
    }

    suspend fun setUseCustomApiKey(enabled: Boolean) {
        context.sonicDataStore.edit { it[KEY_USE_CUSTOM_API] = enabled }
    }

    companion object {
        private val KEY_MODE = stringPreferencesKey("mode")
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_VOICE_NAME = stringPreferencesKey("voice_name")
        private val KEY_SPEECH_RATE = floatPreferencesKey("speech_rate")
        private val KEY_SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        private val KEY_WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        private val KEY_WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        private val KEY_CONTINUOUS = booleanPreferencesKey("continuous_listening")
        private val KEY_BARGE_IN = booleanPreferencesKey("barge_in_enabled")
        private val KEY_AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        private val KEY_ROMAN_TRANSLIT = booleanPreferencesKey("roman_transliteration")
        private val KEY_CONFIRM_SEND = booleanPreferencesKey("confirm_before_send")
        private val KEY_SHOW_CLOUD = booleanPreferencesKey("show_cloud_badge")
        private val KEY_USE_CUSTOM_API = booleanPreferencesKey("use_custom_api_key")
    }
}
