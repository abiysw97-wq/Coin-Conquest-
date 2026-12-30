package com.example.util

import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import java.util.Locale

data class CsvImportResult(
    val expenses: List<Expense>,
    val skippedRows: Int
)

object CsvUtils {
    private const val UTF8_BOM = "\uFEFF"

    fun parseCsv(content: String): CsvImportResult {
        val cleaned = content.removePrefix(UTF8_BOM)
        val rows = parseRows(cleaned)
        if (rows.isEmpty()) return CsvImportResult(emptyList(), 0)

        val firstRowLower = rows.first().map { it.trim().lowercase(Locale.US) }
        val hasHeader = firstRowLower.contains("merchant") || firstRowLower.contains("amount") || firstRowLower.contains("date")

        val dataRows = if (hasHeader) rows.drop(1) else rows
        val colIndex: (String, Int) -> Int = { name, fallback ->
            if (hasHeader) firstRowLower.indexOf(name).takeIf { it >= 0 } ?: fallback else fallback
        }

        val dateIdx = colIndex("date", 1)
        val merchantIdx = colIndex("merchant", 2)
        val amountIdx = colIndex("amount", 3)
        val currencyIdx = colIndex("currency", 4)
        val categoryIdx = colIndex("category", 5)
        val notesIdx = colIndex("notes", 6)
        val folderIdx = if (hasHeader) firstRowLower.indexOf("folder") else -1
        val typeIdx = if (hasHeader) firstRowLower.indexOf("type") else -1

        val imported = mutableListOf<Expense>()
        var skipped = 0

        for (row in dataRows) {
            if (row.all { it.isBlank() }) continue
            val merchant = row.getOrNull(merchantIdx)?.trim().orEmpty()
            val rawAmount = row.getOrNull(amountIdx)?.trim().orEmpty()
            val parsedAmount = CurrencyUtils.parseAmount(rawAmount)

            if (merchant.isBlank() || parsedAmount == null) {
                skipped++
                continue
            }

            val date = DateUtils.sanitizeIsoDateOrToday(row.getOrNull(dateIdx))
            val currency = row.getOrNull(currencyIdx)?.trim()?.uppercase(Locale.US).orEmpty().ifBlank { "IDR" }
            val rawType = if (typeIdx >= 0) row.getOrNull(typeIdx)?.trim()?.lowercase(Locale.US).orEmpty() else ""
            val isIncome = rawType == "income" || rawType == "pemasukan"
            val category = ExpenseCategory.fromLabel(row.getOrNull(categoryIdx), isIncome = if (typeIdx >= 0) isIncome else null).label
            val notes = row.getOrNull(notesIdx)?.trim().orEmpty()
            val folder = if (folderIdx >= 0) {
                row.getOrNull(folderIdx)?.trim().orEmpty().ifBlank { Expense.DEFAULT_FOLDER }
            } else {
                Expense.DEFAULT_FOLDER
            }

            imported.add(
                Expense(
                    id = 0L,
                    merchant = merchant,
                    amount = parsedAmount,
                    currency = currency,
                    date = date,
                    category = category,
                    notes = notes,
                    folder = folder,
                    isIncome = isIncome
                )
            )
        }

        return CsvImportResult(imported, skipped)
    }

    private fun parseRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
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
                ch == ',' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') {
                        i++
                    }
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
}
