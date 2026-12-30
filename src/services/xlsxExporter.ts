import * as XLSX from 'xlsx';
import {
  CATEGORY_BY_ID,
  OUTGOING_CATEGORIES,
  categoryFromLabel,
  type Expense,
} from '../types/models';
import {formatAmount} from '../utils/currency';
import {formatMonthTitle, todayIso} from '../utils/date';

export function exportExpensesToXlsx(
  expenses: Expense[],
  selectedPocket: string | null,
  periodLabel?: string,
): void {
  const sorted = [...expenses].sort((a, b) => {
    if (a.date !== b.date) return b.date.localeCompare(a.date);
    if (a.createdAt !== b.createdAt) return b.createdAt - a.createdAt;
    return (b.id ?? 0) - (a.id ?? 0);
  });

  const includePocketCol = selectedPocket == null;
  const wb = XLSX.utils.book_new();

  // --- Sheet 1: Transactions ---
  const headers = includePocketCol
    ? ['Date', 'Pocket', 'Type', 'Merchant', 'Category', 'Amount', 'Notes', 'Has Receipt']
    : ['Date', 'Type', 'Merchant', 'Category', 'Amount', 'Notes', 'Has Receipt'];

  const txRows: Array<Array<string | number | {f: string; v: number}>> = [headers];
  for (const e of sorted) {
    const curr = (e.currency || 'IDR').trim().toUpperCase();
    const noteText =
      curr !== 'IDR' && e.notes.trim()
        ? `${e.notes.trim()} [${curr}]`
        : curr !== 'IDR'
          ? `[${curr}]`
          : e.notes;
    const typeLabel = e.isIncome ? 'Income' : 'Expense';
    const hasReceipt = e.receiptImageId ? 'Yes' : 'No';
    if (includePocketCol) {
      txRows.push([e.date, e.folder, typeLabel, e.merchant, e.category, e.amount, noteText, hasReceipt]);
    } else {
      txRows.push([e.date, typeLabel, e.merchant, e.category, e.amount, noteText, hasReceipt]);
    }
  }

  if (sorted.length > 0) {
    const dataEnd = sorted.length + 1;
    const totalIncome = sorted.filter((e) => e.isIncome).reduce((s, e) => s + e.amount, 0);
    const totalExpense = sorted.filter((e) => !e.isIncome).reduce((s, e) => s + e.amount, 0);
    const net = totalIncome - totalExpense;
    const typeCol = includePocketCol ? 'C' : 'B';
    const amtCol = includePocketCol ? 'F' : 'E';

    if (includePocketCol) {
      txRows.push([
        '', '', '', 'Total Income', '',
        {f: `SUMIF(${typeCol}2:${typeCol}${dataEnd},"Income",${amtCol}2:${amtCol}${dataEnd})`, v: totalIncome},
        '', '',
      ]);
      txRows.push([
        '', '', '', 'Total Expense', '',
        {f: `SUMIF(${typeCol}2:${typeCol}${dataEnd},"Expense",${amtCol}2:${amtCol}${dataEnd})`, v: totalExpense},
        '', '',
      ]);
      txRows.push([
        '', '', '', 'Net Cashflow (Income - Expense)', '',
        {f: `${amtCol}${dataEnd + 1}-${amtCol}${dataEnd + 2}`, v: net},
        '', '',
      ]);
    } else {
      txRows.push([
        '', '', 'Total Income', '',
        {f: `SUMIF(${typeCol}2:${typeCol}${dataEnd},"Income",${amtCol}2:${amtCol}${dataEnd})`, v: totalIncome},
        '', '',
      ]);
      txRows.push([
        '', '', 'Total Expense', '',
        {f: `SUMIF(${typeCol}2:${typeCol}${dataEnd},"Expense",${amtCol}2:${amtCol}${dataEnd})`, v: totalExpense},
        '', '',
      ]);
      txRows.push([
        '', '', 'Net Cashflow (Income - Expense)', '',
        {f: `${amtCol}${dataEnd + 1}-${amtCol}${dataEnd + 2}`, v: net},
        '', '',
      ]);
    }
  }

  const wsTx = XLSX.utils.aoa_to_sheet(txRows);
  wsTx['!cols'] = includePocketCol
    ? [{wch: 13}, {wch: 16}, {wch: 10}, {wch: 28}, {wch: 20}, {wch: 16}, {wch: 30}, {wch: 12}]
    : [{wch: 13}, {wch: 10}, {wch: 28}, {wch: 20}, {wch: 16}, {wch: 30}, {wch: 12}];
  XLSX.utils.book_append_sheet(wb, wsTx, 'Transactions');

  // --- Sheet 2: Monthly Summary ---
  const hasIdr = sorted.some((e) => (e.currency || 'IDR').toUpperCase() === 'IDR');
  const primaryCurrency = hasIdr
    ? 'IDR'
    : (sorted[0]?.currency || 'IDR').toUpperCase();

  const primaryAll = sorted.filter((e) => (e.currency || 'IDR').toUpperCase() === primaryCurrency);
  const primaryExp = primaryAll.filter((e) => !e.isIncome);
  const primaryInc = primaryAll.filter((e) => e.isIncome);
  const totalExp = primaryExp.reduce((s, e) => s + e.amount, 0);
  const totalInc = primaryInc.reduce((s, e) => s + e.amount, 0);
  const netCash = totalInc - totalExp;

  const periodText = periodLabel?.trim()
    ? `Period: ${periodLabel.trim()}`
    : sorted.length === 0
      ? 'No transactions exported'
      : (() => {
          const minD = sorted[sorted.length - 1].date;
          const maxD = sorted[0].date;
          return minD === maxD ? `Period: ${minD}` : `Period: ${minD} to ${maxD}`;
        })();
  const pocketLabel = selectedPocket?.trim() || 'All Pockets';

  const summaryRows: Array<Array<string | number | {f: string; v: number}>> = [
    ['Coin Conquest — Summary Report'],
    [`Pocket: ${pocketLabel}  •  ${periodText} (${primaryCurrency})`],
    [],
    ['Cashflow Summary', 'Transactions', `Amount (${primaryCurrency})`, 'Notes'],
    ['Total Income', primaryInc.length, totalInc, 'Inflows'],
    ['Total Expense', primaryExp.length, totalExp, 'Outflows'],
    [
      'Net Cashflow',
      {f: 'B5+B6', v: primaryAll.length},
      {f: 'C5-C6', v: netCash},
      'Income - Expense',
    ],
    [],
    ['Expense Category', 'Transactions', `Total (${primaryCurrency})`, 'Share'],
  ];

  const catStartRow = summaryRows.length + 1;
  const catStats = OUTGOING_CATEGORIES.map((cat) => {
    const items = primaryExp.filter((e) => categoryFromLabel(e.category, false) === cat.id);
    return {label: CATEGORY_BY_ID[cat.id].label, count: items.length, sum: items.reduce((s, e) => s + e.amount, 0)};
  }).sort((a, b) => b.sum - a.sum);
  const catTotalRow = catStartRow + catStats.length;

  catStats.forEach((stat, idx) => {
    const rowNum = catStartRow + idx;
    const share = totalExp > 0 ? stat.sum / totalExp : 0;
    summaryRows.push([
      stat.label,
      stat.count,
      stat.sum,
      {f: `IF(C${catTotalRow}>0,C${rowNum}/C${catTotalRow},0)`, v: Number(share.toFixed(4))},
    ]);
  });
  summaryRows.push([
    'Total Expenses',
    {f: `SUM(B${catStartRow}:B${catTotalRow - 1})`, v: primaryExp.length},
    {f: `SUM(C${catStartRow}:C${catTotalRow - 1})`, v: totalExp},
    {f: `SUM(D${catStartRow}:D${catTotalRow - 1})`, v: totalExp > 0 ? 1 : 0},
  ]);

  const byMonth = new Map<string, Expense[]>();
  for (const e of primaryExp) {
    const m = e.date.slice(0, 7);
    const arr = byMonth.get(m) ?? [];
    arr.push(e);
    byMonth.set(m, arr);
  }
  const monthEntries = Array.from(byMonth.entries()).sort((a, b) => b[0].localeCompare(a[0]));
  if (monthEntries.length > 0) {
    summaryRows.push([]);
    summaryRows.push(['Month (Expenses)', 'Transactions', `Total (${primaryCurrency})`, 'Share']);
    const mStart = summaryRows.length + 1;
    const mTotal = mStart + monthEntries.length;
    monthEntries.forEach(([month, list], idx) => {
      const rowNum = mStart + idx;
      const sum = list.reduce((s, e) => s + e.amount, 0);
      const share = totalExp > 0 ? sum / totalExp : 0;
      summaryRows.push([
        formatMonthTitle(month),
        list.length,
        sum,
        {f: `IF(C${mTotal}>0,C${rowNum}/C${mTotal},0)`, v: Number(share.toFixed(4))},
      ]);
    });
    summaryRows.push([
      'Total Expenses',
      {f: `SUM(B${mStart}:B${mTotal - 1})`, v: primaryExp.length},
      {f: `SUM(C${mStart}:C${mTotal - 1})`, v: totalExp},
      {f: `SUM(D${mStart}:D${mTotal - 1})`, v: totalExp > 0 ? 1 : 0},
    ]);
  }

  const otherCurrMap = new Map<string, Expense[]>();
  for (const e of sorted) {
    const c = (e.currency || 'IDR').toUpperCase();
    if (c === primaryCurrency) continue;
    const arr = otherCurrMap.get(c) ?? [];
    arr.push(e);
    otherCurrMap.set(c, arr);
  }
  if (otherCurrMap.size > 0) {
    const summaryText = Array.from(otherCurrMap.entries())
      .map(([code, items]) => {
        const expSum = items.filter((e) => !e.isIncome).reduce((s, e) => s + e.amount, 0);
        const incSum = items.filter((e) => e.isIncome).reduce((s, e) => s + e.amount, 0);
        return incSum > 0
          ? `${code} Exp ${formatAmount(expSum, code)} / Inc +${formatAmount(incSum, code)}`
          : `${formatAmount(expSum, code)} (${items.length} items)`;
      })
      .join(' • ');
    summaryRows.push([]);
    summaryRows.push([`Other currencies in Transactions sheet: ${summaryText}`]);
  }

  const wsSummary = XLSX.utils.aoa_to_sheet(summaryRows);
  wsSummary['!cols'] = [{wch: 28}, {wch: 15}, {wch: 22}, {wch: 18}];
  XLSX.utils.book_append_sheet(wb, wsSummary, 'Monthly Summary');

  const slug = selectedPocket
    ? selectedPocket.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '')
    : '';
  const filename = slug
    ? `coin_conquest_${slug}_${todayIso()}.xlsx`
    : `coin_conquest_${todayIso()}.xlsx`;

  XLSX.writeFile(wb, filename);
}
