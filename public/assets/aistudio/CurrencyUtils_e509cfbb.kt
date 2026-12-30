package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String,
    val isWholeNumber: Boolean = false
) {
    fun displayLabel(): String = "$code ($symbol) - $name"
}

object CurrencyUtils {
    val currencyOptions: List<CurrencyOption> = listOf(
        CurrencyOption("IDR", "Rp", "Indonesian Rupiah", isWholeNumber = true),
        CurrencyOption("USD", "$", "US Dollar"),
        CurrencyOption("SGD", "S$", "Singapore Dollar"),
        CurrencyOption("EUR", "€", "Euro"),
        CurrencyOption("JPY", "¥", "Japanese Yen", isWholeNumber = true),
        CurrencyOption("MYR", "RM", "Malaysian Ringgit"),
        CurrencyOption("GBP", "£", "British Pound"),
        CurrencyOption("AUD", "A$", "Australian Dollar"),
        CurrencyOption("CAD", "C$", "Canadian Dollar"),
        CurrencyOption("KRW", "₩", "South Korean Won", isWholeNumber = true),
        CurrencyOption("CNY", "¥", "Chinese Yuan"),
        CurrencyOption("INR", "₹", "Indian Rupee"),
        CurrencyOption("THB", "฿", "Thai Baht"),
        CurrencyOption("PHP", "₱", "Philippine Peso"),
        CurrencyOption("VND", "₫", "Vietnamese Dong", isWholeNumber = true),
        CurrencyOption("BRL", "R$", "Brazilian Real"),
        CurrencyOption("MXN", "Mex$", "Mexican Peso"),
        CurrencyOption("CHF", "CHF", "Swiss Franc"),
        CurrencyOption("AED", "AED", "UAE Dirham"),
        CurrencyOption("SAR", "SAR", "Saudi Riyal")
    )

    val supportedCurrencies: List<String> = currencyOptions.map { it.code }

    private val optionsByCode: Map<String, CurrencyOption> = currencyOptions.associateBy { it.code }

    fun optionFor(currency: String): CurrencyOption? =
        optionsByCode[currency.trim().uppercase(Locale.US)]

    fun currencySymbol(currency: String): String {
        val code = currency.trim().uppercase(Locale.US).ifBlank { "IDR" }
        return optionsByCode[code]?.symbol ?: code
    }

    fun isWholeNumberCurrency(currency: String): Boolean {
        val code = currency.trim().uppercase(Locale.US)
        return optionsByCode[code]?.isWholeNumber == true
    }

    /**
     * Parses localized currency strings accurately across all 20 supported currencies:
     * - "Rp 50.000" -> 50000.0
     * - "IDR 50,000" -> 50000.0
     * - "Rp1.250.000,50" -> 1250000.5
     * - "R$ 50,00" -> 50.0
     * - "£45.00" -> 45.0
     * - "₫120.000" -> 120000.0
     * - "Mex$200" -> 200.0
     */
    fun parseAmount(raw: String): Double? {
        val cleaned = raw
            .trim()
            .replace(
                Regex("(?i)(mex\\$|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|rp|rm|s\\$|a\\$|c\\$|r\\$|\\$|€|¥|£|₩|₹|฿|₱|₫)"),
                ""
            )
            .replace(Regex("\\s+"), "")
            .replace(Regex("[^0-9.,-]"), "")

        if (cleaned.isBlank() || cleaned == "-") return null

        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')

        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) {
                    // European / Indonesian / Brazilian format: 1.250.000,50
                    cleaned.replace(".", "").replace(",", ".")
                } else {
                    // US format: 1,250,000.50
                    cleaned.replace(",", "")
                }
            }
            lastDot >= 0 -> {
                val dotCount = cleaned.count { it == '.' }
                val digitsAfterLastDot = cleaned.length - lastDot - 1
                if (dotCount > 1 || digitsAfterLastDot == 3) {
                    // Thousand separator (e.g., 50.000 or 1.250.000)
                    cleaned.replace(".", "")
                } else {
                    cleaned
                }
            }
            lastComma >= 0 -> {
                val commaCount = cleaned.count { it == ',' }
                val digitsAfterLastComma = cleaned.length - lastComma - 1
                if (commaCount > 1 || digitsAfterLastComma == 3) {
                    // Thousand separator (e.g., 50,000 or 1,250,000)
                    cleaned.replace(",", "")
                } else {
                    // Decimal comma (e.g., 12,50)
                    cleaned.replace(",", ".")
                }
            }
            else -> cleaned
        }

        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    }

    fun formatAmount(amount: Double, currency: String = "IDR"): String {
        val code = currency.trim().uppercase(Locale.US).ifBlank { "IDR" }
        val isWhole = abs(amount - amount.toLong()) < 0.001
        val usSymbols = DecimalFormatSymbols(Locale.US)
        return when (code) {
            "IDR" -> {
                val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
                    groupingSeparator = '.'
                    decimalSeparator = ','
                }
                val pattern = if (isWhole) "#,##0" else "#,##0.##"
                "Rp ${DecimalFormat(pattern, symbols).format(amount)}"
            }
            "JPY" -> "¥${DecimalFormat("#,##0", usSymbols).format(amount)}"
            "KRW" -> "₩${DecimalFormat("#,##0", usSymbols).format(amount)}"
            "VND" -> {
                val symbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
                    groupingSeparator = '.'
                    decimalSeparator = ','
                }
                "₫${DecimalFormat("#,##0", symbols).format(amount)}"
            }
            "USD" -> "$${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "SGD" -> "S$${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "EUR" -> {
                val symbols = DecimalFormatSymbols(Locale.GERMANY)
                "€${DecimalFormat("#,##0.00", symbols).format(amount)}"
            }
            "MYR" -> "RM ${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "GBP" -> "£${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "AUD" -> "A$${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "CAD" -> "C$${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "CNY" -> "¥${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "INR" -> "₹${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "THB" -> "฿${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "PHP" -> "₱${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "BRL" -> {
                val symbols = DecimalFormatSymbols(Locale("pt", "BR")).apply {
                    groupingSeparator = '.'
                    decimalSeparator = ','
                }
                "R$ ${DecimalFormat("#,##0.00", symbols).format(amount)}"
            }
            "MXN" -> "Mex$${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "CHF" -> "CHF ${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "AED" -> "AED ${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            "SAR" -> "SAR ${DecimalFormat("#,##0.00", usSymbols).format(amount)}"
            else -> {
                val pattern = if (isWhole) "#,##0" else "#,##0.00"
                "$code ${DecimalFormat(pattern, usSymbols).format(amount)}"
            }
        }
    }

    fun formatInputAmount(amount: Double, currency: String): String {
        val code = currency.trim().uppercase(Locale.US)
        val isWhole = abs(amount - amount.toLong()) < 0.001
        return if (isWholeNumberCurrency(code) || isWhole) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }
}
