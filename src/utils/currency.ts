export interface CurrencyOption {
  code: string;
  symbol: string;
  name: string;
  isWholeNumber?: boolean;
}

export const CURRENCY_OPTIONS: CurrencyOption[] = [
  {code: 'IDR', symbol: 'Rp', name: 'Indonesian Rupiah', isWholeNumber: true},
  {code: 'USD', symbol: '$', name: 'US Dollar'},
  {code: 'SGD', symbol: 'S$', name: 'Singapore Dollar'},
  {code: 'EUR', symbol: '€', name: 'Euro'},
  {code: 'JPY', symbol: '¥', name: 'Japanese Yen', isWholeNumber: true},
  {code: 'MYR', symbol: 'RM', name: 'Malaysian Ringgit'},
  {code: 'GBP', symbol: '£', name: 'British Pound'},
  {code: 'AUD', symbol: 'A$', name: 'Australian Dollar'},
  {code: 'CAD', symbol: 'C$', name: 'Canadian Dollar'},
  {code: 'KRW', symbol: '₩', name: 'South Korean Won', isWholeNumber: true},
  {code: 'CNY', symbol: '¥', name: 'Chinese Yuan'},
  {code: 'INR', symbol: '₹', name: 'Indian Rupee'},
  {code: 'THB', symbol: '฿', name: 'Thai Baht'},
  {code: 'PHP', symbol: '₱', name: 'Philippine Peso'},
  {code: 'VND', symbol: '₫', name: 'Vietnamese Dong', isWholeNumber: true},
  {code: 'BRL', symbol: 'R$', name: 'Brazilian Real'},
  {code: 'MXN', symbol: 'Mex$', name: 'Mexican Peso'},
  {code: 'CHF', symbol: 'CHF', name: 'Swiss Franc'},
  {code: 'AED', symbol: 'AED', name: 'UAE Dirham'},
  {code: 'SAR', symbol: 'SAR', name: 'Saudi Riyal'},
];

export const SUPPORTED_CURRENCIES: string[] = CURRENCY_OPTIONS.map((c) => c.code);

const OPTIONS_BY_CODE = new Map<string, CurrencyOption>(
  CURRENCY_OPTIONS.map((c) => [c.code, c]),
);

export function currencyOptionFor(currency?: string | null): CurrencyOption | undefined {
  return OPTIONS_BY_CODE.get((currency ?? '').trim().toUpperCase());
}

export function currencySymbol(currency?: string | null): string {
  const code = (currency ?? '').trim().toUpperCase() || 'IDR';
  return OPTIONS_BY_CODE.get(code)?.symbol ?? code;
}

export function isWholeNumberCurrency(currency?: string | null): boolean {
  const code = (currency ?? '').trim().toUpperCase();
  return OPTIONS_BY_CODE.get(code)?.isWholeNumber === true;
}

export function currencyDisplayLabel(opt: CurrencyOption): string {
  return `${opt.code} (${opt.symbol}) - ${opt.name}`;
}

export function parseAmount(raw: string): number | null {
  const cleaned = raw
    .trim()
    .replace(
      /(?:mex\$|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|rp|rm|s\$|a\$|c\$|r\$|\$|€|¥|£|₩|₹|฿|₱|₫)/gi,
      '',
    )
    .replace(/\s+/g, '')
    .replace(/[^0-9.,-]/g, '');

  if (!cleaned || cleaned === '-') return null;

  const lastDot = cleaned.lastIndexOf('.');
  const lastComma = cleaned.lastIndexOf(',');
  let normalized = cleaned;

  if (lastDot >= 0 && lastComma >= 0) {
    if (lastComma > lastDot) {
      normalized = cleaned.replace(/\./g, '').replace(',', '.');
    } else {
      normalized = cleaned.replace(/,/g, '');
    }
  } else if (lastDot >= 0) {
    const dotCount = (cleaned.match(/\./g) ?? []).length;
    const digitsAfter = cleaned.length - lastDot - 1;
    if (dotCount > 1 || digitsAfter === 3) {
      normalized = cleaned.replace(/\./g, '');
    }
  } else if (lastComma >= 0) {
    const commaCount = (cleaned.match(/,/g) ?? []).length;
    const digitsAfter = cleaned.length - lastComma - 1;
    if (commaCount > 1 || digitsAfter === 3) {
      normalized = cleaned.replace(/,/g, '');
    } else {
      normalized = cleaned.replace(',', '.');
    }
  }

  const num = Number(normalized);
  if (!Number.isFinite(num) || num < 0) return null;
  return num;
}

function formatWithSeparators(
  value: number,
  decimals: number,
  groupSep: string,
  decSep: string,
  trimZeroDecimals = false,
): string {
  const negative = value < 0;
  const absVal = Math.abs(value);
  const fixed = absVal.toFixed(decimals);
  let [intPart, fracPart] = fixed.split('.');
  intPart = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, groupSep);
  if (trimZeroDecimals && fracPart) {
    fracPart = fracPart.replace(/0+$/, '');
  }
  const result = fracPart ? `${intPart}${decSep}${fracPart}` : intPart;
  return negative ? `-${result}` : result;
}

export function formatAmount(amount: number, currency = 'IDR'): string {
  const code = (currency ?? '').trim().toUpperCase() || 'IDR';
  const safeAmt = Number.isFinite(amount) ? amount : 0;
  const isWhole = Math.abs(safeAmt - Math.trunc(safeAmt)) < 0.001;

  switch (code) {
    case 'IDR':
      return `Rp ${formatWithSeparators(safeAmt, isWhole ? 0 : 2, '.', ',', true)}`;
    case 'JPY':
      return `¥${formatWithSeparators(Math.round(safeAmt), 0, ',', '.')}`;
    case 'KRW':
      return `₩${formatWithSeparators(Math.round(safeAmt), 0, ',', '.')}`;
    case 'VND':
      return `₫${formatWithSeparators(Math.round(safeAmt), 0, '.', ',')}`;
    case 'USD':
      return `$${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'SGD':
      return `S$${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'EUR':
      return `€${formatWithSeparators(safeAmt, 2, '.', ',')}`;
    case 'MYR':
      return `RM ${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'GBP':
      return `£${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'AUD':
      return `A$${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'CAD':
      return `C$${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'CNY':
      return `¥${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'INR':
      return `₹${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'THB':
      return `฿${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'PHP':
      return `₱${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'BRL':
      return `R$ ${formatWithSeparators(safeAmt, 2, '.', ',')}`;
    case 'MXN':
      return `Mex$${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'CHF':
      return `CHF ${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'AED':
      return `AED ${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    case 'SAR':
      return `SAR ${formatWithSeparators(safeAmt, 2, ',', '.')}`;
    default:
      return `${code} ${formatWithSeparators(safeAmt, isWhole ? 0 : 2, ',', '.', true)}`;
  }
}

export function formatInputAmount(amount: number, currency: string): string {
  const code = (currency ?? '').trim().toUpperCase();
  const safeAmt = Number.isFinite(amount) ? amount : 0;
  const isWhole = Math.abs(safeAmt - Math.trunc(safeAmt)) < 0.001;
  if (isWholeNumberCurrency(code) || isWhole) {
    return String(Math.round(safeAmt));
  }
  return safeAmt.toFixed(2);
}
