package com.example.data.local

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String
) {
    ENGLISH("en", "English", "English"),
    INDONESIAN("in", "Bahasa Indonesia", "Indonesian"),
    SPANISH("es", "Español", "Spanish"),
    PORTUGUESE("pt", "Português", "Portuguese"),
    JAPANESE("ja", "日本語", "Japanese"),
    KOREAN("ko", "한국어", "Korean"),
    HINDI("hi", "हिन्दी", "Hindi");

    fun toLocale(): Locale = when (this) {
        ENGLISH -> Locale.ENGLISH
        INDONESIAN -> Locale("in", "ID")
        SPANISH -> Locale("es")
        PORTUGUESE -> Locale("pt")
        JAPANESE -> Locale.JAPANESE
        KOREAN -> Locale.KOREAN
        HINDI -> Locale("hi")
    }

    companion object {
        fun fromCode(raw: String?): AppLanguage {
            val normalized = raw.orEmpty().trim().lowercase(Locale.US)
            return when (normalized) {
                "id", "in" -> INDONESIAN
                else -> entries.firstOrNull { it.code == normalized } ?: ENGLISH
            }
        }
    }
}

/**
 * Persists the user's selected in-app language inside the existing `snapledger_prefs`
 * SharedPreferences file without disturbing Gemini API keys or Pocket data.
 */
class LanguageStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.code))
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun getCurrentLanguage(): AppLanguage = _language.value

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.code).apply()
        Locale.setDefault(language.toLocale())
        _language.value = language
    }

    companion object {
        const val PREFS_NAME = "snapledger_prefs"
        const val KEY_APP_LANGUAGE = "app_language"
    }
}

object LocaleHelper {
    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.applicationContext.getSharedPreferences(
            LanguageStore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return AppLanguage.fromCode(
            prefs.getString(LanguageStore.KEY_APP_LANGUAGE, AppLanguage.ENGLISH.code)
        )
    }

    fun applyLocale(base: Context, language: AppLanguage): Context {
        val locale = language.toLocale()
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }

    fun createLocalizedConfig(baseConfig: Configuration, language: AppLanguage): Configuration {
        val locale = language.toLocale()
        return Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    /**
     * Wraps an Activity context so `getResources()` resolves strings in [language]
     * while delegating `startActivity`, permissions, and system services to [base].
     */
    fun wrapActivityContext(base: Context, language: AppLanguage): Context {
        val config = createLocalizedConfig(base.resources.configuration, language)
        val localizedResources = base.createConfigurationContext(config).resources
        return LocalizedContextWrapper(base, localizedResources)
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}
