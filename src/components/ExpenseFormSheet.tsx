import {Camera, ChevronDown, Plus, Trash2, X} from 'lucide-react';
import {useEffect, useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  CATEGORY_BY_ID,
  categoriesForType,
  defaultCategoryForType,
  type ExpenseCategoryId,
  type ExpenseFormState,
  type Wallet,
} from '../types/models';
import {CURRENCY_OPTIONS, currencyDisplayLabel} from '../utils/currency';
import {isValidIsoDate} from '../utils/date';
import {getReceiptObjectUrl} from '../utils/imageStorage';
import {CurrencyConversionPill} from './CurrencyConversionPill';
import {CategoryIcon} from './Icons';

export function ExpenseFormSheet({
  t,
  form,
  pockets,
  pocketCurrencies,
  walletsByPocket,
  exchangeRates,
  onRefreshRates,
  onChange,
  onQuickCreatePocket,
  onQuickCreateWallet,
  onViewReceipt,
  onSave,
  onDelete,
  onClose,
}: {
  t: TranslationKeys;
  form: ExpenseFormState;
  pockets: string[];
  pocketCurrencies: Record<string, string>;
  walletsByPocket: Record<string, Wallet[]>;
  exchangeRates: Record<string, number>;
  onRefreshRates: () => Promise<void>;
  onChange: (next: ExpenseFormState) => void;
  onQuickCreatePocket: () => void;
  onQuickCreateWallet: (pocketName: string) => void;
  onViewReceipt: (url: string) => void;
  onSave: () => void;
  onDelete?: () => void;
  onClose: () => void;
}) {
  const [existingUrl, setExistingUrl] = useState<string | null>(null);
  const [pocketMenuOpen, setPocketMenuOpen] = useState(false);
  const [walletMenuOpen, setWalletMenuOpen] = useState(false);

  useEffect(() => {
    let active = true;
    if (form.existingReceiptImageId && !form.previewUrl) {
      getReceiptObjectUrl(form.existingReceiptImageId).then((url) => {
        if (active) setExistingUrl(url);
      });
    } else {
      setExistingUrl(null);
    }
    return () => {
      active = false;
    };
  }, [form.existingReceiptImageId, form.previewUrl]);

  const activeReceiptUrl = form.previewUrl || existingUrl;
  const availableCategories = categoriesForType(form.isIncome);
  const walletsInPocket = walletsByPocket[form.folder.toLowerCase()] ?? [];
  const selectedWallet = walletsInPocket.find((w) => w.id === form.walletId) ?? null;
  const pocketCurrency = pocketCurrencies[form.folder.toLowerCase()] ?? 'IDR';

  const handleToggleType = (isIncome: boolean) => {
    if (form.isIncome === isIncome) return;
    const valid = categoriesForType(isIncome).some((c) => c.id === form.categoryId);
    onChange({
      ...form,
      isIncome,
      categoryId: valid ? form.categoryId : defaultCategoryForType(isIncome),
    });
  };

  const title =
    form.editingId != null
      ? form.isIncome
        ? 'Edit Income'
        : 'Edit Expense'
      : form.isFromScan
        ? 'Review Scanned Receipt'
        : form.isIncome
          ? 'Add Income'
          : 'Add Expense';

  const dateInvalid = form.date.trim().length > 0 && !isValidIsoDate(form.date);

  return (
    <div
      className="fixed inset-0 z-[75] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="flex max-h-[92dvh] w-full max-w-lg flex-col rounded-t-3xl border border-[#E2E7E3] bg-white shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex shrink-0 items-center justify-between border-b border-[#E2E7E3] px-5 py-3.5 dark:border-[#28332D]">
          <h2 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">{title}</h2>
          <div className="flex items-center gap-1">
            {form.editingId != null && onDelete && (
              <button
                type="button"
                onClick={onDelete}
                aria-label={t.delete}
                className="flex h-9 w-9 items-center justify-center rounded-full text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            )}
            <button
              type="button"
              onClick={onClose}
              aria-label={t.close}
              className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Scrollable Body */}
        <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
          {/* Expense / Income Segmented Toggle */}
          <div className="grid grid-cols-2 rounded-2xl bg-[#EDF0EC] p-1 dark:bg-[#212B26]">
            <button
              type="button"
              onClick={() => handleToggleType(false)}
              className={`min-h-[38px] rounded-xl text-sm font-bold transition ${
                !form.isIncome
                  ? 'bg-white text-[#141C18] shadow-sm dark:bg-[#161E1A] dark:text-[#E9EFEA]'
                  : 'text-[#55625B] dark:text-[#A0B0A7]'
              }`}
            >
              {t.expense}
            </button>
            <button
              type="button"
              onClick={() => handleToggleType(true)}
              className={`min-h-[38px] rounded-xl text-sm font-bold transition ${
                form.isIncome
                  ? 'bg-[#0F6A50] text-white shadow-sm dark:bg-[#5AD4AC] dark:text-[#043828]'
                  : 'text-[#55625B] dark:text-[#A0B0A7]'
              }`}
            >
              {t.income}
            </button>
          </div>

          {/* Receipt Preview */}
          {activeReceiptUrl && (
            <button
              type="button"
              onClick={() => onViewReceipt(activeReceiptUrl)}
              className="relative flex w-full items-center gap-3 overflow-hidden rounded-2xl border border-[#E2E7E3] bg-[#F6F7F5] p-2 text-left transition hover:border-[#0F6A50]/40 dark:border-[#28332D] dark:bg-[#0E1411]"
            >
              <img
                src={activeReceiptUrl}
                alt="Receipt preview"
                className="h-16 w-16 shrink-0 rounded-xl object-cover"
              />
              <div className="min-w-0 flex-1">
                <p className="inline-flex items-center gap-1 text-xs font-bold text-[#0F6A50] dark:text-[#5AD4AC]">
                  <Camera className="h-3.5 w-3.5" />
                  Receipt attached
                </p>
                <p className="text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
                  Tap to inspect full size
                </p>
              </div>
            </button>
          )}

          {/* Merchant */}
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.merchant}
            </label>
            <input
              type="text"
              value={form.merchant}
              onChange={(e) => onChange({...form, merchant: e.target.value, merchantError: null})}
              placeholder={form.isIncome ? 'e.g. Company Payroll, Client' : 'e.g. Kopi Kenangan, Indomaret'}
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA] dark:focus:border-[#5AD4AC]"
            />
            {form.merchantError && (
              <p className="mt-1 text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">
                {form.merchantError}
              </p>
            )}
          </div>

          {/* Amount + Currency */}
          <div className="grid grid-cols-3 gap-2.5">
            <div className="col-span-2">
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.amount}
              </label>
              <input
                type="text"
                inputMode="decimal"
                value={form.amountInput}
                onChange={(e) => onChange({...form, amountInput: e.target.value, amountError: null})}
                placeholder="0"
                className="font-num w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-base font-bold text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA] dark:focus:border-[#5AD4AC]"
              />
              {form.amountError && (
                <p className="mt-1 text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">
                  {form.amountError}
                </p>
              )}
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.currency}
              </label>
              <select
                value={form.currency}
                onChange={(e) => onChange({...form, currency: e.target.value})}
                className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2.5 text-sm font-semibold text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              >
                {CURRENCY_OPTIONS.map((opt) => (
                  <option key={opt.code} value={opt.code} title={currencyDisplayLabel(opt)}>
                    {opt.code} ({opt.symbol})
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Inline v1.1 Currency Conversion Mismatch Pill */}
          <CurrencyConversionPill
            currentCurrency={form.currency}
            currentAmountInput={form.amountInput}
            pocketCurrency={pocketCurrency}
            currentNotes={form.notes}
            exchangeRates={exchangeRates}
            onRefreshRates={onRefreshRates}
            convertLabel={t.convertTo}
            editRateLabel={t.manualRate}
            onApplyConversion={({amountInput, currency, notes}) =>
              onChange({...form, amountInput, currency, notes, amountError: null})
            }
          />

          {/* Date */}
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.date}
            </label>
            <input
              type="date"
              value={form.date}
              onChange={(e) => onChange({...form, date: e.target.value, dateError: null})}
              className="font-num w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            />
            {(form.dateError || dateInvalid) && (
              <p className="mt-1 text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">
                {form.dateError || 'Enter a valid date.'}
              </p>
            )}
          </div>

          {/* Pocket & Wallet Selectors (v1.1 Upgrade #5: single "+" icon, no double "++") */}
          <div className="grid grid-cols-2 gap-2.5">
            {/* Pocket Dropdown */}
            <div className="relative">
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.pocket}
              </label>
              <button
                type="button"
                onClick={() => {
                  setPocketMenuOpen((v) => !v);
                  setWalletMenuOpen(false);
                }}
                className="flex min-h-[44px] w-full items-center justify-between gap-2 rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 text-left text-sm font-semibold text-[#141C18] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              >
                <span className="truncate">{form.folder}</span>
                <ChevronDown className="h-4 w-4 shrink-0 text-[#55625B]" />
              </button>
              {pocketMenuOpen && (
                <div className="absolute left-0 top-[72px] z-30 max-h-52 w-full overflow-y-auto rounded-2xl border border-[#E2E7E3] bg-white p-1.5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]">
                  {pockets.map((p) => (
                    <button
                      key={p}
                      type="button"
                      onClick={() => {
                        const targetWallets = walletsByPocket[p.toLowerCase()] ?? [];
                        const keepWallet = targetWallets.some((w) => w.id === form.walletId);
                        onChange({
                          ...form,
                          folder: p,
                          walletId: keepWallet ? form.walletId : null,
                        });
                        setPocketMenuOpen(false);
                      }}
                      className={`flex min-h-[38px] w-full items-center rounded-xl px-3 text-left text-xs font-semibold ${
                        p.toLowerCase() === form.folder.toLowerCase()
                          ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                          : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]'
                      }`}
                    >
                      <span className="truncate">{p}</span>
                    </button>
                  ))}
                  <div className="my-1 border-t border-[#E2E7E3] dark:border-[#28332D]" />
                  <button
                    type="button"
                    onClick={() => {
                      setPocketMenuOpen(false);
                      onQuickCreatePocket();
                    }}
                    className="flex min-h-[38px] w-full items-center gap-1.5 rounded-xl px-3 text-left text-xs font-bold text-[#0F6A50] hover:bg-[#D5EDE3]/60 dark:text-[#5AD4AC] dark:hover:bg-[#154C3B]/50"
                  >
                    <Plus className="h-3.5 w-3.5 shrink-0" />
                    <span>{t.newPocket}</span>
                  </button>
                </div>
              )}
            </div>

            {/* Wallet Dropdown */}
            <div className="relative">
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.wallet}
              </label>
              <button
                type="button"
                onClick={() => {
                  setWalletMenuOpen((v) => !v);
                  setPocketMenuOpen(false);
                }}
                className="flex min-h-[44px] w-full items-center justify-between gap-2 rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 text-left text-sm font-semibold text-[#141C18] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              >
                <span className="flex min-w-0 items-center gap-1.5">
                  {selectedWallet && (
                    <span
                      className="h-2 w-2 shrink-0 rounded-full"
                      style={{backgroundColor: selectedWallet.colorHex}}
                    />
                  )}
                  <span className="truncate">{selectedWallet ? selectedWallet.name : 'None'}</span>
                </span>
                <ChevronDown className="h-4 w-4 shrink-0 text-[#55625B]" />
              </button>
              {walletMenuOpen && (
                <div className="absolute right-0 top-[72px] z-30 max-h-52 w-full overflow-y-auto rounded-2xl border border-[#E2E7E3] bg-white p-1.5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]">
                  <button
                    type="button"
                    onClick={() => {
                      onChange({...form, walletId: null});
                      setWalletMenuOpen(false);
                    }}
                    className={`flex min-h-[38px] w-full items-center rounded-xl px-3 text-left text-xs font-semibold ${
                      form.walletId == null
                        ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                        : 'text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]'
                    }`}
                  >
                    None
                  </button>
                  {walletsInPocket.map((w) => (
                    <button
                      key={w.id}
                      type="button"
                      onClick={() => {
                        onChange({...form, walletId: w.id ?? null});
                        setWalletMenuOpen(false);
                      }}
                      className={`flex min-h-[38px] w-full items-center gap-1.5 rounded-xl px-3 text-left text-xs font-semibold ${
                        form.walletId === w.id
                          ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                          : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]'
                      }`}
                    >
                      <span
                        className="h-2 w-2 shrink-0 rounded-full"
                        style={{backgroundColor: w.colorHex}}
                      />
                      <span className="truncate">{w.name}</span>
                    </button>
                  ))}
                  <div className="my-1 border-t border-[#E2E7E3] dark:border-[#28332D]" />
                  <button
                    type="button"
                    onClick={() => {
                      setWalletMenuOpen(false);
                      onQuickCreateWallet(form.folder);
                    }}
                    className="flex min-h-[38px] w-full items-center gap-1.5 rounded-xl px-3 text-left text-xs font-bold text-[#0F6A50] hover:bg-[#D5EDE3]/60 dark:text-[#5AD4AC] dark:hover:bg-[#154C3B]/50"
                  >
                    <Plus className="h-3.5 w-3.5 shrink-0" />
                    <span>{t.newWallet}</span>
                  </button>
                </div>
              )}
            </div>
          </div>

          {/* Categories */}
          <div>
            <label className="mb-2 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.category}
            </label>
            <div className="flex flex-wrap gap-2">
              {availableCategories.map((cat) => {
                const active = form.categoryId === cat.id;
                const meta = CATEGORY_BY_ID[cat.id as ExpenseCategoryId];
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => onChange({...form, categoryId: cat.id})}
                    className={`inline-flex min-h-[38px] items-center gap-1.5 rounded-full border px-3 text-xs font-semibold transition ${
                      active
                        ? 'border-transparent text-white shadow-sm'
                        : 'border-[#E2E7E3] bg-[#F6F7F5] text-[#141C18] dark:border-[#28332D] dark:bg-[#212B26] dark:text-[#E9EFEA]'
                    }`}
                    style={active ? {backgroundColor: meta.accentHex} : undefined}
                  >
                    <CategoryIcon categoryId={cat.id} className="h-3.5 w-3.5" />
                    <span>{t.categories[cat.id]}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Notes */}
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.notes}
            </label>
            <textarea
              rows={2}
              value={form.notes}
              onChange={(e) => onChange({...form, notes: e.target.value})}
              placeholder="Optional items, payment reference, or memo..."
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            />
          </div>
        </div>

        {/* Sticky Footer */}
        <div className="safe-bottom flex shrink-0 gap-2 border-t border-[#E2E7E3] px-5 py-3 dark:border-[#28332D]">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[46px] rounded-xl px-5 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="button"
            onClick={onSave}
            className="min-h-[46px] flex-1 rounded-xl bg-[#0F6A50] text-sm font-bold text-white transition hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.save}
          </button>
        </div>
      </div>
    </div>
  );
}
