import {AlertCircle, Plus, Trash2, X} from 'lucide-react';
import type {TranslationKeys} from '../i18n/translations';
import {
  categoriesForType,
  defaultCategoryForType,
  type BatchReceiptDraft,
  type ExpenseCategoryId,
  type Wallet,
} from '../types/models';
import {CURRENCY_OPTIONS} from '../utils/currency';
import {CurrencyConversionPill} from './CurrencyConversionPill';

export function BatchReviewDialog({
  t,
  targetFolder,
  items,
  isSaving,
  pockets,
  pocketCurrencies,
  walletsByPocket,
  exchangeRates,
  onRefreshRates,
  onChangeTargetFolder,
  onUpdateItem,
  onRemoveItem,
  onQuickCreatePocket,
  onQuickCreateWallet,
  onZoomImage,
  onSaveAll,
  onClose,
}: {
  t: TranslationKeys;
  targetFolder: string;
  items: BatchReceiptDraft[];
  isSaving: boolean;
  pockets: string[];
  pocketCurrencies: Record<string, string>;
  walletsByPocket: Record<string, Wallet[]>;
  exchangeRates: Record<string, number>;
  onRefreshRates: () => Promise<void>;
  onChangeTargetFolder: (pocket: string) => void;
  onUpdateItem: (id: string, patch: Partial<BatchReceiptDraft>) => void;
  onRemoveItem: (id: string) => void;
  onQuickCreatePocket: () => void;
  onQuickCreateWallet: (pocketName: string) => void;
  onZoomImage: (url: string, label: string) => void;
  onSaveAll: () => void;
  onClose: () => void;
}) {
  return (
    <div className="fixed inset-0 z-[80] flex flex-col bg-[#F6F7F5] dark:bg-[#0E1411]">
      {/* Header */}
      <div className="safe-top flex shrink-0 items-center justify-between border-b border-[#E2E7E3] bg-white px-4 py-3 dark:border-[#28332D] dark:bg-[#161E1A]">
        <div>
          <h2 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {t.reviewBatch} ({items.length})
          </h2>
          <p className="text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
            Verify amounts, pockets, and categories before saving.
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          disabled={isSaving}
          aria-label={t.close}
          className="flex h-10 w-10 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
        >
          <X className="h-5 w-5" />
        </button>
      </div>

      {/* Global Target Pocket Bar */}
      <div className="flex shrink-0 items-center gap-2 border-b border-[#E2E7E3] bg-white px-4 py-2.5 dark:border-[#28332D] dark:bg-[#161E1A]">
        <span className="text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
          Apply {t.pocket}:
        </span>
        <select
          value={targetFolder}
          onChange={(e) => {
            if (e.target.value === '__new__') {
              onQuickCreatePocket();
            } else {
              onChangeTargetFolder(e.target.value);
            }
          }}
          className="min-h-[36px] flex-1 rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2.5 text-xs font-semibold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
        >
          {pockets.map((p) => (
            <option key={p} value={p}>
              {p}
            </option>
          ))}
          <option value="__new__">+ {t.newPocket}</option>
        </select>
        <button
          type="button"
          onClick={onQuickCreatePocket}
          aria-label={t.newPocket}
          className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]"
        >
          <Plus className="h-4 w-4" />
        </button>
      </div>

      {/* Cards List */}
      <div className="flex-1 space-y-3 overflow-y-auto p-4">
        {items.map((item, idx) => {
          const cats = categoriesForType(item.isIncome);
          const wallets = walletsByPocket[item.folder.toLowerCase()] ?? [];
          const pocketCurrency = pocketCurrencies[item.folder.toLowerCase()] ?? 'IDR';

          return (
            <div
              key={item.id}
              className="space-y-3 rounded-2xl border border-[#E2E7E3] bg-white p-3.5 shadow-sm dark:border-[#28332D] dark:bg-[#161E1A]"
            >
              <div className="flex items-start gap-3">
                <button
                  type="button"
                  onClick={() => onZoomImage(item.previewUrl, item.merchant || `Receipt ${idx + 1}`)}
                  className="h-16 w-16 shrink-0 overflow-hidden rounded-xl border border-[#E2E7E3] dark:border-[#28332D]"
                >
                  <img
                    src={item.previewUrl}
                    alt={`Receipt ${idx + 1}`}
                    className="h-full w-full object-cover"
                  />
                </button>
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <div className="inline-flex rounded-lg bg-[#EDF0EC] p-0.5 dark:bg-[#212B26]">
                      <button
                        type="button"
                        onClick={() =>
                          onUpdateItem(item.id, {
                            isIncome: false,
                            categoryId: categoriesForType(false).some((c) => c.id === item.categoryId)
                              ? item.categoryId
                              : defaultCategoryForType(false),
                          })
                        }
                        className={`rounded-md px-2.5 py-1 text-[11px] font-bold ${
                          !item.isIncome
                            ? 'bg-white text-[#141C18] shadow-sm dark:bg-[#161E1A] dark:text-[#E9EFEA]'
                            : 'text-[#55625B] dark:text-[#A0B0A7]'
                        }`}
                      >
                        {t.expense}
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          onUpdateItem(item.id, {
                            isIncome: true,
                            categoryId: categoriesForType(true).some((c) => c.id === item.categoryId)
                              ? item.categoryId
                              : defaultCategoryForType(true),
                          })
                        }
                        className={`rounded-md px-2.5 py-1 text-[11px] font-bold ${
                          item.isIncome
                            ? 'bg-[#0F6A50] text-white dark:bg-[#5AD4AC] dark:text-[#043828]'
                            : 'text-[#55625B] dark:text-[#A0B0A7]'
                        }`}
                      >
                        {t.income}
                      </button>
                    </div>
                    <button
                      type="button"
                      onClick={() => onRemoveItem(item.id)}
                      aria-label="Remove item"
                      className="flex h-8 w-8 items-center justify-center rounded-lg text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                  <input
                    type="text"
                    value={item.merchant}
                    onChange={(e) =>
                      onUpdateItem(item.id, {merchant: e.target.value, merchantError: null})
                    }
                    placeholder={t.merchant}
                    className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2.5 py-1.5 text-sm font-semibold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                  />
                  {(item.merchantError || item.scanError) && (
                    <p className="inline-flex items-center gap-1 text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                      <AlertCircle className="h-3 w-3 shrink-0" />
                      <span>{item.merchantError || item.scanError}</span>
                    </p>
                  )}
                </div>
              </div>

              {/* Amount, Currency, Date */}
              <div className="grid grid-cols-3 gap-2">
                <input
                  type="text"
                  inputMode="decimal"
                  value={item.amountInput}
                  onChange={(e) =>
                    onUpdateItem(item.id, {amountInput: e.target.value, amountError: null})
                  }
                  placeholder={t.amount}
                  className="font-num rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2.5 py-2 text-xs font-bold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                />
                <select
                  value={item.currency}
                  onChange={(e) => onUpdateItem(item.id, {currency: e.target.value})}
                  className="rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2 text-xs font-semibold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                >
                  {CURRENCY_OPTIONS.map((opt) => (
                    <option key={opt.code} value={opt.code}>
                      {opt.code}
                    </option>
                  ))}
                </select>
                <input
                  type="date"
                  value={item.date}
                  onChange={(e) =>
                    onUpdateItem(item.id, {date: e.target.value, dateError: null})
                  }
                  className="font-num rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2 text-[11px] text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                />
              </div>
              {item.amountError && (
                <p className="text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                  {item.amountError}
                </p>
              )}

              {/* Inline Conversion Pill */}
              <CurrencyConversionPill
                currentCurrency={item.currency}
                currentAmountInput={item.amountInput}
                pocketCurrency={pocketCurrency}
                currentNotes={item.notes}
                exchangeRates={exchangeRates}
                onRefreshRates={onRefreshRates}
                convertLabel={t.convertTo}
                editRateLabel={t.manualRate}
                onApplyConversion={({amountInput, currency, notes}) =>
                  onUpdateItem(item.id, {amountInput, currency, notes, amountError: null})
                }
              />

              {/* Pocket, Wallet, Category */}
              <div className="grid grid-cols-3 gap-2">
                <select
                  value={item.folder}
                  onChange={(e) => {
                    if (e.target.value === '__new__') {
                      onQuickCreatePocket();
                      return;
                    }
                    const nextWallets = walletsByPocket[e.target.value.toLowerCase()] ?? [];
                    const keep = nextWallets.some((w) => w.id === item.walletId);
                    onUpdateItem(item.id, {
                      folder: e.target.value,
                      walletId: keep ? item.walletId : null,
                    });
                  }}
                  className="rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2 text-xs font-medium text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                >
                  {pockets.map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                  <option value="__new__">+ {t.newPocket}</option>
                </select>
                <select
                  value={item.walletId ?? ''}
                  onChange={(e) => {
                    if (e.target.value === '__new__') {
                      onQuickCreateWallet(item.folder);
                      return;
                    }
                    onUpdateItem(item.id, {
                      walletId: e.target.value ? Number(e.target.value) : null,
                    });
                  }}
                  className="rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2 text-xs font-medium text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                >
                  <option value="">No Wallet</option>
                  {wallets.map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.name}
                    </option>
                  ))}
                  <option value="__new__">+ {t.newWallet}</option>
                </select>
                <select
                  value={item.categoryId}
                  onChange={(e) =>
                    onUpdateItem(item.id, {categoryId: e.target.value as ExpenseCategoryId})
                  }
                  className="rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-2 py-2 text-xs font-medium text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
                >
                  {cats.map((c) => (
                    <option key={c.id} value={c.id}>
                      {t.categories[c.id]}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          );
        })}
      </div>

      {/* Footer */}
      <div className="safe-bottom flex shrink-0 gap-2 border-t border-[#E2E7E3] bg-white px-4 py-3 dark:border-[#28332D] dark:bg-[#161E1A]">
        <button
          type="button"
          onClick={onClose}
          disabled={isSaving}
          className="min-h-[46px] rounded-xl px-5 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
        >
          {t.discard}
        </button>
        <button
          type="button"
          onClick={onSaveAll}
          disabled={isSaving || items.length === 0}
          className="min-h-[46px] flex-1 rounded-xl bg-[#0F6A50] text-sm font-bold text-white transition hover:bg-[#0A4D3A] disabled:opacity-50 dark:bg-[#5AD4AC] dark:text-[#043828]"
        >
          {isSaving ? 'Saving...' : `${t.saveAll} (${items.length})`}
        </button>
      </div>
    </div>
  );
}
