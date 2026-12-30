import {ArrowLeftRight, Check, MoreHorizontal, Plus} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  CATEGORY_BY_ID,
  getBudgetHealthStatus,
  type CategoryBreakdownItem,
  type CategoryBudgetStatus,
  type CurrencyTotal,
  type ExpenseCategoryId,
  type TimeframeMode,
  type Wallet,
  type WalletSummary,
} from '../types/models';
import {formatAmount} from '../utils/currency';
import {BudgetHealthBar, getBudgetBarColor} from './BudgetHealthBar';

export function SummaryCard({
  t,
  timeframeMode,
  periodLabel,
  primaryCurrency,
  periodTotalPrimary,
  otherCurrencyTotals,
  periodIncomePrimary,
  otherIncomeCurrencyTotals,
  periodNetPrimary,
  transactionCount,
  pocketBudget,
  pocketMonthlySpent,
  activePocketName,
  activePocketWallets,
  selectedWalletId,
  selectedWallet,
  categoryBreakdown,
  activeCategoryBudgetStatuses,
  showWalletBreakdown,
  showCategoryBreakdown,
  showIncomeSummary,
  showRemainingOrNet,
  onToggleHeadlineMode,
  onToggleWalletBreakdown,
  onToggleCategoryBreakdown,
  onToggleIncomeSummary,
  onSelectWallet,
  onEditWallet,
  onCreateWallet,
  onManageWallets,
  onOpenCategoryDrillDown,
}: {
  t: TranslationKeys;
  timeframeMode: TimeframeMode;
  periodLabel: string;
  primaryCurrency: string;
  periodTotalPrimary: number;
  otherCurrencyTotals: CurrencyTotal[];
  periodIncomePrimary: number;
  otherIncomeCurrencyTotals: CurrencyTotal[];
  periodNetPrimary: number;
  transactionCount: number;
  pocketBudget: number;
  pocketMonthlySpent: number;
  activePocketName: string | null;
  activePocketWallets: WalletSummary[];
  selectedWalletId: number | null;
  selectedWallet: WalletSummary | null;
  categoryBreakdown: CategoryBreakdownItem[];
  activeCategoryBudgetStatuses: Partial<Record<ExpenseCategoryId, CategoryBudgetStatus>>;
  showWalletBreakdown: boolean;
  showCategoryBreakdown: boolean;
  showIncomeSummary: boolean;
  showRemainingOrNet: boolean;
  onToggleHeadlineMode: () => void;
  onToggleWalletBreakdown: () => void;
  onToggleCategoryBreakdown: () => void;
  onToggleIncomeSummary: () => void;
  onSelectWallet: (id: number | null) => void;
  onEditWallet: (wallet: Wallet) => void;
  onCreateWallet: () => void;
  onManageWallets: () => void;
  onOpenCategoryDrillDown: (catId: ExpenseCategoryId) => void;
}) {
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);
  const pressTimerRef = useRef<number | null>(null);

  useEffect(() => {
    if (!menuOpen) return;
    const onDocClick = (e: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, [menuOpen]);

  // Budget hero calculation
  const effectiveBudget =
    selectedWallet && selectedWallet.hasBudget ? selectedWallet.budgetAmount : pocketBudget;
  const effectiveBudgetSpent =
    selectedWallet && selectedWallet.hasBudget ? selectedWallet.monthlySpent : pocketMonthlySpent;
  const hasBudget = effectiveBudget > 0;
  const budgetRatio = hasBudget ? effectiveBudgetSpent / effectiveBudget : 0;
  const budgetStatus = getBudgetHealthStatus(budgetRatio);
  const remaining = effectiveBudget - effectiveBudgetSpent;

  const canFlipToRemaining = hasBudget && timeframeMode === 'MONTHLY';
  const isShowingFlipped = showRemainingOrNet;

  let heroLabel = t.totalSpending;
  let heroAmountText = formatAmount(periodTotalPrimary, primaryCurrency);
  let heroAmountColorClass = 'text-white';

  if (isShowingFlipped) {
    if (canFlipToRemaining) {
      heroLabel = remaining < 0 ? t.overBudget : t.remainingBudget;
      heroAmountText =
        remaining < 0
          ? `-${formatAmount(Math.abs(remaining), primaryCurrency)}`
          : formatAmount(remaining, primaryCurrency);
      heroAmountColorClass = remaining < 0 ? 'text-[#FECACA]' : 'text-[#BBF7D0]';
    } else {
      heroLabel = t.netCashflow;
      const prefix = periodNetPrimary > 0 ? '+' : periodNetPrimary < 0 ? '-' : '';
      heroAmountText = `${prefix}${formatAmount(Math.abs(periodNetPrimary), primaryCurrency)}`;
      heroAmountColorClass =
        periodNetPrimary > 0
          ? 'text-[#BBF7D0]'
          : periodNetPrimary < 0
            ? 'text-[#FECACA]'
            : 'text-white';
    }
  }

  const startWalletLongPress = (wallet: Wallet) => {
    cancelWalletLongPress();
    pressTimerRef.current = window.setTimeout(() => {
      onEditWallet(wallet);
    }, 520);
  };

  const cancelWalletLongPress = () => {
    if (pressTimerRef.current != null) {
      window.clearTimeout(pressTimerRef.current);
      pressTimerRef.current = null;
    }
  };

  const showSecondaryTotals = otherCurrencyTotals.length > 0 || otherIncomeCurrencyTotals.length > 0;

  return (
    <div className="space-y-3">
      {/* Hero Emerald Gradient Card */}
      <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#158565] via-[#0F6A50] to-[#0A4D3A] p-5 text-white shadow-lg shadow-[#0A4D3A]/20">
        <div className="pointer-events-none absolute -right-12 -top-12 h-40 w-40 rounded-full bg-white/10 blur-2xl" />
        <div className="pointer-events-none absolute -bottom-16 -left-10 h-36 w-36 rounded-full bg-[#5AD4AC]/15 blur-2xl" />

        {/* Header Row */}
        <div className="relative flex items-center justify-between gap-2">
          <div className="min-w-0">
            <p className="truncate text-xs font-medium text-emerald-100/90">
              {selectedWallet
                ? `${selectedWallet.wallet.name} • ${periodLabel}`
                : `${activePocketName ?? t.allPockets} • ${periodLabel}`}
            </p>
          </div>

          <div className="relative" ref={menuRef}>
            <button
              type="button"
              onClick={() => setMenuOpen((v) => !v)}
              aria-label="Summary display options"
              className="flex h-9 w-9 items-center justify-center rounded-full bg-white/10 text-white transition hover:bg-white/20"
            >
              <MoreHorizontal className="h-4 w-4" />
            </button>
            {menuOpen && (
              <div className="absolute right-0 top-10 z-30 w-60 rounded-2xl border border-[#E2E7E3] bg-white p-1.5 text-[#141C18] shadow-xl dark:border-[#28332D] dark:bg-[#161E1A] dark:text-[#E9EFEA]">
                <button
                  type="button"
                  onClick={() => {
                    onToggleHeadlineMode();
                    setMenuOpen(false);
                  }}
                  className="flex min-h-[40px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                >
                  <span>
                    {canFlipToRemaining
                      ? `Headline: ${t.remainingBudget}`
                      : `Headline: ${t.netCashflow}`}
                  </span>
                  {showRemainingOrNet && <Check className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    onToggleIncomeSummary();
                    setMenuOpen(false);
                  }}
                  className="flex min-h-[40px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                >
                  <span>{t.showIncomeSummary}</span>
                  {showIncomeSummary && <Check className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />}
                </button>
                {activePocketName != null && (
                  <button
                    type="button"
                    onClick={() => {
                      onToggleWalletBreakdown();
                      setMenuOpen(false);
                    }}
                    className="flex min-h-[40px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                  >
                    <span>{t.showWalletBreakdown}</span>
                    {showWalletBreakdown && <Check className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />}
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => {
                    onToggleCategoryBreakdown();
                    setMenuOpen(false);
                  }}
                  className="flex min-h-[40px] w-full items-center justify-between rounded-xl px-3 text-left text-xs font-semibold hover:bg-[#EDF0EC] dark:hover:bg-[#212B26]"
                >
                  <span>{t.showCategoryBreakdown}</span>
                  {showCategoryBreakdown && <Check className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />}
                </button>
                {activePocketName != null && (
                  <>
                    <div className="my-1 border-t border-[#E2E7E3] dark:border-[#28332D]" />
                    <button
                      type="button"
                      onClick={() => {
                        setMenuOpen(false);
                        onManageWallets();
                      }}
                      className="flex min-h-[40px] w-full items-center rounded-xl px-3 text-left text-xs font-semibold text-[#0F6A50] hover:bg-[#D5EDE3]/60 dark:text-[#5AD4AC] dark:hover:bg-[#154C3B]/60"
                    >
                      {t.manageWallets}
                    </button>
                  </>
                )}
              </div>
            )}
          </div>
        </div>

        {/* Tap-to-flip Headline (v1.1 Upgrade #2) */}
        <button
          type="button"
          onClick={onToggleHeadlineMode}
          className="relative mt-2 w-full rounded-2xl text-left transition active:scale-[0.99]"
          aria-label={t.tapToFlipHint}
        >
          <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-100/90">
            <span>{heroLabel}</span>
            <ArrowLeftRight className="h-3 w-3 opacity-75" />
            <span className="ml-auto text-[11px] font-medium text-emerald-100/75">
              {transactionCount} tx
            </span>
          </div>
          <div
            className={`font-num mt-1 truncate text-3xl font-bold tracking-tight sm:text-[34px] ${heroAmountColorClass}`}
          >
            {heroAmountText}
          </div>
        </button>

        {/* Secondary currencies note (no false auto-conversion) */}
        {showSecondaryTotals && (
          <div className="relative mt-1.5 flex flex-wrap gap-x-3 gap-y-0.5 text-[11px] font-medium text-emerald-100/85 font-num">
            {otherCurrencyTotals.map((ct) => (
              <span key={`exp-${ct.currency}`}>
                {formatAmount(ct.total, ct.currency)}
              </span>
            ))}
            {otherIncomeCurrencyTotals.map((ct) => (
              <span key={`inc-${ct.currency}`} className="text-[#BBF7D0]">
                +{formatAmount(ct.total, ct.currency)}
              </span>
            ))}
          </div>
        )}

        {/* Secondary pills: Income / Net or Spent / Budget */}
        {(showIncomeSummary || isShowingFlipped) && (
          <div className="relative mt-3 flex flex-wrap items-center gap-2">
            {isShowingFlipped && (
              <span className="font-num inline-flex items-center gap-1 rounded-full bg-white/15 px-2.5 py-1 text-[11px] font-semibold text-white">
                {t.spent}: {formatAmount(periodTotalPrimary, primaryCurrency)}
              </span>
            )}
            {showIncomeSummary && (periodIncomePrimary > 0 || !isShowingFlipped) && (
              <span className="font-num inline-flex items-center gap-1 rounded-full bg-[#4ADE80]/20 px-2.5 py-1 text-[11px] font-semibold text-[#DCFCE7]">
                {t.income}: +{formatAmount(periodIncomePrimary, primaryCurrency)}
              </span>
            )}
            {showIncomeSummary && !isShowingFlipped && (periodIncomePrimary > 0 || periodTotalPrimary > 0) && (
              <span
                className={`font-num inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-[11px] font-semibold ${
                  periodNetPrimary < 0
                    ? 'bg-[#F87171]/25 text-[#FEE2E2]'
                    : 'bg-white/15 text-emerald-50'
                }`}
              >
                {t.netCashflow}: {periodNetPrimary > 0 ? '+' : periodNetPrimary < 0 ? '-' : ''}
                {formatAmount(Math.abs(periodNetPrimary), primaryCurrency)}
              </span>
            )}
          </div>
        )}

        {/* Monthly Budget Bar */}
        {hasBudget && (
          <div className="relative mt-3.5 space-y-1.5">
            <div className="flex items-center justify-between text-[11px] font-semibold text-emerald-50/95">
              <span>
                {selectedWallet?.hasBudget ? selectedWallet.wallet.name : t.monthlyBudget}{' '}
                <span className="font-num opacity-90">
                  ({Math.round(budgetRatio * 100)}%)
                </span>
              </span>
              <span className="font-num">
                {formatAmount(effectiveBudgetSpent, primaryCurrency)} /{' '}
                {formatAmount(effectiveBudget, primaryCurrency)}
              </span>
            </div>
            <BudgetHealthBar ratio={budgetRatio} status={budgetStatus} onHero heightClass="h-2" />
          </div>
        )}

        {/* Per-Pocket Wallet Filter Chips (inside Hero Card) */}
        {showWalletBreakdown && activePocketName != null && (
          <div className="relative mt-3.5 border-t border-white/15 pt-3">
            <div className="no-scrollbar flex items-center gap-1.5 overflow-x-auto pb-0.5">
              <button
                type="button"
                onClick={() => onSelectWallet(null)}
                className={`inline-flex min-h-[34px] shrink-0 items-center rounded-full px-3 text-xs font-semibold transition ${
                  selectedWalletId == null
                    ? 'bg-white text-[#0A4D3A]'
                    : 'bg-white/12 text-white hover:bg-white/20'
                }`}
              >
                {t.all}
              </button>
              {activePocketWallets.map((ws) => {
                const isSelected = selectedWalletId === ws.wallet.id;
                const pct = Math.round(ws.periodPercentage * 100);
                return (
                  <button
                    key={ws.wallet.id}
                    type="button"
                    onClick={() => onSelectWallet(isSelected ? null : ws.wallet.id ?? null)}
                    onContextMenu={(e) => {
                      e.preventDefault();
                      onEditWallet(ws.wallet);
                    }}
                    onPointerDown={() => startWalletLongPress(ws.wallet)}
                    onPointerUp={cancelWalletLongPress}
                    onPointerLeave={cancelWalletLongPress}
                    onPointerCancel={cancelWalletLongPress}
                    className={`inline-flex min-h-[34px] shrink-0 items-center gap-1.5 rounded-full px-3 text-xs font-semibold transition ${
                      isSelected
                        ? 'bg-white text-[#0A4D3A]'
                        : 'bg-white/12 text-white hover:bg-white/20'
                    }`}
                  >
                    <span
                      className="h-2 w-2 shrink-0 rounded-full ring-1 ring-white/40"
                      style={{backgroundColor: ws.wallet.colorHex}}
                    />
                    <span className="max-w-[110px] truncate">{ws.wallet.name}</span>
                    {ws.periodSpent > 0 && (
                      <span className="font-num text-[10px] opacity-80">{pct}%</span>
                    )}
                  </button>
                );
              })}
              <button
                type="button"
                onClick={onCreateWallet}
                aria-label={t.newWallet}
                className="inline-flex h-[34px] w-[34px] shrink-0 items-center justify-center rounded-full bg-white/15 text-white transition hover:bg-white/25"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>

            {/* Wallet Share progress bar when a wallet is selected */}
            {selectedWallet && (
              <div className="mt-2.5 flex items-center gap-2 text-[11px] font-medium text-emerald-50/90">
                <span className="shrink-0">{t.walletShare}</span>
                <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-white/20">
                  <div
                    className="h-full rounded-full transition-all duration-300"
                    style={{
                      width: `${Math.min(100, Math.round(selectedWallet.periodPercentage * 100))}%`,
                      backgroundColor: selectedWallet.wallet.colorHex || '#4ADE80',
                    }}
                  />
                </div>
                <span className="font-num shrink-0 font-semibold">
                  {Math.round(selectedWallet.periodPercentage * 100)}%
                </span>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Clickable Category Breakdown Card */}
      {showCategoryBreakdown && categoryBreakdown.length > 0 && (
        <div className="rounded-2xl border border-[#E2E7E3] bg-white p-4 shadow-sm dark:border-[#28332D] dark:bg-[#161E1A]">
          <div className="mb-2.5 flex items-center justify-between">
            <h3 className="text-xs font-bold uppercase tracking-wider text-[#55625B] dark:text-[#A0B0A7]">
              {t.categoryBreakdown}
            </h3>
            <span className="font-num text-[11px] font-medium text-[#55625B] dark:text-[#A0B0A7]">
              {primaryCurrency}
            </span>
          </div>

          {/* Stacked Bar */}
          <div className="mb-3 flex h-2.5 w-full overflow-hidden rounded-full bg-[#EDF0EC] dark:bg-[#212B26]">
            {categoryBreakdown.map((item) => (
              <button
                key={item.categoryId}
                type="button"
                onClick={() => onOpenCategoryDrillDown(item.categoryId)}
                title={`${t.categories[item.categoryId]} (${Math.round(item.percentage * 100)}%)`}
                className="h-full transition-opacity hover:opacity-85"
                style={{
                  width: `${Math.max(2, item.percentage * 100)}%`,
                  backgroundColor: CATEGORY_BY_ID[item.categoryId].accentHex,
                }}
              />
            ))}
          </div>

          {/* Category Chips */}
          <div className="flex flex-wrap gap-2">
            {categoryBreakdown.map((item) => {
              const cat = CATEGORY_BY_ID[item.categoryId];
              const bStatus = activeCategoryBudgetStatuses[item.categoryId];
              const isWarn = bStatus && bStatus.healthStatus === 'WARNING';
              const isOver = bStatus && bStatus.healthStatus === 'OVER_BUDGET';
              return (
                <button
                  key={item.categoryId}
                  type="button"
                  onClick={() => onOpenCategoryDrillDown(item.categoryId)}
                  className={`inline-flex min-h-[34px] items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-semibold transition active:scale-[0.98] ${
                    isOver
                      ? 'border-[#DC4C41]/50 bg-[#FEE2E2]/70 text-[#991B1B] dark:border-[#F28B82]/40 dark:bg-[#461F1B] dark:text-[#FECACA]'
                      : isWarn
                        ? 'border-[#D97706]/50 bg-[#FEF3C7]/70 text-[#92400E] dark:border-[#F2B066]/40 dark:bg-[#472C12] dark:text-[#FDE68A]'
                        : 'border-[#E2E7E3] bg-[#F6F7F5] text-[#141C18] hover:border-[#0F6A50]/40 dark:border-[#28332D] dark:bg-[#212B26] dark:text-[#E9EFEA]'
                  }`}
                >
                  <span
                    className="h-2 w-2 shrink-0 rounded-full"
                    style={{
                      backgroundColor: bStatus
                        ? getBudgetBarColor(bStatus.healthStatus, false)
                        : cat.accentHex,
                    }}
                  />
                  <span>{t.categories[item.categoryId]}</span>
                  <span className="font-num text-[11px] opacity-75">
                    {Math.round(item.percentage * 100)}%
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
