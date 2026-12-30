package com.example.util

import android.content.Context
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight, zero-dependency ECMA-376 OpenXML (.xlsx) workbook writer compatible with
 * Microsoft Excel, ONLYOFFICE, LibreOffice Calc, and Google Sheets.
 */
object XlsxExporter {
    const val XLSX_MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun writeWorkbookToFile(
        context: Context,
        expenses: List<Expense>,
        selectedFolder: String? = null,
        periodLabel: String? = null
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean up older temporary exports to keep cache lean
        dir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing.name.endsWith(".xlsx")) {
                existing.delete()
            }
        }
        val folderSlug = selectedFolder
            ?.lowercase(Locale.US)
            ?.replace(Regex("[^a-z0-9]+"), "_")
            ?.trim('_')
            ?.takeIf { it.isNotBlank() }
        val fileName = if (folderSlug != null) {
            "snapledger_${folderSlug}_${DateUtils.todayIso()}.xlsx"
        } else {
            "snapledger_${DateUtils.todayIso()}.xlsx"
        }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            writeWorkbook(expenses, out, selectedFolder = selectedFolder, periodLabel = periodLabel)
            out.flush()
        }
        return file
    }

    fun writeWorkbookToBytes(
        expenses: List<Expense>,
        selectedFolder: String? = null,
        periodLabel: String? = null
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        writeWorkbook(expenses, baos, selectedFolder = selectedFolder, periodLabel = periodLabel)
        return baos.toByteArray()
    }

    fun writeWorkbook(
        expenses: List<Expense>,
        outputStream: OutputStream,
        selectedFolder: String? = null,
        periodLabel: String? = null
    ) {
        val sorted = expenses.sortedWith(
            compareByDescending<Expense> { it.date }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )
        val includeFolderColumn = selectedFolder == null

        ZipOutputStream(outputStream).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml())
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zip, "xl/styles.xml", stylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", transactionsSheetXml(sorted, includeFolderColumn))
            writeEntry(zip, "xl/worksheets/sheet2.xml", summarySheetXml(sorted, selectedFolder, periodLabel))
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Transactions" sheetId="1" r:id="rId1"/>
    <sheet name="Monthly Summary" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    /**
     * Style indices:
     * 0: default
     * 1: emerald bold header (white text on #0F6A50)
     * 2: body text left
     * 3: body text wrapped left
     * 4: body text centered
     * 5: numeric IDR (#,##0) right
     * 6: numeric decimal (#,##0.00) right
     * 7: total label (bold #0A4D3A on #E6F4EE)
     * 8: total numeric IDR (#,##0, bold #0A4D3A on #E6F4EE)
     * 9: percentage (0.0%) right
     * 10: title (bold 14pt #0A4D3A)
     * 11: total integer count (#,##0 centered bold #0A4D3A on #E6F4EE)
     * 12: integer count (#,##0 centered)
     * 13: total percentage (0.0% bold #0A4D3A on #E6F4EE)
     * 14: income type badge (green #059669 bold centered)
     * 15: income numeric IDR (#,##0 green #059669 right)
     * 16: income numeric decimal (#,##0.00 green #059669 right)
     * 17: total net negative IDR (#,##0 bold #B9382C on #E6F4EE right)
     */
    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="3">
    <numFmt numFmtId="164" formatCode="#,##0"/>
    <numFmt numFmtId="165" formatCode="#,##0.00"/>
    <numFmt numFmtId="166" formatCode="0.0%"/>
  </numFmts>
  <fonts count="6">
    <font><sz val="11"/><color rgb="FF141C18"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0A4D3A"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FF0A4D3A"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF059669"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFB9382C"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F6A50"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F4EE"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="3">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><left/><right/><top/><bottom style="thin"><color rgb="FFD5DDD8"/></bottom><diagonal/></border>
    <border><left/><right/><top style="thin"><color rgb="FF0F6A50"/></top><bottom style="double"><color rgb="FF0F6A50"/></bottom><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="18">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="166" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="166" fontId="2" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="4" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="4" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="165" fontId="4" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
    <xf numFmtId="164" fontId="5" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center"/>
    </xf>
  </cellXfs>
</styleSheet>"""

    private fun transactionsSheetXml(expenses: List<Expense>, includeFolderColumn: Boolean): String {
        val headers = if (includeFolderColumn) {
            listOf("Date", "Folder", "Type", "Merchant", "Category", "Amount", "Notes", "Has Receipt")
        } else {
            listOf("Date", "Type", "Merchant", "Category", "Amount", "Notes", "Has Receipt")
        }
        val colWidths = IntArray(headers.size) { headers[it].length }

        val rowsSb = StringBuilder()
        rowsSb.append("""<row r="1" ht="24" customHeight="1">""")
        headers.forEachIndexed { idx, h ->
            rowsSb.append(inlineStringCell(colLetter(idx) + "1", h, styleIndex = 1))
        }
        rowsSb.append("</row>\n")

        expenses.forEachIndexed { i, e ->
            val r = i + 2
            val hasReceiptText = if (ImageStorageUtils.hasReadableFile(e.receiptImagePath)) "Yes" else "No"
            val curr = e.currency.trim().uppercase(Locale.US).ifBlank { "IDR" }
            val noteText = if (curr != "IDR" && e.notes.isNotBlank()) {
                "${e.notes} [$curr]"
            } else if (curr != "IDR") {
                "[$curr]"
            } else {
                e.notes
            }
            val folderName = e.folder.trim().ifBlank { Expense.DEFAULT_FOLDER }
            val typeLabel = if (e.isIncome) "Income" else "Expense"
            val typeStyle = if (e.isIncome) 14 else 4
            val isWhole = curr == "IDR" || curr == "JPY" || curr == "KRW" || curr == "VND" || abs(e.amount - e.amount.toLong()) < 0.001
            val amountStyle = when {
                e.isIncome && isWhole -> 15
                e.isIncome -> 16
                isWhole -> 5
                else -> 6
            }
            val formattedAmountLen = String.format(Locale.US, "%,.0f", e.amount).length + 3

            if (includeFolderColumn) {
                colWidths[0] = max(colWidths[0], e.date.length)
                colWidths[1] = max(colWidths[1], folderName.length)
                colWidths[2] = max(colWidths[2], typeLabel.length)
                colWidths[3] = max(colWidths[3], e.merchant.length)
                colWidths[4] = max(colWidths[4], e.category.length)
                colWidths[5] = max(colWidths[5], formattedAmountLen)
                colWidths[6] = max(colWidths[6], noteText.length)
                colWidths[7] = max(colWidths[7], hasReceiptText.length)

                rowsSb.append("""<row r="$r" ht="20">""")
                rowsSb.append(inlineStringCell("A$r", e.date, styleIndex = 4))
                rowsSb.append(inlineStringCell("B$r", folderName, styleIndex = 2))
                rowsSb.append(inlineStringCell("C$r", typeLabel, styleIndex = typeStyle))
                rowsSb.append(inlineStringCell("D$r", e.merchant, styleIndex = 2))
                rowsSb.append(inlineStringCell("E$r", e.category, styleIndex = 2))
                rowsSb.append(numberCell("F$r", e.amount, styleIndex = amountStyle))
                rowsSb.append(inlineStringCell("G$r", noteText, styleIndex = 3))
                rowsSb.append(inlineStringCell("H$r", hasReceiptText, styleIndex = 4))
                rowsSb.append("</row>\n")
            } else {
                colWidths[0] = max(colWidths[0], e.date.length)
                colWidths[1] = max(colWidths[1], typeLabel.length)
                colWidths[2] = max(colWidths[2], e.merchant.length)
                colWidths[3] = max(colWidths[3], e.category.length)
                colWidths[4] = max(colWidths[4], formattedAmountLen)
                colWidths[5] = max(colWidths[5], noteText.length)
                colWidths[6] = max(colWidths[6], hasReceiptText.length)

                rowsSb.append("""<row r="$r" ht="20">""")
                rowsSb.append(inlineStringCell("A$r", e.date, styleIndex = 4))
                rowsSb.append(inlineStringCell("B$r", typeLabel, styleIndex = typeStyle))
                rowsSb.append(inlineStringCell("C$r", e.merchant, styleIndex = 2))
                rowsSb.append(inlineStringCell("D$r", e.category, styleIndex = 2))
                rowsSb.append(numberCell("E$r", e.amount, styleIndex = amountStyle))
                rowsSb.append(inlineStringCell("F$r", noteText, styleIndex = 3))
                rowsSb.append(inlineStringCell("G$r", hasReceiptText, styleIndex = 4))
                rowsSb.append("</row>\n")
            }
        }

        var lastRowIdx = expenses.size + 1
        if (expenses.isNotEmpty()) {
            val totalIncome = expenses.filter { it.isIncome }.sumOf { it.amount }
            val totalExpense = expenses.filter { !it.isIncome }.sumOf { it.amount }
            val netTotal = totalIncome - totalExpense
            val netStyle = if (netTotal < 0.0) 17 else 8
            val typeCol = if (includeFolderColumn) "C" else "B"
            val amtCol = if (includeFolderColumn) "F" else "E"
            val dataEnd = expenses.size + 1

            val footerRows = listOf(
                Triple("Total Income", """SUMIF(${typeCol}2:${typeCol}$dataEnd,"Income",${amtCol}2:${amtCol}$dataEnd)""", totalIncome to 8),
                Triple("Total Expense", """SUMIF(${typeCol}2:${typeCol}$dataEnd,"Expense",${amtCol}2:${amtCol}$dataEnd)""", totalExpense to 8),
                Triple("Net Cashflow (Income - Expense)", "${amtCol}${expenses.size + 2}-${amtCol}${expenses.size + 3}", netTotal to netStyle)
            )
            footerRows.forEachIndexed { idx, (label, formula, valuePair) ->
                val r = expenses.size + 2 + idx
                lastRowIdx = r
                rowsSb.append("""<row r="$r" ht="22" customHeight="1">""")
                if (includeFolderColumn) {
                    rowsSb.append(inlineStringCell("A$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("B$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("C$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("D$r", label, styleIndex = 7))
                    rowsSb.append(inlineStringCell("E$r", "", styleIndex = 7))
                    rowsSb.append(formulaCell("F$r", formula, valuePair.first, styleIndex = valuePair.second))
                    rowsSb.append(inlineStringCell("G$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("H$r", "", styleIndex = 7))
                } else {
                    rowsSb.append(inlineStringCell("A$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("B$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("C$r", label, styleIndex = 7))
                    rowsSb.append(inlineStringCell("D$r", "", styleIndex = 7))
                    rowsSb.append(formulaCell("E$r", formula, valuePair.first, styleIndex = valuePair.second))
                    rowsSb.append(inlineStringCell("F$r", "", styleIndex = 7))
                    rowsSb.append(inlineStringCell("G$r", "", styleIndex = 7))
                }
                rowsSb.append("</row>\n")
            }
        }

        val lastColLetter = colLetter(headers.size - 1)
        val lastColRow = max(1, expenses.size + 1)
        val colsXml = buildColsXml(
            if (includeFolderColumn) {
                listOf(
                    clampWidth(colWidths[0], 12.0, 16.0),
                    clampWidth(colWidths[1], 14.0, 24.0),
                    clampWidth(colWidths[2], 10.0, 14.0),
                    clampWidth(colWidths[3], 18.0, 38.0),
                    clampWidth(colWidths[4], 18.0, 26.0),
                    clampWidth(colWidths[5], 14.0, 22.0),
                    clampWidth(colWidths[6], 20.0, 46.0),
                    clampWidth(colWidths[7], 13.0, 16.0)
                )
            } else {
                listOf(
                    clampWidth(colWidths[0], 12.0, 16.0),
                    clampWidth(colWidths[1], 10.0, 14.0),
                    clampWidth(colWidths[2], 18.0, 38.0),
                    clampWidth(colWidths[3], 18.0, 26.0),
                    clampWidth(colWidths[4], 14.0, 22.0),
                    clampWidth(colWidths[5], 20.0, 46.0),
                    clampWidth(colWidths[6], 13.0, 16.0)
                )
            }
        )

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <dimension ref="A1:$lastColLetter${max(lastRowIdx, 1)}"/>
  <sheetViews>
    <sheetView workbookViewId="0">
      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>
    </sheetView>
  </sheetViews>
  <sheetFormatPr defaultRowHeight="20"/>
  $colsXml
  <sheetData>
    $rowsSb
  </sheetData>
  <autoFilter ref="A1:$lastColLetter$lastColRow"/>
</worksheet>"""
    }

    private fun summarySheetXml(
        expenses: List<Expense>,
        selectedFolder: String?,
        periodLabelOverride: String?
    ): String {
        val hasIdr = expenses.any { it.currency.trim().uppercase(Locale.US).ifBlank { "IDR" } == "IDR" }
        val primaryCurrency = if (hasIdr) "IDR" else {
            expenses.firstOrNull()?.currency?.trim()?.uppercase(Locale.US).orEmpty().ifBlank { "IDR" }
        }
        val primaryAll = expenses.filter { it.currency.trim().uppercase(Locale.US).ifBlank { "IDR" } == primaryCurrency }
        val targetExpenseItems = primaryAll.filter { !it.isIncome }
        val targetIncomeItems = primaryAll.filter { it.isIncome }
        val totalExpense = targetExpenseItems.sumOf { it.amount }
        val totalIncome = targetIncomeItems.sumOf { it.amount }
        val netCashflow = totalIncome - totalExpense

        val periodLabel = periodLabelOverride?.takeIf { it.isNotBlank() }?.let { "Period: $it" }
            ?: if (expenses.isEmpty()) {
                "No transactions exported"
            } else {
                val minDate = expenses.minOf { it.date }
                val maxDate = expenses.maxOf { it.date }
                if (minDate == maxDate) "Period: $minDate" else "Period: $minDate to $maxDate"
            }
        val folderLabel = selectedFolder?.takeIf { it.isNotBlank() } ?: "All Folders"

        val rowsSb = StringBuilder()
        var rowNum = 1

        // Title
        rowsSb.append("""<row r="$rowNum" ht="26" customHeight="1">""")
        rowsSb.append(inlineStringCell("A$rowNum", "SnapLedger — Summary Report", styleIndex = 10))
        rowsSb.append("</row>\n")
        rowNum++

        rowsSb.append("""<row r="$rowNum" ht="18">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Folder: $folderLabel  •  $periodLabel ($primaryCurrency)", styleIndex = 0))
        rowsSb.append("</row>\n")
        rowNum += 2 // leave blank row 3

        // Cashflow Overview table (Income, Expense, Net)
        rowsSb.append("""<row r="$rowNum" ht="24" customHeight="1">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Cashflow Summary", styleIndex = 1))
        rowsSb.append(inlineStringCell("B$rowNum", "Transactions", styleIndex = 1))
        rowsSb.append(inlineStringCell("C$rowNum", "Amount ($primaryCurrency)", styleIndex = 1))
        rowsSb.append(inlineStringCell("D$rowNum", "Notes", styleIndex = 1))
        rowsSb.append("</row>\n")
        rowNum++

        val incomeRowNum = rowNum
        rowsSb.append("""<row r="$rowNum" ht="20">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Total Income", styleIndex = 2))
        rowsSb.append(numberCell("B$rowNum", targetIncomeItems.size.toDouble(), styleIndex = 12))
        rowsSb.append(numberCell("C$rowNum", totalIncome, styleIndex = 15))
        rowsSb.append(inlineStringCell("D$rowNum", "Inflows", styleIndex = 2))
        rowsSb.append("</row>\n")
        rowNum++

        val expenseRowNum = rowNum
        rowsSb.append("""<row r="$rowNum" ht="20">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Total Expense", styleIndex = 2))
        rowsSb.append(numberCell("B$rowNum", targetExpenseItems.size.toDouble(), styleIndex = 12))
        rowsSb.append(numberCell("C$rowNum", totalExpense, styleIndex = 5))
        rowsSb.append(inlineStringCell("D$rowNum", "Outflows", styleIndex = 2))
        rowsSb.append("</row>\n")
        rowNum++

        rowsSb.append("""<row r="$rowNum" ht="22" customHeight="1">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Net Cashflow", styleIndex = 7))
        rowsSb.append(formulaCell("B$rowNum", "B$incomeRowNum+B$expenseRowNum", primaryAll.size.toDouble(), styleIndex = 11))
        rowsSb.append(formulaCell("C$rowNum", "C$incomeRowNum-C$expenseRowNum", netCashflow, styleIndex = if (netCashflow < 0.0) 17 else 8))
        rowsSb.append(inlineStringCell("D$rowNum", "Income - Expense", styleIndex = 7))
        rowsSb.append("</row>\n")
        rowNum += 2

        // Category breakdown table header (Expenses only)
        rowsSb.append("""<row r="$rowNum" ht="24" customHeight="1">""")
        rowsSb.append(inlineStringCell("A$rowNum", "Expense Category", styleIndex = 1))
        rowsSb.append(inlineStringCell("B$rowNum", "Transactions", styleIndex = 1))
        rowsSb.append(inlineStringCell("C$rowNum", "Total ($primaryCurrency)", styleIndex = 1))
        rowsSb.append(inlineStringCell("D$rowNum", "Share", styleIndex = 1))
        rowsSb.append("</row>\n")
        val catHeaderRow = rowNum
        rowNum++

        val catFirstDataRow = rowNum
        val groupedByCategory = targetExpenseItems
            .groupBy { ExpenseCategory.fromLabel(it.category, isIncome = false).label }
        val categoryRows = ExpenseCategory.expenseEntries.map { cat ->
            val items = groupedByCategory[cat.label].orEmpty()
            Triple(cat.label, items.size, items.sumOf { it.amount })
        }.sortedByDescending { it.third }

        val catTotalRow = catFirstDataRow + categoryRows.size
        categoryRows.forEach { (label, count, sum) ->
            val pct = if (totalExpense > 0.0) sum / totalExpense else 0.0
            rowsSb.append("""<row r="$rowNum" ht="20">""")
            rowsSb.append(inlineStringCell("A$rowNum", label, styleIndex = 2))
            rowsSb.append(numberCell("B$rowNum", count.toDouble(), styleIndex = 12))
            rowsSb.append(numberCell("C$rowNum", sum, styleIndex = 5))
            rowsSb.append(
                formulaCell(
                    "D$rowNum",
                    "IF(C$catTotalRow>0,C$rowNum/C$catTotalRow,0)",
                    pct,
                    styleIndex = 9
                )
            )
            rowsSb.append("</row>\n")
            rowNum++
        }

        // Grand Total row for Expense Categories
        rowsSb.append("""<row r="$catTotalRow" ht="22" customHeight="1">""")
        rowsSb.append(inlineStringCell("A$catTotalRow", "Total Expenses", styleIndex = 7))
        rowsSb.append(
            formulaCell(
                "B$catTotalRow",
                "SUM(B$catFirstDataRow:B${catTotalRow - 1})",
                targetExpenseItems.size.toDouble(),
                styleIndex = 11
            )
        )
        rowsSb.append(
            formulaCell(
                "C$catTotalRow",
                "SUM(C$catFirstDataRow:C${catTotalRow - 1})",
                totalExpense,
                styleIndex = 8
            )
        )
        rowsSb.append(
            formulaCell(
                "D$catTotalRow",
                "SUM(D$catFirstDataRow:D${catTotalRow - 1})",
                if (totalExpense > 0.0) 1.0 else 0.0,
                styleIndex = 13
            )
        )
        rowsSb.append("</row>\n")
        rowNum = catTotalRow + 2

        // Month-by-Month Expense Totals section
        val byMonth = targetExpenseItems
            .groupBy { it.date.take(7) }
            .entries
            .sortedByDescending { it.key }

        if (byMonth.isNotEmpty()) {
            rowsSb.append("""<row r="$rowNum" ht="24" customHeight="1">""")
            rowsSb.append(inlineStringCell("A$rowNum", "Month (Expenses)", styleIndex = 1))
            rowsSb.append(inlineStringCell("B$rowNum", "Transactions", styleIndex = 1))
            rowsSb.append(inlineStringCell("C$rowNum", "Total ($primaryCurrency)", styleIndex = 1))
            rowsSb.append(inlineStringCell("D$rowNum", "Share", styleIndex = 1))
            rowsSb.append("</row>\n")
            rowNum++

            val monthFirstRow = rowNum
            val monthTotalRow = monthFirstRow + byMonth.size
            byMonth.forEach { (month, list) ->
                val sum = list.sumOf { it.amount }
                val pct = if (totalExpense > 0.0) sum / totalExpense else 0.0
                rowsSb.append("""<row r="$rowNum" ht="20">""")
                rowsSb.append(inlineStringCell("A$rowNum", DateUtils.formatMonthTitle(month), styleIndex = 2))
                rowsSb.append(numberCell("B$rowNum", list.size.toDouble(), styleIndex = 12))
                rowsSb.append(numberCell("C$rowNum", sum, styleIndex = 5))
                rowsSb.append(
                    formulaCell(
                        "D$rowNum",
                        "IF(C$monthTotalRow>0,C$rowNum/C$monthTotalRow,0)",
                        pct,
                        styleIndex = 9
                    )
                )
                rowsSb.append("</row>\n")
                rowNum++
            }

            rowsSb.append("""<row r="$monthTotalRow" ht="22" customHeight="1">""")
            rowsSb.append(inlineStringCell("A$monthTotalRow", "Total Expenses", styleIndex = 7))
            rowsSb.append(
                formulaCell(
                    "B$monthTotalRow",
                    "SUM(B$monthFirstRow:B${monthTotalRow - 1})",
                    targetExpenseItems.size.toDouble(),
                    styleIndex = 11
                )
            )
            rowsSb.append(
                formulaCell(
                    "C$monthTotalRow",
                    "SUM(C$monthFirstRow:C${monthTotalRow - 1})",
                    totalExpense,
                    styleIndex = 8
                )
            )
            rowsSb.append(
                formulaCell(
                    "D$monthTotalRow",
                    "SUM(D$monthFirstRow:D${monthTotalRow - 1})",
                    if (totalExpense > 0.0) 1.0 else 0.0,
                    styleIndex = 13
                )
            )
            rowsSb.append("</row>\n")
            rowNum = monthTotalRow + 2
        }

        // Optional footnote if other currencies were also exported
        val otherCurrencies = expenses
            .filter { it.currency.trim().uppercase(Locale.US).ifBlank { "IDR" } != primaryCurrency }
            .groupBy { it.currency.trim().uppercase(Locale.US) }
        if (otherCurrencies.isNotEmpty()) {
            val summary = otherCurrencies.entries.joinToString(" • ") { (code, items) ->
                val expSum = items.filter { !it.isIncome }.sumOf { it.amount }
                val incSum = items.filter { it.isIncome }.sumOf { it.amount }
                if (incSum > 0.0) {
                    "$code Exp ${CurrencyUtils.formatAmount(expSum, code)} / Inc +${CurrencyUtils.formatAmount(incSum, code)}"
                } else {
                    "${CurrencyUtils.formatAmount(expSum, code)} (${items.size} items)"
                }
            }
            rowsSb.append("""<row r="$rowNum" ht="20">""")
            rowsSb.append(inlineStringCell("A$rowNum", "Other currencies in Transactions sheet: $summary", styleIndex = 0))
            rowsSb.append("</row>\n")
            rowNum++
        }

        val colsXml = buildColsXml(listOf(26.0, 15.0, 22.0, 18.0))
        val lastRow = max(catHeaderRow, rowNum)

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <dimension ref="A1:D$lastRow"/>
  <sheetFormatPr defaultRowHeight="20"/>
  $colsXml
  <sheetData>
    $rowsSb
  </sheetData>
</worksheet>"""
    }

    private fun buildColsXml(widths: List<Double>): String {
        val sb = StringBuilder("<cols>")
        widths.forEachIndexed { idx, width ->
            val col = idx + 1
            sb.append(
                String.format(
                    Locale.US,
                    """<col min="%d" max="%d" width="%.1f" customWidth="1"/>""",
                    col,
                    col,
                    width
                )
            )
        }
        sb.append("</cols>")
        return sb.toString()
    }

    private fun clampWidth(maxChars: Int, minW: Double, maxW: Double): Double =
        min(maxW, max(minW, maxChars + 4.0))

    private fun colLetter(index: Int): String = ('A' + index).toString()

    private fun inlineStringCell(ref: String, value: String, styleIndex: Int): String {
        val escaped = escapeXml(value)
        val preserve = if (value.startsWith(" ") || value.endsWith(" ")) """ xml:space="preserve"""" else ""
        return """<c r="$ref" s="$styleIndex" t="inlineStr"><is><t$preserve>$escaped</t></is></c>"""
    }

    private fun numberCell(ref: String, value: Double, styleIndex: Int): String {
        val formatted = if (abs(value - value.toLong()) < 0.0001) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
        return """<c r="$ref" s="$styleIndex"><v>$formatted</v></c>"""
    }

    private fun formulaCell(ref: String, formula: String, cachedValue: Double, styleIndex: Int): String {
        val cached = if (abs(cachedValue - cachedValue.toLong()) < 0.0001) {
            cachedValue.toLong().toString()
        } else {
            String.format(Locale.US, "%.6f", cachedValue).trimEnd('0').trimEnd('.')
        }
        return """<c r="$ref" s="$styleIndex"><f>$formula</f><v>$cached</v></c>"""
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\n', '\r', '\t' -> sb.append(ch)
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }
}
