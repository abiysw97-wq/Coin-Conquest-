import {Check, Layers, Pencil, Plus, Trash2, X} from 'lucide-react';
import type {TranslationKeys} from '../i18n/translations';
import type {CurrencyTotal, PocketSummary} from '../types/models';
import {formatAmount} from '../utils/currency';
import {BudgetHealthBar} from './BudgetHealthBar';
import {PocketIcon} from './Icons';

export function PocketSwitcherSheet({
  t,
  pockets,
  activePocketName,
  overallPrimaryCurrency,
  overallTotalPrimary,
  overallOtherCurrencyTotals,
  overallTransactionCount,
  onSelectPocket,
  onCreatePocket,
  onEditPocket,
  onDeletePocket,
  onClose,
}: {
  t: TranslationKeys;
  pockets: PocketSummary[];
  activePocketName: string | null;
  overallPrimaryCurrency: string;
  overallTotalPrimary: number;
  overallOtherCurrencyTotals: CurrencyTotal[];
  overallTransactionCount: number;
  onSelectPocket: (name: string | null) => void;
  onCreatePocket: () => void;
  onEditPocket: (pocket: PocketSummary) => void;
  onDeletePocket: (pocket: PocketSummary) => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[70] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[85dvh] w-full max-w-md overflow-y-auto rounded-t-3xl border border-[#E2E7E3] bg-white p-5 shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-[#141C18] dark:text-[#E9EFEA]">Pockets</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label={t.close}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-2.5">
          {/* All Pockets Row */}
          <button
            type="button"
            onClick={() => {
              onSelectPocket(null);
              onClose();
            }}
            className={`flex w-full items-center gap-3 rounded-2xl border p-3 text-left transition ${
              activePocketName == null
                ? 'border-[#0F6A50] bg-[#D5EDE3]/55 dark:border-[#5AD4AC] dark:bg-[#154C3B]/45'
                : 'border-[#E2E7E3] bg-[#F6F7F5] hover:border-[#0F6A50]/40 dark:border-[#28332D] dark:bg-[#212B26]'
            }`}
          >
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#0F6A50] text-white dark:bg-[#5AD4AC] dark:text-[#043828]">
              <Layers className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1">
              <div className="flex items-center gap-1.5">
                <p className="truncate text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                  {t.allPockets}
                </p>
                {activePocketName == null && (
                  <Check className="h-4 w-4 shrink-0 text-[#0F6A50] dark:text-[#5AD4AC]" />
                )}
              </div>
              <p className="text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
                {overallTransactionCount} transactions
                {overallOtherCurrencyTotals.length > 0
                  ? ` • +${overallOtherCurrencyTotals.length} curr`
                  : ''}
              </p>
            </div>
            <span className="font-num shrink-0 text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
              {formatAmount(overallTotalPrimary, overallPrimaryCurrency)}
            </span>
          </button>

          {/* Individual Pockets */}
          {pockets.map((pocket) => {
            const isActive =
              activePocketName != null &&
              activePocketName.toLowerCase() === pocket.name.toLowerCase();
            const hasBudget = pocket.monthlyBudget > 0;
            const ratio = hasBudget ? pocket.monthlySpent / pocket.monthlyBudget : 0;
            const status = ratio >= 1 ? 'OVER_BUDGET' : ratio >= 0.7 ? 'WARNING' : 'HEALTHY';

            return (
              <div
                key={pocket.name}
                className={`rounded-2xl border p-3 transition ${
                  isActive
                    ? 'border-[#0F6A50] bg-[#D5EDE3]/55 dark:border-[#5AD4AC] dark:bg-[#154C3B]/45'
                    : 'border-[#E2E7E3] bg-white dark:border-[#28332D] dark:bg-[#212B26]'
                }`}
              >
                <div className="flex items-center gap-3">
                  <button
                    type="button"
                    onClick={() => {
                      onSelectPocket(pocket.name);
                      onClose();
                    }}
                    className="flex min-w-0 flex-1 items-center gap-3 text-left"
                  >
                    <div
                      className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl"
                      style={{
                        backgroundColor: pocket.color.containerLight,
                        color: pocket.color.accent,
                      }}
                    >
                      <PocketIcon iconId={pocket.iconId} className="h-5 w-5" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-1.5">
                        <p className="truncate text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                          {pocket.name}
                        </p>
                        <span className="font-num rounded bg-[#EDF0EC] px-1.5 py-0.5 text-[10px] font-semibold text-[#55625B] dark:bg-[#161E1A] dark:text-[#A0B0A7]">
                          {pocket.currency}
                        </span>
                        {isActive && (
                          <Check className="h-3.5 w-3.5 shrink-0 text-[#0F6A50] dark:text-[#5AD4AC]" />
                        )}
                      </div>
                      <p className="font-num text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
                        {formatAmount(pocket.totalPrimary, pocket.primaryCurrency)} •{' '}
                        {pocket.transactionCount} tx
                      </p>
                    </div>
                  </button>

                  <div className="flex shrink-0 items-center gap-1">
                    <button
                      type="button"
                      onClick={() => onEditPocket(pocket)}
                      aria-label={t.editPocket}
                      className="flex h-8 w-8 items-center justify-center rounded-lg text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#161E1A]"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    {pockets.length > 1 && (
                      <button
                        type="button"
                        onClick={() => onDeletePocket(pocket)}
                        aria-label={t.deletePocket}
                        className="flex h-8 w-8 items-center justify-center rounded-lg text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    )}
                  </div>
                </div>

                {hasBudget && (
                  <div className="mt-2.5 space-y-1">
                    <BudgetHealthBar ratio={ratio} status={status} />
                    <div className="font-num flex justify-between text-[10px] font-medium text-[#55625B] dark:text-[#A0B0A7]">
                      <span>{Math.round(ratio * 100)}% of budget</span>
                      <span>
                        {formatAmount(pocket.monthlySpent, pocket.currency)} /{' '}
                        {formatAmount(pocket.monthlyBudget, pocket.currency)}
                      </span>
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>

        <button
          type="button"
          onClick={onCreatePocket}
          className="mt-4 inline-flex min-h-[46px] w-full items-center justify-center gap-2 rounded-2xl bg-[#0F6A50] text-sm font-semibold text-white transition hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
        >
          <Plus className="h-4 w-4" />
          <span>{t.newPocket}</span>
        </button>
      </div>
    </div>
  );
}
