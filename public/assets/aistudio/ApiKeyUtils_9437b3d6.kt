package com.example.util

import android.content.ClipboardManager
import android.content.Context

/**
 * Helpers for detecting and reading Gemini API keys from text or the Android clipboard.
 */
object ApiKeyUtils {
    private val geminiKeyRegex = Regex("""AIza[0-9A-Za-z\-_]{31,}""")

    /**
     * Extracts the first valid Gemini API key (`AIza...`, at least 35 chars) from [text],
     * trimming surrounding whitespace or descriptive text. Returns null if none is found.
     */
    fun extractGeminiApiKey(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val trimmed = text.trim()
        if (trimmed.startsWith("AIza") && trimmed.length >= 35 && trimmed.matches(geminiKeyRegex)) {
            return trimmed
        }
        return geminiKeyRegex.find(trimmed)?.value
    }

    /**
     * Reads the current clipboard primary clip (if text-based) and extracts a valid Gemini API key.
     */
    fun readClipboardApiKey(context: Context): String? = runCatching {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        val text = clip.getItemAt(0).coerceToText(context)?.toString()
        extractGeminiApiKey(text)
    }.getOrNull()
}
