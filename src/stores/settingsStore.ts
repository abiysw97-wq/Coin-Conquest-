import {
  DEFAULT_FOLDER,
  defaultPocketStyleForName,
  type AppLanguageCode,
  type ExpenseCategoryId,
  type PocketColorId,
  type PocketIconId,
  type PocketMeta,
  type ThemeMode,
  type TimeframeMode,
} from '../types/models';

const STORAGE_KEY = 'coin_conquest_prefs';
export const ALL_POCKETS_BUDGET_KEY = '__all_pockets__';
export const DEFAULT_GEMINI_MODEL = 'gemini-3.5-flash-lite';
export const FALLBACK_GEMINI_MODELS = [
  'gemini-3.5-flash-lite',
  'gemini-4-hydrogen',
  'gemini-3.8-flash',
];

export const ALL_LABEL = 'All';
export const ALL_POCKETS_LABEL = 'All Pockets';

export interface AppSettings {
  pockets: string[];
  pocketStyles: Record<string, PocketMeta>;
  categoryBudgets: Record<string, Partial<Record<ExpenseCategoryId, number>>>;
  monthlyStartDay: number;
  showWalletBreakdown: boolean;
  showCategoryBreakdown: boolean;
  showIncomeSummary: boolean;
  lastTimeframeMode: TimeframeMode;
  showRemainingOrNet: boolean;
  language: AppLanguageCode;
  themeMode: ThemeMode;
  geminiApiKey: string;
  geminiModel: string;
  preferOfflineMode: boolean;
  apiOnboardingSeen: boolean;
  activePocketName: string | null; // null = All Pockets
  exchangeRates: Record<string, number>;
  exchangeRatesUpdatedAtMs: number;
}

const DEFAULT_SETTINGS: AppSettings = {
  pockets: [DEFAULT_FOLDER],
  pocketStyles: {},
  categoryBudgets: {},
  monthlyStartDay: 1,
  showWalletBreakdown: true,
  showCategoryBreakdown: true,
  showIncomeSummary: true,
  lastTimeframeMode: 'DAILY',
  showRemainingOrNet: false,
  language: 'en',
  themeMode: 'system',
  geminiApiKey: '',
  geminiModel: DEFAULT_GEMINI_MODEL,
  preferOfflineMode: false,
  apiOnboardingSeen: false,
  activePocketName: DEFAULT_FOLDER,
  exchangeRates: {},
  exchangeRatesUpdatedAtMs: 0,
};

export function categoryBudgetScopeKey(pocketName?: string | null): string {
  const cleaned = (pocketName ?? '').trim().toLowerCase();
  return cleaned || ALL_POCKETS_BUDGET_KEY;
}

export function normalizePocketName(rawName: string): string | null {
  const cleaned = rawName.trim().replace(/\s+/g, ' ');
  if (!cleaned) return null;
  if (
    cleaned.toLowerCase() === ALL_LABEL.toLowerCase() ||
    cleaned.toLowerCase() === ALL_POCKETS_LABEL.toLowerCase()
  ) {
    return null;
  }
  return cleaned;
}

export function resolvePocketConfig(
  pocketName: string,
  styles: Record<string, PocketMeta>,
): PocketMeta {
  const saved = styles[pocketName.trim().toLowerCase()];
  if (saved) {
    return {
      ...saved,
      currency: (saved.currency || 'IDR').trim().toUpperCase() || 'IDR',
      monthlyBudget:
        Number.isFinite(saved.monthlyBudget) && saved.monthlyBudget > 0
          ? saved.monthlyBudget
          : 0,
    };
  }
  const {iconId, colorId} = defaultPocketStyleForName(pocketName);
  return {
    name: pocketName,
    iconId,
    colorId,
    currency: 'IDR',
    monthlyBudget: 0,
  };
}

export function mergeFolders(savedPockets: string[], expenseFolders: string[]): string[] {
  const result: string[] = [];
  const append = (name: string) => {
    const cleaned = name.trim();
    if (!cleaned) return;
    const lower = cleaned.toLowerCase();
    if (lower === ALL_LABEL.toLowerCase() || lower === ALL_POCKETS_LABEL.toLowerCase()) return;
    if (!result.some((existing) => existing.toLowerCase() === lower)) {
      result.push(cleaned);
    }
  };
  savedPockets.forEach(append);
  expenseFolders.forEach(append);
  if (result.length === 0) result.push(DEFAULT_FOLDER);
  return result;
}

export function loadSettings(): AppSettings {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return {...DEFAULT_SETTINGS};
    const parsed = JSON.parse(raw) as Partial<AppSettings>;
    const validPockets = Array.isArray(parsed.pockets)
      ? parsed.pockets
          .map((p) => (typeof p === 'string' ? normalizePocketName(p) : null))
          .filter((p): p is string => Boolean(p))
      : [];
    const dedupedPockets: string[] = [];
    for (const p of validPockets) {
      if (!dedupedPockets.some((x) => x.toLowerCase() === p.toLowerCase())) {
        dedupedPockets.push(p);
      }
    }
    const pockets = dedupedPockets.length > 0 ? dedupedPockets : [DEFAULT_FOLDER];

    const timeframeRaw = parsed.lastTimeframeMode;
    const lastTimeframeMode: TimeframeMode =
      timeframeRaw === 'DAILY' || timeframeRaw === 'WEEKLY' || timeframeRaw === 'MONTHLY'
        ? timeframeRaw
        : 'DAILY';

    const startDay = Math.min(
      31,
      Math.max(1, Number.isFinite(parsed.monthlyStartDay) ? Math.round(parsed.monthlyStartDay!) : 1),
    );

    const activePocketRaw =
      parsed.activePocketName === null
        ? null
        : typeof parsed.activePocketName === 'string' &&
            pockets.some((p) => p.toLowerCase() === parsed.activePocketName!.toLowerCase())
          ? pockets.find((p) => p.toLowerCase() === parsed.activePocketName!.toLowerCase())!
          : pockets[0];

    const langRaw = parsed.language;
    const language: AppLanguageCode =
      langRaw === 'en' ||
      langRaw === 'in' ||
      langRaw === 'es' ||
      langRaw === 'pt' ||
      langRaw === 'ja' ||
      langRaw === 'ko' ||
      langRaw === 'hi'
        ? langRaw
        : 'en';

    const themeRaw = parsed.themeMode;
    const themeMode: ThemeMode =
      themeRaw === 'light' || themeRaw === 'dark' || themeRaw === 'system' ? themeRaw : 'system';

    return {
      pockets,
      pocketStyles:
        parsed.pocketStyles && typeof parsed.pocketStyles === 'object' ? parsed.pocketStyles : {},
      categoryBudgets:
        parsed.categoryBudgets && typeof parsed.categoryBudgets === 'object'
          ? parsed.categoryBudgets
          : {},
      monthlyStartDay: startDay,
      showWalletBreakdown: parsed.showWalletBreakdown !== false,
      showCategoryBreakdown: parsed.showCategoryBreakdown !== false,
      showIncomeSummary: parsed.showIncomeSummary !== false,
      lastTimeframeMode,
      showRemainingOrNet: parsed.showRemainingOrNet === true,
      language,
      themeMode,
      geminiApiKey: typeof parsed.geminiApiKey === 'string' ? parsed.geminiApiKey.trim() : '',
      geminiModel:
        typeof parsed.geminiModel === 'string' && parsed.geminiModel.trim()
          ? parsed.geminiModel.trim().replace(/^models\//, '')
          : DEFAULT_GEMINI_MODEL,
      preferOfflineMode: parsed.preferOfflineMode === true,
      apiOnboardingSeen: parsed.apiOnboardingSeen === true,
      activePocketName: activePocketRaw,
      exchangeRates:
        parsed.exchangeRates && typeof parsed.exchangeRates === 'object'
          ? parsed.exchangeRates
          : {},
      exchangeRatesUpdatedAtMs:
        typeof parsed.exchangeRatesUpdatedAtMs === 'number' &&
        Number.isFinite(parsed.exchangeRatesUpdatedAtMs)
          ? parsed.exchangeRatesUpdatedAtMs
          : 0,
    };
  } catch {
    return {...DEFAULT_SETTINGS};
  }
}

export function saveSettings(settings: AppSettings): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
  } catch {
    // Ignore storage quota errors
  }
}

export function updatePocketStyleHelper(
  settings: AppSettings,
  rawName: string,
  iconId: PocketIconId,
  colorId: PocketColorId,
  currency: string,
  monthlyBudget: number,
): {settings: AppSettings; canonicalName: string | null} {
  const cleaned = normalizePocketName(rawName);
  if (!cleaned) return {settings, canonicalName: null};

  const existing = settings.pockets.find((p) => p.toLowerCase() === cleaned.toLowerCase());
  const canonicalName = existing ?? cleaned;
  const pockets = existing ? settings.pockets : [...settings.pockets, canonicalName];
  const safeCurrency = (currency || 'IDR').trim().toUpperCase() || 'IDR';
  const safeBudget = Number.isFinite(monthlyBudget) && monthlyBudget > 0 ? monthlyBudget : 0;

  return {
    canonicalName,
    settings: {
      ...settings,
      pockets,
      pocketStyles: {
        ...settings.pocketStyles,
        [canonicalName.toLowerCase()]: {
          name: canonicalName,
          iconId,
          colorId,
          currency: safeCurrency,
          monthlyBudget: safeBudget,
        },
      },
    },
  };
}

export function renamePocketHelper(
  settings: AppSettings,
  oldName: string,
  rawNewName: string,
  iconId: PocketIconId,
  colorId: PocketColorId,
  currency: string,
  monthlyBudget: number,
): {settings: AppSettings; newName: string | null} {
  const cleanedNew = normalizePocketName(rawNewName);
  if (!cleanedNew) return {settings, newName: null};

  const conflict = settings.pockets.some(
    (p) =>
      p.toLowerCase() === cleanedNew.toLowerCase() &&
      p.toLowerCase() !== oldName.trim().toLowerCase(),
  );
  if (conflict) return {settings, newName: null};

  const oldIdx = settings.pockets.findIndex(
    (p) => p.toLowerCase() === oldName.trim().toLowerCase(),
  );
  const pockets = [...settings.pockets];
  if (oldIdx >= 0) pockets[oldIdx] = cleanedNew;
  else pockets.push(cleanedNew);

  const safeCurrency = (currency || 'IDR').trim().toUpperCase() || 'IDR';
  const safeBudget = Number.isFinite(monthlyBudget) && monthlyBudget > 0 ? monthlyBudget : 0;

  const pocketStyles = {...settings.pocketStyles};
  delete pocketStyles[oldName.trim().toLowerCase()];
  pocketStyles[cleanedNew.toLowerCase()] = {
    name: cleanedNew,
    iconId,
    colorId,
    currency: safeCurrency,
    monthlyBudget: safeBudget,
  };

  const oldBudgetKey = categoryBudgetScopeKey(oldName);
  const newBudgetKey = categoryBudgetScopeKey(cleanedNew);
  const categoryBudgets = {...settings.categoryBudgets};
  if (oldBudgetKey !== newBudgetKey && categoryBudgets[oldBudgetKey]) {
    categoryBudgets[newBudgetKey] = categoryBudgets[oldBudgetKey];
    delete categoryBudgets[oldBudgetKey];
  }

  const activePocketName =
    settings.activePocketName &&
    settings.activePocketName.toLowerCase() === oldName.trim().toLowerCase()
      ? cleanedNew
      : settings.activePocketName;

  return {
    newName: cleanedNew,
    settings: {
      ...settings,
      pockets,
      pocketStyles,
      categoryBudgets,
      activePocketName,
    },
  };
}

export function removePocketHelper(
  settings: AppSettings,
  pocketName: string,
): {settings: AppSettings; removed: boolean} {
  if (settings.pockets.length <= 1) return {settings, removed: false};
  const updated = settings.pockets.filter(
    (p) => p.toLowerCase() !== pocketName.trim().toLowerCase(),
  );
  if (updated.length === 0 || updated.length === settings.pockets.length) {
    return {settings, removed: false};
  }
  const pocketStyles = {...settings.pocketStyles};
  delete pocketStyles[pocketName.trim().toLowerCase()];
  const categoryBudgets = {...settings.categoryBudgets};
  delete categoryBudgets[categoryBudgetScopeKey(pocketName)];
  const activePocketName =
    settings.activePocketName &&
    settings.activePocketName.toLowerCase() === pocketName.trim().toLowerCase()
      ? updated[0]
      : settings.activePocketName;

  return {
    removed: true,
    settings: {
      ...settings,
      pockets: updated,
      pocketStyles,
      categoryBudgets,
      activePocketName,
    },
  };
}
