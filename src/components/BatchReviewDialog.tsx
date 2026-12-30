import {
  AlertCircle,
  Calendar,
  Check,
  CheckCircle2,
  ChevronDown,
  Plus,
  Trash2,
  Wallet as WalletIcon,
  X,
  ZoomIn,
} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  CATEGORY_BY_ID,
  categoriesForType,
  defaultCategoryForType,
  type BatchReceiptDraft,
  type ExpenseCategoryId,
  type Wallet,
} from '../types/models';
import {CURRENCY_OPTIONS, formatAmount, parseAmount} from '../utils/currency';
import {CurrencyConversionPill} from './CurrencyConversionPill';
import {CategoryIcon} from './Icons';

const CATEGORY_DARK_TEXT_HEX: Record<ExpenseCategoryId, string> = {
  FOOD_AND_DRINK: '#F6B860',
  TRANSPORT: '#89BCFF',
  SHOPPING: '#D8A6FF',
  BILLS_AND_UTILITIES: '#5EEAD4',
  TRANSFER: '#A5B4FC',
  OTHER: '#CBD5E1',
  SALARY: '#6EE7B7',
  BUSINESS_AND_FREELANCE: '#6EE7B7',
  INCOMING_TRANSFER: '#6EE7B7',
  BONUS_AND_GIFT: '#BEF264',
  OTHER_INCOME: '#5EEAD4',
};

function useIsDarkMode(): boolean {
  const [isDark, setIsDark] = useState(
    () => typeof document !== 'undefined' && document.documentElement.classList.contains('dark'),
  );
  useEffect(() => {
    if (typeof document === 'undefined') return;
    const root = document.documentElement;
    const update = () => setIsDark(root.classList.contains('dark'));
    update();
    const obs = new MutationObserver(update);
    obs.observe(root, {attributes: true, attributeFilter: ['class']});
    return () => obs.disconnect();
  }, []);
  return isDark;
}

function useOutsideClose(isOpen: boolean, onClose: () => void) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!isOpen) return;
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        onClose();
      }
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [isOpen, onClose]);
  return ref;
}

function PocketMenuDropdown({
  value,
  pockets,
  prefixLabel,
  newPocketLabel,
  variant = 'card',
  onSelect,
  onCreateNew,
}: {
  value: string;
  pockets: string[];
  prefixLabel?: string;
  newPocketLabel: string;
  variant?: 'header' | 'card';
  onSelect: (pocket: string) => void;
  onCreateNew: () => void;
}) {
  const [open, setOpen] = useState(false);
  const ref = useOutsideClose(open, () => setOpen(false));

  const buttonClass =
    variant === 'header'
      ? 'inline-flex min-h-[38px] max-w-[190px] items-center gap-1.5 rounded-full border border-[#0F6A50]/45 bg-[#E2F3EC] px-3 text-xs font-semibold text-[#0A4D3A] transition hover:border-[#0F6A50] dark:border-[#348266] dark:bg-[#173F31] dark:text-[#78E2BE]'
      : 'flex min-h-[42px] w-full items-center justify-between gap-2 rounded-xl border border-[#0F6A50]/35 bg-[#EAF5F0] px-3 text-[13px] font-medium text-[#0A4D3A] transition hover:border-[#0F6A50]/70 dark:border-[#2C6B55] dark:bg-[#142D24] dark:text-[#72DBB7]';

  return (
    <div className={`relative ${variant === 'header' ? 'shrink-0' : 'min-w-0'}`} ref={ref}>
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        className={buttonClass}
        aria-haspopup="listbox"
        aria-expanded={open}
      >
        <span className="flex min-w-0 items-center gap-1.5">
          {prefixLabel && (
            <span className="shrink-0 font-normal opacity-80">{prefixLabel}:</span>
          )}
          <WalletIcon className="h-3.5 w-3.5 shrink-0 opacity-90" />
          <span className="truncate">{value}</span>
        </span>
        <ChevronDown className="h-3.5 w-3.5 shrink-0 opacity-75" />
      </button>

      {open && (
        <div
          role="listbox"
          className={`absolute z-40 mt-1.5 w-48 overflow-hidden rounded-2xl border border-[#D4DDD7] bg-white p-1.5 shadow-2xl dark:border-[#2E3C35] dark:bg-[#18221D] ${
            variant === 'header' ? 'right-0' : 'left-0'
          }`}
        >
          <div className="max-h-56 overflow-y-auto">
            {pockets.map((p) => {
              const active = p.toLowerCase() === value.toLowerCase();
              return (
                <button
                  key={p}
                  type="button"
                  role="option"
                  aria-selected={active}
                  onClick={() => {
                    setOpen(false);
                    onSelect(p);
                  }}
                  className={`flex min-h-[38px] w-full items-center justify-between gap-2 rounded-xl px-2.5 text-left text-xs font-medium transition ${
                    active
                      ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#194A39] dark:text-[#86E6C4]'
                      : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E2EAE5] dark:hover:bg-[#223029]'
                  }`}
                >
                  <span className="flex min-w-0 items-center gap-2">
                    <WalletIcon className="h-3.5 w-3.5 shrink-0 opacity-75" />
                    <span className="truncate">{p}</span>
                  </span>
                  {active && <Check className="h-3.5 w-3.5 shrink-0" />}
                </button>
              );
            })}
          </div>
          <div className="my-1 border-t border-[#E2E7E3] dark:border-[#2C3A33]" />
          <button
            type="button"
            onClick={() => {
              setOpen(false);
              onCreateNew();
            }}
            className="flex min-h-[38px] w-full items-center gap-2 rounded-xl px-2.5 text-left text-xs font-semibold text-[#0F6A50] hover:bg-[#E8F5EF] dark:text-[#66DCB4] dark:hover:bg-[#194A39]/60"
          >
            <Plus className="h-4 w-4 shrink-0" />
            <span className="truncate">{newPocketLabel}</span>
          </button>
        </div>
      )}
    </div>
  );
}

function WalletMenuDropdown({
  walletId,
  wallets,
  newWalletLabel,
  onSelect,
  onCreateNew,
}: {
  walletId: number | null;
  wallets: Wallet[];
  newWalletLabel: string;
  onSelect: (id: number | null) => void;
  onCreateNew: () => void;
}) {
  const [open, setOpen] = useState(false);
  const ref = useOutsideClose(open, () => setOpen(false));
  const selected = walletId != null ? wallets.find((w) => w.id === walletId) ?? null : null;

  return (
    <div className="relative min-w-0" ref={ref}>
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        className="flex min-h-[42px] w-full items-center justify-between gap-2 rounded-xl border border-[#0F6A50]/35 bg-[#EAF5F0] px-3 text-[13px] font-medium text-[#141C18] transition hover:border-[#0F6A50]/70 dark:border-[#2C6B55] dark:bg-[#142D24] dark:text-[#E7EFEA]"
        aria-haspopup="listbox"
        aria-expanded={open}
      >
        <span className="flex min-w-0 items-center gap-2">
          <span
            className="h-2.5 w-2.5 shrink-0 rounded-full"
            style={{backgroundColor: selected?.colorHex ?? '#64748B'}}
          />
          <span className="truncate">{selected ? selected.name : 'No Wallet'}</span>
        </span>
        <ChevronDown className="h-3.5 w-3.5 shrink-0 opacity-75" />
      </button>

      {open && (
        <div
          role="listbox"
          className="absolute right-0 z-40 mt-1.5 w-48 overflow-hidden rounded-2xl border border-[#D4DDD7] bg-white p-1.5 shadow-2xl dark:border-[#2E3C35] dark:bg-[#18221D]"
        >
          <div className="max-h-56 overflow-y-auto">
            <button
              type="button"
              role="option"
              aria-selected={walletId == null}
              onClick={() => {
                setOpen(false);
                onSelect(null);
              }}
              className={`flex min-h-[38px] w-full items-center justify-between gap-2 rounded-xl px-2.5 text-left text-xs font-medium transition ${
                walletId == null
                  ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#194A39] dark:text-[#86E6C4]'
                  : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E2EAE5] dark:hover:bg-[#223029]'
              }`}
            >
              <span className="flex min-w-0 items-center gap-2">
                <span className="h-2.5 w-2.5 shrink-0 rounded-full bg-[#64748B]" />
                <span className="truncate">No Wallet</span>
              </span>
              {walletId == null && <Check className="h-3.5 w-3.5 shrink-0" />}
            </button>
            {wallets.map((w) => {
              const active = w.id === walletId;
              return (
                <button
                  key={w.id}
                  type="button"
                  role="option"
                  aria-selected={active}
                  onClick={() => {
                    setOpen(false);
                    onSelect(w.id ?? null);
                  }}
                  className={`flex min-h-[38px] w-full items-center justify-between gap-2 rounded-xl px-2.5 text-left text-xs font-medium transition ${
                    active
                      ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#194A39] dark:text-[#86E6C4]'
                      : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E2EAE5] dark:hover:bg-[#223029]'
                  }`}
                >
                  <span className="flex min-w-0 items-center gap-2">
                    <span
                      className="h-2.5 w-2.5 shrink-0 rounded-full"
                      style={{backgroundColor: w.colorHex}}
                    />
                    <span className="truncate">{w.name}</span>
                  </span>
                  {active && <Check className="h-3.5 w-3.5 shrink-0" />}
                </button>
              );
            })}
          </div>
          <div className="my-1 border-t border-[#E2E7E3] dark:border-[#2C3A33]" />
          <button
            type="button"
            onClick={() => {
              setOpen(false);
              onCreateNew();
            }}
            className="flex min-h-[38px] w-full items-center gap-2 rounded-xl px-2.5 text-left text-xs font-semibold text-[#0F6A50] hover:bg-[#E8F5EF] dark:text-[#66DCB4] dark:hover:bg-[#194A39]/60"
          >
            <Plus className="h-4 w-4 shrink-0" />
            <span className="truncate">{newWalletLabel}</span>
          </button>
        </div>
      )}
    </div>
  );
}

function OutlinedField({
  label,
  hasError = false,
  children,
}: {
  label: string;
  hasError?: boolean;
  children: React.ReactNode;
}) {
  return (
    <div className="relative pt-1.5">
      <label
        className={`pointer-events-none absolute left-3 top-0 z-10 bg-white px-1 text-[11px] font-medium leading-none dark:bg-[#141B17] ${
          hasError ? 'text-[#B9382C] dark:text-[#F28B82]' : 'text-[#55625B] dark:text-[#98A89F]'
        }`}
      >
        {label}
      </label>
      {children}
    </div>
  );
}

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
  const isDark = useIsDarkMode();

  return (
    <div className="fixed inset-0 z-[80] flex flex-col bg-[#F3F6F4] dark:bg-[#0D1310]">
      {/* Top Header (1:1 Android APK layout) */}
      <header className="safe-top flex shrink-0 items-center justify-between gap-2 border-b border-[#DFE6E1] bg-white px-3 py-3 dark:border-[#25302A] dark:bg-[#19221D]">
        <div className="flex min-w-0 items-center gap-2">
          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            aria-label={t.close}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-[#141C18] hover:bg-[#EDF0EC] disabled:opacity-50 dark:text-[#E9EFEA] dark:hover:bg-[#24302A]"
          >
            <X className="h-5 w-5" />
          </button>
          <div className="min-w-0">
            <h2 className="truncate text-[17px] font-semibold leading-tight text-[#141C18] dark:text-[#F0F5F2]">
              Batch Review ({items.length})
            </h2>
            <p className="mt-0.5 text-[11px] leading-tight text-[#55625B] dark:text-[#96A69D]">
              Review fields below, then save all at once
            </p>
          </div>
        </div>

        <PocketMenuDropdown
          variant="header"
          prefixLabel={t.pocket}
          value={targetFolder}
          pockets={pockets}
          newPocketLabel={t.newPocket}
          onSelect={onChangeTargetFolder}
          onCreateNew={onQuickCreatePocket}
        />
      </header>

      {/* Vertically Scrollable Receipt Cards */}
      <div className="flex-1 space-y-3.5 overflow-y-auto px-3.5 pb-6 pt-3.5">
        {items.map((item, idx) => {
          const cats = categoriesForType(item.isIncome);
          const wallets = walletsByPocket[item.folder.toLowerCase()] ?? [];
          const pocketCurrency = pocketCurrencies[item.folder.toLowerCase()] ?? 'IDR';
          const numericAmount = parseAmount(item.amountInput) ?? 0;
          const previewAmount = formatAmount(numericAmount, item.currency || pocketCurrency);

          return (
            <article
              key={item.id}
              className="space-y-3 rounded-[20px] border border-[#DCE3DF] bg-white p-4 shadow-sm dark:border-[#2A352F] dark:bg-[#141B17]"
            >
              {/* Card Header Row: 48x48 thumb + zoom badge, Receipt #N + green amount, trash icon */}
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() =>
                    onZoomImage(item.previewUrl, item.merchant || `Receipt #${idx + 1}`)
                  }
                  aria-label={`Zoom Receipt #${idx + 1}`}
                  className="relative h-12 w-12 shrink-0 overflow-hidden rounded-xl border border-[#DCE3DF] bg-[#F3F6F4] dark:border-[#2E3A34] dark:bg-[#0D1310]"
                >
                  <img
                    src={item.previewUrl}
                    alt={`Receipt #${idx + 1}`}
                    className="h-full w-full object-cover"
                  />
                  <span className="absolute bottom-0.5 right-0.5 flex h-5 w-5 items-center justify-center rounded-full bg-[#1C2420]/90 text-white ring-1 ring-white/25">
                    <ZoomIn className="h-3 w-3" />
                  </span>
                </button>

                <div className="min-w-0 flex-1">
                  <p className="text-[14px] font-medium leading-tight text-[#141C18] dark:text-[#ECF2EE]">
                    Receipt #{idx + 1}
                  </p>
                  <p className="font-num mt-0.5 truncate text-[16px] font-bold leading-tight text-[#0F6A50] dark:text-[#4AD4A5]">
                    {item.isIncome ? `+ ${previewAmount}` : previewAmount}
                  </p>
                </div>

                <button
                  type="button"
                  onClick={() => onRemoveItem(item.id)}
                  disabled={isSaving}
                  aria-label={`Remove Receipt #${idx + 1}`}
                  className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-[#6B7871] transition hover:bg-[#FEE2E2] hover:text-[#B9382C] dark:text-[#A4B2AA] dark:hover:bg-[#461F1B] dark:hover:text-[#F28B82]"
                >
                  <Trash2 className="h-[18px] w-[18px]" />
                </button>
              </div>

              {item.scanError && (
                <p className="inline-flex items-center gap-1.5 text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                  <AlertCircle className="h-3.5 w-3.5 shrink-0" />
                  <span>{item.scanError}</span>
                </p>
              )}

              {/* Full-width 2-column segmented toggle: Expense / Income */}
              <div className="grid grid-cols-2 overflow-hidden rounded-xl border border-[#C9D1CC] dark:border-[#3A463F]">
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
                  className={`flex min-h-[42px] items-center justify-center gap-1.5 border-r border-[#C9D1CC] text-[13px] font-semibold transition dark:border-[#3A463F] ${
                    !item.isIncome
                      ? 'bg-[#D5EDE3] text-[#053829] shadow-[inset_0_0_0_1px_rgba(15,106,80,0.45)] dark:bg-[#174E3B] dark:text-[#E8F8F2] dark:shadow-[inset_0_0_0_1px_rgba(90,212,172,0.55)]'
                      : 'bg-transparent text-[#55625B] hover:bg-[#F3F6F4] dark:text-[#A9B7AF] dark:hover:bg-[#1C2520]'
                  }`}
                >
                  {!item.isIncome && <Check className="h-4 w-4 shrink-0" />}
                  <span>{t.expense}</span>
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
                  className={`flex min-h-[42px] items-center justify-center gap-1.5 text-[13px] font-semibold transition ${
                    item.isIncome
                      ? 'bg-[#D5EDE3] text-[#053829] shadow-[inset_0_0_0_1px_rgba(15,106,80,0.45)] dark:bg-[#174E3B] dark:text-[#E8F8F2] dark:shadow-[inset_0_0_0_1px_rgba(90,212,172,0.55)]'
                      : 'bg-transparent text-[#55625B] hover:bg-[#F3F6F4] dark:text-[#A9B7AF] dark:hover:bg-[#1C2520]'
                  }`}
                >
                  {item.isIncome && <Check className="h-4 w-4 shrink-0" />}
                  <span>{t.income}</span>
                </button>
              </div>

              {/* 50/50 Split: Pocket & Wallet dropdowns (single + icon inside popovers) */}
              <div className="grid grid-cols-2 gap-2.5">
                <PocketMenuDropdown
                  value={item.folder}
                  pockets={pockets}
                  newPocketLabel={t.newPocket}
                  onSelect={(nextPocket) => {
                    const nextWallets = walletsByPocket[nextPocket.toLowerCase()] ?? [];
                    const keep = nextWallets.some((w) => w.id === item.walletId);
                    onUpdateItem(item.id, {
                      folder: nextPocket,
                      walletId: keep ? item.walletId : null,
                    });
                  }}
                  onCreateNew={onQuickCreatePocket}
                />
                <WalletMenuDropdown
                  walletId={item.walletId}
                  wallets={wallets}
                  newWalletLabel={t.newWallet}
                  onSelect={(wid) => onUpdateItem(item.id, {walletId: wid})}
                  onCreateNew={() => onQuickCreateWallet(item.folder)}
                />
              </div>

              {/* Outlined Merchant / Recipient */}
              <OutlinedField label="Merchant / Recipient" hasError={Boolean(item.merchantError)}>
                <input
                  type="text"
                  value={item.merchant}
                  onChange={(e) =>
                    onUpdateItem(item.id, {merchant: e.target.value, merchantError: null})
                  }
                  placeholder="Enter merchant or recipient"
                  className={`min-h-[48px] w-full rounded-xl border bg-transparent px-3.5 text-[15px] text-[#141C18] outline-none transition placeholder:text-[#86948C] focus:border-[#0F6A50] dark:text-[#EFF4F1] dark:placeholder:text-[#5F7067] dark:focus:border-[#5AD4AC] ${
                    item.merchantError
                      ? 'border-[#B9382C] dark:border-[#F28B82]'
                      : 'border-[#C4CCC7] dark:border-[#3B4740]'
                  }`}
                />
                {item.merchantError && (
                  <p className="mt-1 text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                    {item.merchantError}
                  </p>
                )}
              </OutlinedField>

              {/* 65/35 Split: Amount Paid + Currency */}
              <div className="grid grid-cols-[1.85fr_1fr] gap-2.5">
                <OutlinedField label="Amount Paid" hasError={Boolean(item.amountError)}>
                  <input
                    type="text"
                    inputMode="decimal"
                    value={item.amountInput}
                    onChange={(e) =>
                      onUpdateItem(item.id, {amountInput: e.target.value, amountError: null})
                    }
                    placeholder="0"
                    className={`font-num min-h-[48px] w-full rounded-xl border bg-transparent px-3.5 text-[15px] text-[#141C18] outline-none transition placeholder:text-[#86948C] focus:border-[#0F6A50] dark:text-[#EFF4F1] dark:placeholder:text-[#5F7067] dark:focus:border-[#5AD4AC] ${
                      item.amountError
                        ? 'border-[#B9382C] dark:border-[#F28B82]'
                        : 'border-[#C4CCC7] dark:border-[#3B4740]'
                    }`}
                  />
                </OutlinedField>

                <OutlinedField label="Currency">
                  <div className="relative">
                    <select
                      value={item.currency}
                      onChange={(e) => onUpdateItem(item.id, {currency: e.target.value})}
                      className="min-h-[48px] w-full appearance-none rounded-xl border border-[#C4CCC7] bg-transparent pl-3.5 pr-8 text-[15px] font-medium text-[#141C18] outline-none transition focus:border-[#0F6A50] dark:border-[#3B4740] dark:bg-[#141B17] dark:text-[#EFF4F1] dark:focus:border-[#5AD4AC]"
                    >
                      {CURRENCY_OPTIONS.map((opt) => (
                        <option key={opt.code} value={opt.code}>
                          {opt.code}
                        </option>
                      ))}
                    </select>
                    <ChevronDown className="pointer-events-none absolute right-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#55625B] dark:text-[#98A89F]" />
                  </div>
                </OutlinedField>
              </div>
              {item.amountError && (
                <p className="-mt-1.5 text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                  {item.amountError}
                </p>
              )}

              {/* Inline Currency Mismatch Conversion Pill */}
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

              {/* Full-width Outlined Date Input (YYYY-MM-DD) */}
              <OutlinedField label="Date" hasError={Boolean(item.dateError)}>
                <div className="relative">
                  <input
                    type="date"
                    value={item.date}
                    onChange={(e) =>
                      onUpdateItem(item.id, {date: e.target.value, dateError: null})
                    }
                    className={`font-num min-h-[48px] w-full rounded-xl border bg-transparent px-3.5 pr-10 text-[15px] text-[#141C18] outline-none transition focus:border-[#0F6A50] dark:text-[#EFF4F1] dark:[color-scheme:dark] dark:focus:border-[#5AD4AC] ${
                      item.dateError
                        ? 'border-[#B9382C] dark:border-[#F28B82]'
                        : 'border-[#C4CCC7] dark:border-[#3B4740]'
                    } [&::-webkit-calendar-picker-indicator]:opacity-0 [&::-webkit-calendar-picker-indicator]:absolute [&::-webkit-calendar-picker-indicator]:right-2 [&::-webkit-calendar-picker-indicator]:h-8 [&::-webkit-calendar-picker-indicator]:w-8 [&::-webkit-calendar-picker-indicator]:cursor-pointer`}
                  />
                  <Calendar className="pointer-events-none absolute right-3.5 top-1/2 h-[18px] w-[18px] -translate-y-1/2 text-[#55625B] dark:text-[#A4B2AA]" />
                </div>
                {item.dateError && (
                  <p className="mt-1 text-[11px] font-medium text-[#B9382C] dark:text-[#F28B82]">
                    {item.dateError}
                  </p>
                )}
              </OutlinedField>

              {/* Single-row Horizontally Scrollable Category Pill Chips */}
              <div className="no-scrollbar flex flex-nowrap items-center gap-2 overflow-x-auto py-0.5">
                {cats.map((cat) => {
                  const active = item.categoryId === cat.id;
                  const meta = CATEGORY_BY_ID[cat.id];
                  return (
                    <button
                      key={cat.id}
                      type="button"
                      onClick={() =>
                        onUpdateItem(item.id, {categoryId: cat.id as ExpenseCategoryId})
                      }
                      className={`inline-flex min-h-[34px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border px-2.5 text-xs font-medium transition ${
                        active
                          ? ''
                          : 'border-[#C9D1CC] bg-transparent text-[#46534C] hover:bg-[#EDF0EC] dark:border-[#3A463F] dark:text-[#B5C2BA] dark:hover:bg-[#1E2822]'
                      }`}
                      style={
                        active
                          ? {
                              backgroundColor: isDark
                                ? meta.containerHexDark
                                : meta.containerHexLight,
                              borderColor: `${meta.accentHex}88`,
                              color: isDark ? CATEGORY_DARK_TEXT_HEX[cat.id] : meta.accentHex,
                            }
                          : undefined
                      }
                    >
                      <CategoryIcon categoryId={cat.id} className="h-3.5 w-3.5 shrink-0" />
                      <span>{t.categories[cat.id]}</span>
                    </button>
                  );
                })}
              </div>

              {/* Outlined Notes / Payment Method */}
              <OutlinedField label="Notes / Payment Method">
                <input
                  type="text"
                  value={item.notes}
                  onChange={(e) => onUpdateItem(item.id, {notes: e.target.value})}
                  placeholder="Add note or payment method"
                  className="min-h-[48px] w-full rounded-xl border border-[#C4CCC7] bg-transparent px-3.5 text-[14px] text-[#141C18] outline-none transition placeholder:text-[#86948C] focus:border-[#0F6A50] dark:border-[#3B4740] dark:text-[#EFF4F1] dark:placeholder:text-[#5F7067] dark:focus:border-[#5AD4AC]"
                />
              </OutlinedField>
            </article>
          );
        })}
      </div>

      {/* Sticky Bottom Bar: Cancel (~35%) + Mint-green Save All (N) (~65%) */}
      <footer className="safe-bottom flex shrink-0 items-center gap-3 border-t border-[#DFE6E1] bg-white px-4 py-3 dark:border-[#26322C] dark:bg-[#19221D]">
        <button
          type="button"
          onClick={onClose}
          disabled={isSaving}
          className="min-h-[48px] flex-[0.35] rounded-2xl border border-[#C9D1CC] bg-[#F6F7F5] px-4 text-[14px] font-medium text-[#2A352F] transition hover:bg-[#E7ECE9] disabled:opacity-50 dark:border-[#3A463F] dark:bg-[#141B17] dark:text-[#E1E8E4] dark:hover:bg-[#1F2923]"
        >
          Cancel
        </button>
        <button
          type="button"
          onClick={onSaveAll}
          disabled={isSaving || items.length === 0}
          className="inline-flex min-h-[48px] flex-[0.65] items-center justify-center gap-2 rounded-2xl bg-[#0F6A50] px-4 text-[14px] font-semibold text-white transition hover:bg-[#0A4D3A] disabled:opacity-50 dark:bg-[#68DDB7] dark:text-[#043828] dark:hover:bg-[#5AD4AC]"
        >
          <CheckCircle2 className="h-[18px] w-[18px] shrink-0" />
          <span>{isSaving ? 'Saving...' : `${t.saveAll} (${items.length})`}</span>
        </button>
      </footer>
    </div>
  );
}
