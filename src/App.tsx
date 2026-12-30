import {
  Calendar,
  Camera,
  CheckSquare,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ClipboardPaste,
  FileDown,
  FileSpreadsheet,
  FileUp,
  Globe,
  ImagePlus,
  Layers,
  Loader2,
  Moon,
  MoreHorizontal,
  Pencil,
  Plus,
  Search,
  Sparkles,
  Sun,
  Trash2,
  Wallet as WalletIcon,
  WifiOff,
  X,
} from 'lucide-react';
import {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {BatchReviewDialog} from './components/BatchReviewDialog';
import {BulkDeleteConfirmDialog, BulkEditDialog} from './components/BulkEditDialogs';
import {CategoryDrillDownSheet} from './components/CategoryDrillDownSheet';
import {ExpenseFormSheet} from './components/ExpenseFormSheet';
import {ExpenseItemCard} from './components/ExpenseItemCard';
import {CoinConquestLogo, PocketIcon} from './components/Icons';
import {ManageWalletsSheet} from './components/ManageWalletsSheet';
import {PasteZoneModal} from './components/PasteZoneModal';
import {
  DeletePocketDialog,
  PocketEditorDialog,
  type PocketDialogState,
} from './components/PocketDialogs';
import {PocketSwitcherSheet} from './components/PocketSwitcherSheet';
import {OfflineBanner, PWAInstallButton} from './components/PWAControls';
import {ReceiptViewerDialog} from './components/ReceiptViewerDialog';
import {
  DeleteExpenseDialog,
  HistoryImportPreviewDialog,
  LanguagePickerDialog,
  MonthlyStartDayDialog,
  ScanSettingsDialog,
} from './components/SettingsDialogs';
import {SummaryCard} from './components/SummaryCard';
import {
  DeleteWalletDialog,
  WalletEditorDialog,
  type WalletDialogState,
} from './components/WalletDialogs';
import {db} from './db/database';
import {TRANSLATIONS, getBcp47Locale} from './i18n/translations';
import {fetchExchangeRatesIfStale} from './services/exchangeRateService';
import {scanReceiptWithGemini} from './services/geminiReceiptParser';
import {parseHistoryFile} from './services/historyImporter';
import {scanReceiptOffline} from './services/offlineReceiptParser';
import {exportExpensesToPdf} from './services/pdfReportExporter';
import {exportExpensesToXlsx} from './services/xlsxExporter';
import {
  categoryBudgetScopeKey,
  loadSettings,
  mergeFolders,
  removePocketHelper,
  renamePocketHelper,
  resolvePocketConfig,
  saveSettings,
  updatePocketStyleHelper,
  type AppSettings,
} from './stores/settingsStore';
import {
  CATEGORY_BY_ID,
  DEFAULT_FOLDER,
  OUTGOING_CATEGORIES,
  WALLET_COLOR_DEFAULT,
  categoryFromLabel,
  getBudgetHealthStatus,
  getPocketColor,
  type BatchReceiptDraft,
  type CategoryBreakdownItem,
  type CategoryBudgetStatus,
  type CurrencyTotal,
  type DailyExpenseGroup,
  type Expense,
  type ExpenseCategoryId,
  type ExpenseFormState,
  type HistoryImportResult,
  type ParsedReceipt,
  type PocketSummary,
  type TimeframeMode,
  type Wallet,
  type WalletSummary,
} from './types/models';
import {formatAmount, formatInputAmount, parseAmount} from './utils/currency';
import {
  currentMonthPrefix,
  cycleStartMonthForDate,
  formatFullDate,
  formatMonthCycleTitle,
  formatWeekTitle,
  isValidIsoDate,
  monthCycleRange,
  shiftDays,
  shiftMonth,
  todayIso,
  weekRange,
} from './utils/date';
import {
  compressReceiptImage,
  deleteReceiptBlob,
  saveReceiptBlob,
} from './utils/imageStorage';
import {computeReportSummary} from './utils/summaryCalculator';
import {matchWalletId} from './utils/walletMatcher';

const MAX_BATCH_SIZE = 10;

interface UndoState {
  message: string;
  expenses: Expense[];
}

export default function App() {
  const [settings, setSettings] = useState<AppSettings>(() => loadSettings());
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [isLoaded, setIsLoaded] = useState(false);

  // Active navigation & filters
  const [timeframeMode, setTimeframeMode] = useState<TimeframeMode>(
    () => loadSettings().lastTimeframeMode,
  );
  const [selectedDate, setSelectedDate] = useState<string>(() => todayIso());
  const [selectedMonth, setSelectedMonth] = useState<string>(() => {
    const s = loadSettings();
    return cycleStartMonthForDate(todayIso(), s.monthlyStartDay);
  });
  const [selectedWalletId, setSelectedWalletId] = useState<number | null>(null);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<ExpenseCategoryId | null>(null);

  // Multi-select bulk edit state (v1.1 Upgrade #4)
  const [isSelectionMode, setIsSelectionMode] = useState(false);
  const [selectedExpenseIds, setSelectedExpenseIds] = useState<Set<number>>(new Set());
  const [showBulkEditDialog, setShowBulkEditDialog] = useState(false);
  const [showBulkDeleteDialog, setShowBulkDeleteDialog] = useState(false);

  // Menus & dialogs
  const [topMenuOpen, setTopMenuOpen] = useState(false);
  const topMenuRef = useRef<HTMLDivElement>(null);
  const [showPocketSwitcher, setShowPocketSwitcher] = useState(false);
  const [pocketDialog, setPocketDialog] = useState<PocketDialogState | null>(null);
  const [pendingDeletePocket, setPendingDeletePocket] = useState<PocketSummary | null>(null);
  const [showManageWallets, setShowManageWallets] = useState(false);
  const [walletDialog, setWalletDialog] = useState<WalletDialogState | null>(null);
  const [pendingDeleteWallet, setPendingDeleteWallet] = useState<Wallet | null>(null);
  const [formState, setFormState] = useState<ExpenseFormState | null>(null);
  const [viewingExpense, setViewingExpense] = useState<Expense | null>(null);
  const [directViewerImage, setDirectViewerImage] = useState<{url: string; title: string} | null>(
    null,
  );
  const [pendingDeleteExpense, setPendingDeleteExpense] = useState<Expense | null>(null);
  const [drillDownCategoryId, setDrillDownCategoryId] = useState<ExpenseCategoryId | null>(null);
  const [showScanSettings, setShowScanSettings] = useState(false);
  const [showLanguagePicker, setShowLanguagePicker] = useState(false);
  const [showStartDayDialog, setShowStartDayDialog] = useState(false);
  const [showPasteModal, setShowPasteModal] = useState(false);
  const [historyImportPreview, setHistoryImportPreview] = useState<{
    result: HistoryImportResult;
    targetPocket: string;
    isImporting: boolean;
  } | null>(null);

  // Scan progress
  const [scanProgress, setScanProgress] = useState<{
    currentIndex: number;
    totalCount: number;
    previewUrl: string;
    label: string;
  } | null>(null);
  const [batchReview, setBatchReview] = useState<{
    targetFolder: string;
    items: BatchReceiptDraft[];
    isSaving: boolean;
  } | null>(null);

  // Feedback toast / undo
  const [toast, setToast] = useState<string | null>(null);
  const [undoState, setUndoState] = useState<UndoState | null>(null);
  const toastTimerRef = useRef<number | null>(null);
  const undoTimerRef = useRef<number | null>(null);

  // Hidden file inputs
  const uploadInputRef = useRef<HTMLInputElement>(null);
  const cameraInputRef = useRef<HTMLInputElement>(null);
  const importInputRef = useRef<HTMLInputElement>(null);

  // Quick-create return flags
  const quickCreatePocketCallbackRef = useRef<((name: string) => void) | null>(null);
  const quickCreateWalletCallbackRef = useRef<((walletId: number) => void) | null>(null);

  const t = TRANSLATIONS[settings.language];
  const locale = getBcp47Locale(settings.language);
  const isGeminiActive = Boolean(settings.geminiApiKey.trim()) && !settings.preferOfflineMode;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToast(null), 3200);
  }, []);

  const updateSettings = useCallback((updater: (prev: AppSettings) => AppSettings) => {
    setSettings((prev) => {
      const next = updater(prev);
      saveSettings(next);
      return next;
    });
  }, []);

  const reloadDb = useCallback(async () => {
    const [allExp, allWal] = await Promise.all([
      db.expenses.orderBy('date').reverse().toArray(),
      db.wallets.toArray(),
    ]);
    allExp.sort((a, b) => {
      if (a.date !== b.date) return b.date.localeCompare(a.date);
      if (a.createdAt !== b.createdAt) return b.createdAt - a.createdAt;
      return (b.id ?? 0) - (a.id ?? 0);
    });
    setExpenses(allExp);
    setWallets(allWal);
    setIsLoaded(true);
  }, []);

  // Wait explicitly for IndexedDB tx.oncomplete before refreshing React state
  const commitExpensesTx = useCallback(async <T,>(fn: () => Promise<T>): Promise<T> => {
    let settled = false;
    let resolveDone: (() => void) | null = null;
    const donePromise = new Promise<void>((resolve) => {
      resolveDone = () => {
        if (!settled) {
          settled = true;
          resolve();
        }
      };
    });

    const result = await db.transaction('rw', db.expenses, async (tx) => {
      tx.on('complete', () => resolveDone?.());
      tx.on('abort', () => resolveDone?.());
      tx.on('error', () => resolveDone?.());
      const out = await fn();
      // Guarantee resolution if Dexie closes synchronously before listener flush
      return out;
    });

    // Ensure transaction's native oncomplete has fired
    if (!settled) {
      await Promise.race([
        donePromise,
        new Promise<void>((resolve) => window.setTimeout(resolve, 150)),
      ]);
    }
    return result;
  }, []);

  useEffect(() => {
    reloadDb();
  }, [reloadDb]);

  // Apply theme mode
  useEffect(() => {
    const root = document.documentElement;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const apply = () => {
      const useDark =
        settings.themeMode === 'dark' || (settings.themeMode === 'system' && mq.matches);
      root.classList.toggle('dark', useDark);
    };
    apply();
    mq.addEventListener?.('change', apply);
    return () => mq.removeEventListener?.('change', apply);
  }, [settings.themeMode]);

  // Close top menu on outside click
  useEffect(() => {
    if (!topMenuOpen) return;
    const handler = (e: MouseEvent) => {
      if (topMenuRef.current && !topMenuRef.current.contains(e.target as Node)) {
        setTopMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [topMenuOpen]);

  // Refresh public 24h exchange rates on mount
  const refreshRates = useCallback(
    async (force = false) => {
      const updated = await fetchExchangeRatesIfStale(
        settings.exchangeRates,
        settings.exchangeRatesUpdatedAtMs,
        force,
      );
      if (updated) {
        updateSettings((prev) => ({
          ...prev,
          exchangeRates: updated.rates,
          exchangeRatesUpdatedAtMs: updated.updatedAtMs,
        }));
      }
    },
    [settings.exchangeRates, settings.exchangeRatesUpdatedAtMs, updateSettings],
  );

  useEffect(() => {
    refreshRates(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Derive pockets list, wallets maps, and summaries
  const availablePockets = useMemo(() => {
    const expenseFolders = expenses.map((e) => e.folder).filter(Boolean);
    return mergeFolders(settings.pockets, expenseFolders);
  }, [settings.pockets, expenses]);

  const primaryPocketName = availablePockets[0] ?? DEFAULT_FOLDER;
  const activePocketName = settings.activePocketName;

  const pocketCurrencies = useMemo(() => {
    const map: Record<string, string> = {};
    for (const p of availablePockets) {
      map[p.toLowerCase()] = resolvePocketConfig(p, settings.pocketStyles).currency;
    }
    return map;
  }, [availablePockets, settings.pocketStyles]);

  const walletMap = useMemo(() => {
    const m = new Map<number, Wallet>();
    for (const w of wallets) {
      if (w.id != null) m.set(w.id, w);
    }
    return m;
  }, [wallets]);

  const walletsByPocket = useMemo(() => {
    const map: Record<string, Wallet[]> = {};
    for (const w of wallets) {
      const k = w.pocketId.trim().toLowerCase();
      if (!map[k]) map[k] = [];
      map[k].push(w);
    }
    return map;
  }, [wallets]);

  // Period range and label
  const [periodStartIso, periodEndIso, periodLabel] = useMemo((): [string, string, string] => {
    if (timeframeMode === 'DAILY') {
      return [selectedDate, selectedDate, formatFullDate(selectedDate, locale)];
    }
    if (timeframeMode === 'WEEKLY') {
      const [s, e] = weekRange(selectedDate);
      return [s, e, formatWeekTitle(selectedDate, locale)];
    }
    const [s, e] = monthCycleRange(selectedMonth, settings.monthlyStartDay);
    return [s, e, formatMonthCycleTitle(selectedMonth, settings.monthlyStartDay, locale)];
  }, [timeframeMode, selectedDate, selectedMonth, settings.monthlyStartDay, locale]);

  // Current monthly cycle range (for monthly budgets)
  const [currentCycleStart, currentCycleEnd] = useMemo(() => {
    const activeCycleMonth =
      timeframeMode === 'MONTHLY'
        ? selectedMonth
        : cycleStartMonthForDate(selectedDate, settings.monthlyStartDay);
    return monthCycleRange(activeCycleMonth, settings.monthlyStartDay);
  }, [timeframeMode, selectedMonth, selectedDate, settings.monthlyStartDay]);

  // Pocket Summaries
  const pocketSummaries = useMemo<PocketSummary[]>(() => {
    return availablePockets.map((name, idx) => {
      const cfg = resolvePocketConfig(name, settings.pocketStyles);
      const pocketExps = expenses.filter((e) => e.folder.toLowerCase() === name.toLowerCase());
      const report = computeReportSummary(pocketExps, cfg.currency);
      const monthlySpent = pocketExps
        .filter(
          (e) =>
            !e.isIncome &&
            (e.currency || 'IDR').toUpperCase() === cfg.currency.toUpperCase() &&
            e.date >= currentCycleStart &&
            e.date <= currentCycleEnd,
        )
        .reduce((acc, e) => acc + e.amount, 0);
      const pTotal =
        report.currencyTotals.find((c) => c.currency === report.primaryCurrency)?.total ?? 0;
      const otherTotals: CurrencyTotal[] = report.currencyTotals
        .filter((c) => c.currency !== report.primaryCurrency)
        .map((c) => ({currency: c.currency, total: c.total}));

      return {
        name,
        iconId: cfg.iconId,
        color: getPocketColor(cfg.colorId),
        currency: cfg.currency,
        monthlyBudget: cfg.monthlyBudget,
        monthlySpent,
        primaryCurrency: report.primaryCurrency,
        totalPrimary: pTotal,
        otherCurrencyTotals: otherTotals,
        transactionCount: pocketExps.length,
        isDefault: idx === 0,
      };
    });
  }, [availablePockets, settings.pocketStyles, expenses, currentCycleStart, currentCycleEnd]);

  const activePocket = useMemo(
    () =>
      activePocketName
        ? pocketSummaries.find((p) => p.name.toLowerCase() === activePocketName.toLowerCase()) ??
          null
        : null,
    [activePocketName, pocketSummaries],
  );

  // Overall report across all pockets (period)
  const overallPeriodReport = useMemo(() => {
    const inPeriod = expenses.filter((e) => e.date >= periodStartIso && e.date <= periodEndIso);
    return computeReportSummary(inPeriod, null);
  }, [expenses, periodStartIso, periodEndIso]);

  const overallSummaryAllTime = useMemo(() => computeReportSummary(expenses, null), [expenses]);

  // Scoped period expenses (before wallet/search/category filters)
  const pocketPeriodExpenses = useMemo(() => {
    return expenses.filter((e) => {
      if (e.date < periodStartIso || e.date > periodEndIso) return false;
      if (activePocketName && e.folder.toLowerCase() !== activePocketName.toLowerCase()) {
        return false;
      }
      return true;
    });
  }, [expenses, periodStartIso, periodEndIso, activePocketName]);

  // Per-Pocket Wallet summaries
  const activePocketWallets = useMemo<WalletSummary[]>(() => {
    if (!activePocketName) return [];
    const list = walletsByPocket[activePocketName.toLowerCase()] ?? [];
    const curr = activePocket?.currency ?? 'IDR';
    const totalPocketPeriod = pocketPeriodExpenses
      .filter((e) => !e.isIncome && (e.currency || 'IDR').toUpperCase() === curr.toUpperCase())
      .reduce((acc, e) => acc + e.amount, 0);

    const pocketMonthlyExpenses = expenses.filter(
      (e) =>
        e.folder.toLowerCase() === activePocketName.toLowerCase() &&
        !e.isIncome &&
        (e.currency || 'IDR').toUpperCase() === curr.toUpperCase() &&
        e.date >= currentCycleStart &&
        e.date <= currentCycleEnd,
    );

    return list.map((wallet) => {
      const periodSpent = pocketPeriodExpenses
        .filter(
          (e) =>
            !e.isIncome &&
            e.walletId === wallet.id &&
            (e.currency || 'IDR').toUpperCase() === curr.toUpperCase(),
        )
        .reduce((acc, e) => acc + e.amount, 0);
      const monthlySpent = pocketMonthlyExpenses
        .filter((e) => e.walletId === wallet.id)
        .reduce((acc, e) => acc + e.amount, 0);
      const budgetAmt = wallet.monthlyBudget && wallet.monthlyBudget > 0 ? wallet.monthlyBudget : 0;
      const hasBudget = budgetAmt > 0;
      const budgetRatio = hasBudget ? monthlySpent / budgetAmt : 0;
      return {
        wallet,
        currency: curr,
        periodSpent,
        periodPercentage: totalPocketPeriod > 0 ? Math.min(1, periodSpent / totalPocketPeriod) : 0,
        monthlySpent,
        hasBudget,
        budgetAmount: budgetAmt,
        budgetRatio,
        budgetStatus: getBudgetHealthStatus(budgetRatio),
      };
    });
  }, [
    activePocketName,
    walletsByPocket,
    activePocket,
    pocketPeriodExpenses,
    expenses,
    currentCycleStart,
    currentCycleEnd,
  ]);

  const selectedWallet = useMemo(
    () =>
      selectedWalletId != null
        ? activePocketWallets.find((w) => w.wallet.id === selectedWalletId) ?? null
        : null,
    [selectedWalletId, activePocketWallets],
  );

  // Scoped by wallet (for SummaryCard totals)
  const scopedPeriodExpenses = useMemo(() => {
    if (selectedWalletId == null) return pocketPeriodExpenses;
    return pocketPeriodExpenses.filter((e) => e.walletId === selectedWalletId);
  }, [pocketPeriodExpenses, selectedWalletId]);

  const scopedReport = useMemo(
    () => computeReportSummary(scopedPeriodExpenses, activePocket?.currency ?? null),
    [scopedPeriodExpenses, activePocket?.currency],
  );

  const primaryCurrency = scopedReport.primaryCurrency;
  const periodTotalPrimary =
    scopedReport.currencyTotals.find((c) => c.currency === primaryCurrency)?.total ?? 0;
  const periodIncomePrimary =
    scopedReport.incomeTotals.find((c) => c.currency === primaryCurrency)?.total ?? 0;
  const periodNetPrimary = periodIncomePrimary - periodTotalPrimary;
  const otherCurrencyTotals: CurrencyTotal[] = scopedReport.currencyTotals
    .filter((c) => c.currency !== primaryCurrency)
    .map((c) => ({currency: c.currency, total: c.total}));
  const otherIncomeCurrencyTotals: CurrencyTotal[] = scopedReport.incomeTotals
    .filter((c) => c.currency !== primaryCurrency)
    .map((c) => ({currency: c.currency, total: c.total}));

  const categoryBreakdown: CategoryBreakdownItem[] = useMemo(
    () =>
      scopedReport.categoryRows.map((row) => ({
        categoryId: row.categoryId,
        total: row.total,
        percentage: row.percentage,
        count: row.count,
      })),
    [scopedReport.categoryRows],
  );

  // Monthly Category Budget Statuses
  const activeCategoryBudgetStatuses = useMemo<
    Partial<Record<ExpenseCategoryId, CategoryBudgetStatus>>
  >(() => {
    const scopeKey = categoryBudgetScopeKey(activePocketName);
    const configured = settings.categoryBudgets[scopeKey] ?? {};
    const out: Partial<Record<ExpenseCategoryId, CategoryBudgetStatus>> = {};
    const monthlyExps = expenses.filter((e) => {
      if (e.isIncome) return false;
      if (e.date < currentCycleStart || e.date > currentCycleEnd) return false;
      if (activePocketName && e.folder.toLowerCase() !== activePocketName.toLowerCase()) return false;
      return (e.currency || 'IDR').toUpperCase() === primaryCurrency.toUpperCase();
    });

    for (const [catId, limit] of Object.entries(configured) as Array<[ExpenseCategoryId, number]>) {
      if (!limit || limit <= 0) continue;
      const spent = monthlyExps
        .filter((e) => categoryFromLabel(e.category, false) === catId)
        .reduce((acc, e) => acc + e.amount, 0);
      const ratio = spent / limit;
      out[catId] = {
        categoryId: catId,
        monthlySpent: spent,
        monthlyBudget: limit,
        currency: primaryCurrency,
        ratio,
        healthStatus: getBudgetHealthStatus(ratio),
      };
    }
    return out;
  }, [
    activePocketName,
    settings.categoryBudgets,
    expenses,
    currentCycleStart,
    currentCycleEnd,
    primaryCurrency,
  ]);

  // Filtered list (after search & category chip filter)
  const filteredExpenses = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return scopedPeriodExpenses.filter((e) => {
      if (selectedCategory && categoryFromLabel(e.category, e.isIncome) !== selectedCategory) {
        return false;
      }
      if (!q) return true;
      return (
        e.merchant.toLowerCase().includes(q) ||
        e.notes.toLowerCase().includes(q) ||
        e.category.toLowerCase().includes(q) ||
        e.folder.toLowerCase().includes(q)
      );
    });
  }, [scopedPeriodExpenses, selectedCategory, searchQuery]);

  // Date-grouped sections (used for Weekly & Monthly views)
  const dailyGroups = useMemo<DailyExpenseGroup[]>(() => {
    const map = new Map<string, Expense[]>();
    for (const e of filteredExpenses) {
      const arr = map.get(e.date) ?? [];
      arr.push(e);
      map.set(e.date, arr);
    }
    return Array.from(map.entries())
      .sort((a, b) => b[0].localeCompare(a[0]))
      .map(([date, list]) => {
        const rep = computeReportSummary(list, primaryCurrency);
        return {
          date,
          primaryCurrency,
          subtotalPrimary:
            rep.currencyTotals.find((c) => c.currency === primaryCurrency)?.total ?? 0,
          otherCurrencyTotals: rep.currencyTotals
            .filter((c) => c.currency !== primaryCurrency)
            .map((c) => ({currency: c.currency, total: c.total})),
          incomePrimary:
            rep.incomeTotals.find((c) => c.currency === primaryCurrency)?.total ?? 0,
          otherIncomeCurrencyTotals: rep.incomeTotals
            .filter((c) => c.currency !== primaryCurrency)
            .map((c) => ({currency: c.currency, total: c.total})),
          expenses: list,
        };
      });
  }, [filteredExpenses, primaryCurrency]);

  // Clear wallet filter if switching pocket
  useEffect(() => {
    setSelectedWalletId(null);
  }, [activePocketName]);

  // Handlers: timeframe & date stepping
  const handleSelectTimeframe = (mode: TimeframeMode) => {
    setTimeframeMode(mode);
    updateSettings((prev) => ({...prev, lastTimeframeMode: mode}));
    if (mode === 'MONTHLY') {
      setSelectedMonth(cycleStartMonthForDate(selectedDate, settings.monthlyStartDay));
    }
  };

  const stepPeriod = (delta: number) => {
    if (timeframeMode === 'DAILY') {
      setSelectedDate((d) => shiftDays(d, delta));
    } else if (timeframeMode === 'WEEKLY') {
      setSelectedDate((d) => shiftDays(d, delta * 7));
    } else {
      setSelectedMonth((m) => shiftMonth(m, delta));
    }
  };

  const isCurrentPeriod = useMemo(() => {
    const today = todayIso();
    if (timeframeMode === 'DAILY') return selectedDate === today;
    if (timeframeMode === 'WEEKLY') {
      const [s, e] = weekRange(selectedDate);
      return today >= s && today <= e;
    }
    return selectedMonth === cycleStartMonthForDate(today, settings.monthlyStartDay);
  }, [timeframeMode, selectedDate, selectedMonth, settings.monthlyStartDay]);

  const jumpToToday = () => {
    const today = todayIso();
    setSelectedDate(today);
    setSelectedMonth(cycleStartMonthForDate(today, settings.monthlyStartDay));
  };

  // Scanning pipeline (single & batch up to 10)
  const scanSingleBlob = useCallback(
    async (blob: Blob): Promise<ParsedReceipt> => {
      if (isGeminiActive) {
        try {
          return await scanReceiptWithGemini(
            blob,
            settings.geminiApiKey,
            settings.geminiModel,
          );
        } catch (err) {
          const fallback = await scanReceiptOffline(blob, todayIso());
          fallback.notes = fallback.notes
            ? `${fallback.notes} (AI fallback)`
            : 'Offline OCR fallback';
          if (err instanceof Error) {
            showToast('Gemini AI unavailable — used Fast Scan offline OCR.');
          }
          return fallback;
        }
      }
      return scanReceiptOffline(blob, todayIso());
    },
    [isGeminiActive, settings.geminiApiKey, settings.geminiModel, showToast],
  );

  const handleIncomingImages = useCallback(
    async (rawFiles: Blob[]) => {
      const files = rawFiles.slice(0, MAX_BATCH_SIZE);
      if (files.length === 0) return;
      if (rawFiles.length > MAX_BATCH_SIZE) {
        showToast(`Processing first ${MAX_BATCH_SIZE} receipts at once.`);
      }

      const targetFolder = activePocketName ?? primaryPocketName;
      const targetWallets = walletsByPocket[targetFolder.toLowerCase()] ?? [];
      const defaultCurrency = pocketCurrencies[targetFolder.toLowerCase()] ?? 'IDR';

      // Compress images first
      const compressedList: Array<{blob: Blob; url: string}> = [];
      for (const f of files) {
        const compressed = await compressReceiptImage(f);
        compressedList.push({blob: compressed, url: URL.createObjectURL(compressed)});
      }

      if (compressedList.length === 1) {
        const {blob, url} = compressedList[0];
        setScanProgress({
          currentIndex: 1,
          totalCount: 1,
          previewUrl: url,
          label: isGeminiActive ? 'Analyzing with Gemini AI...' : 'Reading receipt offline...',
        });
        try {
          const parsed = await scanSingleBlob(blob);
          const matchedWallet = matchWalletId(targetWallets, parsed.paymentMethod, parsed.notes);
          setFormState({
            editingId: null,
            merchant: parsed.merchant,
            amountInput: parsed.amount > 0 ? formatInputAmount(parsed.amount, parsed.currency) : '',
            currency: parsed.currency || defaultCurrency,
            date: parsed.date || todayIso(),
            categoryId: parsed.category,
            notes: parsed.notes,
            folder: targetFolder,
            walletId: matchedWallet,
            isIncome: parsed.isIncome,
            detectedPaymentMethod: parsed.paymentMethod,
            previewBlob: blob,
            previewUrl: url,
            existingReceiptImageId: null,
            isFromScan: true,
            merchantError: null,
            amountError: null,
            dateError: null,
          });
        } catch {
          showToast('Could not read text — please enter details manually.');
          setFormState({
            editingId: null,
            merchant: '',
            amountInput: '',
            currency: defaultCurrency,
            date: todayIso(),
            categoryId: 'OTHER',
            notes: '',
            folder: targetFolder,
            walletId: null,
            isIncome: false,
            detectedPaymentMethod: '',
            previewBlob: blob,
            previewUrl: url,
            existingReceiptImageId: null,
            isFromScan: true,
            merchantError: null,
            amountError: null,
            dateError: null,
          });
        } finally {
          setScanProgress(null);
        }
        return;
      }

      // Batch scan (sequential 1.2s delay for Gemini AI; parallel concurrency 3 for offline OCR)
      const drafts: BatchReceiptDraft[] = new Array(compressedList.length);
      let completed = 0;

      const processOne = async (idx: number) => {
        const {blob, url} = compressedList[idx];
        setScanProgress({
          currentIndex: Math.min(compressedList.length, completed + 1),
          totalCount: compressedList.length,
          previewUrl: url,
          label: `Scanning ${idx + 1} of ${compressedList.length}...`,
        });
        try {
          const parsed = await scanSingleBlob(blob);
          const matchedWallet = matchWalletId(targetWallets, parsed.paymentMethod, parsed.notes);
          drafts[idx] = {
            id: `batch_${Date.now()}_${idx}`,
            previewBlob: blob,
            previewUrl: url,
            merchant: parsed.merchant,
            amountInput: parsed.amount > 0 ? formatInputAmount(parsed.amount, parsed.currency) : '',
            currency: parsed.currency || defaultCurrency,
            date: parsed.date || todayIso(),
            categoryId: parsed.category,
            notes: parsed.notes,
            folder: targetFolder,
            walletId: matchedWallet,
            isIncome: parsed.isIncome,
            detectedPaymentMethod: parsed.paymentMethod,
            scanError: null,
            merchantError: null,
            amountError: null,
            dateError: null,
          };
        } catch (err) {
          drafts[idx] = {
            id: `batch_${Date.now()}_${idx}`,
            previewBlob: blob,
            previewUrl: url,
            merchant: '',
            amountInput: '',
            currency: defaultCurrency,
            date: todayIso(),
            categoryId: 'OTHER',
            notes: '',
            folder: targetFolder,
            walletId: null,
            isIncome: false,
            detectedPaymentMethod: '',
            scanError: err instanceof Error ? err.message : 'Scan failed',
            merchantError: null,
            amountError: null,
            dateError: null,
          };
        } finally {
          completed++;
        }
      };

      try {
        if (isGeminiActive) {
          for (let i = 0; i < compressedList.length; i++) {
            await processOne(i);
            if (i < compressedList.length - 1) {
              await new Promise((r) => window.setTimeout(r, 1200));
            }
          }
        } else {
          // Concurrency 3 for offline Tesseract.js
          const queue = compressedList.map((_, i) => i);
          const workers = Array.from({length: Math.min(3, queue.length)}, async () => {
            while (queue.length > 0) {
              const idx = queue.shift();
              if (idx != null) await processOne(idx);
            }
          });
          await Promise.all(workers);
        }
        setBatchReview({
          targetFolder,
          items: drafts.filter(Boolean),
          isSaving: false,
        });
      } finally {
        setScanProgress(null);
      }
    },
    [
      activePocketName,
      primaryPocketName,
      walletsByPocket,
      pocketCurrencies,
      isGeminiActive,
      scanSingleBlob,
      showToast,
    ],
  );

  // Global paste listener (outside form inputs)
  useEffect(() => {
    const onGlobalPaste = (e: ClipboardEvent) => {
      if (showPasteModal || showScanSettings || formState || batchReview) return;
      const target = e.target as HTMLElement | null;
      if (
        target &&
        (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)
      ) {
        return;
      }
      const items = Array.from(e.clipboardData?.items ?? []);
      const imgs: Blob[] = [];
      for (const item of items) {
        if (item.type.startsWith('image/')) {
          const f = item.getAsFile();
          if (f) imgs.push(f);
        }
      }
      if (imgs.length > 0) {
        e.preventDefault();
        handleIncomingImages(imgs);
      }
    };
    window.addEventListener('paste', onGlobalPaste);
    return () => window.removeEventListener('paste', onGlobalPaste);
  }, [showPasteModal, showScanSettings, formState, batchReview, handleIncomingImages]);

  // CRUD: Open Manual Add / Edit Form
  const openManualForm = () => {
    const folder = activePocketName ?? primaryPocketName;
    const currency = pocketCurrencies[folder.toLowerCase()] ?? 'IDR';
    setFormState({
      editingId: null,
      merchant: '',
      amountInput: '',
      currency,
      date: timeframeMode === 'DAILY' ? selectedDate : todayIso(),
      categoryId: 'FOOD_AND_DRINK',
      notes: '',
      folder,
      walletId: selectedWalletId,
      isIncome: false,
      detectedPaymentMethod: '',
      previewBlob: null,
      previewUrl: null,
      existingReceiptImageId: null,
      isFromScan: false,
      merchantError: null,
      amountError: null,
      dateError: null,
    });
  };

  const openEditForm = (expense: Expense) => {
    setFormState({
      editingId: expense.id ?? null,
      merchant: expense.merchant,
      amountInput: formatInputAmount(expense.amount, expense.currency),
      currency: expense.currency || 'IDR',
      date: expense.date,
      categoryId: categoryFromLabel(expense.category, expense.isIncome),
      notes: expense.notes,
      folder: expense.folder || primaryPocketName,
      walletId: expense.walletId ?? null,
      isIncome: expense.isIncome,
      detectedPaymentMethod: '',
      previewBlob: null,
      previewUrl: null,
      existingReceiptImageId: expense.receiptImageId ?? null,
      isFromScan: false,
      merchantError: null,
      amountError: null,
      dateError: null,
    });
  };

  // Ensure newly saved single/batch transaction(s) are immediately visible in the active view
  const revealSavedTransactions = useCallback(
    (
      savedRecords: Array<{
        date: string;
        folder: string;
        walletId: number | null;
        categoryId: ExpenseCategoryId;
      }>,
    ): string | null => {
      if (savedRecords.length === 0) return null;

      const validDates = savedRecords
        .map((r) => r.date)
        .filter((d) => isValidIsoDate(d))
        .sort();
      if (validDates.length === 0) return null;

      // Pocket visibility: if viewing a specific pocket that doesn't include any saved record, switch to it
      if (activePocketName != null) {
        const hasInActive = savedRecords.some(
          (r) => r.folder.toLowerCase() === activePocketName.toLowerCase(),
        );
        if (!hasInActive) {
          const targetPocket = savedRecords[0].folder;
          updateSettings((prev) => ({...prev, activePocketName: targetPocket}));
        }
      }

      // Wallet filter visibility
      if (selectedWalletId != null) {
        const hasInWallet = savedRecords.some((r) => r.walletId === selectedWalletId);
        if (!hasInWallet) {
          setSelectedWalletId(null);
        }
      }

      // Category filter visibility
      if (selectedCategory != null) {
        const hasInCat = savedRecords.some((r) => r.categoryId === selectedCategory);
        if (!hasInCat) {
          setSelectedCategory(null);
        }
      }

      // Clear search query if it would hide a newly saved item? Leave search untouched unless outside period
      const anyOutside = validDates.some((d) => d < periodStartIso || d > periodEndIso);
      if (!anyOutside) return null;

      const newestDate = validDates[validDates.length - 1];
      const oldestDate = validDates[0];
      const targetCycleMonth = cycleStartMonthForDate(newestDate, settings.monthlyStartDay);

      const distinctDays = new Set(validDates).size;
      const [newestWeekStart, newestWeekEnd] = weekRange(newestDate);
      const batchSpansMultipleWeeks = oldestDate < newestWeekStart || oldestDate > newestWeekEnd;

      if (
        (timeframeMode === 'DAILY' && distinctDays > 1) ||
        (timeframeMode === 'WEEKLY' && batchSpansMultipleWeeks)
      ) {
        setTimeframeMode('MONTHLY');
        updateSettings((prev) => ({...prev, lastTimeframeMode: 'MONTHLY'}));
        setSelectedDate(newestDate);
        setSelectedMonth(targetCycleMonth);
        return `Monthly (${targetCycleMonth})`;
      }

      setSelectedDate(newestDate);
      setSelectedMonth(targetCycleMonth);
      return timeframeMode === 'MONTHLY' ? targetCycleMonth : newestDate;
    },
    [
      activePocketName,
      selectedWalletId,
      selectedCategory,
      periodStartIso,
      periodEndIso,
      settings.monthlyStartDay,
      timeframeMode,
      updateSettings,
    ],
  );

  const handleSaveForm = async () => {
    if (!formState) return;
    const merchant = formState.merchant.trim();
    const parsedAmount = parseAmount(formState.amountInput);
    const dateValid = isValidIsoDate(formState.date);

    if (!merchant || parsedAmount == null || parsedAmount <= 0 || !dateValid) {
      setFormState({
        ...formState,
        merchantError: merchant ? null : 'Merchant name is required.',
        amountError: parsedAmount != null && parsedAmount > 0 ? null : 'Enter a valid amount > 0.',
        dateError: dateValid ? null : 'Enter a valid date.',
      });
      return;
    }

    let receiptImageId = formState.existingReceiptImageId;
    if (formState.previewBlob) {
      receiptImageId = await saveReceiptBlob(formState.previewBlob);
      if (formState.previewUrl) URL.revokeObjectURL(formState.previewUrl);
    }

    const record: Expense = {
      merchant,
      amount: parsedAmount,
      currency: formState.currency || 'IDR',
      date: formState.date,
      category: CATEGORY_BY_ID[formState.categoryId].label,
      notes: formState.notes.trim(),
      folder: formState.folder || primaryPocketName,
      walletId: formState.walletId,
      isIncome: formState.isIncome,
      receiptImageId,
      createdAt: Date.now(),
    };

    const isEditing = formState.editingId != null;
    if (isEditing) {
      const existing = expenses.find((e) => e.id === formState.editingId);
      const editId = formState.editingId!;
      await commitExpensesTx(() =>
        db.expenses.put({
          ...record,
          id: editId,
          createdAt: existing?.createdAt ?? record.createdAt,
        }),
      );
    } else {
      await commitExpensesTx(() => db.expenses.add(record));
    }

    const savedCatId = formState.categoryId;
    setFormState(null);
    await reloadDb();
    const shiftedTo = revealSavedTransactions([
      {
        date: record.date,
        folder: record.folder,
        walletId: record.walletId,
        categoryId: savedCatId,
      },
    ]);

    const baseMsg = isEditing
      ? 'Transaction updated.'
      : record.isIncome
        ? 'Income saved.'
        : 'Expense saved.';
    showToast(shiftedTo ? `${baseMsg} Showing ${shiftedTo}.` : baseMsg);
  };

  // Batch Save All
  const handleSaveBatch = async () => {
    if (!batchReview) return;
    let hasError = false;
    const validated = batchReview.items.map((item) => {
      const mErr = item.merchant.trim() ? null : 'Required';
      const amt = parseAmount(item.amountInput);
      const aErr = amt != null && amt > 0 ? null : 'Enter amount > 0';
      const dErr = isValidIsoDate(item.date) ? null : 'Invalid date';
      if (mErr || aErr || dErr) hasError = true;
      return {...item, merchantError: mErr, amountError: aErr, dateError: dErr};
    });

    if (hasError) {
      setBatchReview({...batchReview, items: validated});
      showToast('Please fix highlighted fields before saving.');
      return;
    }

    setBatchReview({...batchReview, isSaving: true});
    const toInsert: Expense[] = [];
    const savedMeta: Array<{
      date: string;
      folder: string;
      walletId: number | null;
      categoryId: ExpenseCategoryId;
    }> = [];
    const now = Date.now();
    for (let i = 0; i < validated.length; i++) {
      const item = validated[i];
      const receiptImageId = await saveReceiptBlob(item.previewBlob);
      URL.revokeObjectURL(item.previewUrl);
      const folder = item.folder || primaryPocketName;
      toInsert.push({
        merchant: item.merchant.trim(),
        amount: parseAmount(item.amountInput) ?? 0,
        currency: item.currency || 'IDR',
        date: item.date,
        category: CATEGORY_BY_ID[item.categoryId].label,
        notes: item.notes.trim(),
        folder,
        walletId: item.walletId,
        isIncome: item.isIncome,
        receiptImageId,
        createdAt: now + i,
      });
      savedMeta.push({
        date: item.date,
        folder,
        walletId: item.walletId,
        categoryId: item.categoryId,
      });
    }

    await commitExpensesTx(() => db.expenses.bulkAdd(toInsert));
    setBatchReview(null);
    await reloadDb();
    const shiftedTo = revealSavedTransactions(savedMeta);
    showToast(
      shiftedTo
        ? `Saved ${toInsert.length} receipt(s). Showing ${shiftedTo}.`
        : `Saved ${toInsert.length} receipt(s).`,
    );
  };

  // Delete & Undo
  const queueUndo = (message: string, deletedItems: Expense[]) => {
    setUndoState({message, expenses: deletedItems});
    if (undoTimerRef.current) window.clearTimeout(undoTimerRef.current);
    undoTimerRef.current = window.setTimeout(() => setUndoState(null), 5500);
  };

  const handleConfirmDeleteExpense = async () => {
    if (!pendingDeleteExpense?.id) return;
    const target = pendingDeleteExpense;
    await commitExpensesTx(() => db.expenses.delete(target.id!));
    setPendingDeleteExpense(null);
    setViewingExpense(null);
    setFormState(null);
    await reloadDb();
    queueUndo(`Deleted "${target.merchant}"`, [target]);
  };

  const handleUndoDelete = async () => {
    if (!undoState) return;
    const restore = undoState.expenses.map(({id: _ignore, ...rest}) => rest);
    await commitExpensesTx(() => db.expenses.bulkAdd(restore));
    setUndoState(null);
    if (undoTimerRef.current) window.clearTimeout(undoTimerRef.current);
    await reloadDb();
    showToast('Restored deleted transaction(s).');
  };

  // Multi-select bulk actions (v1.1 Upgrade #4)
  const toggleSelectExpense = (id: number) => {
    setIsSelectionMode(true);
    setSelectedExpenseIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const exitSelectionMode = () => {
    setIsSelectionMode(false);
    setSelectedExpenseIds(new Set());
  };

  const handleSelectAllVisible = () => {
    const visibleIds = filteredExpenses.map((e) => e.id).filter((id): id is number => id != null);
    if (selectedExpenseIds.size === visibleIds.length && visibleIds.length > 0) {
      setSelectedExpenseIds(new Set());
    } else {
      setSelectedExpenseIds(new Set(visibleIds));
    }
  };

  const handleBulkEditApply = async (patch: {
    pocket?: string;
    walletId?: number | null;
    updateWallet: boolean;
    categoryId?: ExpenseCategoryId;
  }) => {
    const ids = Array.from(selectedExpenseIds);
    await commitExpensesTx(async () => {
      for (const id of ids) {
        const current = await db.expenses.get(id);
        if (!current) continue;
        const updates: Partial<Expense> = {};
        if (patch.pocket) updates.folder = patch.pocket;
        if (patch.updateWallet) updates.walletId = patch.walletId ?? null;
        if (patch.categoryId) {
          const catMeta = CATEGORY_BY_ID[patch.categoryId];
          updates.category = catMeta.label;
          updates.isIncome = catMeta.isIncome;
        }
        await db.expenses.update(id, updates);
      }
    });
    setShowBulkEditDialog(false);
    exitSelectionMode();
    await reloadDb();
    showToast(`Updated ${ids.length} transaction(s).`);
  };

  const handleBulkDeleteConfirm = async () => {
    const ids = Array.from(selectedExpenseIds);
    const deleted = expenses.filter((e) => e.id != null && selectedExpenseIds.has(e.id));
    await commitExpensesTx(() => db.expenses.bulkDelete(ids));
    setShowBulkDeleteDialog(false);
    exitSelectionMode();
    await reloadDb();
    queueUndo(`Deleted ${deleted.length} transaction(s)`, deleted);
  };

  // Pocket CRUD
  const handleSavePocket = async (data: {
    editingName: string | null;
    name: string;
    iconId: PocketDialogState['initialIconId'];
    colorId: PocketDialogState['initialColorId'];
    currency: string;
    monthlyBudget: number;
  }) => {
    if (data.editingName) {
      const result = renamePocketHelper(
        settings,
        data.editingName,
        data.name,
        data.iconId,
        data.colorId,
        data.currency,
        data.monthlyBudget,
      );
      if (result.newName) {
        updateSettings(() => result.settings);
        if (result.newName.toLowerCase() !== data.editingName.toLowerCase()) {
          await db.expenses
            .filter((e) => e.folder.toLowerCase() === data.editingName!.toLowerCase())
            .modify({folder: result.newName!});
          await db.wallets
            .filter((w) => w.pocketId.toLowerCase() === data.editingName!.toLowerCase())
            .modify({pocketId: result.newName!});
          await reloadDb();
        }
        showToast(`Updated Pocket "${result.newName}".`);
      }
    } else {
      const result = updatePocketStyleHelper(
        settings,
        data.name,
        data.iconId,
        data.colorId,
        data.currency,
        data.monthlyBudget,
      );
      if (result.canonicalName) {
        updateSettings(() => result.settings);
        showToast(`Created Pocket "${result.canonicalName}".`);
        if (quickCreatePocketCallbackRef.current) {
          quickCreatePocketCallbackRef.current(result.canonicalName);
          quickCreatePocketCallbackRef.current = null;
        } else {
          updateSettings((prev) => ({...prev, activePocketName: result.canonicalName}));
        }
      }
    }
    setPocketDialog(null);
  };

  const handleConfirmDeletePocket = async () => {
    if (!pendingDeletePocket) return;
    const targetName = pendingDeletePocket.name;
    const result = removePocketHelper(settings, targetName);
    if (!result.removed) return;
    const fallbackPocket = result.settings.pockets[0] ?? DEFAULT_FOLDER;
    await db.expenses
      .filter((e) => e.folder.toLowerCase() === targetName.toLowerCase())
      .modify({folder: fallbackPocket, walletId: null});
    await db.wallets
      .filter((w) => w.pocketId.toLowerCase() === targetName.toLowerCase())
      .delete();
    updateSettings(() => result.settings);
    setPendingDeletePocket(null);
    await reloadDb();
    showToast(`Deleted "${targetName}". Entries moved to "${fallbackPocket}".`);
  };

  // Wallet CRUD
  const handleSaveWallet = async (data: {
    editingWalletId: number | null;
    pocketName: string;
    name: string;
    monthlyBudget: number | null;
    colorHex: string;
  }) => {
    let savedId: number;
    if (data.editingWalletId != null) {
      await db.wallets.update(data.editingWalletId, {
        name: data.name,
        monthlyBudget: data.monthlyBudget,
        colorHex: data.colorHex,
      });
      savedId = data.editingWalletId;
      showToast(`Updated wallet "${data.name}".`);
    } else {
      savedId = await db.wallets.add({
        pocketId: data.pocketName,
        name: data.name,
        monthlyBudget: data.monthlyBudget,
        colorHex: data.colorHex,
      });
      showToast(`Created wallet "${data.name}".`);
      if (quickCreateWalletCallbackRef.current) {
        quickCreateWalletCallbackRef.current(savedId);
        quickCreateWalletCallbackRef.current = null;
      }
    }
    setWalletDialog(null);
    await reloadDb();
  };

  const handleConfirmDeleteWallet = async () => {
    if (!pendingDeleteWallet?.id) return;
    const wid = pendingDeleteWallet.id;
    await db.expenses.filter((e) => e.walletId === wid).modify({walletId: null});
    await db.wallets.delete(wid);
    if (selectedWalletId === wid) setSelectedWalletId(null);
    setPendingDeleteWallet(null);
    await reloadDb();
    showToast('Wallet deleted.');
  };

  // Category Budget Save
  const handleSaveCategoryBudget = (catId: ExpenseCategoryId, budget: number | null) => {
    const scopeKey = categoryBudgetScopeKey(activePocketName);
    updateSettings((prev) => {
      const nextBudgets = {...prev.categoryBudgets};
      const nextScope = {...(nextBudgets[scopeKey] ?? {})};
      if (budget == null || budget <= 0) delete nextScope[catId];
      else nextScope[catId] = budget;
      if (Object.keys(nextScope).length === 0) delete nextBudgets[scopeKey];
      else nextBudgets[scopeKey] = nextScope;
      return {...prev, categoryBudgets: nextBudgets};
    });
    showToast(budget ? 'Category budget saved.' : 'Category budget cleared.');
  };

  // Exports & History Import
  const handleExportExcel = () => {
    setTopMenuOpen(false);
    exportExpensesToXlsx(filteredExpenses, activePocketName, periodLabel);
    showToast('Excel report downloaded.');
  };

  const handleExportPdf = async () => {
    setTopMenuOpen(false);
    showToast('Generating PDF report...');
    try {
      await exportExpensesToPdf(
        filteredExpenses,
        activePocketName,
        activePocket?.currency ?? null,
        periodLabel,
      );
      showToast('PDF report downloaded.');
    } catch {
      showToast('Failed to generate PDF report.');
    }
  };

  const handleImportFileChosen = async (file: File) => {
    try {
      const defaultCurr = activePocket?.currency ?? 'IDR';
      const result = await parseHistoryFile(file, defaultCurr);
      setHistoryImportPreview({
        result,
        targetPocket: activePocketName ?? primaryPocketName,
        isImporting: false,
      });
    } catch {
      showToast('Could not parse file. Use CSV, TSV, or Excel (.xlsx).');
    }
  };

  const handleConfirmHistoryImport = async () => {
    if (!historyImportPreview) return;
    setHistoryImportPreview({...historyImportPreview, isImporting: true});
    const targetPocket = historyImportPreview.targetPocket;
    const pocketWallets = [...(walletsByPocket[targetPocket.toLowerCase()] ?? [])];

    // Auto-match or create wallets mentioned in Money Lover import
    const newWalletsByNorm = new Map<string, number>();
    const rowsToAdd: Expense[] = [];

    for (const row of historyImportPreview.result.rows) {
      let walletId = matchWalletId(pocketWallets, row.walletName, null);
      if (walletId == null && row.walletName.trim()) {
        const norm = row.walletName.trim().toLowerCase();
        if (newWalletsByNorm.has(norm)) {
          walletId = newWalletsByNorm.get(norm)!;
        } else {
          const createdId = await db.wallets.add({
            pocketId: targetPocket,
            name: row.walletName.trim(),
            monthlyBudget: null,
            colorHex: WALLET_COLOR_DEFAULT,
          });
          newWalletsByNorm.set(norm, createdId);
          pocketWallets.push({
            id: createdId,
            pocketId: targetPocket,
            name: row.walletName.trim(),
            monthlyBudget: null,
            colorHex: WALLET_COLOR_DEFAULT,
          });
          walletId = createdId;
        }
      }
      rowsToAdd.push({
        merchant: row.merchant,
        amount: row.amount,
        currency: row.currency,
        date: row.date,
        category: CATEGORY_BY_ID[row.categoryId].label,
        notes: row.notes,
        folder: targetPocket,
        walletId,
        isIncome: row.isIncome,
        receiptImageId: null,
        createdAt: Date.now(),
      });
    }

    await commitExpensesTx(() => db.expenses.bulkAdd(rowsToAdd));
    setHistoryImportPreview(null);
    await reloadDb();
    const shiftedTo = revealSavedTransactions(
      rowsToAdd.map((r) => ({
        date: r.date,
        folder: r.folder,
        walletId: r.walletId,
        categoryId: categoryFromLabel(r.category, r.isIncome),
      })),
    );
    showToast(
      shiftedTo
        ? `Imported ${rowsToAdd.length} transaction(s) into "${targetPocket}". Showing ${shiftedTo}.`
        : `Imported ${rowsToAdd.length} transaction(s) into "${targetPocket}".`,
    );
  };

  // Cycle theme mode
  const cycleTheme = () => {
    updateSettings((prev) => ({
      ...prev,
      themeMode:
        prev.themeMode === 'system' ? 'dark' : prev.themeMode === 'dark' ? 'light' : 'system',
    }));
  };

  // Suppress unused import warnings for clean lint
  void deleteReceiptBlob;
  void OUTGOING_CATEGORIES;
  void currentMonthPrefix;
  void overallPeriodReport;

  return (
    <div className="min-h-[100dvh] bg-[#F6F7F5] text-[#141C18] dark:bg-[#0E1411] dark:text-[#E9EFEA]">
      <OfflineBanner label={t.offlineBanner} />

      {/* Top App Bar */}
      <header className="safe-top sticky top-0 z-40 border-b border-[#E2E7E3] bg-white/90 backdrop-blur-md dark:border-[#28332D] dark:bg-[#161E1A]/90">
        <div className="mx-auto flex h-14 max-w-6xl items-center justify-between gap-2 px-4">
          {/* Left: Brand + Pocket Switcher */}
          <div className="flex min-w-0 items-center gap-2.5">
            <CoinConquestLogo className="h-8 w-8 shrink-0 drop-shadow-sm" />
            <span className="hidden truncate text-sm font-extrabold tracking-tight text-[#0A4D3A] sm:inline dark:text-[#5AD4AC]">
              {t.appName}
            </span>
            <button
              type="button"
              onClick={() => setShowPocketSwitcher(true)}
              className="inline-flex min-h-[36px] max-w-[165px] shrink items-center gap-1.5 rounded-full border border-[#E2E7E3] bg-[#F6F7F5] px-3 text-xs font-bold text-[#141C18] transition hover:border-[#0F6A50]/40 dark:border-[#28332D] dark:bg-[#212B26] dark:text-[#E9EFEA]"
            >
              {activePocket ? (
                <span
                  className="flex h-4 w-4 shrink-0 items-center justify-center rounded-full text-white"
                  style={{backgroundColor: activePocket.color.accent}}
                >
                  <PocketIcon iconId={activePocket.iconId} className="h-2.5 w-2.5" />
                </span>
              ) : (
                <Layers className="h-3.5 w-3.5 shrink-0 text-[#0F6A50] dark:text-[#5AD4AC]" />
              )}
              <span className="truncate">{activePocketName ?? t.allPockets}</span>
              <ChevronDown className="h-3.5 w-3.5 shrink-0 opacity-60" />
            </button>
          </div>

          {/* Right: Install + Scan Mode Pill + Overflow Menu */}
          <div className="flex shrink-0 items-center gap-1.5">
            <div className="hidden sm:block">
              <PWAInstallButton label={t.installApp} />
            </div>
            <button
              type="button"
              onClick={() => setShowScanSettings(true)}
              className={`inline-flex min-h-[36px] shrink-0 items-center gap-1.5 rounded-full border px-2.5 text-[11px] font-bold transition ${
                isGeminiActive
                  ? 'border-[#C26B27]/35 bg-[#FCECD9] text-[#7C3F0E] dark:border-[#F2B066]/35 dark:bg-[#472C12] dark:text-[#FCECD9]'
                  : 'border-[#0F6A50]/25 bg-[#D5EDE3] text-[#053829] dark:border-[#5AD4AC]/30 dark:bg-[#154C3B] dark:text-[#C2F2E0]'
              }`}
            >
              {isGeminiActive ? (
                <Sparkles className="h-3.5 w-3.5 shrink-0" />
              ) : (
                <WifiOff className="h-3.5 w-3.5 shrink-0" />
              )}
              <span className="hidden whitespace-nowrap sm:inline">
                {isGeminiActive ? t.geminiAiScan : t.fastLocalScan}
              </span>
            </button>

            <div className="relative" ref={topMenuRef}>
              <button
                type="button"
                onClick={() => setTopMenuOpen((v) => !v)}
                aria-label="More options"
                className="flex h-9 w-9 items-center justify-center rounded-full text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]"
              >
                <MoreHorizontal className="h-5 w-5" />
              </button>

              {topMenuOpen && (
                <div className="absolute right-0 top-11 z-50 w-64 rounded-2xl border border-[#E2E7E3] bg-white p-1.5 shadow-2xl dark:border-[#28332D] dark:bg-[#161E1A]">
                  <button
                    type="button"
                    onClick={handleExportExcel}
                    className="flex min-h-[42px] w-full items-center gap-2.5 rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <FileSpreadsheet className="h-4 w-4 text-[#059669]" />
                    <span>{t.exportExcel}</span>
                  </button>
                  <button
                    type="button"
                    onClick={handleExportPdf}
                    className="flex min-h-[42px] w-full items-center gap-2.5 rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <FileDown className="h-4 w-4 text-[#B9382C]" />
                    <span>{t.exportPdf}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setTopMenuOpen(false);
                      importInputRef.current?.click();
                    }}
                    className="flex min-h-[42px] w-full items-center gap-2.5 rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <FileUp className="h-4 w-4 text-[#2B5EA7]" />
                    <span>{t.importHistory}</span>
                  </button>
                  <div className="my-1 border-t border-[#E2E7E3] dark:border-[#28332D]" />
                  {activePocketName && (
                    <button
                      type="button"
                      onClick={() => {
                        setTopMenuOpen(false);
                        setShowManageWallets(true);
                      }}
                      className="flex min-h-[42px] w-full items-center gap-2.5 rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                    >
                      <WalletIcon className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />
                      <span>{t.manageWallets}</span>
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => {
                      setTopMenuOpen(false);
                      setShowStartDayDialog(true);
                    }}
                    className="flex min-h-[42px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <span className="flex items-center gap-2.5">
                      <Calendar className="h-4 w-4 text-[#55625B] dark:text-[#A0B0A7]" />
                      <span>{t.monthlyStartDay}</span>
                    </span>
                    <span className="font-num text-[11px] opacity-70">
                      Day {settings.monthlyStartDay}
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setTopMenuOpen(false);
                      setShowLanguagePicker(true);
                    }}
                    className="flex min-h-[42px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <span className="flex items-center gap-2.5">
                      <Globe className="h-4 w-4 text-[#55625B] dark:text-[#A0B0A7]" />
                      <span>{t.language}</span>
                    </span>
                    <span className="text-[11px] uppercase opacity-70">{settings.language}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setTopMenuOpen(false);
                      setShowScanSettings(true);
                    }}
                    className="flex min-h-[42px] w-full items-center gap-2.5 rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <Sparkles className="h-4 w-4 text-[#C26B27] dark:text-[#F2B066]" />
                    <span>{t.scanSettings}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      cycleTheme();
                      setTopMenuOpen(false);
                    }}
                    className="flex min-h-[42px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <span className="flex items-center gap-2.5">
                      {settings.themeMode === 'dark' ? (
                        <Moon className="h-4 w-4" />
                      ) : (
                        <Sun className="h-4 w-4" />
                      )}
                      <span>Theme</span>
                    </span>
                    <span className="text-[11px] capitalize opacity-70">{settings.themeMode}</span>
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      </header>

      {/* Main Content (responsive 1-col mobile, 2-col 45/55 split on desktop) */}
      <main className="mx-auto max-w-6xl px-4 pb-28 pt-4">
        <div className="mb-3 sm:hidden">
          <PWAInstallButton label={t.installApp} />
        </div>

        <div className="grid grid-cols-1 gap-5 md:grid-cols-[0.45fr_0.55fr] md:items-start lg:gap-6">
          {/* LEFT COLUMN: Timeframe, Summary Card, Quick Actions, Scan Banner */}
          <div className="space-y-4 md:sticky md:top-[72px]">
            {/* Timeframe Segmented Control + Date Stepper */}
            <div className="space-y-2.5 rounded-2xl border border-[#E2E7E3] bg-white p-2.5 shadow-sm dark:border-[#28332D] dark:bg-[#161E1A]">
              <div className="grid grid-cols-3 rounded-xl bg-[#EDF0EC] p-1 dark:bg-[#212B26]">
                {(['DAILY', 'WEEKLY', 'MONTHLY'] as TimeframeMode[]).map((mode) => {
                  const active = timeframeMode === mode;
                  const label =
                    mode === 'DAILY' ? t.daily : mode === 'WEEKLY' ? t.weekly : t.monthly;
                  return (
                    <button
                      key={mode}
                      type="button"
                      onClick={() => handleSelectTimeframe(mode)}
                      className={`min-h-[34px] rounded-lg text-xs font-bold transition ${
                        active
                          ? 'bg-white text-[#0A4D3A] shadow-sm dark:bg-[#161E1A] dark:text-[#5AD4AC]'
                          : 'text-[#55625B] dark:text-[#A0B0A7]'
                      }`}
                    >
                      {label}
                    </button>
                  );
                })}
              </div>

              <div className="flex items-center justify-between gap-2 px-1">
                <button
                  type="button"
                  onClick={() => stepPeriod(-1)}
                  aria-label="Previous period"
                  className="flex h-9 w-9 items-center justify-center rounded-full text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]"
                >
                  <ChevronLeft className="h-4.5 w-4.5" />
                </button>
                <button
                  type="button"
                  onClick={jumpToToday}
                  className="min-w-0 flex-1 text-center"
                  title="Jump to current period"
                >
                  <p className="truncate text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                    {periodLabel}
                  </p>
                  {!isCurrentPeriod && (
                    <span className="text-[10px] font-semibold text-[#0F6A50] dark:text-[#5AD4AC]">
                      Tap to return to Today
                    </span>
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => stepPeriod(1)}
                  aria-label="Next period"
                  className="flex h-9 w-9 items-center justify-center rounded-full text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]"
                >
                  <ChevronRight className="h-4.5 w-4.5" />
                </button>
              </div>
            </div>

            {/* Hero Summary Card + Category Breakdown */}
            <SummaryCard
              t={t}
              timeframeMode={timeframeMode}
              periodLabel={periodLabel}
              primaryCurrency={primaryCurrency}
              periodTotalPrimary={periodTotalPrimary}
              otherCurrencyTotals={otherCurrencyTotals}
              periodIncomePrimary={periodIncomePrimary}
              otherIncomeCurrencyTotals={otherIncomeCurrencyTotals}
              periodNetPrimary={periodNetPrimary}
              transactionCount={scopedPeriodExpenses.length}
              pocketBudget={activePocket?.monthlyBudget ?? 0}
              pocketMonthlySpent={activePocket?.monthlySpent ?? 0}
              activePocketName={activePocketName}
              activePocketWallets={activePocketWallets}
              selectedWalletId={selectedWalletId}
              selectedWallet={selectedWallet}
              categoryBreakdown={categoryBreakdown}
              activeCategoryBudgetStatuses={activeCategoryBudgetStatuses}
              showWalletBreakdown={settings.showWalletBreakdown}
              showCategoryBreakdown={settings.showCategoryBreakdown}
              showIncomeSummary={settings.showIncomeSummary}
              showRemainingOrNet={settings.showRemainingOrNet}
              onToggleHeadlineMode={() =>
                updateSettings((prev) => ({
                  ...prev,
                  showRemainingOrNet: !prev.showRemainingOrNet,
                }))
              }
              onToggleWalletBreakdown={() =>
                updateSettings((prev) => ({
                  ...prev,
                  showWalletBreakdown: !prev.showWalletBreakdown,
                }))
              }
              onToggleCategoryBreakdown={() =>
                updateSettings((prev) => ({
                  ...prev,
                  showCategoryBreakdown: !prev.showCategoryBreakdown,
                }))
              }
              onToggleIncomeSummary={() =>
                updateSettings((prev) => ({
                  ...prev,
                  showIncomeSummary: !prev.showIncomeSummary,
                }))
              }
              onSelectWallet={setSelectedWalletId}
              onEditWallet={(wallet) =>
                setWalletDialog({
                  editingWalletId: wallet.id ?? null,
                  pocketName: wallet.pocketId,
                  initialName: wallet.name,
                  initialBudget: wallet.monthlyBudget,
                  initialColorHex: wallet.colorHex,
                })
              }
              onCreateWallet={() =>
                setWalletDialog({
                  editingWalletId: null,
                  pocketName: activePocketName ?? primaryPocketName,
                  initialName: '',
                  initialBudget: null,
                  initialColorHex: WALLET_COLOR_DEFAULT,
                })
              }
              onManageWallets={() => setShowManageWallets(true)}
              onOpenCategoryDrillDown={(catId) => setDrillDownCategoryId(catId)}
            />

            {/* Circular Quick Action Row */}
            <div className="grid grid-cols-4 gap-2 rounded-2xl border border-[#E2E7E3] bg-white p-3 shadow-sm dark:border-[#28332D] dark:bg-[#161E1A]">
              <button
                type="button"
                onClick={() => uploadInputRef.current?.click()}
                className="flex flex-col items-center gap-1.5 rounded-xl py-1 transition active:scale-95"
              >
                <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <ImagePlus className="h-5 w-5" />
                </span>
                <span className="text-[11px] font-semibold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.upload}
                </span>
              </button>
              <button
                type="button"
                onClick={() => cameraInputRef.current?.click()}
                className="flex flex-col items-center gap-1.5 rounded-xl py-1 transition active:scale-95"
              >
                <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <Camera className="h-5 w-5" />
                </span>
                <span className="text-[11px] font-semibold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.camera}
                </span>
              </button>
              <button
                type="button"
                onClick={() => setShowPasteModal(true)}
                className="flex flex-col items-center gap-1.5 rounded-xl py-1 transition active:scale-95"
              >
                <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <ClipboardPaste className="h-5 w-5" />
                </span>
                <span className="text-[11px] font-semibold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.paste}
                </span>
              </button>
              <button
                type="button"
                onClick={openManualForm}
                className="flex flex-col items-center gap-1.5 rounded-xl py-1 transition active:scale-95"
              >
                <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#0F6A50] text-white shadow-sm dark:bg-[#5AD4AC] dark:text-[#043828]">
                  <Plus className="h-5 w-5" />
                </span>
                <span className="text-[11px] font-semibold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.manual}
                </span>
              </button>
            </div>

            {/* Active Scan / Batch Progress Banner */}
            {scanProgress && (
              <div className="flex items-center gap-3 rounded-2xl border border-[#0F6A50]/30 bg-[#D5EDE3] p-3 text-[#053829] dark:border-[#5AD4AC]/30 dark:bg-[#154C3B] dark:text-[#C2F2E0]">
                <img
                  src={scanProgress.previewUrl}
                  alt="Scanning receipt"
                  className="h-12 w-12 shrink-0 rounded-xl object-cover"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2 text-xs font-bold">
                    <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    <span className="truncate">{scanProgress.label}</span>
                  </div>
                  <p className="mt-0.5 text-[11px] opacity-80">
                    Receipt {scanProgress.currentIndex} of {scanProgress.totalCount}
                  </p>
                </div>
              </div>
            )}
          </div>

          {/* RIGHT COLUMN: Transaction History */}
          <div className="space-y-3">
            {/* History Header */}
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                Transactions{' '}
                <span className="font-num text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                  ({filteredExpenses.length})
                </span>
              </h2>
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => setSearchOpen((v) => !v)}
                  aria-label="Search transactions"
                  className={`flex h-9 w-9 items-center justify-center rounded-full transition ${
                    searchOpen || searchQuery
                      ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                      : 'text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]'
                  }`}
                >
                  <Search className="h-4 w-4" />
                </button>
                {filteredExpenses.length > 0 && (
                  <button
                    type="button"
                    onClick={() => {
                      if (isSelectionMode) exitSelectionMode();
                      else setIsSelectionMode(true);
                    }}
                    className={`inline-flex min-h-[34px] items-center gap-1.5 rounded-full px-3 text-xs font-semibold transition ${
                      isSelectionMode
                        ? 'bg-[#0F6A50] text-white dark:bg-[#5AD4AC] dark:text-[#043828]'
                        : 'border border-[#E2E7E3] bg-white text-[#141C18] dark:border-[#28332D] dark:bg-[#161E1A] dark:text-[#E9EFEA]'
                    }`}
                  >
                    <CheckSquare className="h-3.5 w-3.5" />
                    <span>{isSelectionMode ? t.done : t.select}</span>
                  </button>
                )}
              </div>
            </div>

            {/* Collapsible Search & Category Filter */}
            {(searchOpen || searchQuery || selectedCategory) && (
              <div className="space-y-2 rounded-2xl border border-[#E2E7E3] bg-white p-3 dark:border-[#28332D] dark:bg-[#161E1A]">
                <div className="relative">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#55625B]" />
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder={t.searchPlaceholder}
                    className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] py-2 pl-9 pr-8 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                  />
                  {searchQuery && (
                    <button
                      type="button"
                      onClick={() => setSearchQuery('')}
                      className="absolute right-2 top-1/2 -translate-y-1/2 rounded-full p-1 text-[#55625B]"
                    >
                      <X className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
                <div className="no-scrollbar flex items-center gap-1.5 overflow-x-auto">
                  <button
                    type="button"
                    onClick={() => setSelectedCategory(null)}
                    className={`min-h-[30px] shrink-0 rounded-full px-2.5 text-[11px] font-semibold ${
                      selectedCategory == null
                        ? 'bg-[#0F6A50] text-white dark:bg-[#5AD4AC] dark:text-[#043828]'
                        : 'bg-[#EDF0EC] text-[#55625B] dark:bg-[#212B26] dark:text-[#A0B0A7]'
                    }`}
                  >
                    {t.all}
                  </button>
                  {Object.values(CATEGORY_BY_ID).map((cat) => (
                    <button
                      key={cat.id}
                      type="button"
                      onClick={() =>
                        setSelectedCategory((prev) => (prev === cat.id ? null : cat.id))
                      }
                      className={`min-h-[30px] shrink-0 rounded-full px-2.5 text-[11px] font-semibold transition ${
                        selectedCategory === cat.id
                          ? 'text-white'
                          : 'bg-[#EDF0EC] text-[#55625B] dark:bg-[#212B26] dark:text-[#A0B0A7]'
                      }`}
                      style={
                        selectedCategory === cat.id ? {backgroundColor: cat.accentHex} : undefined
                      }
                    >
                      {t.categories[cat.id]}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {/* Empty State */}
            {!isLoaded ? (
              <div className="flex items-center justify-center py-12">
                <Loader2 className="h-6 w-6 animate-spin text-[#0F6A50] dark:text-[#5AD4AC]" />
              </div>
            ) : filteredExpenses.length === 0 ? (
              <div className="rounded-3xl border border-dashed border-[#C9D1CC] bg-white/60 px-6 py-12 text-center dark:border-[#3E4C44] dark:bg-[#161E1A]/50">
                <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <WalletIcon className="h-6 w-6" />
                </div>
                <h3 className="text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.noTransactions}
                </h3>
                <p className="mx-auto mt-1 max-w-xs text-xs text-[#55625B] dark:text-[#A0B0A7]">
                  {t.noTransactionsHint}
                </p>
                {(searchQuery || selectedCategory || selectedWalletId != null) && (
                  <button
                    type="button"
                    onClick={() => {
                      setSearchQuery('');
                      setSelectedCategory(null);
                      setSelectedWalletId(null);
                    }}
                    className="mt-4 min-h-[38px] rounded-xl bg-[#D5EDE3] px-4 text-xs font-bold text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]"
                  >
                    {t.clearFilter}
                  </button>
                )}
              </div>
            ) : timeframeMode === 'DAILY' ? (
              <div className="space-y-2.5">
                {filteredExpenses.map((exp) => (
                  <ExpenseItemCard
                    key={exp.id}
                    expense={exp}
                    t={t}
                    locale={locale}
                    showPocketBadge={activePocketName == null}
                    wallet={exp.walletId != null ? walletMap.get(exp.walletId) : null}
                    isSelectionMode={isSelectionMode}
                    isSelected={exp.id != null && selectedExpenseIds.has(exp.id)}
                    onClick={() => {
                      if (isSelectionMode && exp.id != null) toggleSelectExpense(exp.id);
                      else openEditForm(exp);
                    }}
                    onLongPress={() => {
                      if (exp.id != null) toggleSelectExpense(exp.id);
                    }}
                    onThumbnailClick={() => setViewingExpense(exp)}
                  />
                ))}
              </div>
            ) : (
              /* Weekly & Monthly: date-grouped sections */
              <div className="space-y-4">
                {dailyGroups.map((group) => (
                  <section key={group.date} className="space-y-2">
                    <div className="sticky top-14 z-10 flex items-center justify-between rounded-xl bg-[#EDF0EC]/95 px-3 py-1.5 backdrop-blur-sm dark:bg-[#212B26]/95">
                      <span className="text-xs font-bold text-[#141C18] dark:text-[#E9EFEA]">
                        {formatFullDate(group.date, locale)}
                      </span>
                      <div className="font-num flex items-center gap-2 text-[11px] font-bold">
                        {group.incomePrimary > 0 && (
                          <span className="text-[#059669] dark:text-[#4ADE80]">
                            +{formatAmount(group.incomePrimary, group.primaryCurrency)}
                          </span>
                        )}
                        {group.subtotalPrimary > 0 && (
                          <span className="text-[#55625B] dark:text-[#A0B0A7]">
                            -{formatAmount(group.subtotalPrimary, group.primaryCurrency)}
                          </span>
                        )}
                      </div>
                    </div>
                    {group.expenses.map((exp) => (
                      <ExpenseItemCard
                        key={exp.id}
                        expense={exp}
                        t={t}
                        locale={locale}
                        showPocketBadge={activePocketName == null}
                        wallet={exp.walletId != null ? walletMap.get(exp.walletId) : null}
                        isSelectionMode={isSelectionMode}
                        isSelected={exp.id != null && selectedExpenseIds.has(exp.id)}
                        onClick={() => {
                          if (isSelectionMode && exp.id != null) toggleSelectExpense(exp.id);
                          else openEditForm(exp);
                        }}
                        onLongPress={() => {
                          if (exp.id != null) toggleSelectExpense(exp.id);
                        }}
                        onThumbnailClick={() => setViewingExpense(exp)}
                      />
                    ))}
                  </section>
                ))}
              </div>
            )}
          </div>
        </div>
      </main>

      {/* Hidden File Inputs */}
      <input
        ref={uploadInputRef}
        type="file"
        accept="image/*"
        multiple
        className="hidden"
        onChange={(e) => {
          const files = Array.from(e.target.files ?? []);
          e.target.value = '';
          if (files.length > 0) handleIncomingImages(files);
        }}
      />
      <input
        ref={cameraInputRef}
        type="file"
        accept="image/*"
        capture="environment"
        className="hidden"
        onChange={(e) => {
          const files = Array.from(e.target.files ?? []);
          e.target.value = '';
          if (files.length > 0) handleIncomingImages(files);
        }}
      />
      <input
        ref={importInputRef}
        type="file"
        accept=".csv,.tsv,.xlsx,text/csv,text/tab-separated-values,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          e.target.value = '';
          if (f) handleImportFileChosen(f);
        }}
      />

      {/* Floating Bulk Selection Action Bar (v1.1 Upgrade #4) */}
      {isSelectionMode && (
        <div className="safe-bottom fixed inset-x-0 bottom-0 z-50 border-t border-[#E2E7E3] bg-white/95 px-4 py-3 shadow-2xl backdrop-blur-md dark:border-[#28332D] dark:bg-[#161E1A]/95">
          <div className="mx-auto flex max-w-2xl items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={handleSelectAllVisible}
                className="min-h-[40px] rounded-xl bg-[#EDF0EC] px-3 text-xs font-bold text-[#141C18] dark:bg-[#212B26] dark:text-[#E9EFEA]"
              >
                {t.selectAll}
              </button>
              <span className="font-num text-xs font-bold text-[#55625B] dark:text-[#A0B0A7]">
                {selectedExpenseIds.size} {t.selectedCount}
              </span>
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={selectedExpenseIds.size === 0}
                onClick={() => setShowBulkEditDialog(true)}
                className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-[#0F6A50] px-3.5 text-xs font-bold text-white disabled:opacity-40 dark:bg-[#5AD4AC] dark:text-[#043828]"
              >
                <Pencil className="h-3.5 w-3.5" />
                <span>{t.edit}</span>
              </button>
              <button
                type="button"
                disabled={selectedExpenseIds.size === 0}
                onClick={() => setShowBulkDeleteDialog(true)}
                className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-[#B9382C] px-3.5 text-xs font-bold text-white disabled:opacity-40"
              >
                <Trash2 className="h-3.5 w-3.5" />
                <span>{t.bulkDelete}</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Undo Snackbar */}
      {undoState && !isSelectionMode && (
        <div className="safe-bottom fixed inset-x-0 bottom-4 z-50 flex justify-center px-4">
          <div className="flex w-full max-w-md items-center justify-between gap-3 rounded-2xl bg-[#141C18] px-4 py-3 text-sm text-white shadow-2xl dark:bg-[#E9EFEA] dark:text-[#141C18]">
            <span className="truncate font-medium">{undoState.message}</span>
            <button
              type="button"
              onClick={handleUndoDelete}
              className="shrink-0 rounded-lg bg-[#0F6A50] px-3 py-1.5 text-xs font-bold text-white dark:bg-[#0A4D3A]"
            >
              {t.undo}
            </button>
          </div>
        </div>
      )}

      {/* Toast */}
      {toast && !undoState && !isSelectionMode && (
        <div className="safe-bottom pointer-events-none fixed inset-x-0 bottom-4 z-50 flex justify-center px-4">
          <div className="rounded-full bg-[#141C18]/92 px-4 py-2 text-xs font-semibold text-white shadow-lg dark:bg-[#E9EFEA] dark:text-[#141C18]">
            {toast}
          </div>
        </div>
      )}

      {/* MODALS & SHEETS */}
      {showPocketSwitcher && (
        <PocketSwitcherSheet
          t={t}
          pockets={pocketSummaries}
          activePocketName={activePocketName}
          overallPrimaryCurrency={overallSummaryAllTime.primaryCurrency}
          overallTotalPrimary={
            overallSummaryAllTime.currencyTotals.find(
              (c) => c.currency === overallSummaryAllTime.primaryCurrency,
            )?.total ?? 0
          }
          overallOtherCurrencyTotals={overallSummaryAllTime.currencyTotals
            .filter((c) => c.currency !== overallSummaryAllTime.primaryCurrency)
            .map((c) => ({currency: c.currency, total: c.total}))}
          overallTransactionCount={expenses.length}
          onSelectPocket={(name) => updateSettings((prev) => ({...prev, activePocketName: name}))}
          onCreatePocket={() => {
            setShowPocketSwitcher(false);
            setPocketDialog({
              editingName: null,
              initialName: '',
              initialIconId: 'wallet',
              initialColorId: 'emerald',
              initialCurrency: activePocket?.currency ?? 'IDR',
              initialBudget: 0,
            });
          }}
          onEditPocket={(pocket) => {
            setShowPocketSwitcher(false);
            setPocketDialog({
              editingName: pocket.name,
              initialName: pocket.name,
              initialIconId: pocket.iconId,
              initialColorId: pocket.color.id,
              initialCurrency: pocket.currency,
              initialBudget: pocket.monthlyBudget,
            });
          }}
          onDeletePocket={(pocket) => {
            setShowPocketSwitcher(false);
            setPendingDeletePocket(pocket);
          }}
          onClose={() => setShowPocketSwitcher(false)}
        />
      )}

      {pocketDialog && (
        <PocketEditorDialog
          t={t}
          state={pocketDialog}
          existingNames={availablePockets}
          onSave={handleSavePocket}
          onClose={() => {
            quickCreatePocketCallbackRef.current = null;
            setPocketDialog(null);
          }}
        />
      )}

      {pendingDeletePocket && (
        <DeletePocketDialog
          t={t}
          pocket={pendingDeletePocket}
          onConfirm={handleConfirmDeletePocket}
          onClose={() => setPendingDeletePocket(null)}
        />
      )}

      {showManageWallets && activePocketName && (
        <ManageWalletsSheet
          t={t}
          pocketName={activePocketName}
          wallets={activePocketWallets}
          currency={activePocket?.currency ?? 'IDR'}
          onCreateWallet={() =>
            setWalletDialog({
              editingWalletId: null,
              pocketName: activePocketName,
              initialName: '',
              initialBudget: null,
              initialColorHex: WALLET_COLOR_DEFAULT,
            })
          }
          onEditWallet={(wallet) =>
            setWalletDialog({
              editingWalletId: wallet.id ?? null,
              pocketName: wallet.pocketId,
              initialName: wallet.name,
              initialBudget: wallet.monthlyBudget,
              initialColorHex: wallet.colorHex,
            })
          }
          onDeleteWallet={(wallet) => setPendingDeleteWallet(wallet)}
          onClose={() => setShowManageWallets(false)}
        />
      )}

      {walletDialog && (
        <WalletEditorDialog
          t={t}
          state={walletDialog}
          currency={pocketCurrencies[walletDialog.pocketName.toLowerCase()] ?? 'IDR'}
          onSave={handleSaveWallet}
          onClose={() => {
            quickCreateWalletCallbackRef.current = null;
            setWalletDialog(null);
          }}
        />
      )}

      {pendingDeleteWallet && (
        <DeleteWalletDialog
          t={t}
          wallet={pendingDeleteWallet}
          onConfirm={handleConfirmDeleteWallet}
          onClose={() => setPendingDeleteWallet(null)}
        />
      )}

      {formState && (
        <ExpenseFormSheet
          t={t}
          form={formState}
          pockets={availablePockets}
          pocketCurrencies={pocketCurrencies}
          walletsByPocket={walletsByPocket}
          exchangeRates={settings.exchangeRates}
          onRefreshRates={() => refreshRates(true)}
          onChange={setFormState}
          onQuickCreatePocket={() => {
            quickCreatePocketCallbackRef.current = (newName) => {
              setFormState((prev) => (prev ? {...prev, folder: newName, walletId: null} : null));
            };
            setPocketDialog({
              editingName: null,
              initialName: '',
              initialIconId: 'wallet',
              initialColorId: 'emerald',
              initialCurrency: formState.currency || 'IDR',
              initialBudget: 0,
            });
          }}
          onQuickCreateWallet={(pocketName) => {
            quickCreateWalletCallbackRef.current = (wid) => {
              setFormState((prev) => (prev ? {...prev, walletId: wid} : null));
            };
            setWalletDialog({
              editingWalletId: null,
              pocketName,
              initialName: '',
              initialBudget: null,
              initialColorHex: WALLET_COLOR_DEFAULT,
            });
          }}
          onViewReceipt={(url) =>
            setDirectViewerImage({url, title: formState.merchant || 'Receipt preview'})
          }
          onSave={handleSaveForm}
          onDelete={
            formState.editingId != null
              ? () => {
                  const found = expenses.find((e) => e.id === formState.editingId);
                  if (found) setPendingDeleteExpense(found);
                }
              : undefined
          }
          onClose={() => {
            if (formState.previewUrl) URL.revokeObjectURL(formState.previewUrl);
            setFormState(null);
          }}
        />
      )}

      {batchReview && (
        <BatchReviewDialog
          t={t}
          targetFolder={batchReview.targetFolder}
          items={batchReview.items}
          isSaving={batchReview.isSaving}
          pockets={availablePockets}
          pocketCurrencies={pocketCurrencies}
          walletsByPocket={walletsByPocket}
          exchangeRates={settings.exchangeRates}
          onRefreshRates={() => refreshRates(true)}
          onChangeTargetFolder={(pocket) =>
            setBatchReview((prev) =>
              prev
                ? {
                    ...prev,
                    targetFolder: pocket,
                    items: prev.items.map((it) => ({...it, folder: pocket, walletId: null})),
                  }
                : null,
            )
          }
          onUpdateItem={(id, patch) =>
            setBatchReview((prev) =>
              prev
                ? {
                    ...prev,
                    items: prev.items.map((it) => (it.id === id ? {...it, ...patch} : it)),
                  }
                : null,
            )
          }
          onRemoveItem={(id) =>
            setBatchReview((prev) => {
              if (!prev) return null;
              const found = prev.items.find((it) => it.id === id);
              if (found) URL.revokeObjectURL(found.previewUrl);
              const remaining = prev.items.filter((it) => it.id !== id);
              return remaining.length === 0 ? null : {...prev, items: remaining};
            })
          }
          onQuickCreatePocket={() => {
            quickCreatePocketCallbackRef.current = (newName) => {
              setBatchReview((prev) =>
                prev
                  ? {
                      ...prev,
                      targetFolder: newName,
                      items: prev.items.map((it) => ({...it, folder: newName, walletId: null})),
                    }
                  : null,
              );
            };
            setPocketDialog({
              editingName: null,
              initialName: '',
              initialIconId: 'wallet',
              initialColorId: 'emerald',
              initialCurrency: 'IDR',
              initialBudget: 0,
            });
          }}
          onQuickCreateWallet={(pocketName) => {
            quickCreateWalletCallbackRef.current = (wid) => {
              setBatchReview((prev) =>
                prev
                  ? {
                      ...prev,
                      items: prev.items.map((it) =>
                        it.folder.toLowerCase() === pocketName.toLowerCase() && it.walletId == null
                          ? {...it, walletId: wid}
                          : it,
                      ),
                    }
                  : null,
              );
            };
            setWalletDialog({
              editingWalletId: null,
              pocketName,
              initialName: '',
              initialBudget: null,
              initialColorHex: WALLET_COLOR_DEFAULT,
            });
          }}
          onZoomImage={(url, title) => setDirectViewerImage({url, title})}
          onSaveAll={handleSaveBatch}
          onClose={() => {
            batchReview.items.forEach((it) => URL.revokeObjectURL(it.previewUrl));
            setBatchReview(null);
          }}
        />
      )}

      {viewingExpense && (
        <ReceiptViewerDialog
          t={t}
          locale={locale}
          expense={viewingExpense}
          onEdit={() => {
            const target = viewingExpense;
            setViewingExpense(null);
            openEditForm(target);
          }}
          onDelete={() => setPendingDeleteExpense(viewingExpense)}
          onClose={() => setViewingExpense(null)}
        />
      )}

      {directViewerImage && (
        <ReceiptViewerDialog
          t={t}
          locale={locale}
          directImageUrl={directViewerImage.url}
          titleOverride={directViewerImage.title}
          onClose={() => setDirectViewerImage(null)}
        />
      )}

      {pendingDeleteExpense && (
        <DeleteExpenseDialog
          t={t}
          expense={pendingDeleteExpense}
          onConfirm={handleConfirmDeleteExpense}
          onClose={() => setPendingDeleteExpense(null)}
        />
      )}

      {drillDownCategoryId && (
        <CategoryDrillDownSheet
          t={t}
          locale={locale}
          categoryId={drillDownCategoryId}
          periodLabel={periodLabel}
          pocketName={activePocketName}
          primaryCurrency={primaryCurrency}
          expenses={scopedPeriodExpenses}
          budgetStatus={activeCategoryBudgetStatuses[drillDownCategoryId]}
          walletMap={walletMap}
          onSaveCategoryBudget={(budget) => handleSaveCategoryBudget(drillDownCategoryId, budget)}
          onClickExpense={(exp) => openEditForm(exp)}
          onClose={() => setDrillDownCategoryId(null)}
        />
      )}

      {showBulkEditDialog && (
        <BulkEditDialog
          t={t}
          selectedCount={selectedExpenseIds.size}
          pockets={availablePockets}
          walletsByPocket={walletsByPocket}
          onApply={handleBulkEditApply}
          onClose={() => setShowBulkEditDialog(false)}
        />
      )}

      {showBulkDeleteDialog && (
        <BulkDeleteConfirmDialog
          t={t}
          count={selectedExpenseIds.size}
          onConfirm={handleBulkDeleteConfirm}
          onClose={() => setShowBulkDeleteDialog(false)}
        />
      )}

      {showScanSettings && (
        <ScanSettingsDialog
          t={t}
          apiKey={settings.geminiApiKey}
          modelName={settings.geminiModel}
          preferOfflineMode={settings.preferOfflineMode}
          onSave={({apiKey, modelName, preferOfflineMode}) => {
            updateSettings((prev) => ({
              ...prev,
              geminiApiKey: apiKey,
              geminiModel: modelName,
              preferOfflineMode,
            }));
            setShowScanSettings(false);
            showToast(apiKey && !preferOfflineMode ? 'Gemini AI Scan enabled.' : 'Fast Scan (Offline OCR) active.');
          }}
          onClose={() => setShowScanSettings(false)}
        />
      )}

      {showLanguagePicker && (
        <LanguagePickerDialog
          t={t}
          selectedLanguage={settings.language}
          onSelect={(code) => updateSettings((prev) => ({...prev, language: code}))}
          onClose={() => setShowLanguagePicker(false)}
        />
      )}

      {showStartDayDialog && (
        <MonthlyStartDayDialog
          t={t}
          locale={locale}
          currentDay={settings.monthlyStartDay}
          onSave={(day) => {
            updateSettings((prev) => ({...prev, monthlyStartDay: day}));
            setSelectedMonth(cycleStartMonthForDate(todayIso(), day));
            showToast(`Monthly cycle now starts on day ${day}.`);
          }}
          onClose={() => setShowStartDayDialog(false)}
        />
      )}

      {showPasteModal && (
        <PasteZoneModal
          t={t}
          onImagePasted={(blobs) => handleIncomingImages(blobs)}
          onClose={() => setShowPasteModal(false)}
        />
      )}

      {historyImportPreview && (
        <HistoryImportPreviewDialog
          t={t}
          preview={historyImportPreview.result}
          pockets={availablePockets}
          selectedPocket={historyImportPreview.targetPocket}
          isImporting={historyImportPreview.isImporting}
          onSelectPocket={(name) =>
            setHistoryImportPreview((prev) => (prev ? {...prev, targetPocket: name} : null))
          }
          onConfirm={handleConfirmHistoryImport}
          onClose={() => setHistoryImportPreview(null)}
        />
      )}
    </div>
  );
}
