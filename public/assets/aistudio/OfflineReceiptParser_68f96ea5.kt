package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.model.ExpenseCategory
import com.example.data.model.ParsedReceipt
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * On-device ML Kit OCR fallback so users can scan receipts offline immediately without a Gemini API key.
 */
object OfflineReceiptParser {

    suspend fun scanReceiptOffline(
        context: Context,
        uri: Uri,
        todayIso: String = DateUtils.todayIso()
    ): ParsedReceipt = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val recognizedText = try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText.text.orEmpty())
                    }
                    .addOnFailureListener { error ->
                        if (cont.isActive) cont.resumeWithException(error)
                    }
            }
        } finally {
            runCatching { recognizer.close() }
        }
        parseRawReceiptText(recognizedText, todayIso)
    }

    /**
     * Pure heuristic parser converting OCR text into a [ParsedReceipt].
     * Extracted for fast JVM unit testing.
     */
    fun parseRawReceiptText(
        rawText: String,
        todayIso: String = DateUtils.todayIso()
    ): ParsedReceipt {
        val lines = rawText
            .lineSequence()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }
            .toList()

        if (lines.isEmpty()) {
            return ParsedReceipt(
                merchant = "",
                amount = 0.0,
                currency = "IDR",
                date = todayIso,
                category = ExpenseCategory.OTHER,
                notes = "Offline OCR",
                paymentMethod = ""
            )
        }

        val fullLower = lines.joinToString("\n").lowercase(Locale.US)
        val currency = detectCurrency(fullLower)
        val date = detectDate(lines) ?: todayIso
        val amount = detectTotalAmount(lines, currency)
        val merchant = detectMerchant(lines)
        val paymentMethod = detectPaymentMethod(fullLower)
        val isIncome = detectIsIncome(fullLower)
        val category = if (isIncome) {
            detectIncomeCategory(merchant.lowercase(Locale.US), fullLower)
        } else {
            detectCategory(merchant.lowercase(Locale.US), fullLower)
        }

        val notes = buildString {
            append("Offline OCR")
            if (paymentMethod.isNotBlank()) {
                append(" • ")
                append(paymentMethod)
            }
        }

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

    private val merchantLabelRegex = Regex(
        """^(?:(?:to|kepada|penerima|penerima\s+dana|nama\s+penerima|merchant(?:\s+name)?|nama\s+merchant(?:\s*/\s*toko)?|nama\s+toko|recipient|beneficiary|dibayar\s+ke|bayar\s+ke|paid\s+to|pay\s+to|transfer\s+(?:to|ke)|kirim\s+ke|tujuan)(?:\s*[:\-–>]\s*(.*)|\s+(.*))?|toko(?:\s*[:\-–>]\s*(.*))?)$""",
        RegexOption.IGNORE_CASE
    )
    private val standaloneSenderOrLabelRegex = Regex(
        """^(?:from|dari|pengirim|sender|source|sumber|sumber\s+dana|to|kepada|penerima|recipient|beneficiary|merchant|toko|tujuan|notes?|catatan|memo)(?:\s*[:\-–>])?$""",
        RegexOption.IGNORE_CASE
    )
    private val competingFieldBreakRegex = Regex(
        """^(?:from|dari|pengirim|sender|nominal|total(?:\s+\w+)?|amount|transaction\s+amount|date|tanggal|waktu|time|fee|biaya|saldo|balance|ref(?:erence|erensi)?|no\.?)(?:\s*[:\-–].*)?$""",
        RegexOption.IGNORE_CASE
    )
    private val nonNameMerchantLabelPrefixes = listOf(
        "merchant id", "merchant pan", "merchant city", "merchant criteria",
        "merchant code", "merchant category", "tujuan transaksi"
    )
    private val genericHeaderTokens = listOf(
        "transfer result", "transaksi berhasil", "pembayaran berhasil",
        "payment successful", "transaction successful", "transaction details",
        "transaction detail", "transfer details", "transfer detail",
        "detail transaksi", "rincian transaksi", "detail pembayaran",
        "rincian pembayaran", "bukti transaksi", "e-receipt",
        "struk", "receipt", "invoice", "nota", "transaksi", "pembayaran",
        "berhasil", "sukses", "success", "paid", "approved", "completed",
        "selesai", "qris", "edc", "acquirer", "source of fund", "sumber dana",
        "transaction amount", "nominal", "grand total", "total bayar",
        "dana masuk", "transfer masuk", "uang masuk",
        "selamat datang", "welcome", "terima kasih", "thank you", "jl.",
        "jalan ", "telp", "tel:", "npwp", "no.", "ref", "nmid", "tanggal",
        "date", "waktu", "time"
    )
    private val postalOrCityLineRegex = Regex("""(?:,\s*\d{5}\b|\b\d{5}\s*,\s*ID\b)""", RegexOption.IGNORE_CASE)
    private val currencyOnlyLineRegex = Regex(
        """^(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])[\s\d.,]+$""",
        RegexOption.IGNORE_CASE
    )

    private fun isNavHeaderLine(trimmed: String): Boolean =
        trimmed.startsWith("<") ||
            trimmed.startsWith("‹") ||
            trimmed.startsWith("←") ||
            trimmed.startsWith("<-")

    private fun isValidMerchantCandidate(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 2 || trimmed.length > 56) return false
        if (isNavHeaderLine(trimmed)) return false
        if (standaloneSenderOrLabelRegex.matches(trimmed)) return false
        val lower = trimmed.lowercase(Locale.US)
        if (nonNameMerchantLabelPrefixes.any { lower.startsWith(it) }) return false
        if (genericHeaderTokens.any { lower.contains(it) }) return false
        if (postalOrCityLineRegex.containsMatchIn(trimmed)) return false
        if (currencyOnlyLineRegex.matches(trimmed)) return false
        if (merchantLabelRegex.matches(trimmed) && !trimmed.contains(':') && !trimmed.contains('-')) return false
        val letterCount = trimmed.count { it.isLetter() }
        return letterCount >= 2 && letterCount.toFloat() / trimmed.length >= 0.30f
    }

    private fun detectMerchant(lines: List<String>): String {
        // Priority 1: Explicit recipient / merchant labels ("To", "Kepada", "Merchant", "Penerima", "Nama Toko")
        for ((index, line) in lines.withIndex()) {
            val lower = line.lowercase(Locale.US)
            if (nonNameMerchantLabelPrefixes.any { lower.startsWith(it) }) continue

            val match = merchantLabelRegex.matchEntire(line) ?: continue
            val inlineValue = (match.groupValues[1].ifBlank { match.groupValues[2] }.ifBlank { match.groupValues[3] })
                .trim()
                .trimStart(':', '-', '–', '>')
                .trim()
            if (inlineValue.isNotBlank() && isValidMerchantCandidate(inlineValue)) {
                return inlineValue.take(48)
            }

            // Look at the immediate next 1..2 lines when the label is on its own line
            for (offset in 1..2) {
                val next = lines.getOrNull(index + offset)?.trimStart(':', '-', '–', '>')?.trim().orEmpty()
                if (next.isBlank()) continue
                if (isValidMerchantCandidate(next)) {
                    return next.take(48)
                }
                if (competingFieldBreakRegex.matches(next)) {
                    break
                }
            }
        }

        // Priority 2: Top lines excluding generic receipt/transfer headers, navigation titles, sender labels, and amounts
        val candidates = lines.take(10)
        for (line in candidates) {
            if (isValidMerchantCandidate(line)) return line.take(48)
        }
        return lines.firstOrNull { line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase(Locale.US)
            !isNavHeaderLine(trimmed) &&
                !standaloneSenderOrLabelRegex.matches(trimmed) &&
                !nonNameMerchantLabelPrefixes.any { lower.startsWith(it) } &&
                !genericHeaderTokens.any { lower.contains(it) } &&
                !postalOrCityLineRegex.containsMatchIn(trimmed) &&
                !currencyOnlyLineRegex.matches(trimmed) &&
                trimmed.any { it.isLetter() }
        }?.take(48).orEmpty()
    }

    private val preferredTotalKeywords = listOf(
        "transaction amount", "grand total", "total bayar", "total tagihan",
        "total pembayaran", "total belanja", "total transaksi", "total payment",
        "total amount", "amount paid", "total due", "net total", "jumlah bayar",
        "jumlah transaksi", "nominal", "total", "bayar", "tagihan", "amount"
    )

    private val ignoredAmountKeywords = listOf(
        "saldo", "balance", "tunai", "cash tendered", "uang diterima",
        "kembali", "kembalian", "change", "no.", "nomor", "ref", "referensi",
        "reference", "rrn", "stan", "trace", "approval", "auth", "tid", "mid",
        "nmid", "trx id", "transaction id", "id transaksi", "order id",
        "kode bayar", "virtual account", "no. rekening", "rekening", "card",
        "kartu", "telp", "phone", "hotline", "call center", "whatsapp", "fax",
        "npwp", "tax id", "kode pos", "postal", "zip", "poin", "point", "qty",
        "item", "disc", "diskon"
    )

    private val currencyPrefixedAmountPattern = Regex(
        """(?:(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar)\b|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])\.?\s*\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar)\s*\d{4,}(?:[.,]\d{1,2})?""",
        RegexOption.IGNORE_CASE
    )

    private val amountPattern = Regex(
        """(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])?\.?\s*\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d{4,}(?:[.,]\d{1,2})?|\d+[.,]\d{2}""",
        RegexOption.IGNORE_CASE
    )

    private val stripPostalCommaCountryRegex = Regex("""(?:,\s*\d{5}(?:\s*,\s*ID)?\b|\b\d{5}\s*,\s*ID\b)""", RegexOption.IGNORE_CASE)
    private val stripCityPostalRegex = Regex(
        """\b(?:kode\s*pos|postal|zip|jakarta(?:\s+(?:selatan|utara|barat|timur|pusat))?|bogor|cibinong|depok|tangerang|bekasi|bandung|surabaya|semarang|medan|yogyakarta|jogja|denpasar|bali|makassar|palembang|malang|solo|surakarta|batam|pekanbaru|balikpapan|samarinda|banjarmasin|pontianak|manado|padang|lampung)\s*,?\s*\d{5}\b""",
        RegexOption.IGNORE_CASE
    )
    private val stripPhoneRegex = Regex("""(?:\+?62|0)\s*[-.]?\s*\d{2,4}(?:[-.\s]+\d{3,4}){1,3}\b|\b0\d{8,12}\b""")
    private val stripBareLongRefRegex = Regex("""(?<![A-Za-z$€£¥₩₹฿₱₫]\s)\b\d{9,}\b""")

    private fun sanitizeLineForAmounts(line: String): String {
        var cleaned = stripPostalCommaCountryRegex.replace(line, " ")
        cleaned = stripCityPostalRegex.replace(cleaned, " ")
        cleaned = stripPhoneRegex.replace(cleaned, " ")
        cleaned = stripBareLongRefRegex.replace(cleaned, " ")
        return cleaned
    }

    private fun detectTotalAmount(lines: List<String>, currency: String): Double {
        var bestPreferred: Double? = null
        var bestCurrencyPrefixed: Double? = null
        var fallbackMax = 0.0

        for ((index, line) in lines.withIndex()) {
            val lower = line.lowercase(Locale.US)
            val isIgnored = ignoredAmountKeywords.any { lower.contains(it) }
            val hardIgnored = lower.contains("saldo") || lower.contains("balance") ||
                lower.contains("kembali") || lower.contains("change") ||
                lower.contains("rrn") || lower.contains("ref") ||
                lower.contains("no.") || lower.contains("telp") ||
                lower.contains("phone") || lower.contains("tunai") ||
                lower.contains("npwp") || lower.contains("rekening") ||
                lower.contains("nmid") || lower.contains("stan") ||
                lower.contains("trx id") || lower.contains("transaction id")

            if (hardIgnored) continue

            val isPreferred = preferredTotalKeywords.any { lower.contains(it) } &&
                !lower.contains("subtotal") && !lower.contains("sub total")

            if (isPreferred) {
                val sameLinePrefixed = extractCurrencyPrefixedAmounts(line)
                val sameLineAmounts = sameLinePrefixed.ifEmpty { extractAmounts(line, currency) }
                val chosen = sameLineAmounts.lastOrNull()
                    ?: lines.getOrNull(index + 1)?.let { nextLine ->
                        extractCurrencyPrefixedAmounts(nextLine).lastOrNull()
                            ?: extractAmounts(nextLine, currency).lastOrNull()
                    }
                if (chosen != null && chosen > 0.0) {
                    if (bestPreferred == null || chosen >= bestPreferred) {
                        bestPreferred = chosen
                    }
                }
            } else if (!isIgnored) {
                val prefixed = extractCurrencyPrefixedAmounts(line)
                for (amt in prefixed) {
                    if (amt > (bestCurrencyPrefixed ?: 0.0) && amt < 1_000_000_000.0) {
                        bestCurrencyPrefixed = amt
                    }
                }

                val lineAmounts = extractAmounts(line, currency)
                for (amt in lineAmounts) {
                    // Guard against years/timestamps being picked as amounts
                    if (currency == "IDR" && amt in 1990.0..2099.0 && !lower.contains("rp") && !lower.contains("idr")) continue
                    if (amt > fallbackMax && amt < 1_000_000_000.0) {
                        fallbackMax = amt
                    }
                }
            }
        }
        return bestPreferred ?: bestCurrencyPrefixed ?: fallbackMax
    }

    private fun extractCurrencyPrefixedAmounts(line: String): List<Double> {
        val sanitized = sanitizeLineForAmounts(line)
        return currencyPrefixedAmountPattern.findAll(sanitized).mapNotNull { match ->
            CurrencyUtils.parseAmount(match.value.trim())
                ?.takeIf { it > 0.0 && it < 1_000_000_000.0 }
        }.toList()
    }

    private fun extractAmounts(line: String, currency: String): List<Double> {
        val sanitized = sanitizeLineForAmounts(line)
        val matches = amountPattern.findAll(sanitized).toList()
        return matches.mapNotNull { match ->
            val raw = match.value.trim()
            val cleaned = if (raw.any { it.isDigit() }) {
                CurrencyUtils.parseAmount(if (raw.any { it.isLetter() || it in "$€£¥₩₹฿₱₫" }) raw else "$currency $raw")
            } else null
            cleaned?.takeIf { it > 0.0 && it < 1_000_000_000.0 }
        }
    }

    private fun detectCurrency(fullLower: String): String = when {
        fullLower.contains("sgd") || fullLower.contains("s$") -> "SGD"
        fullLower.contains("aud") || fullLower.contains("a$") -> "AUD"
        fullLower.contains("cad") || fullLower.contains("c$") -> "CAD"
        fullLower.contains("mxn") || fullLower.contains("mex$") -> "MXN"
        fullLower.contains("brl") || fullLower.contains("r$") -> "BRL"
        fullLower.contains("usd") || (fullLower.contains("$") && !fullLower.contains("rp")) -> "USD"
        fullLower.contains("eur") || fullLower.contains("€") -> "EUR"
        fullLower.contains("gbp") || fullLower.contains("£") -> "GBP"
        fullLower.contains("myr") || Regex("""\brm\s*\d""").containsMatchIn(fullLower) -> "MYR"
        fullLower.contains("cny") || fullLower.contains("rmb") -> "CNY"
        fullLower.contains("jpy") || fullLower.contains("¥") -> "JPY"
        fullLower.contains("krw") || fullLower.contains("₩") -> "KRW"
        fullLower.contains("inr") || fullLower.contains("₹") -> "INR"
        fullLower.contains("thb") || fullLower.contains("฿") -> "THB"
        fullLower.contains("php") || fullLower.contains("₱") -> "PHP"
        fullLower.contains("vnd") || fullLower.contains("₫") -> "VND"
        Regex("""\bchf\b""").containsMatchIn(fullLower) -> "CHF"
        Regex("""\baed\b""").containsMatchIn(fullLower) -> "AED"
        Regex("""\bsar\b""").containsMatchIn(fullLower) -> "SAR"
        fullLower.contains("rp") || fullLower.contains("idr") -> "IDR"
        else -> "IDR"
    }

    private val isoDateRegex = Regex("""\b(20\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\d|3[01])\b""")
    private val dmyDateRegex = Regex("""\b(0?[1-9]|[12]\d|3[01])[-/](0?[1-9]|1[0-2])[-/](20\d{2}|\d{2})\b""")

    private fun detectDate(lines: List<String>): String? {
        for (line in lines) {
            isoDateRegex.find(line)?.let { match ->
                val y = match.groupValues[1].toInt()
                val m = match.groupValues[2].toInt()
                val d = match.groupValues[3].toInt()
                val candidate = "%04d-%02d-%02d".format(Locale.US, y, m, d)
                if (DateUtils.isValidIsoDate(candidate)) return candidate
            }
            dmyDateRegex.find(line)?.let { match ->
                val d = match.groupValues[1].toInt()
                val m = match.groupValues[2].toInt()
                val rawYear = match.groupValues[3].toInt()
                val y = if (rawYear < 100) 2000 + rawYear else rawYear
                val candidate = "%04d-%02d-%02d".format(Locale.US, y, m, d)
                if (DateUtils.isValidIsoDate(candidate)) return candidate
            }
        }
        return null
    }

    private val paymentKeywords = listOf(
        "seabank" to "SeaBank",
        "sea bank" to "SeaBank",
        "gopay" to "GoPay",
        "go-pay" to "GoPay",
        "shopeepay" to "ShopeePay",
        "spay" to "ShopeePay",
        "ovo" to "OVO",
        "dana" to "DANA",
        "linkaja" to "LinkAja",
        "bank jago" to "Jago",
        "jago" to "Jago",
        "m-bca" to "BCA",
        "mybca" to "BCA",
        "bca" to "BCA",
        "mandiri" to "Mandiri",
        "livin" to "Mandiri",
        "brimo" to "BRI",
        "bri" to "BRI",
        "bni" to "BNI",
        "jenius" to "Jenius",
        "permata" to "Permata",
        "cimb" to "CIMB",
        "bsi" to "BSI",
        "qris" to "QRIS",
        "apple pay" to "Apple Pay",
        "google pay" to "Google Pay",
        "paypal" to "PayPal",
        "tunai" to "Cash",
        "cash" to "Cash"
    )

    private val genericDanaPhrasesRegex = Regex(
        """\b(dana\s+masuk|dana\s+keluar|terima\s+dana|menerima\s+dana|kirim\s+dana|transfer\s+dana|sumber\s+dana|dana\s+diterima)\b"""
    )

    private fun detectPaymentMethod(fullLower: String): String {
        val cleanedForDana = genericDanaPhrasesRegex.replace(fullLower, " ")
        for ((keyword, display) in paymentKeywords) {
            val haystack = if (keyword == "dana") cleanedForDana else fullLower
            if (keyword.length <= 3) {
                if (Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(haystack)) {
                    return display
                }
            } else if (haystack.contains(keyword)) {
                return display
            }
        }
        return ""
    }

    private val incomePhraseKeywords = listOf(
        "transfer masuk", "dana masuk", "uang masuk", "incoming transfer",
        "you received", "received from", "terima dana", "menerima dana",
        "slip gaji", "gaji bulanan", "salary credit", "credit received",
        "cashback received", "bonus diterima", "uang diterima dari",
        "bunga tabungan", "interest earned", "reimbursement", "pemasukan",
        "pendapatan", "dividen"
    )
    private val incomeWordRegex = Regex("""\b(gaji|salary|payroll|thr|honor)\b""")

    private fun detectIsIncome(fullLower: String): Boolean {
        if (incomePhraseKeywords.any { fullLower.contains(it) }) return true
        return incomeWordRegex.containsMatchIn(fullLower)
    }

    private fun detectIncomeCategory(merchantLower: String, fullLower: String): ExpenseCategory {
        val text = "$merchantLower $fullLower"
        return when {
            listOf("gaji", "salary", "payroll", "upah", "wage").any { text.contains(it) } -> ExpenseCategory.SALARY
            listOf("invoice", "freelance", "client", "klien", "usaha", "honor", "fee", "project", "bisnis").any { text.contains(it) } -> ExpenseCategory.BUSINESS_AND_FREELANCE
            listOf("bonus", "thr", "gift", "hadiah", "reward", "cashback", "award").any { text.contains(it) } -> ExpenseCategory.BONUS_AND_GIFT
            listOf("transfer masuk", "dana masuk", "uang masuk", "incoming", "received from", "terima dana").any { text.contains(it) } -> ExpenseCategory.INCOMING_TRANSFER
            else -> ExpenseCategory.OTHER_INCOME
        }
    }

    private val foodKeywords = listOf(
        "kopi kenangan", "janji jiwa", "fore coffee", "fore", "chatime", "mixue",
        "starbucks", "mcdonald", "mcd", "kfc", "burger king", "wendy", "hokben",
        "solaria", "sushi tei", "marugame", "gacoan", "richeese", "pizza hut",
        "domino", "j.co", "breadtalk", "mako", "holland bakery", "dunkin",
        "subway", "chipotle", "gofood", "grabfood", "shopeefood", "kenangan",
        "ayam", "bakso", "mie", "bakmi", "indomie", "nasi", "kopi", "coffee",
        "cafe", "resto", "restaurant", "warung", "kantin", "kebuli", "sate",
        "soto", "martabak", "roti", "bakery", "boba", "tea", "teh", "food",
        "seafood", "drink", "makan", "minum", "kitchen", "eatery", "ramen",
        "sushi", "pizza", "burger", "bistro", "diner"
    )
    private val shoppingKeywords = listOf(
        "indomaret", "alfamart", "alfamidi", "lawson", "familymart", "supermarket",
        "hypermart", "transmart", "superindo", "super indo", "ranch market",
        "farmers market", "hero", "lotte", "tokopedia", "shopee", "lazada",
        "blibli", "amazon", "uniqlo", "zara", "h&m", "decathlon", "ikea",
        "ace hardware", "ace", "azko", "mr diy", "miniso", "guardian",
        "watsons", "watson", "apotek", "kimia farma", "century", "gramedia",
        "store", "shop", "mart", "save", "computer", "elektronik", "grocery",
        "groceries", "fresh", "pasar", "mall", "target", "walmart", "costco",
        "7-eleven"
    )
    private val transportKeywords = listOf(
        "grab", "gojek", "goride", "gocar", "grabcar", "grabbike", "maxim",
        "indrive", "bluebird", "taxi", "uber", "bolt", "lyft", "spbu",
        "pertamina", "shell", "vivo", "bensin", "pertalite", "pertamax",
        "solar", "parkir", "parking", "e-toll", "toll", "tol", "kai",
        "kereta", "krl", "mrt", "lrt", "transjakarta", "whoosh", "bus",
        "tiket.com", "tiket", "bengkel", "ban", "oli", "traveloka",
        "garuda", "airasia", "lion air", "citilink", "batik air", "fuel",
        "flight"
    )
    private val billsKeywords = listOf(
        "pln", "listrik", "token", "pdam", "air", "wifi", "indihome", "biznet",
        "myrepublic", "first media", "telkom", "telkomsel", "xl", "indosat",
        "tri", "smartfren", "pulsa", "paket data", "kuota", "bpjs",
        "asuransi", "cicilan", "tagihan", "internet", "netflix", "spotify",
        "youtube", "apple", "icloud", "google", "disney", "bill", "electric",
        "water", "subscription", "insurance"
    )
    private val strictBankTransferKeywords = listOf(
        "bi-fast", "bifast", "transfer ke", "transfer to", "rekening tujuan",
        "kirim uang", "send money", "remittance", "flip", "wise"
    )
    private val wordBoundaryCategoryTokens = setOf(
        "mcd", "kfc", "mie", "tea", "teh", "tol", "toll", "kai", "krl", "mrt",
        "lrt", "bus", "ban", "oli", "vivo", "ace", "azko", "mart", "shop",
        "save", "pln", "pdam", "air", "xl", "tri", "hero", "fore"
    )

    private fun containsKeyword(text: String, keyword: String): Boolean =
        if (keyword.length <= 3 || keyword in wordBoundaryCategoryTokens) {
            Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(text)
        } else {
            text.contains(keyword)
        }

    private fun detectCategory(merchantLower: String, fullLower: String): ExpenseCategory {
        val text = "$merchantLower $fullLower"
        val isQrisOrMerchantPayment = listOf("qris", "acquirer", "merchant")
            .any { containsKeyword(fullLower, it) }

        return when {
            foodKeywords.any { containsKeyword(text, it) } -> ExpenseCategory.FOOD_AND_DRINK
            transportKeywords.any { containsKeyword(text, it) } -> ExpenseCategory.TRANSPORT
            shoppingKeywords.any { containsKeyword(text, it) } -> ExpenseCategory.SHOPPING
            billsKeywords.any { containsKeyword(text, it) } -> ExpenseCategory.BILLS_AND_UTILITIES
            !isQrisOrMerchantPayment && strictBankTransferKeywords.any { containsKeyword(text, it) } ->
                ExpenseCategory.TRANSFER
            else -> ExpenseCategory.OTHER
        }
    }
}
