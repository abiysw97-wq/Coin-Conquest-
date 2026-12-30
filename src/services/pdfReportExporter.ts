import {jsPDF} from 'jspdf';
import {CATEGORY_BY_ID, type Expense} from '../types/models';
import {formatAmount} from '../utils/currency';
import {formatFullDate, formatShortDate, todayIso} from '../utils/date';
import {blobToDataUrl, getReceiptBlob} from '../utils/imageStorage';
import {computeReportSummary} from '../utils/summaryCalculator';

const PAGE_W = 595;
const PAGE_H = 842;
const MARGIN = 36;
const CONTENT_W = PAGE_W - MARGIN * 2;
const FOOTER_Y = PAGE_H - 22;
const BOTTOM_Y = PAGE_H - 42;

const COL_DATE_W = 60;
const COL_TYPE_W = 46;
const COL_MERCHANT_W = 128;
const COL_CAT_W = 84;
const COL_AMT_W = 92;
const COL_NOTES_W = CONTENT_W - COL_DATE_W - COL_TYPE_W - COL_MERCHANT_W - COL_CAT_W - COL_AMT_W;
const ROW_H = 22;
const HEADER_H = 21;

function hexToRgb(hex: string): [number, number, number] {
  const clean = hex.replace('#', '');
  const n = Number.parseInt(clean, 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function fitText(doc: jsPDF, text: string, maxW: number): string {
  if (!text || doc.getTextWidth(text) <= maxW) return text;
  let out = text;
  while (out.length > 1 && doc.getTextWidth(`${out}…`) > maxW) {
    out = out.slice(0, -1);
  }
  return `${out}…`;
}

function drawFooter(doc: jsPDF, pageNum: number, pocketTitle: string, periodLabel: string) {
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(7.5);
  doc.setTextColor(85, 98, 91);
  doc.text(`Coin Conquest  •  ${pocketTitle}  •  ${periodLabel}`, MARGIN, FOOTER_Y);
  doc.text(`Page ${pageNum}`, MARGIN + CONTENT_W, FOOTER_Y, {align: 'right'});
}

function drawContinuationHeader(
  doc: jsPDF,
  pocketTitle: string,
  periodLabel: string,
  sectionTitle: string,
): number {
  doc.setFillColor(15, 106, 80);
  doc.rect(MARGIN, MARGIN, CONTENT_W, 4, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(12);
  doc.setTextColor(20, 28, 24);
  doc.text(`${pocketTitle}  •  ${sectionTitle}`, MARGIN, MARGIN + 22);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(8.5);
  doc.setTextColor(85, 98, 91);
  doc.text(periodLabel, MARGIN + CONTENT_W, MARGIN + 22, {align: 'right'});
  doc.setDrawColor(217, 224, 220);
  doc.setLineWidth(0.8);
  doc.line(MARGIN, MARGIN + 29, MARGIN + CONTENT_W, MARGIN + 29);
  return MARGIN + 42;
}

function drawTableHeader(doc: jsPDF, topY: number): number {
  doc.setFillColor(15, 106, 80);
  doc.rect(MARGIN, topY, CONTENT_W, HEADER_H, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(7.5);
  doc.setTextColor(255, 255, 255);
  const ty = topY + 13.5;
  let x = MARGIN;
  doc.text('DATE', x + 5, ty);
  x += COL_DATE_W;
  doc.text('TYPE', x + 4, ty);
  x += COL_TYPE_W;
  doc.text('MERCHANT', x + 5, ty);
  x += COL_MERCHANT_W;
  doc.text('CATEGORY', x + 5, ty);
  x += COL_CAT_W;
  doc.text('AMOUNT', x + COL_AMT_W - 5, ty, {align: 'right'});
  x += COL_AMT_W;
  doc.text('NOTES', x + 5, ty);
  return topY + HEADER_H;
}

async function getImageDimensions(dataUrl: string): Promise<{w: number; h: number} | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => resolve({w: img.naturalWidth, h: img.naturalHeight});
    img.onerror = () => resolve(null);
    img.src = dataUrl;
  });
}

export async function exportExpensesToPdf(
  expenses: Expense[],
  pocketName: string | null,
  preferredCurrency: string | null,
  periodLabel: string,
): Promise<void> {
  const sorted = [...expenses].sort((a, b) => {
    if (a.date !== b.date) return b.date.localeCompare(a.date);
    return (b.id ?? 0) - (a.id ?? 0);
  });
  const summary = computeReportSummary(sorted, preferredCurrency);
  const receiptExpenses = sorted.filter((e) => Boolean(e.receiptImageId));
  const reportTitle = pocketName?.trim() || 'All Pockets';
  const generatedOn = formatFullDate(todayIso());

  const doc = new jsPDF({unit: 'pt', format: 'a4', orientation: 'portrait'});
  let pageNum = 1;

  // --- Emerald Banner ---
  doc.setFillColor(15, 106, 80);
  doc.roundedRect(MARGIN, MARGIN, CONTENT_W, 68, 10, 10, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(8.5);
  doc.setTextColor(220, 244, 234);
  doc.text('COIN CONQUEST  •  CASHFLOW & EXPENSE REPORT', MARGIN + 16, MARGIN + 20);
  doc.setFontSize(18);
  doc.setTextColor(255, 255, 255);
  doc.text(fitText(doc, reportTitle, CONTENT_W - 190), MARGIN + 16, MARGIN + 43);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9.2);
  doc.setTextColor(235, 248, 242);
  doc.text(
    `${periodLabel}  •  ${sorted.length} transaction(s)  •  ${receiptExpenses.length} photo(s)`,
    MARGIN + 16,
    MARGIN + 58,
  );
  doc.setFontSize(8.5);
  doc.text(`Generated ${generatedOn}`, MARGIN + CONTENT_W - 16, MARGIN + 20, {align: 'right'});
  doc.text(`Primary: ${summary.primaryCurrency}`, MARGIN + CONTENT_W - 16, MARGIN + 58, {
    align: 'right',
  });

  let y = MARGIN + 84;
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(10);
  doc.setTextColor(20, 28, 24);
  doc.text(`Summary (${summary.primaryCurrency})`, MARGIN, y + 9);
  y += 16;

  const pExp = summary.currencyTotals.find((c) => c.currency === summary.primaryCurrency);
  const pInc = summary.incomeTotals.find((c) => c.currency === summary.primaryCurrency);
  const expVal = pExp?.total ?? 0;
  const incVal = pInc?.total ?? 0;
  const netVal = incVal - expVal;
  const netSign = netVal > 0 ? '+ ' : netVal < 0 ? '- ' : '';

  const gap = 8;
  const cardW = (CONTENT_W - gap * 2) / 3;
  const cardH = 44;
  const cards: Array<{label: string; value: string; color: [number, number, number]; tint: boolean}> = [
    {
      label: `TOTAL EXPENSE (${pExp?.count ?? 0})`,
      value: formatAmount(expVal, summary.primaryCurrency),
      color: [20, 28, 24],
      tint: false,
    },
    {
      label: `TOTAL INCOME (${pInc?.count ?? 0})`,
      value: `+ ${formatAmount(incVal, summary.primaryCurrency)}`,
      color: [15, 106, 80],
      tint: true,
    },
    {
      label: 'NET CASHFLOW',
      value: `${netSign}${formatAmount(Math.abs(netVal), summary.primaryCurrency)}`,
      color: netVal > 0 ? [15, 106, 80] : netVal < 0 ? [185, 56, 44] : [20, 28, 24],
      tint: false,
    },
  ];
  cards.forEach((card, i) => {
    const left = MARGIN + i * (cardW + gap);
    if (card.tint) {
      doc.setFillColor(234, 245, 240);
      doc.setDrawColor(15, 106, 80);
    } else {
      doc.setFillColor(249, 251, 250);
      doc.setDrawColor(217, 224, 220);
    }
    doc.setLineWidth(0.8);
    doc.roundedRect(left, y, cardW, cardH, 7, 7, 'FD');
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(7.2);
    doc.setTextColor(card.tint ? 15 : 85, card.tint ? 106 : 98, card.tint ? 80 : 91);
    doc.text(card.label, left + 10, y + 14);
    doc.setFont('courier', 'bold');
    doc.setFontSize(10.8);
    doc.setTextColor(card.color[0], card.color[1], card.color[2]);
    doc.text(fitText(doc, card.value, cardW - 18), left + 10, y + 32);
  });
  y += cardH + 10;

  const otherParts: string[] = [];
  for (const c of summary.currencyTotals) {
    if (c.currency !== summary.primaryCurrency) {
      otherParts.push(`${c.currency} Exp: ${formatAmount(c.total, c.currency)}`);
    }
  }
  for (const c of summary.incomeTotals) {
    if (c.currency !== summary.primaryCurrency) {
      otherParts.push(`${c.currency} Inc: +${formatAmount(c.total, c.currency)}`);
    }
  }
  if (otherParts.length > 0) {
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(7.8);
    doc.setTextColor(85, 98, 91);
    doc.text(fitText(doc, `Other currencies: ${otherParts.join('  •  ')}`, CONTENT_W), MARGIN, y + 5);
    y += 16;
  }

  // Category Breakdown bar + 2-column legend
  if (summary.categoryRows.length > 0) {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10);
    doc.setTextColor(20, 28, 24);
    doc.text(`Category Breakdown (${summary.primaryCurrency})`, MARGIN, y + 8);
    y += 14;

    doc.setFillColor(246, 248, 247);
    doc.roundedRect(MARGIN, y, CONTENT_W, 8, 4, 4, 'F');
    let cursor = MARGIN;
    for (const row of summary.categoryRows) {
      const segW = Math.max(3, CONTENT_W * row.percentage);
      const endX = Math.min(cursor + segW, MARGIN + CONTENT_W);
      const [r, g, b] = hexToRgb(CATEGORY_BY_ID[row.categoryId].accentHex);
      doc.setFillColor(r, g, b);
      doc.rect(cursor, y, Math.max(0, endX - cursor), 8, 'F');
      cursor = endX;
    }
    y += 18;

    const colW = (CONTENT_W - 16) / 2;
    const rowsToShow = summary.categoryRows.slice(0, 6);
    rowsToShow.forEach((row, idx) => {
      const col = idx % 2;
      const line = Math.floor(idx / 2);
      const rx = MARGIN + col * (colW + 16);
      const ry = y + line * 14 + 6;
      const [r, g, b] = hexToRgb(CATEGORY_BY_ID[row.categoryId].accentHex);
      doc.setFillColor(r, g, b);
      doc.circle(rx + 4, ry - 2.5, 3, 'F');
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(8.2);
      doc.setTextColor(20, 28, 24);
      doc.text(
        `${CATEGORY_BY_ID[row.categoryId].label} (${Math.round(row.percentage * 100)}%)`,
        rx + 11,
        ry,
      );
      doc.setFont('courier', 'normal');
      doc.setTextColor(85, 98, 91);
      doc.text(formatAmount(row.total, summary.primaryCurrency), rx + colW, ry, {align: 'right'});
    });
    y += Math.ceil(rowsToShow.length / 2) * 14 + 14;
  }

  // Ledger Table
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(10);
  doc.setTextColor(20, 28, 24);
  doc.text(`Transaction Ledger (${sorted.length})`, MARGIN, y + 6);
  y += 13;
  y = drawTableHeader(doc, y);

  if (sorted.length === 0) {
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9.5);
    doc.setTextColor(85, 98, 91);
    doc.text('No transactions recorded for this period.', MARGIN + 10, y + 18);
    y += 28;
  } else {
    sorted.forEach((expense, idx) => {
      if (y + ROW_H > BOTTOM_Y) {
        drawFooter(doc, pageNum, reportTitle, periodLabel);
        doc.addPage();
        pageNum++;
        y = drawContinuationHeader(doc, reportTitle, periodLabel, 'Ledger Table (continued)');
        y = drawTableHeader(doc, y);
      }
      if (idx % 2 === 1) {
        doc.setFillColor(246, 248, 247);
        doc.rect(MARGIN, y, CONTENT_W, ROW_H, 'F');
      }
      doc.setDrawColor(217, 224, 220);
      doc.setLineWidth(0.5);
      doc.line(MARGIN, y + ROW_H, MARGIN + CONTENT_W, y + ROW_H);

      const ty = y + 14;
      let x = MARGIN;
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(7.6);
      doc.setTextColor(85, 98, 91);
      doc.text(fitText(doc, formatShortDate(expense.date), COL_DATE_W - 6), x + 5, ty);
      x += COL_DATE_W;

      doc.setFont('helvetica', expense.isIncome ? 'bold' : 'normal');
      doc.setTextColor(expense.isIncome ? 15 : 85, expense.isIncome ? 106 : 98, expense.isIncome ? 80 : 91);
      doc.text(expense.isIncome ? 'Income' : 'Expense', x + 4, ty);
      x += COL_TYPE_W;

      doc.setFont('helvetica', 'normal');
      doc.setTextColor(20, 28, 24);
      const merchantLabel = pocketName == null ? `${expense.merchant} [${expense.folder}]` : expense.merchant;
      doc.text(fitText(doc, merchantLabel, COL_MERCHANT_W - 8), x + 5, ty);
      x += COL_MERCHANT_W;

      doc.setTextColor(85, 98, 91);
      doc.text(fitText(doc, expense.category, COL_CAT_W - 8), x + 5, ty);
      x += COL_CAT_W;

      doc.setFont('courier', 'bold');
      doc.setTextColor(expense.isIncome ? 15 : 20, expense.isIncome ? 106 : 28, expense.isIncome ? 80 : 24);
      const amtStr = expense.isIncome
        ? `+ ${formatAmount(expense.amount, expense.currency)}`
        : formatAmount(expense.amount, expense.currency);
      doc.text(fitText(doc, amtStr, COL_AMT_W - 6), x + COL_AMT_W - 5, ty, {align: 'right'});
      x += COL_AMT_W;

      doc.setFont('helvetica', 'normal');
      doc.setTextColor(85, 98, 91);
      const notesClean = expense.notes.replace(/\s+/g, ' ').trim() || '—';
      doc.text(fitText(doc, notesClean, COL_NOTES_W - 8), x + 5, ty);
      y += ROW_H;
    });
  }
  drawFooter(doc, pageNum, reportTitle, periodLabel);

  // --- Appendix: Receipt Photos (2 per page) ---
  if (receiptExpenses.length > 0) {
    const totalPages = Math.ceil(receiptExpenses.length / 2);
    for (let p = 0; p < totalPages; p++) {
      doc.addPage();
      pageNum++;
      const topY = drawContinuationHeader(
        doc,
        reportTitle,
        periodLabel,
        `Receipt Photos (${p + 1} of ${totalPages})`,
      );
      const chunk = receiptExpenses.slice(p * 2, p * 2 + 2);
      const availH = BOTTOM_Y - topY - 6;
      const slotGap = 14;
      const slotH = chunk.length === 1 ? availH : (availH - slotGap) / 2;

      for (let slot = 0; slot < chunk.length; slot++) {
        const exp = chunk[slot];
        const receiptNum = p * 2 + slot + 1;
        const slotTop = topY + slot * (slotH + slotGap);

        doc.setFillColor(255, 255, 255);
        doc.setDrawColor(217, 224, 220);
        doc.setLineWidth(0.9);
        doc.roundedRect(MARGIN, slotTop, CONTENT_W, slotH, 8, 8, 'FD');

        const capH = 34;
        doc.setFillColor(234, 245, 240);
        doc.roundedRect(MARGIN, slotTop, CONTENT_W, capH, 8, 8, 'F');
        doc.rect(MARGIN, slotTop + capH - 8, CONTENT_W, 8, 'F');
        doc.line(MARGIN, slotTop + capH, MARGIN + CONTENT_W, slotTop + capH);

        const amtStr = exp.isIncome
          ? `+ ${formatAmount(exp.amount, exp.currency)}`
          : formatAmount(exp.amount, exp.currency);
        doc.setFont('courier', 'bold');
        doc.setFontSize(10.5);
        doc.setTextColor(exp.isIncome ? 15 : 20, exp.isIncome ? 106 : 28, exp.isIncome ? 80 : 24);
        const amtW = doc.getTextWidth(amtStr) + 20;
        doc.text(amtStr, MARGIN + CONTENT_W - 10, slotTop + 21, {align: 'right'});

        doc.setFont('helvetica', 'bold');
        doc.setFontSize(9.8);
        doc.setTextColor(20, 28, 24);
        doc.text(
          fitText(doc, `#${receiptNum}  •  ${exp.merchant}`, CONTENT_W - amtW - 20),
          MARGIN + 10,
          slotTop + 15,
        );
        doc.setFont('helvetica', 'normal');
        doc.setFontSize(8);
        doc.setTextColor(85, 98, 91);
        doc.text(
          `${formatFullDate(exp.date)}  •  ${exp.isIncome ? 'Income' : 'Expense'}  •  ${exp.category}`,
          MARGIN + 10,
          slotTop + 27.5,
        );

        const blob = await getReceiptBlob(exp.receiptImageId);
        if (blob) {
          try {
            const dataUrl = await blobToDataUrl(blob);
            const dims = await getImageDimensions(dataUrl);
            const pad = 10;
            const maxW = CONTENT_W - pad * 2;
            const maxH = slotH - capH - pad * 2;
            if (dims && dims.w > 0 && dims.h > 0) {
              const scale = Math.min(maxW / dims.w, maxH / dims.h);
              const drawW = dims.w * scale;
              const drawH = dims.h * scale;
              const drawX = MARGIN + pad + (maxW - drawW) / 2;
              const drawY = slotTop + capH + pad + (maxH - drawH) / 2;
              doc.addImage(dataUrl, 'JPEG', drawX, drawY, drawW, drawH);
            }
          } catch {
            doc.setFontSize(9);
            doc.setTextColor(85, 98, 91);
            doc.text('Receipt image unavailable', MARGIN + CONTENT_W / 2, slotTop + capH + (slotH - capH) / 2, {
              align: 'center',
            });
          }
        }
      }
      drawFooter(doc, pageNum, reportTitle, periodLabel);
    }
  }

  const safePocket = reportTitle.replace(/[^A-Za-z0-9]+/g, '_').replace(/^_|_$/g, '') || 'Pocket';
  const safePeriod = periodLabel.replace(/[^A-Za-z0-9]+/g, '_').replace(/^_|_$/g, '') || 'Report';
  doc.save(`CoinConquest_${safePocket}_${safePeriod}.pdf`);
}
