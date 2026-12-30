package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.util.CurrencyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

data class ExchangeRateCache(
    val ratesFromUsd: Map<String, Double> = emptyMap(),
    val updatedAtMs: Long = 0L
)

class ExchangeRateRepository(
    context: Context
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _cache = MutableStateFlow(loadCache())
    val cache: StateFlow<ExchangeRateCache> = _cache.asStateFlow()

    suspend fun refreshIfStale(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val current = _cache.value
        val now = System.currentTimeMillis()
        val isFresh = current.ratesFromUsd.isNotEmpty() &&
            current.updatedAtMs > 0L &&
            (now - current.updatedAtMs) < CACHE_TTL_MS
        if (!force && isFresh) return@withContext false

        val fetched = fetchFromJsDelivr() ?: fetchFromOpenErApi()
        if (fetched != null && fetched.isNotEmpty()) {
            saveCache(fetched, now)
            _cache.value = ExchangeRateCache(ratesFromUsd = fetched, updatedAtMs = now)
            true
        } else {
            false
        }
    }

    private fun fetchFromJsDelivr(): Map<String, Double>? {
        return runCatching {
            val body = httpGet(JSDELIVR_URL) ?: return null
            parseJsDelivrUsdJson(body).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun fetchFromOpenErApi(): Map<String, Double>? {
        return runCatching {
            val body = httpGet(OPEN_ER_API_URL) ?: return null
            parseOpenErApiJson(body).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun httpGet(urlString: String): String? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun loadCache(): ExchangeRateCache {
        val raw = prefs.getString(KEY_RATES_JSON, null).orEmpty()
        val updatedAt = prefs.getLong(KEY_UPDATED_AT_MS, 0L)
        if (raw.isBlank()) return ExchangeRateCache()
        val parsed = runCatching { parseFlatRatesJson(raw) }.getOrDefault(emptyMap())
        return ExchangeRateCache(ratesFromUsd = parsed, updatedAtMs = updatedAt)
    }

    private fun saveCache(rates: Map<String, Double>, updatedAtMs: Long) {
        val json = JSONObject()
        rates.forEach { (code, value) -> json.put(code, value) }
        prefs.edit()
            .putString(KEY_RATES_JSON, json.toString())
            .putLong(KEY_UPDATED_AT_MS, updatedAtMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "snapledger_prefs"
        private const val KEY_RATES_JSON = "exchange_rates_json"
        private const val KEY_UPDATED_AT_MS = "exchange_rates_updated_ms"
        internal const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        private const val HTTP_TIMEOUT_MS = 10_000

        private const val JSDELIVR_URL =
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"
        private const val OPEN_ER_API_URL =
            "https://open.er-api.com/v6/latest/USD"

        private val supportedCodes: Set<String> = CurrencyUtils.supportedCurrencies.toSet()

        fun parseJsDelivrUsdJson(json: String): Map<String, Double> {
            val root = JSONObject(json)
            val usdObj = root.optJSONObject("usd") ?: return emptyMap()
            val out = mutableMapOf("USD" to 1.0)
            for (code in supportedCodes) {
                val value = usdObj.optDouble(code.lowercase(Locale.US), Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    out[code] = value
                }
            }
            return out
        }

        fun parseOpenErApiJson(json: String): Map<String, Double> {
            val root = JSONObject(json)
            val ratesObj = root.optJSONObject("rates") ?: return emptyMap()
            val out = mutableMapOf("USD" to 1.0)
            for (code in supportedCodes) {
                val value = ratesObj.optDouble(code.uppercase(Locale.US), Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    out[code] = value
                }
            }
            return out
        }

        private fun parseFlatRatesJson(json: String): Map<String, Double> {
            val root = JSONObject(json)
            val out = mutableMapOf<String, Double>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next().uppercase(Locale.US)
                val value = root.optDouble(key, Double.NaN)
                if (value.isFinite() && value > 0.0) {
                    out[key] = value
                }
            }
            if (!out.containsKey("USD") && out.isNotEmpty()) out["USD"] = 1.0
            return out
        }

        fun computeCrossRate(
            ratesFromUsd: Map<String, Double>,
            fromCurrency: String,
            toCurrency: String
        ): Double? {
            val from = fromCurrency.uppercase(Locale.US)
            val to = toCurrency.uppercase(Locale.US)
            if (from == to) return 1.0
            val fromRate = if (from == "USD") 1.0 else ratesFromUsd[from] ?: return null
            val toRate = if (to == "USD") 1.0 else ratesFromUsd[to] ?: return null
            if (!fromRate.isFinite() || !toRate.isFinite() || fromRate <= 0.0 || toRate <= 0.0) return null
            return toRate / fromRate
        }

        fun formatRate(rate: Double): String {
            if (!rate.isFinite() || rate <= 0.0) return ""
            val symbols = DecimalFormatSymbols(Locale.US)
            val pattern = when {
                abs(rate) >= 100.0 -> "#,##0.##"
                abs(rate) >= 1.0 -> "#,##0.####"
                else -> "0.######"
            }
            return DecimalFormat(pattern, symbols).format(rate)
        }

        fun formatPlainRateInput(rate: Double): String {
            if (!rate.isFinite() || rate <= 0.0) return ""
            val symbols = DecimalFormatSymbols(Locale.US)
            val pattern = when {
                abs(rate) >= 100.0 -> "0.##"
                abs(rate) >= 1.0 -> "0.####"
                else -> "0.######"
            }
            return DecimalFormat(pattern, symbols).format(rate)
        }

        fun parseUserRate(input: String): Double? {
            val cleaned = input.trim().replace(" ", "").replace(",", ".")
            if (cleaned.isBlank()) return null
            return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        }

        fun buildOrigNoteSuffix(
            originalAmount: Double,
            originalCurrency: String,
            rate: Double
        ): String {
            val formattedOrig = CurrencyUtils.formatInputAmount(originalAmount, originalCurrency)
            val formattedRate = formatRate(rate)
            return "(Orig: $formattedOrig ${originalCurrency.uppercase(Locale.US)} @ $formattedRate)"
        }

        fun appendNotePreservingOriginal(existingNotes: String, suffix: String): String {
            val trimmed = existingNotes.trim()
            if (trimmed.isEmpty()) return suffix
            if (trimmed.contains(suffix)) return trimmed
            return "$trimmed $suffix"
        }
    }
}
