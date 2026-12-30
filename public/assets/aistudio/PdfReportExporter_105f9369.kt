package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

data class PdfCurrencySummary(
    val currency: String,
    val total: Double,
    val count: Int
)

data class PdfCategoryRow(
    val category: ExpenseCategory,
    val total: Double,
    val percentage: Float,
    val count: Int
)

data class PdfReportSummary(
    val primaryCurrency: String,
    val currencyTotals: List<PdfCurrencySummary>,
    val categoryRows: List<PdfCategoryRow>,
    val incomeTotals: List<PdfCurrencySummary> = emptyList(),
    val netTotals: List<PdfCurrencySummary> = emptyList()
)

/**
 * Shared pure calculation for multi-currency totals and primary-currency-only category breakdown
 * percentages so the dashboard and PDF reports always agree.
 * Spending totals and category breakdown percentages are computed strictly from Expenses;
 * Income and Net (Income - Expense) totals are tracked separately per currency.
 */
object ExpenseSummaryCalculator {
    fun normalizeCurrency(raw: String?): String =
        raw?.trim()?.uppercase(Locale.US)?.ifBlank { "IDR" } ?: "IDR"

    fun computeReportSummary(
        expenses: List<Expense>,
        preferredCurrency: String? = null
    ): PdfReportSummary {
        val expenseItems = expenses.filter { !it.isIncome }
        val incomeItems = expenses.filter { it.isIncome }

        val expensesByCurrency = expenseItems.groupBy { normalizeCurrency(it.currency) }
        val incomeByCurrency = incomeItems.groupBy { normalizeCurrency(it.currency) }
        val allCurrencies = (expensesByCurrency.keys + incomeByCurrency.keys).toSet()

        val normalizedPreferred = preferredCurrency?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        val primaryCurrency = when {
            normalizedPreferred != null -> normalizedPreferred
            allCurrencies.contains("IDR") -> "IDR"
            expensesByCurrency.isNotEmpty() -> expensesByCurrency.maxByOrNull { (_, list) -> list.sumOf { it.amount } }?.key ?: "IDR"
            incomeByCurrency.isNotEmpty() -> incomeByCurrency.maxByOrNull { (_, list) -> list.sumOf { it.amount } }?.key ?: "IDR"
            else -> "IDR"
        }

        val currencyTotals = expensesByCurrency.entries
            .map { (code, list) ->
                PdfCurrencySummary(
                    currency = code,
                    total = list.sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedWith(
                compareByDescending<PdfCurrencySummary> { it.currency == primaryCurrency }
                    .thenByDescending { it.total }
            )

        val incomeTotals = incomeByCurrency.entries
            .map { (code, list) ->
                PdfCurrencySummary(
                    currency = code,
                    total = list.sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedWith(
                compareByDescending<PdfCurrencySummary> { it.currency == primaryCurrency }
                    .thenByDescending { it.total }
            )

        val netTotals = allCurrencies
            .map { code ->
                val expList = expensesByCurrency[code].orEmpty()
                val incList = incomeByCurrency[code].orEmpty()
                PdfCurrencySummary(
                    currency = code,
                    total = incList.sumOf { it.amount } - expList.sumOf { it.amount },
                    count = expList.size + incList.size
                )
            }
            .sortedWith(
                compareByDescending<PdfCurrencySummary> { it.currency == primaryCurrency }
                    .thenByDescending { kotlin.math.abs(it.total) }
            )

        val primaryExpenses = expensesByCurrency[primaryCurrency].orEmpty()
        val primaryTotal = primaryExpenses.sumOf { it.amount }
        val categoryRows = if (primaryTotal > 0.0) {
            primaryExpenses
                .groupBy { ExpenseCategory.fromLabel(it.category, isIncome = false) }
                .entries
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amount }
                    PdfCategoryRow(
                        category = cat,
                        total = sum,
                        percentage = (sum / primaryTotal).toFloat().coerceIn(0f, 1f),
                        count = list.size
                    )
                }
                .sortedByDescending { it.total }
        } else {
            emptyList()
        }

        return PdfReportSummary(
            primaryCurrency = primaryCurrency,
            currencyTotals = currencyTotals,
            categoryRows = categoryRows,
            incomeTotals = incomeTotals,
            netTotals = netTotals
        )
    }
}

/**
 * Generates a clean, print-ready A4 multi-page PDF expense report using Android's built-in
 * [PdfDocument] API:
 * - Page 1+ : Executive summary header, currency-grouped totals, primary-currency category
 *   breakdown bar chart, and paginated ledger table (Date, Merchant, Category, Amount, Notes).
 * - Appendix: Embedded receipt photos (2 per A4 page, aspect ratio preserved) with clear captions.
 */
object PdfReportExporter {
    const val PDF_MIME_TYPE = "application/pdf"

    // A4 page size in points (72 dpi)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
    private const val FOOTER_Y = PAGE_HEIGHT - 22f
    private const val CONTENT_BOTTOM_Y = PAGE_HEIGHT - 42f
    private const val RECEIPTS_PER_PAGE = 2
    private const val EXPORTS_DIR = "exports"

    // Brand colors matching SnapLedger Emerald theme
    private const val COLOR_EMERALD = 0xFF0F6A50.toInt()
    private const val COLOR_EMERALD_SOFT = 0xFFEAF5F0.toInt()
    private const val COLOR_INK = 0xFF141C18.toInt()
    private const val COLOR_MUTED = 0xFF55625B.toInt()
    private const val COLOR_HAIRLINE = 0xFFD9E0DC.toInt()
    private const val COLOR_ALT_ROW = 0xFFF6F8F7.toInt()
    private const val COLOR_CARD_BG = 0xFFF9FBFA.toInt()

    // Ledger table column widths (sum = CONTENT_WIDTH = 523f)
    private const val COL_DATE_W = 58f
    private const val COL_TYPE_W = 48f
    private const val COL_MERCHANT_W = 128f
    private const val COL_CATEGORY_W = 84f
    private const val COL_AMOUNT_W = 90f
    private const val COL_NOTES_W = CONTENT_WIDTH - COL_DATE_W - COL_TYPE_W - COL_MERCHANT_W - COL_CATEGORY_W - COL_AMOUNT_W // 115f
    private const val ROW_HEIGHT = 24f
    private const val TABLE_HEADER_H = 22f

    fun generateReportFile(
        context: Context,
        expenses: List<Expense>,
        pocketName: String?,
        preferredCurrency: String?,
        periodLabel: String
    ): File {
        val sortedExpenses = expenses.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
        val summary = ExpenseSummaryCalculator.computeReportSummary(sortedExpenses, preferredCurrency)
        val receiptExpenses = sortedExpenses.filter { ImageStorageUtils.hasReadableFile(it.receiptImagePath) }
        val reportTitle = pocketName?.takeIf { it.isNotBlank() } ?: "All Pockets"
        val generatedOn = DateUtils.formatFullDate(DateUtils.todayIso())

        val doc = PdfDocument()
        try {
            val pagesWritten = mutableListOf<Int>()
            var pageNumber = 1

            // --- Page 1: Header, Summary, Category Breakdown, Start of Ledger Table ---
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas

            var y = drawPageOneHeader(
                canvas = canvas,
                pocketTitle = reportTitle,
                periodLabel = periodLabel,
                generatedOn = generatedOn,
                totalCount = sortedExpenses.size,
                receiptCount = receiptExpenses.size,
                summary = summary
            )

            // Draw ledger section label + table header
            y = drawLedgerSectionHeader(canvas, y, sortedExpenses.size)
            y = drawTableHeader(canvas, y)

            // Paginate ledger rows cleanly
            if (sortedExpenses.isEmpty()) {
                val emptyPaint = paint(COLOR_MUTED, 9.5f)
                canvas.drawText("No expenses recorded for this period.", MARGIN + 10f, y + 18f, emptyPaint)
                y += 28f
            } else {
                for ((index, expense) in sortedExpenses.withIndex()) {
                    if (y + ROW_HEIGHT > CONTENT_BOTTOM_Y) {
                        drawFooter(canvas, pageNumber, reportTitle, periodLabel)
                        doc.finishPage(page)
                        pagesWritten.add(pageNumber)

                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        page = doc.startPage(pageInfo)
                        canvas = page.canvas
                        y = drawContinuationHeader(canvas, reportTitle, periodLabel, "Ledger Table (continued)")
                        y = drawTableHeader(canvas, y)
                    }
                    drawLedgerRow(canvas, expense, y, index % 2 == 1, showPocket = pocketName == null)
                    y += ROW_HEIGHT
                }
            }

            // Bottom hairline closing the table
            canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, strokePaint(COLOR_HAIRLINE, 0.8f))
            drawFooter(canvas, pageNumber, reportTitle, periodLabel)
            doc.finishPage(page)
            pagesWritten.add(pageNumber)

            // --- Receipt Appendix Pages (2 receipts per A4 page) ---
            if (receiptExpenses.isNotEmpty()) {
                val totalAppendixPages = ceil(receiptExpenses.size.toDouble() / RECEIPTS_PER_PAGE.toDouble()).toInt()
                for (appendixPageIdx in 0 until totalAppendixPages) {
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = doc.startPage(pageInfo)
                    canvas = page.canvas

                    val topY = drawContinuationHeader(
                        canvas = canvas,
                        pocketTitle = reportTitle,
                        periodLabel = periodLabel,
                        sectionTitle = "Receipt Photos (${appendixPageIdx + 1} of $totalAppendixPages)"
                    )

                    val startIndex = appendixPageIdx * RECEIPTS_PER_PAGE
                    val chunk = receiptExpenses.subList(
                        startIndex,
                        min(startIndex + RECEIPTS_PER_PAGE, receiptExpenses.size)
                    )

                    val availableHeight = CONTENT_BOTTOM_Y - topY - 6f
                    val slotGap = 14f
                    val slotHeight = if (chunk.size == 1) {
                        availableHeight
                    } else {
                        (availableHeight - slotGap) / 2f
                    }

                    for ((slotIdx, expense) in chunk.withIndex()) {
                        val slotTop = topY + slotIdx * (slotHeight + slotGap)
                        drawReceiptAppendixSlot(
                            canvas = canvas,
                            expense = expense,
                            receiptNumber = startIndex + slotIdx + 1,
                            topY = slotTop,
                            height = slotHeight
                        )
                    }

                    drawFooter(canvas, pageNumber, reportTitle, periodLabel)
                    doc.finishPage(page)
                    pagesWritten.add(pageNumber)
                }
            }

            val dir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
            val safePocket = reportTitle.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Pocket" }
            val safePeriod = periodLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Report" }
            val file = File(dir, "SnapLedger_${safePocket}_${safePeriod}.pdf")
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
                out.flush()
            }
            return file
        } finally {
            doc.close()
        }
    }

    private fun drawPageOneHeader(
        canvas: Canvas,
        pocketTitle: String,
        periodLabel: String,
        generatedOn: String,
        totalCount: Int,
        receiptCount: Int,
        summary: PdfReportSummary
    ): Float {
        // Top Emerald Accent Banner
        val bannerRect = RectF(MARGIN, MARGIN, MARGIN + CONTENT_WIDTH, MARGIN + 68f)
        canvas.drawRoundRect(bannerRect, 10f, 10f, fillPaint(COLOR_EMERALD))

        val brandPaint = paint(Color.argb(210, 255, 255, 255), 8.5f, bold = true)
        canvas.drawText("SNAPLEDGER  •  CASHFLOW & EXPENSE REPORT", MARGIN + 16f, MARGIN + 20f, brandPaint)

        val titlePaint = paint(Color.WHITE, 19f, bold = true)
        canvas.drawText(ellipsize(pocketTitle, titlePaint, CONTENT_WIDTH - 190f), MARGIN + 16f, MARGIN + 43f, titlePaint)

        val metaPaint = paint(Color.argb(225, 255, 255, 255), 9.5f)
        canvas.drawText("$periodLabel  •  $totalCount transaction(s)  •  $receiptCount photo(s)", MARGIN + 16f, MARGIN + 58f, metaPaint)

        val rightPaint = paint(Color.argb(215, 255, 255, 255), 8.5f).apply {
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Generated $generatedOn", MARGIN + CONTENT_WIDTH - 16f, MARGIN + 20f, rightPaint)
        canvas.drawText("Primary: ${summary.primaryCurrency}", MARGIN + CONTENT_WIDTH - 16f, MARGIN + 58f, rightPaint)

        var y = bannerRect.bottom + 14f

        // Cashflow Overview (Primary Currency): Expense, Income, Net
        val sectionTitle = paint(COLOR_INK, 10f, bold = true)
        canvas.drawText("Summary (${summary.primaryCurrency})", MARGIN, y + 9f, sectionTitle)
        y += 16f

        val primaryExpense = summary.currencyTotals.firstOrNull { it.currency == summary.primaryCurrency }?.total ?: 0.0
        val primaryExpenseCount = summary.currencyTotals.firstOrNull { it.currency == summary.primaryCurrency }?.count ?: 0
        val primaryIncome = summary.incomeTotals.firstOrNull { it.currency == summary.primaryCurrency }?.total ?: 0.0
        val primaryIncomeCount = summary.incomeTotals.firstOrNull { it.currency == summary.primaryCurrency }?.count ?: 0
        val primaryNet = primaryIncome - primaryExpense

        val netSign = when {
            primaryNet > 0.0 -> "+ "
            primaryNet < 0.0 -> "- "
            else -> ""
        }
        val netColor = when {
            primaryNet > 0.0 -> COLOR_EMERALD
            primaryNet < 0.0 -> 0xFFB9382C.toInt()
            else -> COLOR_INK
        }

        val gap = 8f
        val cardW = (CONTENT_WIDTH - gap * 2) / 3f
        val cardH = 44f
        val summaryCards = listOf(
            Triple("TOTAL EXPENSE ($primaryExpenseCount)", CurrencyUtils.formatAmount(primaryExpense, summary.primaryCurrency), COLOR_INK),
            Triple("TOTAL INCOME ($primaryIncomeCount)", "+ ${CurrencyUtils.formatAmount(primaryIncome, summary.primaryCurrency)}", COLOR_EMERALD),
            Triple("NET CASHFLOW", "$netSign${CurrencyUtils.formatAmount(kotlin.math.abs(primaryNet), summary.primaryCurrency)}", netColor)
        )
        for ((idx, card) in summaryCards.withIndex()) {
            val left = MARGIN + idx * (cardW + gap)
            val rect = RectF(left, y, left + cardW, y + cardH)
            val isIncomeOrNet = idx == 1
            canvas.drawRoundRect(rect, 7f, 7f, fillPaint(if (isIncomeOrNet) COLOR_EMERALD_SOFT else COLOR_CARD_BG))
            canvas.drawRoundRect(rect, 7f, 7f, strokePaint(if (isIncomeOrNet) COLOR_EMERALD else COLOR_HAIRLINE, 0.8f))

            val labelP = paint(if (isIncomeOrNet) COLOR_EMERALD else COLOR_MUTED, 7.5f, bold = true)
            canvas.drawText(card.first, left + 10f, y + 14f, labelP)

            val valueP = paint(card.third, 11.2f, bold = true, monospace = true)
            canvas.drawText(ellipsize(card.second, valueP, cardW - 18f), left + 10f, y + 33f, valueP)
        }
        y += cardH + 6f

        // Additional currencies footnote if present
        val otherExp = summary.currencyTotals.filter { it.currency != summary.primaryCurrency }
        val otherInc = summary.incomeTotals.filter { it.currency != summary.primaryCurrency }
        val currencies = summary.currencyTotals.ifEmpty {
            listOf(PdfCurrencySummary(summary.primaryCurrency, 0.0, 0))
        }
        if (otherExp.isNotEmpty() || otherInc.isNotEmpty()) {
            val parts = buildList {
                otherExp.forEach { add("${it.currency} Exp: ${CurrencyUtils.formatAmount(it.total, it.currency)}") }
                otherInc.forEach { add("${it.currency} Inc: +${CurrencyUtils.formatAmount(it.total, it.currency)}") }
            }
            val noteP = paint(COLOR_MUTED, 7.8f)
            canvas.drawText(ellipsize("Other currencies: ${parts.joinToString("  •  ")}", noteP, CONTENT_WIDTH), MARGIN, y + 8f, noteP)
            y += 14f
        } else {
            y += 8f
        }

        // Category Breakdown (Primary Currency Only)
        if (summary.categoryRows.isNotEmpty()) {
            val noteText = if (currencies.size > 1) {
                "Category Breakdown (${summary.primaryCurrency} only)"
            } else {
                "Category Breakdown (${summary.primaryCurrency})"
            }
            canvas.drawText(noteText, MARGIN, y + 9f, sectionTitle)
            y += 15f

            val barHeight = 8f
            val barLeft = MARGIN
            var cursor = barLeft
            // Track background
            canvas.drawRoundRect(
                RectF(barLeft, y, barLeft + CONTENT_WIDTH, y + barHeight),
                4f,
                4f,
                fillPaint(COLOR_ALT_ROW)
            )
            for (row in summary.categoryRows) {
                val segW = (CONTENT_WIDTH * row.percentage).coerceAtLeast(3f)
                val endX = min(cursor + segW, barLeft + CONTENT_WIDTH)
                val color = categoryColorInt(row.category)
                canvas.drawRect(RectF(cursor, y, endX, y + barHeight), fillPaint(color))
                cursor = endX
            }
            y += barHeight + 8f

            val cols = 2
            val colW = (CONTENT_WIDTH - 16f) / cols
            val rowsToShow = summary.categoryRows.take(6)
            for ((idx, row) in rowsToShow.withIndex()) {
                val col = idx % cols
                val line = idx / cols
                val rx = MARGIN + col * (colW + 16f)
                val ry = y + line * 14f + 9f
                val dotColor = categoryColorInt(row.category)
                canvas.drawCircle(rx + 4f, ry - 3f, 3.2f, fillPaint(dotColor))
                val labelP = paint(COLOR_INK, 8.2f)
                canvas.drawText("${row.category.label} (${(row.percentage * 100f).roundToInt()}%)", rx + 11f, ry, labelP)
                val amtP = paint(COLOR_MUTED, 8.2f, monospace = true).apply {
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(
                    CurrencyUtils.formatAmount(row.total, summary.primaryCurrency),
                    rx + colW,
                    ry,
                    amtP
                )
            }
            val totalLines = ceil(rowsToShow.size.toDouble() / cols.toDouble()).toInt()
            y += totalLines * 14f + 12f
        }

        return y
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        pocketTitle: String,
        periodLabel: String,
        sectionTitle: String
    ): Float {
        canvas.drawRect(RectF(MARGIN, MARGIN, MARGIN + CONTENT_WIDTH, MARGIN + 4f), fillPaint(COLOR_EMERALD))
        val titleP = paint(COLOR_INK, 12.5f, bold = true)
        canvas.drawText("$pocketTitle  •  $sectionTitle", MARGIN, MARGIN + 22f, titleP)
        val rightP = paint(COLOR_MUTED, 8.5f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(periodLabel, MARGIN + CONTENT_WIDTH, MARGIN + 22f, rightP)
        canvas.drawLine(MARGIN, MARGIN + 29f, MARGIN + CONTENT_WIDTH, MARGIN + 29f, strokePaint(COLOR_HAIRLINE, 0.8f))
        return MARGIN + 40f
    }

    private fun drawLedgerSectionHeader(canvas: Canvas, startY: Float, count: Int): Float {
        val headerP = paint(COLOR_INK, 10f, bold = true)
        canvas.drawText("Transaction Ledger ($count)", MARGIN, startY + 9f, headerP)
        return startY + 15f
    }

    private fun drawTableHeader(canvas: Canvas, topY: Float): Float {
        val rect = RectF(MARGIN, topY, MARGIN + CONTENT_WIDTH, topY + TABLE_HEADER_H)
        canvas.drawRect(rect, fillPaint(COLOR_EMERALD))

        val p = paint(Color.WHITE, 7.6f, bold = true)
        val textY = topY + 14.5f
        var x = MARGIN
        canvas.drawText("DATE", x + 5f, textY, p)
        x += COL_DATE_W
        canvas.drawText("TYPE", x + 4f, textY, p)
        x += COL_TYPE_W
        canvas.drawText("MERCHANT", x + 5f, textY, p)
        x += COL_MERCHANT_W
        canvas.drawText("CATEGORY", x + 5f, textY, p)
        x += COL_CATEGORY_W
        val rightP = paint(Color.WHITE, 7.6f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", x + COL_AMOUNT_W - 5f, textY, rightP)
        x += COL_AMOUNT_W
        canvas.drawText("NOTES", x + 5f, textY, p)

        return topY + TABLE_HEADER_H
    }

    private fun drawLedgerRow(
        canvas: Canvas,
        expense: Expense,
        topY: Float,
        shaded: Boolean,
        showPocket: Boolean
    ) {
        if (shaded) {
            canvas.drawRect(
                RectF(MARGIN, topY, MARGIN + CONTENT_WIDTH, topY + ROW_HEIGHT),
                fillPaint(COLOR_ALT_ROW)
            )
        }
        canvas.drawLine(MARGIN, topY + ROW_HEIGHT, MARGIN + CONTENT_WIDTH, topY + ROW_HEIGHT, strokePaint(COLOR_HAIRLINE, 0.5f))

        val textY = topY + 15.2f
        val bodyP = paint(COLOR_INK, 8f)
        val mutedP = paint(COLOR_MUTED, 7.8f)
        val typeP = paint(if (expense.isIncome) COLOR_EMERALD else COLOR_MUTED, 7.6f, bold = expense.isIncome)
        val amtP = paint(if (expense.isIncome) COLOR_EMERALD else COLOR_INK, 7.9f, bold = true, monospace = true).apply {
            textAlign = Paint.Align.RIGHT
        }

        var x = MARGIN
        canvas.drawText(ellipsize(DateUtils.formatShortDate(expense.date), mutedP, COL_DATE_W - 6f), x + 5f, textY, mutedP)
        x += COL_DATE_W

        canvas.drawText(if (expense.isIncome) "Income" else "Expense", x + 4f, textY, typeP)
        x += COL_TYPE_W

        val merchantText = if (showPocket) {
            "${expense.merchant} [${expense.folder.ifBlank { Expense.DEFAULT_FOLDER }}]"
        } else {
            expense.merchant
        }
        canvas.drawText(ellipsize(merchantText, bodyP, COL_MERCHANT_W - 8f), x + 5f, textY, bodyP)
        x += COL_MERCHANT_W

        canvas.drawText(ellipsize(expense.category, mutedP, COL_CATEGORY_W - 8f), x + 5f, textY, mutedP)
        x += COL_CATEGORY_W

        val formattedAmt = if (expense.isIncome) {
            "+ ${CurrencyUtils.formatAmount(expense.amount, expense.currency)}"
        } else {
            CurrencyUtils.formatAmount(expense.amount, expense.currency)
        }
        canvas.drawText(
            ellipsize(formattedAmt, amtP, COL_AMOUNT_W - 6f),
            x + COL_AMOUNT_W - 5f,
            textY,
            amtP
        )
        x += COL_AMOUNT_W

        val notesDisplay = expense.notes.replace("\n", " ").trim().ifBlank { "—" }
        canvas.drawText(ellipsize(notesDisplay, mutedP, COL_NOTES_W - 8f), x + 5f, textY, mutedP)
    }

    private fun drawReceiptAppendixSlot(
        canvas: Canvas,
        expense: Expense,
        receiptNumber: Int,
        topY: Float,
        height: Float
    ) {
        val frameRect = RectF(MARGIN, topY, MARGIN + CONTENT_WIDTH, topY + height)
        canvas.drawRoundRect(frameRect, 8f, 8f, fillPaint(Color.WHITE))
        canvas.drawRoundRect(frameRect, 8f, 8f, strokePaint(COLOR_HAIRLINE, 0.9f))

        // Caption header bar
        val captionH = 34f
        val captionRect = RectF(MARGIN, topY, MARGIN + CONTENT_WIDTH, topY + captionH)
        canvas.drawRoundRect(captionRect, 8f, 8f, fillPaint(COLOR_EMERALD_SOFT))
        // Square off bottom corners of caption header
        canvas.drawRect(RectF(MARGIN, topY + captionH - 8f, MARGIN + CONTENT_WIDTH, topY + captionH), fillPaint(COLOR_EMERALD_SOFT))
        canvas.drawLine(MARGIN, topY + captionH, MARGIN + CONTENT_WIDTH, topY + captionH, strokePaint(COLOR_HAIRLINE, 0.7f))

        val titleP = paint(COLOR_INK, 10f, bold = true)
        val subP = paint(COLOR_MUTED, 8.2f)
        val amtP = paint(if (expense.isIncome) COLOR_EMERALD else COLOR_INK, 10.5f, bold = true, monospace = true).apply {
            textAlign = Paint.Align.RIGHT
        }

        val amountStr = if (expense.isIncome) {
            "+ ${CurrencyUtils.formatAmount(expense.amount, expense.currency)}"
        } else {
            CurrencyUtils.formatAmount(expense.amount, expense.currency)
        }
        val amountW = amtP.measureText(amountStr) + 24f
        canvas.drawText(
            ellipsize("#$receiptNumber  •  ${expense.merchant}", titleP, CONTENT_WIDTH - amountW - 16f),
            MARGIN + 10f,
            topY + 15f,
            titleP
        )
        val typeTag = if (expense.isIncome) "Income" else "Expense"
        canvas.drawText(
            "${DateUtils.formatFullDate(expense.date)}  •  $typeTag  •  ${expense.category}",
            MARGIN + 10f,
            topY + 27.5f,
            subP
        )
        canvas.drawText(amountStr, MARGIN + CONTENT_WIDTH - 10f, topY + 21f, amtP)

        // Draw embedded receipt photo scaled neatly preserving aspect ratio
        val imgPad = 10f
        val imgLeft = MARGIN + imgPad
        val imgTop = topY + captionH + imgPad
        val imgMaxW = CONTENT_WIDTH - imgPad * 2
        val imgMaxH = height - captionH - imgPad * 2

        val bitmap = expense.receiptImagePath?.let { path ->
            ImageStorageUtils.decodeScaledBitmapFromFile(path, maxEdge = ImageStorageUtils.MAX_IMAGE_DIM)
        }

        if (bitmap != null && bitmap.width > 0 && bitmap.height > 0 && imgMaxW > 0f && imgMaxH > 0f) {
            val scale = min(imgMaxW / bitmap.width.toFloat(), imgMaxH / bitmap.height.toFloat())
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val drawLeft = imgLeft + (imgMaxW - drawW) / 2f
            val drawTop = imgTop + (imgMaxH - drawH) / 2f
            val src = Rect(0, 0, bitmap.width, bitmap.height)
            val dst = RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
            canvas.drawBitmap(bitmap, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            bitmap.recycle()
        } else {
            val placeholderP = paint(COLOR_MUTED, 9f).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(
                "Receipt image unavailable",
                MARGIN + CONTENT_WIDTH / 2f,
                imgTop + imgMaxH / 2f,
                placeholderP
            )
        }
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        pocketTitle: String,
        periodLabel: String
    ) {
        val leftP = paint(COLOR_MUTED, 7.5f)
        canvas.drawText("SnapLedger  •  $pocketTitle  •  $periodLabel", MARGIN, FOOTER_Y, leftP)
        val rightP = paint(COLOR_MUTED, 7.5f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Page $pageNumber", MARGIN + CONTENT_WIDTH, FOOTER_Y, rightP)
    }

    private fun categoryColorInt(category: ExpenseCategory): Int = when (category) {
        ExpenseCategory.FOOD_AND_DRINK -> 0xFFD97706.toInt()
        ExpenseCategory.TRANSPORT -> 0xFF2563EB.toInt()
        ExpenseCategory.SHOPPING -> 0xFF9333EA.toInt()
        ExpenseCategory.BILLS_AND_UTILITIES -> 0xFF0D9488.toInt()
        ExpenseCategory.TRANSFER -> 0xFF4F46E5.toInt()
        ExpenseCategory.OTHER -> 0xFF64748B.toInt()
        ExpenseCategory.SALARY -> 0xFF059669.toInt()
        ExpenseCategory.BUSINESS_AND_FREELANCE -> 0xFF047857.toInt()
        ExpenseCategory.INCOMING_TRANSFER -> 0xFF10B981.toInt()
        ExpenseCategory.BONUS_AND_GIFT -> 0xFF15803D.toInt()
        ExpenseCategory.OTHER_INCOME -> 0xFF0F766E.toInt()
    }

    private fun paint(
        color: Int,
        textSize: Float,
        bold: Boolean = false,
        monospace: Boolean = false
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.textSize = textSize
        this.typeface = when {
            monospace && bold -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            monospace -> Typeface.MONOSPACE
            bold -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            else -> Typeface.DEFAULT
        }
    }

    private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.style = Paint.Style.STROKE
        this.strokeWidth = width
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        val suffix = "…"
        val suffixW = paint.measureText(suffix)
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + suffixW > maxWidth) {
            end--
        }
        return if (end <= 0) suffix else text.substring(0, end) + suffix
    }
}
