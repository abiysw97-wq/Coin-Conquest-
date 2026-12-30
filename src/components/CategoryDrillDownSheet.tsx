import {Pencil, Trash2, X} from 'lucide-react';
import {useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  CATEGORY_BY_ID,
  categoryFromLabel,
  type CategoryBudgetStatus,
  type Expense,
  type ExpenseCategoryId,
  type Wallet,
} from '../types/models';
import {formatAmount, formatInputAmount, parseAmount} from '../utils/currency';
import {formatFullDate} from '../utils/date';
import {BudgetHealthBar} from './BudgetHealthBar';
import {ExpenseItemCard} from './ExpenseItemCard';
import {CategoryIcon} from './Icons';

export function CategoryDrillDownSheet({
  t,
  locale,
  categoryId,
  periodLabel,
  pocketName,
  primaryCurrency,
  expenses,
  budgetStatus,
  walletMap,
  onSaveCategoryBudget,
  onClickExpense,
  onClose,
}: {
  t: TranslationKeys;
  locale: string;
  categoryId: ExpenseCategoryId;
  periodLabel: string;
  pocketName: string | null;
  primaryCurrency: string;
  expenses: Expense[];
  budgetStatus?: CategoryBudgetStatus | null;
  walletMap: Map<number, Wallet>;
  onSaveCategoryBudget: (budget: number | null) => void;
  onClickExpense: (expense: Expense) => void;
  onClose: () => void;
}) {
  const [editingBudget, setEditingBudget] = useState(false);
  const [budgetDraft, setBudgetDraft] = useState(
    budgetStatus?.monthlyBudget
      ? formatInputAmount(budgetStatus.monthlyBudget, primaryCurrency)
      : '',
  );

  const meta = CATEGORY_BY_ID[categoryId];
  const filtered = expenses.filter(
    (e) => !e.isIncome && categoryFromLabel(e.category, false) === categoryId,
  );
  const primaryTotal = filtered
    .filter((e) => (e.currency || 'IDR').toUpperCase() === primaryCurrency.toUpperCase())
    .reduce((acc, e) => acc + e.amount, 0);

  const grouped = new Map<string, Expense[]>();
  for (const e of filtered) {
    const list = grouped.get(e.date) ?? [];
    list.push(e);
    grouped.set(e.date, list);
  }
  const dates = Array.from(grouped.keys()).sort((a, b) => b.localeCompare(a));

  const saveBudget = () => {
    const parsed = budgetDraft.trim() ? parseAmount(budgetDraft) : null;
    onSaveCategoryBudget(parsed && parsed > 0 ? parsed : null);
    setEditingBudget(false);
  };

  return (
    <div
      className="fixed inset-0 z-[75] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="flex max-h-[88dvh] w-full max-w-lg flex-col rounded-t-3xl border border-[#E2E7E3] bg-white shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex shrink-0 items-center justify-between border-b border-[#E2E7E3] px-5 py-4 dark:border-[#28332D]">
          <div className="flex items-center gap-3">
            <div
              className="flex h-10 w-10 items-center justify-center rounded-xl text-white"
              style={{backgroundColor: meta.accentHex}}
            >
              <CategoryIcon categoryId={categoryId} className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
                {t.categories[categoryId]}
              </h2>
              <p className="text-xs text-[#55625B] dark:text-[#A0B0A7]">
                {pocketName ?? t.allPockets} • {periodLabel}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex-1 space-y-4 overflow-y-auto p-5">
          {/* Totals & Monthly Category Budget */}
          <div className="rounded-2xl border border-[#E2E7E3] bg-[#F6F7F5] p-4 dark:border-[#28332D] dark:bg-[#212B26]">
            <div className="flex items-baseline justify-between gap-2">
              <span className="text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {filtered.length} transaction(s)
              </span>
              <span className="font-num text-xl font-bold text-[#141C18] dark:text-[#E9EFEA]">
                {formatAmount(primaryTotal, primaryCurrency)}
              </span>
            </div>

            <div className="mt-3 border-t border-[#E2E7E3] pt-3 dark:border-[#28332D]">
              {!editingBudget ? (
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                      Monthly Category Budget
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setBudgetDraft(
                          budgetStatus?.monthlyBudget
                            ? formatInputAmount(budgetStatus.monthlyBudget, primaryCurrency)
                            : '',
                        );
                        setEditingBudget(true);
                      }}
                      className="inline-flex items-center gap-1 rounded-lg bg-white px-2.5 py-1 text-xs font-semibold text-[#0F6A50] shadow-sm dark:bg-[#161E1A] dark:text-[#5AD4AC]"
                    >
                      <Pencil className="h-3 w-3" />
                      <span>{budgetStatus ? t.edit : 'Set Budget'}</span>
                    </button>
                  </div>
                  {budgetStatus && (
                    <>
                      <BudgetHealthBar
                        ratio={budgetStatus.ratio}
                        status={budgetStatus.healthStatus}
                        heightClass="h-2"
                      />
                      <div className="font-num flex justify-between text-[11px] font-medium text-[#55625B] dark:text-[#A0B0A7]">
                        <span>{Math.round(budgetStatus.ratio * 100)}% used</span>
                        <span>
                          {formatAmount(budgetStatus.monthlySpent, budgetStatus.currency)} /{' '}
                          {formatAmount(budgetStatus.monthlyBudget, budgetStatus.currency)}
                        </span>
                      </div>
                    </>
                  )}
                </div>
              ) : (
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    inputMode="decimal"
                    value={budgetDraft}
                    onChange={(e) => setBudgetDraft(e.target.value)}
                    placeholder={`Monthly limit (${primaryCurrency})`}
                    className="font-num flex-1 rounded-xl border border-[#C9D1CC] bg-white px-3 py-2 text-sm text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                    autoFocus
                  />
                  {budgetStatus && (
                    <button
                      type="button"
                      onClick={() => {
                        onSaveCategoryBudget(null);
                        setEditingBudget(false);
                      }}
                      aria-label="Remove budget"
                      className="flex h-9 w-9 items-center justify-center rounded-xl text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={saveBudget}
                    className="min-h-[36px] rounded-xl bg-[#0F6A50] px-3.5 text-xs font-bold text-white dark:bg-[#5AD4AC] dark:text-[#043828]"
                  >
                    {t.save}
                  </button>
                </div>
              )}
            </div>
          </div>

          {/* Date-grouped expenses */}
          {dates.length === 0 ? (
            <p className="py-6 text-center text-sm text-[#55625B] dark:text-[#A0B0A7]">
              No transactions in this category for this period.
            </p>
          ) : (
            <div className="space-y-4">
              {dates.map((d) => (
                <div key={d} className="space-y-2">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-[#55625B] dark:text-[#A0B0A7]">
                    {formatFullDate(d, locale)}
                  </h4>
                  {(grouped.get(d) ?? []).map((exp) => (
                    <ExpenseItemCard
                      key={exp.id}
                      expense={exp}
                      t={t}
                      locale={locale}
                      showPocketBadge={pocketName == null}
                      wallet={exp.walletId != null ? walletMap.get(exp.walletId) : null}
                      isSelectionMode={false}
                      isSelected={false}
                      onClick={() => {
                        onClose();
                        onClickExpense(exp);
                      }}
                      onLongPress={() => {}}
                    />
                  ))}
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
