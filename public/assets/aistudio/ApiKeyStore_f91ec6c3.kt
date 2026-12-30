package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the user-supplied Gemini API key and preferred model name locally on the device.
 */
class ApiKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim())
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _modelName = MutableStateFlow(
        prefs.getString(KEY_GEMINI_MODEL, DEFAULT_MODEL).orEmpty().trim().ifBlank { DEFAULT_MODEL }
    )
    val modelName: StateFlow<String> = _modelName.asStateFlow()

    private val _preferOfflineMode = MutableStateFlow(
        prefs.getBoolean(KEY_PREFER_OFFLINE_MODE, false)
    )
    val preferOfflineMode: StateFlow<Boolean> = _preferOfflineMode.asStateFlow()

    fun getCurrentKey(): String = _apiKey.value

    fun getCurrentModel(): String = _modelName.value.ifBlank { DEFAULT_MODEL }

    fun hasApiKey(): Boolean = _apiKey.value.isNotBlank()

    fun isPreferOfflineMode(): Boolean = _preferOfflineMode.value

    fun setPreferOfflineMode(preferOffline: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_OFFLINE_MODE, preferOffline).apply()
        _preferOfflineMode.value = preferOffline
    }

    fun isUsingGeminiAi(): Boolean = hasApiKey() && !_preferOfflineMode.value

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        prefs.edit().putString(KEY_GEMINI_API_KEY, cleaned).apply()
        _apiKey.value = cleaned
    }

    fun saveModelName(rawModel: String) {
        val cleaned = rawModel.trim().removePrefix("models/").ifBlank { DEFAULT_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, cleaned).apply()
        _modelName.value = cleaned
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
        _apiKey.value = ""
    }

    fun hasSeenOnboarding(): Boolean = prefs.getBoolean(KEY_API_ONBOARDING_SEEN, false)

    fun markOnboardingSeen() {
        prefs.edit().putBoolean(KEY_API_ONBOARDING_SEEN, true).apply()
    }

    companion object {
        private const val PREFS_NAME = "snapledger_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_API_ONBOARDING_SEEN = "api_key_onboarding_seen"
        private const val KEY_PREFER_OFFLINE_MODE = "prefer_offline_mode"

        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        val FALLBACK_MODELS = listOf(
            "gemini-3.5-flash-lite",
            "gemini-4-hydrogen",
            "gemini-3.8-flash"
        )
    }
}
