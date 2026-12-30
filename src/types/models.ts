export type ExpenseCategoryId =
  | 'FOOD_AND_DRINK'
  | 'TRANSPORT'
  | 'SHOPPING'
  | 'BILLS_AND_UTILITIES'
  | 'TRANSFER'
  | 'OTHER'
  | 'SALARY'
  | 'BUSINESS_AND_FREELANCE'
  | 'INCOMING_TRANSFER'
  | 'BONUS_AND_GIFT'
  | 'OTHER_INCOME';

export interface CategoryMeta {
  id: ExpenseCategoryId;
  label: string;
  accentHex: string;
  containerHexLight: string;
  containerHexDark: string;
  isIncome: boolean;
}

export const EXPENSE_CATEGORIES: CategoryMeta[] = [
  {
    id: 'FOOD_AND_DRINK',
    label: 'Food & Drink',
    accentHex: '#D97706',
    containerHexLight: '#FEF3C7',
    containerHexDark: '#3E2B0A',
    isIncome: false,
  },
  {
    id: 'TRANSPORT',
    label: 'Transport',
    accentHex: '#2563EB',
    containerHexLight: '#DBEAFE',
    containerHexDark: '#14274A',
    isIncome: false,
  },
  {
    id: 'SHOPPING',
    label: 'Shopping',
    accentHex: '#9333EA',
    containerHexLight: '#F3E8FF',
    containerHexDark: '#2F1747',
    isIncome: false,
  },
  {
    id: 'BILLS_AND_UTILITIES',
    label: 'Bills & Utilities',
    accentHex: '#0D9488',
    containerHexLight: '#CCFBF1',
    containerHexDark: '#0E3531',
    isIncome: false,
  },
  {
    id: 'TRANSFER',
    label: 'Transfer',
    accentHex: '#4F46E5',
    containerHexLight: '#E0E7FF',
    containerHexDark: '#1E1E4A',
    isIncome: false,
  },
  {
    id: 'OTHER',
    label: 'Other',
    accentHex: '#64748B',
    containerHexLight: '#F1F5F9',
    containerHexDark: '#232C36',
    isIncome: false,
  },
  {
    id: 'SALARY',
    label: 'Salary',
    accentHex: '#059669',
    containerHexLight: '#D1FAE5',
    containerHexDark: '#0A3828',
    isIncome: true,
  },
  {
    id: 'BUSINESS_AND_FREELANCE',
    label: 'Business / Freelance',
    accentHex: '#047857',
    containerHexLight: '#D5F5E8',
    containerHexDark: '#0D3326',
    isIncome: true,
  },
  {
    id: 'INCOMING_TRANSFER',
    label: 'Incoming Transfer',
    accentHex: '#10B981',
    containerHexLight: '#DCFCE7',
    containerHexDark: '#0E3824',
    isIncome: true,
  },
  {
    id: 'BONUS_AND_GIFT',
    label: 'Bonus / Gift',
    accentHex: '#15803D',
    containerHexLight: '#D9F99D',
    containerHexDark: '#1D3A1A',
    isIncome: true,
  },
  {
    id: 'OTHER_INCOME',
    label: 'Other Income',
    accentHex: '#0F766E',
    containerHexLight: '#CCFBF1',
    containerHexDark: '#0D3330',
    isIncome: true,
  },
];

export const CATEGORY_BY_ID: Record<ExpenseCategoryId, CategoryMeta> = Object.fromEntries(
  EXPENSE_CATEGORIES.map((c) => [c.id, c]),
) as Record<ExpenseCategoryId, CategoryMeta>;

export const OUTGOING_CATEGORIES = EXPENSE_CATEGORIES.filter((c) => !c.isIncome);
export const INCOME_CATEGORIES = EXPENSE_CATEGORIES.filter((c) => c.isIncome);

export function categoriesForType(isIncome: boolean): CategoryMeta[] {
  return isIncome ? INCOME_CATEGORIES : OUTGOING_CATEGORIES;
}

export function defaultCategoryForType(isIncome: boolean): ExpenseCategoryId {
  return isIncome ? 'INCOMING_TRANSFER' : 'OTHER';
}

export function categoryFromLabel(raw?: string | null, isIncome?: boolean | null): ExpenseCategoryId {
  const normalized = (raw ?? '').trim().toLowerCase();
  const exact = EXPENSE_CATEGORIES.find((c) => c.label.toLowerCase() === normalized || c.id.toLowerCase() === normalized);
  if (exact) {
    if (isIncome == null || exact.isIncome === isIncome) return exact.id;
    return defaultCategoryForType(isIncome);
  }
  let inferred: ExpenseCategoryId;
  if (/salary|gaji|payroll/.test(normalized)) inferred = 'SALARY';
  else if (/business|freelance|invoice|usaha/.test(normalized)) inferred = 'BUSINESS_AND_FREELANCE';
  else if (/incoming|transfer masuk|dana masuk|uang masuk/.test(normalized)) inferred = 'INCOMING_TRANSFER';
  else if (/bonus|gift|hadiah|thr/.test(normalized)) inferred = 'BONUS_AND_GIFT';
  else if (/other income|income|pendapatan|pemasukan/.test(normalized)) inferred = 'OTHER_INCOME';
  else if (/food|drink|cafe|coffee/.test(normalized)) inferred = 'FOOD_AND_DRINK';
  else if (/trans|ride|fuel|grab|gojek/.test(normalized)) inferred = 'TRANSPORT';
  else if (/shop|retail|grocer/.test(normalized)) inferred = 'SHOPPING';
  else if (/bill|util|electric|pln|internet/.test(normalized)) inferred = 'BILLS_AND_UTILITIES';
  else if (/transfer|send|bank/.test(normalized)) inferred = isIncome ? 'INCOMING_TRANSFER' : 'TRANSFER';
  else inferred = defaultCategoryForType(isIncome === true);

  const meta = CATEGORY_BY_ID[inferred];
  if (isIncome != null && meta.isIncome !== isIncome) {
    if (isIncome && inferred === 'TRANSFER') return 'INCOMING_TRANSFER';
    if (!isIncome && inferred === 'INCOMING_TRANSFER') return 'TRANSFER';
    return defaultCategoryForType(isIncome);
  }
  return inferred;
}

export const DEFAULT_FOLDER = 'Personal';

export interface Expense {
  id?: number;
  merchant: string;
  amount: number;
  currency: string;
  date: string; // YYYY-MM-DD
  category: string; // Category label (e.g. "Food & Drink")
  notes: string;
  folder: string;
  walletId: number | null;
  isIncome: boolean;
  receiptImageId: string | null; // IndexedDB receipts key
  createdAt: number;
}

export interface Wallet {
  id?: number;
  pocketId: string; // Pocket name
  name: string;
  monthlyBudget: number | null;
  colorHex: string;
}

export const WALLET_COLOR_DEFAULT = '#0F6A50';
export const WALLET_COLOR_SWATCHES: Array<{hex: string; label: string}> = [
  {hex: '#0F6A50', label: 'Emerald'},
  {hex: '#2B5EA7', label: 'Cobalt'},
  {hex: '#1D6E73', label: 'Teal'},
  {hex: '#C26B27', label: 'Amber'},
  {hex: '#B94A3E', label: 'Coral'},
  {hex: '#7A468E', label: 'Plum'},
  {hex: '#9A7B16', label: 'Gold'},
  {hex: '#4B5B63', label: 'Slate'},
];

export type PocketIconId =
  | 'wallet'
  | 'work'
  | 'groceries'
  | 'travel'
  | 'bills'
  | 'dining'
  | 'home'
  | 'transport'
  | 'health'
  | 'study'
  | 'gifts'
  | 'other';

export interface PocketIconOption {
  id: PocketIconId;
  label: string;
}

export const POCKET_ICONS: PocketIconOption[] = [
  {id: 'wallet', label: 'Wallet'},
  {id: 'work', label: 'Work'},
  {id: 'groceries', label: 'Groceries'},
  {id: 'travel', label: 'Travel'},
  {id: 'bills', label: 'Bills'},
  {id: 'dining', label: 'Dining'},
  {id: 'home', label: 'Home'},
  {id: 'transport', label: 'Transport'},
  {id: 'health', label: 'Health'},
  {id: 'study', label: 'Study'},
  {id: 'gifts', label: 'Gifts'},
  {id: 'other', label: 'Other'},
];

export type PocketColorId =
  | 'emerald'
  | 'amber'
  | 'teal'
  | 'cobalt'
  | 'plum'
  | 'coral'
  | 'gold'
  | 'slate';

export interface PocketColorOption {
  id: PocketColorId;
  label: string;
  accent: string;
  accentDark: string;
  containerLight: string;
  containerDark: string;
}

export const POCKET_COLORS: PocketColorOption[] = [
  {id: 'emerald', label: 'Emerald', accent: '#0F6A50', accentDark: '#5AD4AC', containerLight: '#D5EDE3', containerDark: '#154C3B'},
  {id: 'amber', label: 'Amber', accent: '#C26B27', accentDark: '#F2B066', containerLight: '#FCECD9', containerDark: '#472C12'},
  {id: 'teal', label: 'Teal', accent: '#1D6E73', accentDark: '#7FD1D6', containerLight: '#D8F0F1', containerDark: '#143B3E'},
  {id: 'cobalt', label: 'Cobalt', accent: '#2B5EA7', accentDark: '#8AB4F8', containerLight: '#DCE8F9', containerDark: '#172B47'},
  {id: 'plum', label: 'Plum', accent: '#7A468E', accentDark: '#D3A2E5', containerLight: '#EFE2F5', containerDark: '#331D3D'},
  {id: 'coral', label: 'Coral', accent: '#B94A3E', accentDark: '#F29C92', containerLight: '#FBE4E1', containerDark: '#461F1B'},
  {id: 'gold', label: 'Gold', accent: '#9A7B16', accentDark: '#EBD06B', containerLight: '#F9F0CE', containerDark: '#3D3210'},
  {id: 'slate', label: 'Slate', accent: '#4B5B63', accentDark: '#A9BAC2', containerLight: '#E3E9EC', containerDark: '#222B30'},
];

export function getPocketColor(id?: string | null): PocketColorOption {
  const norm = (id ?? '').trim().toLowerCase();
  return POCKET_COLORS.find((c) => c.id === norm) ?? POCKET_COLORS[0];
}

export function getPocketIconId(id?: string | null): PocketIconId {
  const norm = (id ?? '').trim().toLowerCase();
  return POCKET_ICONS.find((i) => i.id === norm)?.id ?? 'wallet';
}

export function defaultPocketStyleForName(name: string): {iconId: PocketIconId; colorId: PocketColorId} {
  const lower = name.trim().toLowerCase();
  if (lower === DEFAULT_FOLDER.toLowerCase()) return {iconId: 'wallet', colorId: 'emerald'};
  if (/work|client|project|office/.test(lower)) return {iconId: 'work', colorId: 'cobalt'};
  if (/travel|trip|bali|flight|holiday/.test(lower)) return {iconId: 'travel', colorId: 'teal'};
  if (/grocer|market|shop/.test(lower)) return {iconId: 'groceries', colorId: 'amber'};
  if (/bill|util|rent/.test(lower)) return {iconId: 'bills', colorId: 'coral'};
  if (/food|eat|dining|coffee/.test(lower)) return {iconId: 'dining', colorId: 'amber'};
  if (/home|house/.test(lower)) return {iconId: 'home', colorId: 'gold'};
  if (/car|transport|commute/.test(lower)) return {iconId: 'transport', colorId: 'slate'};
  if (/health|med/.test(lower)) return {iconId: 'health', colorId: 'coral'};
  if (/study|school|edu/.test(lower)) return {iconId: 'study', colorId: 'plum'};
  if (/gift|party/.test(lower)) return {iconId: 'gifts', colorId: 'plum'};
  let hash = 0;
  for (let i = 0; i < lower.length; i++) {
    hash = (hash * 31 + lower.charCodeAt(i)) | 0;
  }
  const color = POCKET_COLORS[Math.abs(hash) % POCKET_COLORS.length];
  return {iconId: 'wallet', colorId: color.id};
}

export type BudgetHealthStatus = 'HEALTHY' | 'WARNING' | 'OVER_BUDGET';

export function getBudgetHealthStatus(ratio: number): BudgetHealthStatus {
  if (ratio >= 1) return 'OVER_BUDGET';
  if (ratio >= 0.7) return 'WARNING';
  return 'HEALTHY';
}

export interface PocketMeta {
  name: string;
  iconId: PocketIconId;
  colorId: PocketColorId;
  currency: string;
  monthlyBudget: number;
}

export interface CurrencyTotal {
  currency: string;
  total: number;
}

export interface PocketSummary {
  name: string;
  iconId: PocketIconId;
  color: PocketColorOption;
  currency: string;
  monthlyBudget: number;
  monthlySpent: number;
  primaryCurrency: string;
  totalPrimary: number;
  otherCurrencyTotals: CurrencyTotal[];
  transactionCount: number;
  isDefault: boolean;
}

export interface WalletSummary {
  wallet: Wallet;
  currency: string;
  periodSpent: number;
  periodPercentage: number;
  monthlySpent: number;
  hasBudget: boolean;
  budgetAmount: number;
  budgetRatio: number;
  budgetStatus: BudgetHealthStatus;
}

export interface CategoryBreakdownItem {
  categoryId: ExpenseCategoryId;
  total: number;
  percentage: number;
  count: number;
}

export interface CategoryBudgetStatus {
  categoryId: ExpenseCategoryId;
  monthlySpent: number;
  monthlyBudget: number;
  currency: string;
  ratio: number;
  healthStatus: BudgetHealthStatus;
}

export interface DailyExpenseGroup {
  date: string;
  primaryCurrency: string;
  subtotalPrimary: number;
  otherCurrencyTotals: CurrencyTotal[];
  incomePrimary: number;
  otherIncomeCurrencyTotals: CurrencyTotal[];
  expenses: Expense[];
}

export type TimeframeMode = 'DAILY' | 'WEEKLY' | 'MONTHLY';
export type ThemeMode = 'system' | 'light' | 'dark';
export type AppLanguageCode = 'en' | 'in' | 'es' | 'pt' | 'ja' | 'ko' | 'hi';

export interface ParsedReceipt {
  merchant: string;
  amount: number;
  currency: string;
  date: string;
  category: ExpenseCategoryId;
  notes: string;
  paymentMethod: string;
  isIncome: boolean;
}

export interface BatchReceiptDraft {
  id: string;
  previewBlob: Blob;
  previewUrl: string;
  merchant: string;
  amountInput: string;
  currency: string;
  date: string;
  categoryId: ExpenseCategoryId;
  notes: string;
  folder: string;
  walletId: number | null;
  isIncome: boolean;
  detectedPaymentMethod: string;
  scanError: string | null;
  merchantError: string | null;
  amountError: string | null;
  dateError: string | null;
}

export interface ExpenseFormState {
  editingId: number | null;
  merchant: string;
  amountInput: string;
  currency: string;
  date: string;
  categoryId: ExpenseCategoryId;
  notes: string;
  folder: string;
  walletId: number | null;
  isIncome: boolean;
  detectedPaymentMethod: string;
  previewBlob: Blob | null;
  previewUrl: string | null;
  existingReceiptImageId: string | null;
  isFromScan: boolean;
  merchantError: string | null;
  amountError: string | null;
  dateError: string | null;
}

export interface HistoryImportRow {
  date: string;
  merchant: string;
  amount: number;
  currency: string;
  categoryId: ExpenseCategoryId;
  notes: string;
  isIncome: boolean;
  walletName: string;
  sourceFolder: string;
}

export interface HistoryImportResult {
  fileName: string;
  rows: HistoryImportRow[];
  skippedRows: number;
  minDate: string;
  maxDate: string;
  primaryCurrency: string;
  totalExpensePrimary: number;
  totalIncomePrimary: number;
  hasMixedCurrencies: boolean;
}

export interface ReceiptRecord {
  id: string;
  blob: Blob;
  mimeType: string;
  createdAt: number;
}
