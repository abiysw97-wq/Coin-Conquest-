package com.example.data.repository

import android.util.Base64
import com.example.data.local.ApiKeyStore
import com.example.data.model.ExpenseCategory
import com.example.data.model.ParsedReceipt
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

class MissingApiKeyException : IllegalStateException(
    "Enter your Gemini API key in the top-right settings button to scan receipts."
)

class GeminiApiException(message: String, val httpCode: Int? = null) : RuntimeException(message)

interface ReceiptParserRepository {
    fun hasApiKey(): Boolean
    suspend fun parseReceipt(imageBytes: ByteArray, mimeType: String): ParsedReceipt
}

/**
 * Calls the Gemini REST API (generativelanguage.googleapis.com) directly over HTTPS
 * using the API key saved locally by the user.
 */
class GeminiRestReceiptParserRepository(
    private val apiKeyStore: ApiKeyStore
) : ReceiptParserRepository {

    override fun hasApiKey(): Boolean = apiKeyStore.hasApiKey()

    override suspend fun parseReceipt(imageBytes: ByteArray, mimeType: String): ParsedReceipt =
        withContext(Dispatchers.IO) {
            val apiKey = apiKeyStore.getCurrentKey()
            if (apiKey.isBlank()) {
                throw MissingApiKeyException()
            }

            val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val requestBody = buildRequestBody(
                base64Image = base64Image,
                mimeType = mimeType.ifBlank { "image/jpeg" },
                todayIso = DateUtils.todayIso()
            )

            val candidates = buildModelCandidateList(apiKeyStore.getCurrentModel())
            val attemptErrors = mutableListOf<String>()
            var lastError: GeminiApiException? = null

            for (model in candidates) {
                var attempt = 0
                while (true) {
                    try {
                        val rawResponse = postGenerateContent(
                            model = model,
                            apiKey = apiKey,
                            bodyJson = requestBody
                        )
                        return@withContext parseReceiptFromApiResponse(rawResponse)
                    } catch (e: GeminiApiException) {
                        lastError = e
                        val isRetryableStatus = shouldRetryHttpCode(e.httpCode)
                        if (isRetryableStatus && attempt < RETRY_DELAYS_MS.size) {
                            delay(RETRY_DELAYS_MS[attempt])
                            attempt++
                            continue
                        }
                        attemptErrors.add("$model: ${e.message}")
                        val shouldTryNextModel = e.httpCode == 404 || e.httpCode == 429 || e.httpCode == 503 || e.httpCode == 504
                        if (!shouldTryNextModel) {
                            throw e
                        }
                        break
                    } catch (e: SocketTimeoutException) {
                        val timeoutErr = GeminiApiException(
                            "Request to Gemini API timed out. Check your connection and try again."
                        )
                        lastError = timeoutErr
                        if (attempt < RETRY_DELAYS_MS.size) {
                            delay(RETRY_DELAYS_MS[attempt])
                            attempt++
                            continue
                        }
                        throw timeoutErr
                    } catch (e: IOException) {
                        val networkErr = GeminiApiException(
                            "Network error while reaching Gemini API. Check your internet connection and try again."
                        )
                        lastError = networkErr
                        if (attempt < RETRY_DELAYS_MS.size) {
                            delay(RETRY_DELAYS_MS[attempt])
                            attempt++
                            continue
                        }
                        throw networkErr
                    }
                }
            }

            val combinedMessage = if (attemptErrors.size > 1 && lastError?.httpCode == 404) {
                "All Gemini models failed (tried ${candidates.joinToString(", ")}). Last error: ${lastError.message}"
            } else {
                lastError?.message ?: "Failed to analyze receipt with Gemini Vision."
            }
            throw GeminiApiException(combinedMessage, httpCode = lastError?.httpCode)
        }

    private fun postGenerateContent(
        model: String,
        apiKey: String,
        bodyJson: String
    ): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            connection.outputStream.use { out ->
                out.write(bodyJson.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                throw GeminiApiException(
                    message = formatHttpError(code, model, body),
                    httpCode = code
                )
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun formatHttpError(code: Int, model: String, errorBody: String): String {
        val apiMessage = extractApiErrorMessage(errorBody)
        val detail = apiMessage.ifBlank { errorBody.trim().take(280) }

        return if (detail.isNotBlank()) {
            "HTTP $code ($model): $detail"
        } else {
            when (code) {
                400 -> "HTTP 400 ($model): Request or receipt image rejected."
                401, 403 -> "HTTP $code ($model): Invalid or unauthorized Gemini API key."
                404 -> "HTTP 404 ($model): Model not found or unavailable."
                429 -> "HTTP 429 ($model): Rate limit or quota exceeded."
                503, 504 -> "HTTP $code ($model): Service temporarily unavailable."
                else -> "HTTP $code ($model): Gemini API request failed."
            }
        }
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 25_000
        val RETRY_DELAYS_MS = listOf(2_000L, 4_000L)

        internal fun shouldRetryHttpCode(httpCode: Int?): Boolean =
            httpCode == 429 || httpCode == 503

        internal fun buildModelCandidateList(selectedModel: String): List<String> {
            val cleaned = selectedModel.trim().removePrefix("models/")
            return buildList {
                if (cleaned.isNotBlank()) add(cleaned)
                addAll(ApiKeyStore.FALLBACK_MODELS)
            }.distinct()
        }

        internal fun extractApiErrorMessage(errorBody: String): String {
            if (errorBody.isBlank()) return ""
            return runCatching {
                val obj = JSONObject(errorBody)
                obj.optJSONObject("error")?.optString("message").orEmpty().trim()
            }.getOrDefault("")
        }

        internal fun buildRequestBody(
            base64Image: String,
            mimeType: String,
            todayIso: String
        ): String {
            val promptText = """
                Analyze this receipt, invoice, or payment confirmation screenshot (e.g., Indonesian QRIS, GoPay, OVO, Dana, ShopeePay, BCA, Mandiri, BNI, BRI, SeaBank, BI-FAST, payroll slip, bank credit alert, or retail receipt).
                Extract the exact transaction details as JSON:
                - isIncome: Boolean. Set to TRUE if money was RECEIVED / CREDITED into the user's account (e.g., "Transfer Masuk", "Dana Masuk", "Uang Masuk", "Kredit", "Gaji", "Salary", "Payroll", "Incoming Transfer", "Received from", "You received", bonus, freelance invoice paid to user, refund received). Set to FALSE for all outgoing payments, purchases, QRIS payments, retail receipts, bills, or outgoing transfers ("Transfer Keluar", "Pembayaran Berhasil", "Total Bayar", etc.). Default to false when unclear.
                - merchant: Exact store, business, app, sender (if isIncome=true), or recipient (if isIncome=false). For bank/e-wallet transfers, return the counterparty name (not the bank name or status text like "Pembayaran Berhasil" / "Transfer Berhasil").
                - amount: Final total amount actually PAID or RECEIVED as a plain number with NO thousand separators (for example "Rp 50.000" -> 50000, "IDR 1.250.000" -> 1250000, "Rp 15.000,00" -> 15000). CRITICAL: Ignore account balances (Saldo/Balance), reference/RRN/transaction numbers, phone numbers, account numbers, cash tendered (Tunai), and change (Kembali). If there is a subtotal plus tax/service/admin fee, return the final grand total.
                - currency: 3-letter ISO currency code. Default to "IDR" for Rp/Rupiah or if unclear. Detect any of these 20 currencies if shown: IDR, USD, SGD, EUR, JPY, MYR, GBP, AUD, CAD, KRW, CNY, INR, THB, PHP, VND, BRL, MXN, CHF, AED, SAR.
                - date: Transaction date in YYYY-MM-DD format. If not visible on the image, use "$todayIso".
                - category:
                  * When isIncome is FALSE (Expense), classify strictly into one of: "Food & Drink", "Transport", "Shopping", "Bills & Utilities", "Transfer", or "Other".
                  * When isIncome is TRUE (Income), classify strictly into one of: "Salary", "Business / Freelance", "Incoming Transfer", "Bonus / Gift", or "Other Income".
                - notes: Brief summary of purchased items, income source, or payment method (e.g., "QRIS • m-BCA", "GoPay", "BI-FAST Incoming", or key items).
                - paymentMethod: Exact funding source / destination bank / e-wallet / card name (e.g., "SeaBank", "GoPay", "Mandiri", "BCA", "OVO", "DANA", "ShopeePay", "Cash", "Credit Card"). Empty string "" if not visible.
            """.trimIndent()

            val schemaProperties = JSONObject().apply {
                put("isIncome", JSONObject().apply {
                    put("type", "BOOLEAN")
                    put("description", "True for incoming money/credits (e.g. Transfer Masuk, Dana Masuk, payroll/salary), false for outgoing expenses/purchases")
                })
                put("merchant", JSONObject().apply {
                    put("type", "STRING")
                    put("description", "Exact store, app, recipient (expense), or sender (income) name")
                })
                put("amount", JSONObject().apply {
                    put("type", "NUMBER")
                    put("description", "Final numeric total amount paid or received with no thousand separators, ignoring balances and reference numbers")
                })
                put("currency", JSONObject().apply {
                    put("type", "STRING")
                    put("description", "ISO 4217 currency code (IDR, USD, SGD, EUR, JPY, MYR, GBP, AUD, CAD, KRW, CNY, INR, THB, PHP, VND, BRL, MXN, CHF, AED, SAR), defaulting to IDR if unclear")
                })
                put("date", JSONObject().apply {
                    put("type", "STRING")
                    put("description", "Transaction date in YYYY-MM-DD format")
                })
                put("category", JSONObject().apply {
                    put("type", "STRING")
                    put("enum", JSONArray(ExpenseCategory.entries.map { it.label }))
                    put("description", "Best matching Expense category when isIncome=false, or Income category when isIncome=true")
                })
                put("notes", JSONObject().apply {
                    put("type", "STRING")
                    put("description", "Brief summary of items, income note, or payment method")
                })
                put("paymentMethod", JSONObject().apply {
                    put("type", "STRING")
                    put("description", "Bank, e-wallet, or card used (e.g. SeaBank, GoPay, Mandiri, BCA, OVO, Cash), or empty string if unclear")
                })
            }

            val responseSchema = JSONObject().apply {
                put("type", "OBJECT")
                put("properties", schemaProperties)
                put("required", JSONArray(listOf("isIncome", "merchant", "amount", "currency", "date", "category", "notes", "paymentMethod")))
            }

            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptText))
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().apply {
                            put("mime_type", mimeType)
                            put("data", base64Image)
                        }
                    )
                )
            }

            return JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                })
            }.toString()
        }

        internal fun parseReceiptFromApiResponse(rawResponseJson: String): ParsedReceipt {
            val root = JSONObject(rawResponseJson)
            val candidates = root.optJSONArray("candidates")
                ?: throw GeminiApiException("Gemini returned no candidates for this image.")
            if (candidates.length() == 0) {
                throw GeminiApiException("Gemini returned an empty response for this image.")
            }

            val firstCandidate = candidates.getJSONObject(0)
            val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
                ?: throw GeminiApiException("Gemini response did not include extracted content.")

            var textPayload = ""
            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                val isThought = part.optBoolean("thought", false)
                val txt = part.optString("text", "")
                if (!isThought && txt.isNotBlank()) {
                    textPayload = txt.trim()
                    break
                }
            }
            if (textPayload.isBlank()) {
                throw GeminiApiException("Gemini did not extract readable text from this receipt.")
            }

            val cleanJson = textPayload
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val parsed = runCatching { JSONObject(cleanJson) }.getOrElse {
                throw GeminiApiException("Could not parse structured JSON from Gemini response.")
            }

            val isIncome = when (val rawFlag = parsed.opt("isIncome")) {
                is Boolean -> rawFlag
                is String -> rawFlag.trim().equals("true", ignoreCase = true)
                else -> false
            }
            val merchant = parsed.optString("merchant", "").trim()
            val currency = parsed.optString("currency", "IDR").trim().uppercase().ifBlank { "IDR" }

            val rawAmountObj = parsed.opt("amount")
            val amount = when (rawAmountObj) {
                is Number -> rawAmountObj.toDouble().takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                is String -> CurrencyUtils.parseAmount(rawAmountObj) ?: 0.0
                else -> 0.0
            }

            val date = DateUtils.sanitizeIsoDateOrToday(parsed.optString("date", ""))
            val category = ExpenseCategory.fromLabel(parsed.optString("category", ""), isIncome = isIncome)
            val notes = parsed.optString("notes", "").trim()
            val paymentMethod = parsed.optString("paymentMethod", "").trim()

            return ParsedReceipt(
                merchant = merchant,
                amount = amount,
                currency = currency,
                date = date,
                category = category,
                notes = notes,
                paymentMethod = paymentMethod,
                isIncome = isIncome
            )
        }
    }
}
