import type {ExpenseCategoryId, ParsedReceipt} from '../types/models';
import {parseAmount} from '../utils/currency';
import {isValidIsoDate, todayIso as getTodayIso} from '../utils/date';

const escapeRegex = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

const MERCHANT_LABEL_REGEX =
  /^(?:(?:to|kepada|penerima|penerima\s+dana|nama\s+penerima|merchant(?:\s+name)?|nama\s+merchant(?:\s*\/\s*toko)?|nama\s+toko|recipient|beneficiary|dibayar\s+ke|bayar\s+ke|paid\s+to|pay\s+to|transfer\s+(?:to|ke)|kirim\s+ke|tujuan)(?:\s*[:\-–>]\s*(.*)|\s+(.*))?|toko(?:\s*[:\-–>]\s*(.*))?)$/i;

const STANDALONE_SENDER_OR_LABEL_REGEX =
  /^(?:from|dari|pengirim|sender|source|sumber|sumber\s+dana|to|kepada|penerima|recipient|beneficiary|merchant|toko|tujuan|notes?|catatan|memo)(?:\s*[:\-–>])?$/i;

const COMPETING_FIELD_BREAK_REGEX =
  /^(?:from|dari|pengirim|sender|nominal|total(?:\s+\w+)?|amount|transaction\s+amount|date|tanggal|waktu|time|fee|biaya|saldo|balance|ref(?:erence|erensi)?|no\.?)(?:\s*[:\-–].*)?$/i;

const NON_NAME_MERCHANT_LABEL_PREFIXES = [
  'merchant id',
  'merchant pan',
  'merchant city',
  'merchant criteria',
  'merchant code',
  'merchant category',
  'tujuan transaksi',
];

const GENERIC_HEADER_TOKENS = [
  'transfer result',
  'transaksi berhasil',
  'pembayaran berhasil',
  'payment successful',
  'transaction successful',
  'transaction details',
  'transaction detail',
  'transfer details',
  'transfer detail',
  'detail transaksi',
  'rincian transaksi',
  'detail pembayaran',
  'rincian pembayaran',
  'bukti transaksi',
  'e-receipt',
  'struk',
  'receipt',
  'invoice',
  'nota',
  'transaksi',
  'pembayaran',
  'berhasil',
  'sukses',
  'success',
  'paid',
  'approved',
  'completed',
  'selesai',
  'qris',
  'edc',
  'acquirer',
  'source of fund',
  'sumber dana',
  'transaction amount',
  'nominal',
  'grand total',
  'total bayar',
  'dana masuk',
  'transfer masuk',
  'uang masuk',
  'selamat datang',
  'welcome',
  'terima kasih',
  'thank you',
  'jl.',
  'jalan ',
  'telp',
  'tel:',
  'npwp',
  'no.',
  'ref',
  'nmid',
  'tanggal',
  'date',
  'waktu',
  'time',
];

const POSTAL_OR_CITY_LINE_REGEX = /(?:,\s*\d{5}\b|\b\d{5}\s*,\s*ID\b)/i;
const CURRENCY_ONLY_LINE_REGEX =
  /^(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])[\s\d.,]+$/i;

const PREFERRED_TOTAL_KEYWORDS = [
  'transaction amount',
  'grand total',
  'total bayar',
  'total tagihan',
  'total pembayaran',
  'total belanja',
  'total transaksi',
  'total payment',
  'total amount',
  'amount paid',
  'total due',
  'net total',
  'jumlah bayar',
  'jumlah transaksi',
  'nominal',
  'total',
  'bayar',
  'tagihan',
  'amount',
];

const IGNORED_AMOUNT_KEYWORDS = [
  'saldo',
  'balance',
  'tunai',
  'cash tendered',
  'uang diterima',
  'kembali',
  'kembalian',
  'change',
  'no.',
  'nomor',
  'ref',
  'referensi',
  'reference',
  'rrn',
  'stan',
  'trace',
  'approval',
  'auth',
  'tid',
  'mid',
  'nmid',
  'trx id',
  'transaction id',
  'id transaksi',
  'order id',
  'kode bayar',
  'virtual account',
  'no. rekening',
  'rekening',
  'card',
  'kartu',
  'telp',
  'phone',
  'hotline',
  'call center',
  'whatsapp',
  'fax',
  'npwp',
  'tax id',
  'kode pos',
  'postal',
  'zip',
  'poin',
  'point',
  'qty',
  'item',
  'disc',
  'diskon',
];

const CURRENCY_PREFIXED_AMOUNT_REGEX =
  /(?:(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar)\b|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])\.?\s*\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar)\s*\d{4,}(?:[.,]\d{1,2})?/gi;

const AMOUNT_REGEX =
  /(?:rp|idr|usd|sgd|eur|jpy|myr|gbp|aud|cad|krw|cny|inr|thb|php|vnd|brl|mxn|chf|aed|sar|s\$|a\$|c\$|r\$|mex\$|[$€£¥₩₹฿₱₫])?\.?\s*\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d{4,}(?:[.,]\d{1,2})?|\d+[.,]\d{2}/gi;

const STRIP_POSTAL_COMMA_COUNTRY_REGEX = /(?:,\s*\d{5}(?:\s*,\s*ID)?\b|\b\d{5}\s*,\s*ID\b)/gi;
const STRIP_CITY_POSTAL_REGEX =
  /\b(?:kode\s*pos|postal|zip|jakarta(?:\s+(?:selatan|utara|barat|timur|pusat))?|bogor|cibinong|depok|tangerang|bekasi|bandung|surabaya|semarang|medan|yogyakarta|jogja|denpasar|bali|makassar|palembang|malang|solo|surakarta|batam|pekanbaru|balikpapan|samarinda|banjarmasin|pontianak|manado|padang|lampung)\s*,?\s*\d{5}\b/gi;
const STRIP_PHONE_REGEX =
  /(?:\+?62|0)\s*[-.]?\s*\d{2,4}(?:[-.\s]+\d{3,4}){1,3}\b|\b0\d{8,12}\b/g;
const STRIP_BARE_LONG_REF_REGEX = /(?<![A-Za-z$€£¥₩₹฿₱₫]\s)\b\d{9,}\b/g;

const ISO_DATE_REGEX = /\b(20\d{2})\s*[-/.]\s*(0?[1-9]|1[0-2])\s*[-/.]\s*(0?[1-9]|[12]\d|3[01])\b/g;
const NUMERIC_DATE_REGEX = /\b(\d{1,2})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(20\d{2}|\d{2})\b/g;
const DATE_LABEL_LINE_REGEX = /\b(?:tanggal|tgl|date|waktu|time|trx\s*date|transaction\s*date)\b/i;
const INDONESIAN_DATE_CONTEXT_REGEX =
  /\b(?:rp|idr|qris|bca|mybca|m-bca|seabank|sea\s*bank|gopay|go-pay|ovo|dana|mandiri|livin|bri|brimo|bni|shopeepay|spay|jago|jenius|permata|bsi|cimb|indomaret|alfamart|alfamidi|tanggal|tgl|waktu|struk|nota|pembayaran|transaksi|penerima|pengirim|berhasil|kembalian|tunai|nominal)\b/i;

const PAYMENT_KEYWORDS: Array<[string, string]> = [
  ['seabank', 'SeaBank'],
  ['sea bank', 'SeaBank'],
  ['gopay', 'GoPay'],
  ['go-pay', 'GoPay'],
  ['shopeepay', 'ShopeePay'],
  ['spay', 'ShopeePay'],
  ['ovo', 'OVO'],
  ['dana', 'DANA'],
  ['linkaja', 'LinkAja'],
  ['bank jago', 'Jago'],
  ['jago', 'Jago'],
  ['m-bca', 'BCA'],
  ['mybca', 'BCA'],
  ['bca', 'BCA'],
  ['mandiri', 'Mandiri'],
  ['livin', 'Mandiri'],
  ['brimo', 'BRI'],
  ['bri', 'BRI'],
  ['bni', 'BNI'],
  ['jenius', 'Jenius'],
  ['permata', 'Permata'],
  ['cimb', 'CIMB'],
  ['bsi', 'BSI'],
  ['qris', 'QRIS'],
  ['apple pay', 'Apple Pay'],
  ['google pay', 'Google Pay'],
  ['paypal', 'PayPal'],
  ['tunai', 'Cash'],
  ['cash', 'Cash'],
];

const GENERIC_DANA_PHRASES_REGEX =
  /\b(dana\s+masuk|dana\s+keluar|terima\s+dana|menerima\s+dana|kirim\s+dana|transfer\s+dana|sumber\s+dana|dana\s+diterima)\b/g;

const INCOME_PHRASE_KEYWORDS = [
  'transfer masuk',
  'dana masuk',
  'uang masuk',
  'incoming transfer',
  'you received',
  'received from',
  'terima dana',
  'menerima dana',
  'slip gaji',
  'gaji bulanan',
  'salary credit',
  'credit received',
  'cashback received',
  'bonus diterima',
  'uang diterima dari',
  'bunga tabungan',
  'interest earned',
  'reimbursement',
  'pemasukan',
  'pendapatan',
  'dividen',
];

const INCOME_WORD_REGEX = /\b(gaji|salary|payroll|thr|honor)\b/;

const FOOD_KEYWORDS = [
  'kopi kenangan', 'janji jiwa', 'fore coffee', 'fore', 'chatime', 'mixue',
  'starbucks', 'mcdonald', 'mcd', 'kfc', 'burger king', 'wendy', 'hokben',
  'solaria', 'sushi tei', 'marugame', 'gacoan', 'richeese', 'pizza hut',
  'domino', 'j.co', 'breadtalk', 'mako', 'holland bakery', 'dunkin',
  'subway', 'chipotle', 'gofood', 'grabfood', 'shopeefood', 'kenangan',
  'ayam', 'bakso', 'mie', 'bakmi', 'indomie', 'nasi', 'kopi', 'coffee',
  'cafe', 'resto', 'restaurant', 'warung', 'kantin', 'kebuli', 'sate',
  'soto', 'martabak', 'roti', 'bakery', 'boba', 'tea', 'teh', 'food',
  'seafood', 'drink', 'makan', 'minum', 'kitchen', 'eatery', 'ramen',
  'sushi', 'pizza', 'burger', 'bistro', 'diner',
];

const SHOPPING_KEYWORDS = [
  'indomaret', 'alfamart', 'alfamidi', 'lawson', 'familymart', 'supermarket',
  'hypermart', 'transmart', 'superindo', 'super indo', 'ranch market',
  'farmers market', 'hero', 'lotte', 'tokopedia', 'shopee', 'lazada',
  'blibli', 'amazon', 'uniqlo', 'zara', 'h&m', 'decathlon', 'ikea',
  'ace hardware', 'ace', 'azko', 'mr diy', 'miniso', 'guardian',
  'watsons', 'watson', 'apotek', 'kimia farma', 'century', 'gramedia',
  'store', 'shop', 'mart', 'save', 'computer', 'elektronik', 'grocery',
  'groceries', 'fresh', 'pasar', 'mall', 'target', 'walmart', 'costco',
  '7-eleven',
];

const TRANSPORT_KEYWORDS = [
  'grab', 'gojek', 'goride', 'gocar', 'grabcar', 'grabbike', 'maxim',
  'indrive', 'bluebird', 'taxi', 'uber', 'bolt', 'lyft', 'spbu',
  'pertamina', 'shell', 'vivo', 'bensin', 'pertalite', 'pertamax',
  'solar', 'parkir', 'parking', 'e-toll', 'toll', 'tol', 'kai',
  'kereta', 'krl', 'mrt', 'lrt', 'transjakarta', 'whoosh', 'bus',
  'tiket.com', 'tiket', 'bengkel', 'ban', 'oli', 'traveloka',
  'garuda', 'airasia', 'lion air', 'citilink', 'batik air', 'fuel',
  'flight',
];

const BILLS_KEYWORDS = [
  'pln', 'listrik', 'token', 'pdam', 'air', 'wifi', 'indihome', 'biznet',
  'myrepublic', 'first media', 'telkom', 'telkomsel', 'xl', 'indosat',
  'tri', 'smartfren', 'pulsa', 'paket data', 'kuota', 'bpjs',
  'asuransi', 'cicilan', 'tagihan', 'internet', 'netflix', 'spotify',
  'youtube', 'apple', 'icloud', 'google', 'disney', 'bill', 'electric',
  'water', 'subscription', 'insurance',
];

const STRICT_BANK_TRANSFER_KEYWORDS = [
  'bi-fast', 'bifast', 'transfer ke', 'transfer to', 'rekening tujuan',
  'kirim uang', 'send money', 'remittance', 'flip', 'wise',
];

const WORD_BOUNDARY_CATEGORY_TOKENS = new Set([
  'mcd', 'kfc', 'mie', 'tea', 'teh', 'tol', 'toll', 'kai', 'krl', 'mrt',
  'lrt', 'bus', 'ban', 'oli', 'vivo', 'ace', 'azko', 'mart', 'shop',
  'save', 'pln', 'pdam', 'air', 'xl', 'tri', 'hero', 'fore',
]);

function isNavHeaderLine(trimmed: string): boolean {
  return (
    trimmed.startsWith('<') ||
    trimmed.startsWith('‹') ||
    trimmed.startsWith('←') ||
    trimmed.startsWith('<-')
  );
}

function isValidMerchantCandidate(line: string): boolean {
  const trimmed = line.trim();
  if (trimmed.length < 2 || trimmed.length > 56) return false;
  if (isNavHeaderLine(trimmed)) return false;
  if (STANDALONE_SENDER_OR_LABEL_REGEX.test(trimmed)) return false;
  const lower = trimmed.toLowerCase();
  if (NON_NAME_MERCHANT_LABEL_PREFIXES.some((p) => lower.startsWith(p))) return false;
  if (GENERIC_HEADER_TOKENS.some((t) => lower.includes(t))) return false;
  if (POSTAL_OR_CITY_LINE_REGEX.test(trimmed)) return false;
  if (CURRENCY_ONLY_LINE_REGEX.test(trimmed)) return false;
  if (MERCHANT_LABEL_REGEX.test(trimmed) && !trimmed.includes(':') && !trimmed.includes('-')) {
    return false;
  }
  const letters = trimmed.match(/[A-Za-zÀ-ÿ]/g) ?? [];
  return letters.length >= 2 && letters.length / trimmed.length >= 0.3;
}

function detectMerchant(lines: string[]): string {
  // Priority 1: Explicit recipient / merchant labels
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const lower = line.toLowerCase();
    if (NON_NAME_MERCHANT_LABEL_PREFIXES.some((p) => lower.startsWith(p))) continue;

    const match = line.match(MERCHANT_LABEL_REGEX);
    if (!match) continue;

    const inlineValue = (match[1] || match[2] || match[3] || '')
      .trim()
      .replace(/^[:\-–>\s]+/, '')
      .trim();
    if (inlineValue && isValidMerchantCandidate(inlineValue)) {
      return inlineValue.slice(0, 48);
    }

    for (let offset = 1; offset <= 2; offset++) {
      const next = (lines[i + offset] ?? '').replace(/^[:\-–>\s]+/, '').trim();
      if (!next) continue;
      if (isValidMerchantCandidate(next)) return next.slice(0, 48);
      if (COMPETING_FIELD_BREAK_REGEX.test(next)) break;
    }
  }

  // Priority 2: Top lines excluding generic receipt/transfer headers
  for (const line of lines.slice(0, 10)) {
    if (isValidMerchantCandidate(line)) return line.slice(0, 48);
  }

  const fallback = lines.find((line) => {
    const trimmed = line.trim();
    const lower = trimmed.toLowerCase();
    return (
      !isNavHeaderLine(trimmed) &&
      !STANDALONE_SENDER_OR_LABEL_REGEX.test(trimmed) &&
      !NON_NAME_MERCHANT_LABEL_PREFIXES.some((p) => lower.startsWith(p)) &&
      !GENERIC_HEADER_TOKENS.some((t) => lower.includes(t)) &&
      !POSTAL_OR_CITY_LINE_REGEX.test(trimmed) &&
      !CURRENCY_ONLY_LINE_REGEX.test(trimmed) &&
      /[A-Za-zÀ-ÿ]/.test(trimmed)
    );
  });
  return fallback ? fallback.slice(0, 48) : '';
}

function sanitizeLineForAmounts(line: string): string {
  return line
    .replace(STRIP_POSTAL_COMMA_COUNTRY_REGEX, ' ')
    .replace(STRIP_CITY_POSTAL_REGEX, ' ')
    .replace(STRIP_PHONE_REGEX, ' ')
    .replace(STRIP_BARE_LONG_REF_REGEX, ' ');
}

function extractCurrencyPrefixedAmounts(line: string): number[] {
  const sanitized = sanitizeLineForAmounts(line);
  const matches = sanitized.match(CURRENCY_PREFIXED_AMOUNT_REGEX) ?? [];
  const out: number[] = [];
  for (const raw of matches) {
    const parsed = parseAmount(raw.trim());
    if (parsed != null && parsed > 0 && parsed < 1_000_000_000) out.push(parsed);
  }
  return out;
}

function extractAmounts(line: string, currency: string): number[] {
  const sanitized = sanitizeLineForAmounts(line);
  const matches = sanitized.match(AMOUNT_REGEX) ?? [];
  const out: number[] = [];
  for (const rawMatch of matches) {
    const raw = rawMatch.trim();
    if (!/\d/.test(raw)) continue;
    const hasCurrency = /[A-Za-z$€£¥₩₹฿₱₫]/.test(raw);
    const parsed = parseAmount(hasCurrency ? raw : `${currency} ${raw}`);
    if (parsed != null && parsed > 0 && parsed < 1_000_000_000) out.push(parsed);
  }
  return out;
}

function detectTotalAmount(lines: string[], currency: string): number {
  let bestPreferred: number | null = null;
  let bestCurrencyPrefixed: number | null = null;
  let fallbackMax = 0;

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const lower = line.toLowerCase();
    const isIgnored = IGNORED_AMOUNT_KEYWORDS.some((k) => lower.includes(k));
    const hardIgnored =
      lower.includes('saldo') ||
      lower.includes('balance') ||
      lower.includes('kembali') ||
      lower.includes('change') ||
      lower.includes('rrn') ||
      lower.includes('ref') ||
      lower.includes('no.') ||
      lower.includes('telp') ||
      lower.includes('phone') ||
      lower.includes('tunai') ||
      lower.includes('npwp') ||
      lower.includes('rekening') ||
      lower.includes('nmid') ||
      lower.includes('stan') ||
      lower.includes('trx id') ||
      lower.includes('transaction id');

    if (hardIgnored) continue;

    const isPreferred =
      PREFERRED_TOTAL_KEYWORDS.some((k) => lower.includes(k)) &&
      !lower.includes('subtotal') &&
      !lower.includes('sub total');

    if (isPreferred) {
      const sameLinePrefixed = extractCurrencyPrefixedAmounts(line);
      const sameLineAmounts =
        sameLinePrefixed.length > 0 ? sameLinePrefixed : extractAmounts(line, currency);
      let chosen = sameLineAmounts.length > 0 ? sameLineAmounts[sameLineAmounts.length - 1] : null;
      if (chosen == null && lines[i + 1]) {
        const nextLine = lines[i + 1];
        const nextPrefixed = extractCurrencyPrefixedAmounts(nextLine);
        const nextAmounts = nextPrefixed.length > 0 ? nextPrefixed : extractAmounts(nextLine, currency);
        chosen = nextAmounts.length > 0 ? nextAmounts[nextAmounts.length - 1] : null;
      }
      if (chosen != null && chosen > 0) {
        if (bestPreferred == null || chosen >= bestPreferred) {
          bestPreferred = chosen;
        }
      }
    } else if (!isIgnored) {
      const prefixed = extractCurrencyPrefixedAmounts(line);
      for (const amt of prefixed) {
        if (amt > (bestCurrencyPrefixed ?? 0) && amt < 1_000_000_000) {
          bestCurrencyPrefixed = amt;
        }
      }
      const lineAmounts = extractAmounts(line, currency);
      for (const amt of lineAmounts) {
        if (
          currency === 'IDR' &&
          amt >= 1990 &&
          amt <= 2099 &&
          !lower.includes('rp') &&
          !lower.includes('idr')
        ) {
          continue;
        }
        if (amt > fallbackMax && amt < 1_000_000_000) {
          fallbackMax = amt;
        }
      }
    }
  }

  return bestPreferred ?? bestCurrencyPrefixed ?? fallbackMax;
}

function detectCurrency(fullLower: string): string {
  if (fullLower.includes('sgd') || fullLower.includes('s$')) return 'SGD';
  if (fullLower.includes('aud') || fullLower.includes('a$')) return 'AUD';
  if (fullLower.includes('cad') || fullLower.includes('c$')) return 'CAD';
  if (fullLower.includes('mxn') || fullLower.includes('mex$')) return 'MXN';
  if (fullLower.includes('brl') || fullLower.includes('r$')) return 'BRL';
  if (fullLower.includes('usd') || (fullLower.includes('$') && !fullLower.includes('rp'))) {
    return 'USD';
  }
  if (fullLower.includes('eur') || fullLower.includes('€')) return 'EUR';
  if (fullLower.includes('gbp') || fullLower.includes('£')) return 'GBP';
  if (fullLower.includes('myr') || /\brm\s*\d/.test(fullLower)) return 'MYR';
  if (fullLower.includes('cny') || fullLower.includes('rmb')) return 'CNY';
  if (fullLower.includes('jpy') || fullLower.includes('¥')) return 'JPY';
  if (fullLower.includes('krw') || fullLower.includes('₩')) return 'KRW';
  if (fullLower.includes('inr') || fullLower.includes('₹')) return 'INR';
  if (fullLower.includes('thb') || fullLower.includes('฿')) return 'THB';
  if (fullLower.includes('php') || fullLower.includes('₱')) return 'PHP';
  if (fullLower.includes('vnd') || fullLower.includes('₫')) return 'VND';
  if (/\bchf\b/.test(fullLower)) return 'CHF';
  if (/\baed\b/.test(fullLower)) return 'AED';
  if (/\bsar\b/.test(fullLower)) return 'SAR';
  return 'IDR';
}

function parseDateFromLine(line: string, preferDayFirst: boolean): string | null {
  for (const isoMatch of line.matchAll(ISO_DATE_REGEX)) {
    const candidate = `${isoMatch[1]}-${isoMatch[2].padStart(2, '0')}-${isoMatch[3].padStart(2, '0')}`;
    if (isValidIsoDate(candidate)) return candidate;
  }

  for (const m of line.matchAll(NUMERIC_DATE_REGEX)) {
    const p1 = Number.parseInt(m[1], 10);
    const p2 = Number.parseInt(m[2], 10);
    const rawYear = Number.parseInt(m[3], 10);
    const y = rawYear < 100 ? 2000 + rawYear : rawYear;
    if (y < 2000 || y > 2099) continue;
    if (p1 < 1 || p1 > 31 || p2 < 1 || p2 > 31) continue;

    let day: number;
    let month: number;
    if (p1 > 12 && p2 <= 12) {
      // Unambiguously DD/MM/YYYY
      day = p1;
      month = p2;
    } else if (p2 > 12 && p1 <= 12) {
      // Unambiguously MM/DD/YYYY (e.g. 08/20/2026)
      month = p1;
      day = p2;
    } else if (p1 <= 12 && p2 <= 12) {
      // Ambiguous: prioritize DD/MM/YYYY for Indonesian & international receipts
      if (preferDayFirst) {
        day = p1;
        month = p2;
      } else {
        day = p1;
        month = p2;
      }
    } else {
      continue;
    }

    const candidate = `${String(y).padStart(4, '0')}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
    if (isValidIsoDate(candidate)) return candidate;
  }

  return null;
}

function detectDate(lines: string[], fullLower: string, currency: string): string | null {
  const preferDayFirst =
    currency.toUpperCase() === 'IDR' || INDONESIAN_DATE_CONTEXT_REGEX.test(fullLower);

  // First pass: check explicit date/time labeled lines
  for (const line of lines) {
    if (!DATE_LABEL_LINE_REGEX.test(line)) continue;
    const found = parseDateFromLine(line, preferDayFirst);
    if (found) return found;
  }

  // Second pass: scan all lines in order
  for (const line of lines) {
    const found = parseDateFromLine(line, preferDayFirst);
    if (found) return found;
  }

  return null;
}

function detectPaymentMethod(fullLower: string): string {
  const cleanedForDana = fullLower.replace(GENERIC_DANA_PHRASES_REGEX, ' ');
  for (const [keyword, display] of PAYMENT_KEYWORDS) {
    const haystack = keyword === 'dana' ? cleanedForDana : fullLower;
    if (keyword.length <= 3) {
      if (new RegExp(`\\b${escapeRegex(keyword)}\\b`).test(haystack)) return display;
    } else if (haystack.includes(keyword)) {
      return display;
    }
  }
  return '';
}

function detectIsIncome(fullLower: string): boolean {
  if (INCOME_PHRASE_KEYWORDS.some((k) => fullLower.includes(k))) return true;
  return INCOME_WORD_REGEX.test(fullLower);
}

function detectIncomeCategory(merchantLower: string, fullLower: string): ExpenseCategoryId {
  const text = `${merchantLower} ${fullLower}`;
  if (['gaji', 'salary', 'payroll', 'upah', 'wage'].some((k) => text.includes(k))) return 'SALARY';
  if (
    ['invoice', 'freelance', 'client', 'klien', 'usaha', 'honor', 'fee', 'project', 'bisnis'].some(
      (k) => text.includes(k),
    )
  ) {
    return 'BUSINESS_AND_FREELANCE';
  }
  if (['bonus', 'thr', 'gift', 'hadiah', 'reward', 'cashback', 'award'].some((k) => text.includes(k))) {
    return 'BONUS_AND_GIFT';
  }
  if (
    ['transfer masuk', 'dana masuk', 'uang masuk', 'incoming', 'received from', 'terima dana'].some(
      (k) => text.includes(k),
    )
  ) {
    return 'INCOMING_TRANSFER';
  }
  return 'OTHER_INCOME';
}

function containsKeyword(text: string, keyword: string): boolean {
  if (keyword.length <= 3 || WORD_BOUNDARY_CATEGORY_TOKENS.has(keyword)) {
    return new RegExp(`\\b${escapeRegex(keyword)}\\b`).test(text);
  }
  return text.includes(keyword);
}

function detectCategory(merchantLower: string, fullLower: string): ExpenseCategoryId {
  const text = `${merchantLower} ${fullLower}`;
  const isQrisOrMerchantPayment = ['qris', 'acquirer', 'merchant'].some((k) =>
    containsKeyword(fullLower, k),
  );
  if (FOOD_KEYWORDS.some((k) => containsKeyword(text, k))) return 'FOOD_AND_DRINK';
  if (TRANSPORT_KEYWORDS.some((k) => containsKeyword(text, k))) return 'TRANSPORT';
  if (SHOPPING_KEYWORDS.some((k) => containsKeyword(text, k))) return 'SHOPPING';
  if (BILLS_KEYWORDS.some((k) => containsKeyword(text, k))) return 'BILLS_AND_UTILITIES';
  if (!isQrisOrMerchantPayment && STRICT_BANK_TRANSFER_KEYWORDS.some((k) => containsKeyword(text, k))) {
    return 'TRANSFER';
  }
  return 'OTHER';
}

export function parseRawReceiptText(
  rawText: string,
  todayIso: string = getTodayIso(),
): ParsedReceipt {
  const lines = rawText
    .split(/\r?\n/)
    .map((line) => line.trim().replace(/\s+/g, ' '))
    .filter(Boolean);

  if (lines.length === 0) {
    return {
      merchant: '',
      amount: 0,
      currency: 'IDR',
      date: todayIso,
      category: 'OTHER',
      notes: 'Offline OCR',
      paymentMethod: '',
      isIncome: false,
    };
  }

  const fullLower = lines.join('\n').toLowerCase();
  const currency = detectCurrency(fullLower);
  const date = detectDate(lines, fullLower, currency) ?? todayIso;
  const amount = detectTotalAmount(lines, currency);
  const merchant = detectMerchant(lines);
  const paymentMethod = detectPaymentMethod(fullLower);
  const isIncome = detectIsIncome(fullLower);
  const category = isIncome
    ? detectIncomeCategory(merchant.toLowerCase(), fullLower)
    : detectCategory(merchant.toLowerCase(), fullLower);

  const notes = paymentMethod ? `Offline OCR • ${paymentMethod}` : 'Offline OCR';

  return {
    merchant,
    amount,
    currency,
    date,
    category,
    notes,
    paymentMethod,
    isIncome,
  };
}

export async function scanReceiptOffline(
  imageBlob: Blob,
  todayIso: string = getTodayIso(),
): Promise<ParsedReceipt> {
  const {recognize} = await import('tesseract.js');
  const result = await recognize(imageBlob, 'eng');
  const text = result.data?.text ?? '';
  return parseRawReceiptText(text, todayIso);
}
