import * as XLSX from 'xlsx';
import {
  defaultCategoryForType,
  type ExpenseCategoryId,
  type HistoryImportResult,
  type HistoryImportRow,
} from '../types/models';
import {excelSerialToIso, isValidIsoDate} from '../utils/date';

const MAX_ROWS = 10_000;

type ColRole =
  | 'DATE'
  | 'MERCHANT'
  | 'NOTE'
  | 'AMOUNT'
  | 'DEBIT'
  | 'CREDIT'
  | 'TYPE'
  | 'CATEGORY'
  | 'CURRENCY'
  | 'WALLET'
  | 'FOLDER';

const HEADER_ALIASES: Record<ColRole, string[]> = {
  DATE: ['date', 'tanggal', 'tgl', 'transaction date', 'tx date', 'created at', 'waktu', 'day'],
  MERCHANT: ['merchant', 'title', 'payee', 'description', 'deskripsi', 'store', 'vendor', 'name'],
  NOTE: ['note', 'notes', 'catatan', 'memo', 'keterangan', 'remark', 'remarks'],
  AMOUNT: ['amount', 'nominal', 'jumlah', 'total', 'value', 'price', 'money', 'nilai'],
  DEBIT: ['debit', 'expense', 'outflow', 'pengeluaran', 'withdrawal'],
  CREDIT: ['credit', 'income', 'inflow', 'pemasukan', 'deposit'],
  TYPE: ['type', 'tipe', 'jenis', 'transaction type', 'cashflow', 'flow', 'kind'],
  CATEGORY: ['category', 'kategori', 'cat', 'group'],
  CURRENCY: ['currency', 'mata uang', 'curr', 'ccy'],
  WALLET: ['wallet', 'dompet', 'account', 'rekening', 'payment method', 'wallet name', 'payment', 'source', 'bank'],
  FOLDER: ['folder', 'pocket', 'kantong', 'ledger', 'book'],
};

function detectRole(headerCell: string): ColRole | null {
  const norm = headerCell.trim().toLowerCase().replace(/[_\-]+/g, ' ').replace(/\s+/g, ' ');
  if (!norm) return null;
  for (const [role, aliases] of Object.entries(HEADER_ALIASES) as Array<[ColRole, string[]]>) {
    if (aliases.includes(norm)) return role;
  }
  if (norm.includes('tanggal') || norm.startsWith('date')) return 'DATE';
  if (norm.includes('wallet') || norm.includes('dompet')) return 'WALLET';
  if (norm.includes('category') || norm.includes('kategori')) return 'CATEGORY';
  if (norm.includes('currency')) return 'CURRENCY';
  if (norm.includes('amount') || norm.includes('nominal')) return 'AMOUNT';
  if (norm.includes('merchant')) return 'MERCHANT';
  if (norm.includes('note') || norm.includes('catatan')) return 'NOTE';
  if (norm.includes('type') || norm.includes('tipe')) return 'TYPE';
  return null;
}

function findHeaderRow(grid: string[][]): {headerRowIndex: number; indices: Partial<Record<ColRole, number>>} | null {
  const limit = Math.min(grid.length, 15);
  let bestScore = 0;
  let best: {headerRowIndex: number; indices: Partial<Record<ColRole, number>>} | null = null;

  for (let rowIdx = 0; rowIdx < limit; rowIdx++) {
    const row = grid[rowIdx] ?? [];
    const found: Partial<Record<ColRole, number>> = {};
    for (let colIdx = 0; colIdx < row.length; colIdx++) {
      const role = detectRole(String(row[colIdx] ?? ''));
      if (role && found[role] == null) found[role] = colIdx;
    }
    const keysCount = Object.keys(found).length;
    const hasCore = found.AMOUNT != null || found.DEBIT != null || found.CREDIT != null;
    const score = keysCount * 10 + (hasCore ? 5 : 0) + (found.DATE != null ? 5 : 0);
    if (keysCount >= 2 && hasCore && score > bestScore) {
      bestScore = score;
      best = {headerRowIndex: rowIdx, indices: found};
    }
  }
  return best;
}

function isSummaryFooterLabel(lower: string): boolean {
  return [
    'total',
    'grand total',
    'total income',
    'total expense',
    'net cashflow',
    'subtotal',
  ].includes(lower);
}

function parseExplicitType(rawType: string): boolean | null {
  const norm = rawType.trim().toLowerCase();
  if (!norm) return null;
  if (['income', 'pemasukan', 'pendapatan', 'credit', 'in', 'inflow', '+', 'uang masuk'].includes(norm)) return true;
  if (['expense', 'pengeluaran', 'debit', 'out', 'outflow', '-', 'uang keluar'].includes(norm)) return false;
  if (norm.includes('income') || norm.includes('pemasukan')) return true;
  if (norm.includes('expense') || norm.includes('pengeluaran')) return false;
  return null;
}

const INCOME_CATEGORY_KEYWORDS = [
  'salary', 'gaji', 'payroll', 'wage', 'upah', 'business', 'freelance',
  'selling', 'profit', 'bonus', 'award', 'awards', 'thr', 'cashback',
  'interest', 'dividend', 'dividen', 'other income', 'income', 'pemasukan',
  'pendapatan', 'incoming transfer', 'transfer masuk', 'dana masuk',
  'repayment', 'refund', 'gift received', 'grants',
];

function looksLikeIncomeCategory(rawCategory: string): boolean {
  const norm = rawCategory.trim().toLowerCase();
  if (!norm) return false;
  return INCOME_CATEGORY_KEYWORDS.some((k) => norm.includes(k));
}

function mapCategory(rawCategory: string, isIncome: boolean): ExpenseCategoryId {
  const norm = rawCategory.trim().toLowerCase();
  if (!norm) return defaultCategoryForType(isIncome);
  if (isIncome) {
    if (['salary', 'gaji', 'payroll', 'wage', 'upah'].some((k) => norm.includes(k))) return 'SALARY';
    if (['business', 'freelance', 'selling', 'usaha', 'bisnis', 'profit', 'invoice'].some((k) => norm.includes(k))) return 'BUSINESS_AND_FREELANCE';
    if (['incoming', 'transfer masuk', 'dana masuk', 'repayment', 'refund', 'uang masuk'].some((k) => norm.includes(k))) return 'INCOMING_TRANSFER';
    if (['bonus', 'gift', 'hadiah', 'award', 'thr', 'cashback', 'grant'].some((k) => norm.includes(k))) return 'BONUS_AND_GIFT';
    return 'OTHER_INCOME';
  }
  if (['food', 'beverage', 'drink', 'restaurant', 'cafe', 'coffee', 'makan', 'minum', 'dining', 'meal', 'snack'].some((k) => norm.includes(k))) return 'FOOD_AND_DRINK';
  if (['transport', 'taxi', 'fuel', 'petrol', 'bensin', 'parking', 'parkir', 'ride', 'gojek', 'grab', 'mrt', 'train', 'flight', 'travel', 'car', 'bike'].some((k) => norm.includes(k))) return 'TRANSPORT';
  if (['shop', 'belanja', 'grocer', 'clothing', 'fashion', 'electronic', 'footwear', 'health', 'beauty', 'personal', 'household', 'home', 'supermarket'].some((k) => norm.includes(k))) return 'SHOPPING';
  if (['bill', 'util', 'tagihan', 'listrik', 'electric', 'water', 'pdam', 'internet', 'wifi', 'phone', 'pulsa', 'rent', 'rental', 'insurance', 'subscription', 'tv', 'television'].some((k) => norm.includes(k))) return 'BILLS_AND_UTILITIES';
  if (['transfer', 'outgoing', 'send money', 'debt', 'loan', 'cicilan', 'kredit'].some((k) => norm.includes(k))) return 'TRANSFER';
  return 'OTHER';
}

function normalizeCurrencyCode(raw: string, fallback: string): string {
  const cleaned = raw.trim().toUpperCase();
  if (/^[A-Z]{3}$/.test(cleaned)) return cleaned;
  switch (cleaned) {
    case 'RP':
    case 'RP.':
      return 'IDR';
    case '$':
      return 'USD';
    case 'S$':
      return 'SGD';
    case '€':
      return 'EUR';
    case '£':
      return 'GBP';
    case '¥':
      return 'JPY';
    case 'RM':
      return 'MYR';
    case '₩':
      return 'KRW';
    case '₹':
      return 'INR';
    case '฿':
      return 'THB';
    case '₱':
      return 'PHP';
    case '₫':
      return 'VND';
    default:
      return fallback;
  }
}

function normalizeNumberToken(raw: string): string {
  const lastComma = raw.lastIndexOf(',');
  const lastDot = raw.lastIndexOf('.');
  if (lastComma >= 0 && lastDot >= 0) {
    return lastComma > lastDot
      ? raw.replace(/\./g, '').replace(',', '.')
      : raw.replace(/,/g, '');
  }
  if (lastComma >= 0) {
    const after = raw.length - lastComma - 1;
    const count = (raw.match(/,/g) ?? []).length;
    return count > 1 || after === 3 ? raw.replace(/,/g, '') : raw.replace(',', '.');
  }
  if (lastDot >= 0) {
    const after = raw.length - lastDot - 1;
    const count = (raw.match(/\./g) ?? []).length;
    return count > 1 || after === 3 ? raw.replace(/\./g, '') : raw;
  }
  return raw;
}

function parseSignedAmount(raw: string): {absValue: number; isNegative: boolean; hasPlusSign: boolean} | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const hasParens = trimmed.startsWith('(') && trimmed.endsWith(')');
  const hasMinus = trimmed.includes('-') || trimmed.includes('\u2212') || hasParens;
  const hasPlus = !hasMinus && trimmed.includes('+');
  const cleaned = trimmed.replace(/\u2212/g, '').replace(/[^0-9.,]/g, '');
  if (!cleaned) return null;
  const num = Number(normalizeNumberToken(cleaned));
  if (!Number.isFinite(num)) return null;
  return {absValue: Math.abs(num), isNegative: hasMinus, hasPlusSign: hasPlus};
}

function parseFlexibleDate(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;

  const maybeSerial = Number(trimmed);
  if (Number.isFinite(maybeSerial) && maybeSerial >= 20000 && maybeSerial <= 80000) {
    return excelSerialToIso(maybeSerial);
  }

  const datePart = trimmed.split('T')[0].split(' ')[0].trim();
  if (isValidIsoDate(datePart)) return datePart;

  const ymd = datePart.match(/^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})$/);
  if (ymd) {
    const cand = `${ymd[1]}-${ymd[2].padStart(2, '0')}-${ymd[3].padStart(2, '0')}`;
    if (isValidIsoDate(cand)) return cand;
  }

  const dmy = datePart.match(/^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})$/);
  if (dmy) {
    const p1 = Number.parseInt(dmy[1], 10);
    const p2 = Number.parseInt(dmy[2], 10);
    const rawYear = Number.parseInt(dmy[3], 10);
    const year = rawYear < 100 ? 2000 + rawYear : rawYear;
    const [day, month] = p2 > 12 && p1 <= 12 ? [p2, p1] : [p1, p2];
    const cand = `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
    if (isValidIsoDate(cand)) return cand;
  }

  const parsed = Date.parse(trimmed);
  if (Number.isFinite(parsed)) {
    const dt = new Date(parsed);
    const cand = `${String(dt.getFullYear()).padStart(4, '0')}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`;
    if (isValidIsoDate(cand)) return cand;
  }
  return null;
}

function emptyResult(fileName: string, defaultCurrency: string, skippedRows = 0): HistoryImportResult {
  return {
    fileName,
    rows: [],
    skippedRows,
    minDate: '',
    maxDate: '',
    primaryCurrency: defaultCurrency,
    totalExpensePrimary: 0,
    totalIncomePrimary: 0,
    hasMixedCurrencies: false,
  };
}

export async function parseHistoryFile(
  file: File,
  defaultCurrency = 'IDR',
): Promise<HistoryImportResult> {
  const safeCurrency = defaultCurrency.trim().toUpperCase() || 'IDR';
  const buffer = await file.arrayBuffer();
  const workbook = XLSX.read(buffer, {type: 'array', raw: true});
  const firstSheetName = workbook.SheetNames[0];
  if (!firstSheetName) return emptyResult(file.name, safeCurrency);
  const sheet = workbook.Sheets[firstSheetName];
  const rawGrid = XLSX.utils.sheet_to_json<unknown[]>(sheet, {header: 1, defval: '', blankrows: false});
  const grid: string[][] = rawGrid.map((row) =>
    Array.isArray(row) ? row.map((cell) => (cell == null ? '' : String(cell))) : [],
  );

  const columnMap = findHeaderRow(grid);
  if (!columnMap) return emptyResult(file.name, safeCurrency);
  const {indices, headerRowIndex} = columnMap;
  const dataRows = grid.slice(headerRowIndex + 1, headerRowIndex + 1 + MAX_ROWS);

  interface RawCandidate {
    date: string;
    merchant: string;
    notes: string;
    amountAbs: number;
    currency: string;
    rawCategory: string;
    rawType: string;
    walletName: string;
    sourceFolder: string;
    isNegative: boolean;
    hasPlusSign: boolean;
    fromSeparateCredit: boolean;
    fromSeparateDebit: boolean;
  }

  const candidates: RawCandidate[] = [];
  let skipped = 0;

  for (const row of dataRows) {
    if (row.every((c) => !c.trim())) continue;
    const get = (role: ColRole) => (indices[role] != null ? (row[indices[role]!] ?? '').trim() : '');

    const rawDate = get('DATE');
    const rawMerchant = get('MERCHANT');
    const rawNote = get('NOTE');
    const rawCategory = get('CATEGORY');
    const rawType = get('TYPE');
    const rawCurrency = get('CURRENCY');
    const rawWallet = get('WALLET');
    const rawFolder = get('FOLDER');

    const firstNonBlank = (row.find((c) => c.trim()) ?? '').trim().toLowerCase();
    const parsedDate = parseFlexibleDate(rawDate);
    if (!parsedDate && isSummaryFooterLabel(firstNonBlank)) break;

    let amountAbs: number | null = null;
    let isNegative = false;
    let hasPlusSign = false;
    let fromCredit = false;
    let fromDebit = false;

    const rawAmountCell = get('AMOUNT');
    if (rawAmountCell) {
      const parsed = parseSignedAmount(rawAmountCell);
      if (parsed && parsed.absValue > 0) {
        amountAbs = parsed.absValue;
        isNegative = parsed.isNegative;
        hasPlusSign = parsed.hasPlusSign;
      }
    } else {
      const creditParsed = parseSignedAmount(get('CREDIT'));
      const debitParsed = parseSignedAmount(get('DEBIT'));
      if (creditParsed && creditParsed.absValue > 0) {
        amountAbs = creditParsed.absValue;
        fromCredit = true;
      } else if (debitParsed && debitParsed.absValue > 0) {
        amountAbs = debitParsed.absValue;
        fromDebit = true;
      }
    }

    if (amountAbs == null || !parsedDate) {
      skipped++;
      continue;
    }

    const currency = normalizeCurrencyCode(rawCurrency, safeCurrency);
    let merchant = 'Transaction';
    let notes = '';
    if (rawMerchant) {
      merchant = rawMerchant.slice(0, 80);
      notes = rawNote;
    } else if (rawNote) {
      merchant = rawNote.length <= 48 ? rawNote : rawNote.slice(0, 48).trim();
      notes = rawNote.length <= 48 ? '' : rawNote;
    } else if (rawCategory) {
      merchant = rawCategory.slice(0, 60);
    }

    candidates.push({
      date: parsedDate,
      merchant,
      notes,
      amountAbs,
      currency,
      rawCategory,
      rawType,
      walletName: rawWallet,
      sourceFolder: rawFolder,
      isNegative,
      hasPlusSign,
      fromSeparateCredit: fromCredit,
      fromSeparateDebit: fromDebit,
    });
  }

  if (candidates.length === 0) return emptyResult(file.name, safeCurrency, skipped);

  const hasAnyNegative = candidates.some((c) => c.isNegative);
  const hasAnyUnsignedPositive = candidates.some((c) => !c.isNegative && !c.fromSeparateDebit);
  const isDualSign = hasAnyNegative && hasAnyUnsignedPositive;

  const rows: HistoryImportRow[] = candidates.map((raw) => {
    const explicitType = parseExplicitType(raw.rawType);
    const catIncomeHint = looksLikeIncomeCategory(raw.rawCategory);
    const isIncome =
      explicitType != null
        ? explicitType
        : raw.fromSeparateCredit
          ? true
          : raw.fromSeparateDebit
            ? false
            : raw.isNegative
              ? false
              : raw.hasPlusSign
                ? true
                : isDualSign
                  ? true
                  : catIncomeHint;
    return {
      date: raw.date,
      merchant: raw.merchant,
      amount: raw.amountAbs,
      currency: raw.currency,
      categoryId: mapCategory(raw.rawCategory, isIncome),
      notes: raw.notes,
      isIncome,
      walletName: raw.walletName,
      sourceFolder: raw.sourceFolder,
    };
  });

  const counts = new Map<string, number>();
  for (const r of rows) counts.set(r.currency, (counts.get(r.currency) ?? 0) + 1);
  let primaryCurrency = safeCurrency;
  if (!counts.has(safeCurrency)) {
    let bestC = safeCurrency;
    let bestN = -1;
    for (const [c, n] of counts.entries()) {
      if (n > bestN) {
        bestN = n;
        bestC = c;
      }
    }
    primaryCurrency = bestC;
  }

  const dates = rows.map((r) => r.date).sort();
  return {
    fileName: file.name,
    rows,
    skippedRows: skipped,
    minDate: dates[0],
    maxDate: dates[dates.length - 1],
    primaryCurrency,
    totalExpensePrimary: rows
      .filter((r) => !r.isIncome && r.currency === primaryCurrency)
      .reduce((acc, r) => acc + r.amount, 0),
    totalIncomePrimary: rows
      .filter((r) => r.isIncome && r.currency === primaryCurrency)
      .reduce((acc, r) => acc + r.amount, 0),
    hasMixedCurrencies: counts.size > 1,
  };
}
