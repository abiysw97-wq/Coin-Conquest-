package com.example.util

import com.example.data.model.ExpenseCategory
import com.example.ui.HistoryImportRow
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.floor
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

data class HistoryImportResult(
    val fileName: String,
    val rows: List<HistoryImportRow>,
    val skippedRows: Int,
    val minDate: String,
    val maxDate: String,
    val primaryCurrency: String,
    val totalExpensePrimary: Double,
    val totalIncomePrimary: Double,
    val hasMixedCurrencies: Boolean
)

/**
 * Zero-dependency transaction history importer supporting Money Lover exports
 * and general CSV/TSV/Excel (.xlsx) spreadsheets.
 */
object HistoryImporter {
    private const val UTF8_BOM = "\uFEFF"
    private const val MAX_UNCOMPRESSED_BYTES = 20L * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 12 * 1024 * 1024
    private const val MAX_ROWS = 10_000

    fun parseFile(
        bytes: ByteArray,
        fileName: String,
        defaultCurrency: String = "IDR"
    ): HistoryImportResult {
        val safeCurrency = defaultCurrency.trim().uppercase(Locale.US).ifBlank { "IDR" }
        val isZipXlsx = fileName.lowercase(Locale.US).endsWith(".xlsx") || looksLikeZip(bytes)
        val grid = if (isZipXlsx) {
            parseXlsxGrid(bytes)
        } else {
            parseDelimitedGrid(bytes.toString(Charsets.UTF_8))
        }
        return parseGrid(grid = grid, fileName = fileName, defaultCurrency = safeCurrency)
    }

    fun parseCsvString(
        content: String,
        fileName: String = "import.csv",
        defaultCurrency: String = "IDR"
    ): HistoryImportResult = parseGrid(
        grid = parseDelimitedGrid(content),
        fileName = fileName,
        defaultCurrency = defaultCurrency.trim().uppercase(Locale.US).ifBlank { "IDR" }
    )

    private fun looksLikeZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

    private enum class ColRole {
        DATE, MERCHANT, NOTE, AMOUNT, DEBIT, CREDIT, TYPE, CATEGORY, CURRENCY, WALLET, FOLDER
    }

    private val headerAliases: Map<ColRole, Set<String>> = mapOf(
        ColRole.DATE to setOf(
            "date", "tanggal", "tgl", "transaction date", "tx date", "created at", "waktu", "day"
        ),
        ColRole.MERCHANT to setOf(
            "merchant", "title", "payee", "description", "deskripsi", "store", "vendor", "name"
        ),
        ColRole.NOTE to setOf(
            "note", "notes", "catatan", "memo", "keterangan", "remark", "remarks"
        ),
        ColRole.AMOUNT to setOf(
            "amount", "nominal", "jumlah", "total", "value", "price", "money", "nilai"
        ),
        ColRole.DEBIT to setOf(
            "debit", "expense", "outflow", "pengeluaran", "withdrawal"
        ),
        ColRole.CREDIT to setOf(
            "credit", "income", "inflow", "pemasukan", "deposit"
        ),
        ColRole.TYPE to setOf(
            "type", "tipe", "jenis", "transaction type", "cashflow", "flow", "kind"
        ),
        ColRole.CATEGORY to setOf(
            "category", "kategori", "cat", "group"
        ),
        ColRole.CURRENCY to setOf(
            "currency", "mata uang", "curr", "ccy"
        ),
        ColRole.WALLET to setOf(
            "wallet", "dompet", "account", "rekening", "payment method",
            "wallet name", "payment", "source", "bank"
        ),
        ColRole.FOLDER to setOf(
            "folder", "pocket", "kantong", "ledger", "book"
        )
    )

    private fun detectRole(headerCell: String): ColRole? {
        val norm = headerCell.trim().lowercase(Locale.US)
            .replace(Regex("[_\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
        if (norm.isBlank()) return null
        for ((role, aliases) in headerAliases) {
            if (norm in aliases) return role
        }
        return when {
            "tanggal" in norm || norm.startsWith("date") -> ColRole.DATE
            "wallet" in norm || "dompet" in norm -> ColRole.WALLET
            "category" in norm || "kategori" in norm -> ColRole.CATEGORY
            "currency" in norm -> ColRole.CURRENCY
            "amount" in norm || "nominal" in norm -> ColRole.AMOUNT
            "merchant" in norm -> ColRole.MERCHANT
            "note" in norm || "catatan" in norm -> ColRole.NOTE
            "type" in norm || "tipe" in norm -> ColRole.TYPE
            else -> null
        }
    }

    private data class ColumnMap(
        val headerRowIndex: Int,
        val indices: Map<ColRole, Int>
    )

    private fun findHeaderRow(grid: List<List<String>>): ColumnMap? {
        val scanLimit = minOf(grid.size, 15)
        var bestScore = 0
        var bestMap: ColumnMap? = null

        for (rowIdx in 0 until scanLimit) {
            val row = grid[rowIdx]
            val found = mutableMapOf<ColRole, Int>()
            for ((colIdx, cell) in row.withIndex()) {
                val role = detectRole(cell) ?: continue
                if (!found.containsKey(role)) {
                    found[role] = colIdx
                }
            }
            val hasCore = found.containsKey(ColRole.AMOUNT) ||
                found.containsKey(ColRole.DEBIT) ||
                found.containsKey(ColRole.CREDIT)
            val score = found.size * 10 + (if (hasCore) 5 else 0) + (if (found.containsKey(ColRole.DATE)) 5 else 0)
            if (found.size >= 2 && hasCore && score > bestScore) {
                bestScore = score
                bestMap = ColumnMap(rowIdx, found)
            }
        }
        return bestMap
    }

    private data class ParsedRawRow(
        val date: String,
        val merchant: String,
        val notes: String,
        val amountAbs: Double,
        val currency: String,
        val rawCategory: String,
        val rawType: String,
        val walletName: String,
        val sourceFolder: String,
        val isNegative: Boolean,
        val hasPlusSign: Boolean,
        val fromSeparateCredit: Boolean,
        val fromSeparateDebit: Boolean
    )

    private fun parseGrid(
        grid: List<List<String>>,
        fileName: String,
        defaultCurrency: String
    ): HistoryImportResult {
        if (grid.isEmpty()) {
            return emptyResult(fileName, defaultCurrency)
        }
        val columnMap = findHeaderRow(grid) ?: return emptyResult(fileName, defaultCurrency)
        val idx = columnMap.indices
        val dataRows = grid.drop(columnMap.headerRowIndex + 1).take(MAX_ROWS)

        val candidates = mutableListOf<ParsedRawRow>()
        var skipped = 0

        for (row in dataRows) {
            if (row.all { it.isBlank() }) continue

            val rawDate = idx[ColRole.DATE]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawMerchant = idx[ColRole.MERCHANT]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawNote = idx[ColRole.NOTE]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawCategory = idx[ColRole.CATEGORY]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawType = idx[ColRole.TYPE]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawCurrency = idx[ColRole.CURRENCY]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawWallet = idx[ColRole.WALLET]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rawFolder = idx[ColRole.FOLDER]?.let { row.getOrNull(it) }?.trim().orEmpty()

            val firstNonBlank = row.firstOrNull { it.isNotBlank() }?.trim()?.lowercase(Locale.US).orEmpty()
            val parsedDate = parseFlexibleDate(rawDate)
            if (parsedDate == null && isSummaryFooterLabel(firstNonBlank)) {
                break
            }

            var amountAbs: Double? = null
            var isNegative = false
            var hasPlusSign = false
            var fromCredit = false
            var fromDebit = false

            val rawAmountCell = idx[ColRole.AMOUNT]?.let { row.getOrNull(it) }?.trim().orEmpty()
            if (rawAmountCell.isNotBlank()) {
                val parsed = parseSignedAmount(rawAmountCell)
                if (parsed != null && parsed.absValue > 0.0) {
                    amountAbs = parsed.absValue
                    isNegative = parsed.isNegative
                    hasPlusSign = parsed.hasPlusSign
                }
            } else {
                val rawCredit = idx[ColRole.CREDIT]?.let { row.getOrNull(it) }?.trim().orEmpty()
                val rawDebit = idx[ColRole.DEBIT]?.let { row.getOrNull(it) }?.trim().orEmpty()
                val creditParsed = rawCredit.takeIf { it.isNotBlank() }?.let { parseSignedAmount(it) }
                val debitParsed = rawDebit.takeIf { it.isNotBlank() }?.let { parseSignedAmount(it) }
                when {
                    creditParsed != null && creditParsed.absValue > 0.0 -> {
                        amountAbs = creditParsed.absValue
                        fromCredit = true
                    }
                    debitParsed != null && debitParsed.absValue > 0.0 -> {
                        amountAbs = debitParsed.absValue
                        fromDebit = true
                    }
                }
            }

            if (amountAbs == null || parsedDate == null) {
                skipped++
                continue
            }

            val currency = normalizeCurrencyCode(rawCurrency, defaultCurrency)
            val (merchant, notes) = resolveMerchantAndNotes(rawMerchant, rawNote, rawCategory)

            candidates.add(
                ParsedRawRow(
                    date = parsedDate,
                    merchant = merchant,
                    notes = notes,
                    amountAbs = amountAbs,
                    currency = currency,
                    rawCategory = rawCategory,
                    rawType = rawType,
                    walletName = rawWallet,
                    sourceFolder = rawFolder,
                    isNegative = isNegative,
                    hasPlusSign = hasPlusSign,
                    fromSeparateCredit = fromCredit,
                    fromSeparateDebit = fromDebit
                )
            )
        }

        if (candidates.isEmpty()) {
            return emptyResult(fileName, defaultCurrency, skippedRows = skipped)
        }

        // Money Lover dual-sign detection: when the file mixes negative and positive amounts
        // without an explicit Type column, negatives are Expenses and positives are Income.
        val hasAnyNegative = candidates.any { it.isNegative }
        val hasAnyUnsignedPositive = candidates.any { !it.isNegative && !it.fromSeparateDebit }
        val isDualSignFormat = hasAnyNegative && hasAnyUnsignedPositive

        val rows = candidates.map { raw ->
            val explicitType = parseExplicitType(raw.rawType)
            val categoryIncomeHint = looksLikeIncomeCategory(raw.rawCategory)
            val isIncome = when {
                explicitType != null -> explicitType
                raw.fromSeparateCredit -> true
                raw.fromSeparateDebit -> false
                raw.isNegative -> false
                raw.hasPlusSign -> true
                isDualSignFormat -> true
                categoryIncomeHint -> true
                else -> false
            }
            val category = mapCategory(raw.rawCategory, isIncome)
            HistoryImportRow(
                date = raw.date,
                merchant = raw.merchant,
                amount = raw.amountAbs,
                currency = raw.currency,
                category = category,
                notes = raw.notes,
                isIncome = isIncome,
                walletName = raw.walletName,
                sourceFolder = raw.sourceFolder
            )
        }

        val currencyCounts = rows.groupingBy { it.currency }.eachCount()
        val primaryCurrency = when {
            currencyCounts.containsKey(defaultCurrency) -> defaultCurrency
            currencyCounts.isNotEmpty() -> currencyCounts.maxByOrNull { it.value }?.key ?: defaultCurrency
            else -> defaultCurrency
        }
        val hasMixedCurrencies = currencyCounts.size > 1
        val totalExpensePrimary = rows.filter { !it.isIncome && it.currency == primaryCurrency }.sumOf { it.amount }
        val totalIncomePrimary = rows.filter { it.isIncome && it.currency == primaryCurrency }.sumOf { it.amount }
        val dates = rows.map { it.date }.sorted()

        return HistoryImportResult(
            fileName = fileName,
            rows = rows,
            skippedRows = skipped,
            minDate = dates.first(),
            maxDate = dates.last(),
            primaryCurrency = primaryCurrency,
            totalExpensePrimary = totalExpensePrimary,
            totalIncomePrimary = totalIncomePrimary,
            hasMixedCurrencies = hasMixedCurrencies
        )
    }

    private fun emptyResult(
        fileName: String,
        defaultCurrency: String,
        skippedRows: Int = 0
    ): HistoryImportResult = HistoryImportResult(
        fileName = fileName,
        rows = emptyList(),
        skippedRows = skippedRows,
        minDate = "",
        maxDate = "",
        primaryCurrency = defaultCurrency,
        totalExpensePrimary = 0.0,
        totalIncomePrimary = 0.0,
        hasMixedCurrencies = false
    )

    private fun isSummaryFooterLabel(lower: String): Boolean =
        lower == "total" || lower == "grand total" || lower == "total income" ||
            lower == "total expense" || lower == "net cashflow" || lower == "subtotal"

    private fun parseExplicitType(rawType: String): Boolean? {
        val norm = rawType.trim().lowercase(Locale.US)
        if (norm.isBlank()) return null
        return when (norm) {
            "income", "pemasukan", "pendapatan", "credit", "in", "inflow", "+", "uang masuk" -> true
            "expense", "pengeluaran", "debit", "out", "outflow", "-", "uang keluar" -> false
            else -> when {
                "income" in norm || "pemasukan" in norm -> true
                "expense" in norm || "pengeluaran" in norm -> false
                else -> null
            }
        }
    }

    private val incomeCategoryKeywords = listOf(
        "salary", "gaji", "payroll", "wage", "upah", "business", "freelance",
        "selling", "profit", "bonus", "award", "awards", "thr", "cashback",
        "interest", "dividend", "dividen", "other income", "income", "pemasukan",
        "pendapatan", "incoming transfer", "transfer masuk", "dana masuk",
        "repayment", "refund", "gift received", "grants"
    )

    private fun looksLikeIncomeCategory(rawCategory: String): Boolean {
        val norm = rawCategory.trim().lowercase(Locale.US)
        if (norm.isBlank()) return false
        return incomeCategoryKeywords.any { norm.contains(it) }
    }

    private fun mapCategory(rawCategory: String, isIncome: Boolean): ExpenseCategory {
        val norm = rawCategory.trim().lowercase(Locale.US)
        if (norm.isBlank()) return ExpenseCategory.defaultForType(isIncome)

        if (isIncome) {
            return when {
                listOf("salary", "gaji", "payroll", "wage", "upah").any { it in norm } -> ExpenseCategory.SALARY
                listOf("business", "freelance", "selling", "usaha", "bisnis", "profit", "invoice").any { it in norm } -> ExpenseCategory.BUSINESS_AND_FREELANCE
                listOf("incoming", "transfer masuk", "dana masuk", "repayment", "refund", "uang masuk").any { it in norm } -> ExpenseCategory.INCOMING_TRANSFER
                listOf("bonus", "gift", "hadiah", "award", "thr", "cashback", "grant").any { it in norm } -> ExpenseCategory.BONUS_AND_GIFT
                else -> ExpenseCategory.OTHER_INCOME
            }
        }

        return when {
            listOf("food", "beverage", "drink", "restaurant", "cafe", "coffee", "makan", "minum", "dining", "meal", "snack").any { it in norm } -> ExpenseCategory.FOOD_AND_DRINK
            listOf("transport", "taxi", "fuel", "petrol", "bensin", "parking", "parkir", "ride", "gojek", "grab", "mrt", "train", "flight", "travel", "car", "bike").any { it in norm } -> ExpenseCategory.TRANSPORT
            listOf("shop", "belanja", "grocer", "clothing", "fashion", "electronic", "footwear", "health", "beauty", "personal", "household", "home", "supermarket").any { it in norm } -> ExpenseCategory.SHOPPING
            listOf("bill", "util", "tagihan", "listrik", "electric", "water", "pdam", "internet", "wifi", "phone", "pulsa", "rent", "rental", "insurance", "subscription", "tv", "television").any { it in norm } -> ExpenseCategory.BILLS_AND_UTILITIES
            listOf("transfer", "outgoing", "send money", "debt", "loan", "cicilan", "kredit").any { it in norm } -> ExpenseCategory.TRANSFER
            else -> ExpenseCategory.OTHER
        }
    }

    private fun resolveMerchantAndNotes(
        rawMerchant: String,
        rawNote: String,
        rawCategory: String
    ): Pair<String, String> {
        return when {
            rawMerchant.isNotBlank() -> rawMerchant.take(80) to rawNote
            rawNote.isNotBlank() -> {
                if (rawNote.length <= 48) rawNote to ""
                else rawNote.take(48).trim() to rawNote
            }
            rawCategory.isNotBlank() -> rawCategory.take(60) to ""
            else -> "Transaction" to ""
        }
    }

    private fun normalizeCurrencyCode(raw: String, fallback: String): String {
        val cleaned = raw.trim().uppercase(Locale.US)
        if (cleaned.length == 3 && cleaned.all { it in 'A'..'Z' }) return cleaned
        return when (cleaned) {
            "RP", "RP." -> "IDR"
            "$" -> "USD"
            "S$" -> "SGD"
            "€" -> "EUR"
            "£" -> "GBP"
            "¥" -> "JPY"
            "RM" -> "MYR"
            "₩" -> "KRW"
            "₹" -> "INR"
            "฿" -> "THB"
            "₱" -> "PHP"
            "₫" -> "VND"
            else -> fallback
        }
    }

    private data class SignedAmount(
        val absValue: Double,
        val isNegative: Boolean,
        val hasPlusSign: Boolean
    )

    private fun parseSignedAmount(raw: String): SignedAmount? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        val hasParens = trimmed.startsWith("(") && trimmed.endsWith(")")
        val hasMinus = trimmed.contains("-") || trimmed.contains("\u2212") || hasParens
        val hasPlus = !hasMinus && trimmed.contains("+")

        val cleaned = trimmed
            .replace("\u2212", "")
            .replace(Regex("[^0-9.,]"), "")
        if (cleaned.isBlank()) return null

        val normalized = normalizeNumberToken(cleaned)
        val value = normalized.toDoubleOrNull()?.let { abs(it) } ?: return null
        return SignedAmount(absValue = value, isNegative = hasMinus, hasPlusSign = hasPlus)
    }

    private fun normalizeNumberToken(raw: String): String {
        val lastComma = raw.lastIndexOf(',')
        val lastDot = raw.lastIndexOf('.')
        return when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    // European/Indonesian format: 1.234.567,89
                    raw.replace(".", "").replace(',', '.')
                } else {
                    // US format: 1,234,567.89
                    raw.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val after = raw.length - lastComma - 1
                val count = raw.count { it == ',' }
                if (count > 1 || after == 3) raw.replace(",", "")
                else raw.replace(',', '.')
            }
            lastDot >= 0 -> {
                val after = raw.length - lastDot - 1
                val count = raw.count { it == '.' }
                if (count > 1 || after == 3) raw.replace(".", "")
                else raw
            }
            else -> raw
        }
    }

    internal fun parseFlexibleDate(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        // Excel serial date (e.g., 45650 or 45650.5)
        trimmed.toDoubleOrNull()?.let { serial ->
            if (serial in 20000.0..80000.0) {
                return excelSerialToIso(serial)
            }
        }

        // Strip time suffix if present (e.g., "2026-12-25 14:30:00" or "2026-12-25T14:30:00Z")
        val datePart = trimmed
            .substringBefore('T')
            .substringBefore(' ')
            .trim()

        if (DateUtils.isValidIsoDate(datePart)) return datePart

        // Match yyyy/MM/dd or yyyy-MM-dd (with optional single-digit M/d)
        Regex("""^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})$""").matchEntire(datePart)?.let { m ->
            val candidate = "%04d-%02d-%02d".format(
                Locale.US, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()
            )
            if (DateUtils.isValidIsoDate(candidate)) return candidate
        }

        // Match dd/MM/yyyy or MM/dd/yyyy (prefer dd/MM/yyyy when ambiguous for Money Lover / ID)
        Regex("""^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})$""").matchEntire(datePart)?.let { m ->
            val p1 = m.groupValues[1].toInt()
            val p2 = m.groupValues[2].toInt()
            val rawYear = m.groupValues[3].toInt()
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            val (day, month) = when {
                p1 > 12 && p2 in 1..12 -> p1 to p2
                p2 > 12 && p1 in 1..12 -> p2 to p1
                else -> p1 to p2
            }
            val candidate = "%04d-%02d-%02d".format(Locale.US, year, month, day)
            if (DateUtils.isValidIsoDate(candidate)) return candidate
        }

        // Named months (e.g., "25 Dec 2026", "December 25, 2026")
        val patterns = listOf("d MMM yyyy", "dd MMM yyyy", "d MMMM yyyy", "MMM d, yyyy", "MMMM d, yyyy")
        for (pattern in patterns) {
            runCatching {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = parser.parse(trimmed.substringBefore("  "))
                if (parsed != null) {
                    val out = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                    if (DateUtils.isValidIsoDate(out)) return out
                }
            }
        }
        return null
    }

    internal fun excelSerialToIso(serial: Double): String {
        val wholeDays = floor(serial).toInt()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(1899, Calendar.DECEMBER, 30, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_MONTH, wholeDays)
        return "%04d-%02d-%02d".format(
            Locale.US,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun parseDelimitedGrid(rawText: String): List<List<String>> {
        val cleaned = rawText.removePrefix(UTF8_BOM)
        if (cleaned.isBlank()) return emptyList()
        val delimiter = detectDelimiter(cleaned)
        return parseDelimitedRows(cleaned, delimiter)
    }

    private fun detectDelimiter(content: String): Char {
        val sampleLines = content.lineSequence().take(5).toList()
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { delim ->
            sampleLines.sumOf { line -> countUnquotedChar(line, delim) }
        } ?: ','
    }

    private fun countUnquotedChar(line: String, target: Char): Int {
        var inQuotes = false
        var count = 0
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                !inQuotes && ch == target -> count++
            }
        }
        return count
    }

    private fun parseDelimitedRows(input: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length && rows.size < MAX_ROWS + 20) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.setLength(0)
                    rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private fun parseXlsxGrid(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        var totalRead = 0L
        val buffer = ByteArray(8192)

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                val needed = name.equals("xl/sharedStrings.xml", ignoreCase = true) ||
                    name.equals("xl/workbook.xml", ignoreCase = true) ||
                    name.equals("xl/_rels/workbook.xml.rels", ignoreCase = true) ||
                    name.lowercase(Locale.US).startsWith("xl/worksheets/sheet")

                if (needed && !entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    while (true) {
                        val read = zis.read(buffer)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > MAX_UNCOMPRESSED_BYTES || out.size() + read > MAX_ENTRY_BYTES) {
                            error("Spreadsheet exceeds safe size limit")
                        }
                        out.write(buffer, 0, read)
                    }
                    entries[name] = out.toByteArray()
                }
                zis.closeEntry()
            }
        }

        val sharedStrings = entries.findCaseInsensitive("xl/sharedStrings.xml")
            ?.let { parseSharedStrings(it) }
            .orEmpty()

        val firstSheetPath = resolveFirstSheetPath(entries)
        val sheetBytes = entries.findCaseInsensitive(firstSheetPath)
            ?: entries.entries
                .filter { it.key.lowercase(Locale.US).startsWith("xl/worksheets/sheet") }
                .minByOrNull { it.key }
                ?.value
            ?: error("No worksheet found in Excel file")

        return parseWorksheet(sheetBytes, sharedStrings)
    }

    private fun Map<String, ByteArray>.findCaseInsensitive(target: String): ByteArray? =
        entries.firstOrNull { it.key.equals(target, ignoreCase = true) }?.value

    private fun parseXmlDocument(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { isXIncludeAware = false }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXmlDocument(bytes)
        val siNodes = doc.getElementsByTagName("si")
        val result = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            result.add(sb.toString())
        }
        return result
    }

    private fun resolveFirstSheetPath(entries: Map<String, ByteArray>): String {
        val wbBytes = entries.findCaseInsensitive("xl/workbook.xml") ?: return "xl/worksheets/sheet1.xml"
        val relsBytes = entries.findCaseInsensitive("xl/_rels/workbook.xml.rels") ?: return "xl/worksheets/sheet1.xml"
        return runCatching {
            val wbDoc = parseXmlDocument(wbBytes)
            val sheets = wbDoc.getElementsByTagName("sheet")
            val firstSheet = sheets.item(0) as? Element ?: return "xl/worksheets/sheet1.xml"
            val relId = firstSheet.getAttribute("r:id").ifBlank { firstSheet.getAttribute("id") }
            if (relId.isBlank()) return "xl/worksheets/sheet1.xml"

            val relsDoc = parseXmlDocument(relsBytes)
            val rels = relsDoc.getElementsByTagName("Relationship")
            for (i in 0 until rels.length) {
                val rel = rels.item(i) as? Element ?: continue
                if (rel.getAttribute("Id") == relId) {
                    val target = rel.getAttribute("Target").trimStart('/')
                    return if (target.startsWith("xl/")) target else "xl/$target"
                }
            }
            "xl/worksheets/sheet1.xml"
        }.getOrDefault("xl/worksheets/sheet1.xml")
    }

    private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = parseXmlDocument(bytes)
        val rowNodes = doc.getElementsByTagName("row")
        val rows = ArrayList<List<String>>(minOf(rowNodes.length, MAX_ROWS + 20))

        for (r in 0 until minOf(rowNodes.length, MAX_ROWS + 20)) {
            val rowEl = rowNodes.item(r) as? Element ?: continue
            val cellMap = mutableMapOf<Int, String>()
            var maxCol = -1
            var seqCol = 0

            val children = rowEl.childNodes
            for (c in 0 until children.length) {
                val cellNode = children.item(c)
                if (cellNode.nodeType != Node.ELEMENT_NODE || cellNode.nodeName != "c") continue
                val cellEl = cellNode as Element
                val ref = cellEl.getAttribute("r")
                val colIdx = if (ref.isNotBlank()) columnIndexFromRef(ref) else seqCol
                seqCol = colIdx + 1
                if (colIdx > maxCol) maxCol = colIdx

                val type = cellEl.getAttribute("t")
                val value = when (type) {
                    "s" -> {
                        val idx = firstChildText(cellEl, "v")?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val isNodes = cellEl.getElementsByTagName("t")
                        val sb = StringBuilder()
                        for (j in 0 until isNodes.length) {
                            sb.append(isNodes.item(j).textContent.orEmpty())
                        }
                        sb.toString()
                    }
                    "b" -> if (firstChildText(cellEl, "v")?.trim() == "1") "TRUE" else "FALSE"
                    else -> firstChildText(cellEl, "v").orEmpty()
                }
                cellMap[colIdx] = value
            }

            if (maxCol >= 0) {
                val rowList = MutableList(maxCol + 1) { col -> cellMap[col].orEmpty() }
                rows.add(rowList)
            }
        }
        return rows
    }

    private fun firstChildText(parent: Element, tagName: String): String? {
        val nodes = parent.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n.nodeType == Node.ELEMENT_NODE && n.nodeName == tagName) {
                return n.textContent
            }
        }
        return null
    }

    private fun columnIndexFromRef(ref: String): Int {
        var index = 0
        for (ch in ref) {
            if (ch.isLetter()) {
                index = index * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (index - 1).coerceAtLeast(0)
    }
}
