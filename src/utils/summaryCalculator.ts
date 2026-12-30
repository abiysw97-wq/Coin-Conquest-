import {
  categoryFromLabel,
  type Expense,
  type ExpenseCategoryId,
} from '../types/models';

export interface CurrencySummary {
  currency: string;
  total: number;
  count: number;
}

export interface CategorySummaryRow {
  categoryId: ExpenseCategoryId;
  total: number;
  percentage: number;
  count: number;
}

export interface ReportSummary {
  primaryCurrency: string;
  currencyTotals: CurrencySummary[];
  categoryRows: CategorySummaryRow[];
  incomeTotals: CurrencySummary[];
  netTotals: CurrencySummary[];
}

export function normalizeCurrency(raw?: string | null): string {
  const cleaned = (raw ?? '').trim().toUpperCase();
  return cleaned || 'IDR';
}

export function computeReportSummary(
  expenses: Expense[],
  preferredCurrency?: string | null,
): ReportSummary {
  const expenseItems = expenses.filter((e) => !e.isIncome);
  const incomeItems = expenses.filter((e) => e.isIncome);

  const expensesByCurrency = new Map<string, Expense[]>();
  const incomeByCurrency = new Map<string, Expense[]>();
  const allCurrencies = new Set<string>();

  for (const e of expenseItems) {
    const code = normalizeCurrency(e.currency);
    allCurrencies.add(code);
    const list = expensesByCurrency.get(code) ?? [];
    list.push(e);
    expensesByCurrency.set(code, list);
  }
  for (const e of incomeItems) {
    const code = normalizeCurrency(e.currency);
    allCurrencies.add(code);
    const list = incomeByCurrency.get(code) ?? [];
    list.push(e);
    incomeByCurrency.set(code, list);
  }

  const normalizedPreferred = (preferredCurrency ?? '').trim().toUpperCase();
  let primaryCurrency = 'IDR';
  if (normalizedPreferred) {
    primaryCurrency = normalizedPreferred;
  } else if (allCurrencies.has('IDR')) {
    primaryCurrency = 'IDR';
  } else if (expensesByCurrency.size > 0) {
    let bestKey = 'IDR';
    let bestSum = -1;
    for (const [k, list] of expensesByCurrency.entries()) {
      const s = list.reduce((acc, x) => acc + x.amount, 0);
      if (s > bestSum) {
        bestSum = s;
        bestKey = k;
      }
    }
    primaryCurrency = bestKey;
  } else if (incomeByCurrency.size > 0) {
    let bestKey = 'IDR';
    let bestSum = -1;
    for (const [k, list] of incomeByCurrency.entries()) {
      const s = list.reduce((acc, x) => acc + x.amount, 0);
      if (s > bestSum) {
        bestSum = s;
        bestKey = k;
      }
    }
    primaryCurrency = bestKey;
  }

  const currencyTotals: CurrencySummary[] = Array.from(expensesByCurrency.entries())
    .map(([currency, list]) => ({
      currency,
      total: list.reduce((acc, x) => acc + x.amount, 0),
      count: list.length,
    }))
    .sort((a, b) => {
      if (a.currency === primaryCurrency) return -1;
      if (b.currency === primaryCurrency) return 1;
      return b.total - a.total;
    });

  const incomeTotals: CurrencySummary[] = Array.from(incomeByCurrency.entries())
    .map(([currency, list]) => ({
      currency,
      total: list.reduce((acc, x) => acc + x.amount, 0),
      count: list.length,
    }))
    .sort((a, b) => {
      if (a.currency === primaryCurrency) return -1;
      if (b.currency === primaryCurrency) return 1;
      return b.total - a.total;
    });

  const netTotals: CurrencySummary[] = Array.from(allCurrencies)
    .map((currency) => {
      const expList = expensesByCurrency.get(currency) ?? [];
      const incList = incomeByCurrency.get(currency) ?? [];
      const expSum = expList.reduce((acc, x) => acc + x.amount, 0);
      const incSum = incList.reduce((acc, x) => acc + x.amount, 0);
      return {
        currency,
        total: incSum - expSum,
        count: expList.length + incList.length,
      };
    })
    .sort((a, b) => {
      if (a.currency === primaryCurrency) return -1;
      if (b.currency === primaryCurrency) return 1;
      return Math.abs(b.total) - Math.abs(a.total);
    });

  const primaryExpenses = expensesByCurrency.get(primaryCurrency) ?? [];
  const primaryTotal = primaryExpenses.reduce((acc, x) => acc + x.amount, 0);
  const categoryRows: CategorySummaryRow[] = [];

  if (primaryTotal > 0) {
    const grouped = new Map<ExpenseCategoryId, {sum: number; count: number}>();
    for (const e of primaryExpenses) {
      const catId = categoryFromLabel(e.category, false);
      const prev = grouped.get(catId) ?? {sum: 0, count: 0};
      prev.sum += e.amount;
      prev.count += 1;
      grouped.set(catId, prev);
    }
    for (const [categoryId, info] of grouped.entries()) {
      categoryRows.push({
        categoryId,
        total: info.sum,
        percentage: Math.min(1, Math.max(0, info.sum / primaryTotal)),
        count: info.count,
      });
    }
    categoryRows.sort((a, b) => b.total - a.total);
  }

  return {
    primaryCurrency,
    currencyTotals,
    categoryRows,
    incomeTotals,
    netTotals,
  };
}
