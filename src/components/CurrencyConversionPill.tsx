import {ArrowRightLeft, Pencil, RefreshCw, X} from 'lucide-react';
import {useState} from 'react';
import {
  appendNotePreservingOriginal,
  buildOrigNoteSuffix,
  computeCrossRate,
  formatPlainRateInput,
  formatRate,
  parseUserRate,
} from '../services/exchangeRateService';
import {formatAmount, formatInputAmount, parseAmount} from '../utils/currency';

export function CurrencyConversionPill({
  currentCurrency,
  currentAmountInput,
  pocketCurrency,
  currentNotes,
  exchangeRates,
  onRefreshRates,
  onApplyConversion,
  convertLabel = 'Convert to',
  editRateLabel = 'Edit Rate',
}: {
  currentCurrency: string;
  currentAmountInput: string;
  pocketCurrency: string;
  currentNotes: string;
  exchangeRates: Record<string, number>;
  onRefreshRates?: () => Promise<void>;
  onApplyConversion: (next: {
    amountInput: string;
    currency: string;
    notes: string;
  }) => void;
  convertLabel?: string;
  editRateLabel?: string;
}) {
  const [showRateDialog, setShowRateDialog] = useState(false);
  const [rateDraft, setRateDraft] = useState('');
  const [isRefreshing, setIsRefreshing] = useState(false);

  const fromCode = currentCurrency.trim().toUpperCase();
  const toCode = pocketCurrency.trim().toUpperCase();
  if (!fromCode || !toCode || fromCode === toCode) return null;

  const parsedAmount = parseAmount(currentAmountInput) ?? 0;
  const rate = computeCrossRate(exchangeRates, fromCode, toCode);
  const converted = rate != null && parsedAmount > 0 ? parsedAmount * rate : null;

  const handleConvert = (appliedRate: number) => {
    if (parsedAmount <= 0 || !Number.isFinite(appliedRate) || appliedRate <= 0) return;
    const newAmt = parsedAmount * appliedRate;
    const suffix = buildOrigNoteSuffix(parsedAmount, fromCode, appliedRate);
    onApplyConversion({
      amountInput: formatInputAmount(newAmt, toCode),
      currency: toCode,
      notes: appendNotePreservingOriginal(currentNotes, suffix),
    });
  };

  const openRateEditor = () => {
    setRateDraft(rate != null ? formatPlainRateInput(rate) : '');
    setShowRateDialog(true);
  };

  const handleRefresh = async () => {
    if (!onRefreshRates || isRefreshing) return;
    setIsRefreshing(true);
    try {
      await onRefreshRates();
    } finally {
      setIsRefreshing(false);
    }
  };

  return (
    <>
      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-[#C26B27]/30 bg-[#FCECD9]/70 px-3 py-2 text-xs text-[#7C3F0E] dark:border-[#F2B066]/30 dark:bg-[#472C12]/60 dark:text-[#FCECD9]">
        <button
          type="button"
          onClick={() => {
            if (rate != null && parsedAmount > 0) handleConvert(rate);
            else openRateEditor();
          }}
          className="inline-flex min-h-[32px] items-center gap-1.5 font-semibold hover:opacity-80"
        >
          <ArrowRightLeft className="h-3.5 w-3.5 shrink-0" />
          <span>
            {convertLabel} {toCode}
            {converted != null ? ` (${formatAmount(converted, toCode)})` : ''}
          </span>
        </button>

        <div className="ml-auto flex items-center gap-1.5">
          {rate != null && (
            <span className="font-num text-[11px] opacity-80">
              1 {fromCode} ≈ {formatRate(rate)} {toCode}
            </span>
          )}
          <button
            type="button"
            onClick={openRateEditor}
            aria-label={editRateLabel}
            className="inline-flex min-h-[28px] items-center gap-1 rounded-lg bg-white/80 px-2 py-1 text-[11px] font-semibold text-[#7C3F0E] transition hover:bg-white dark:bg-[#212B26] dark:text-[#FCECD9]"
          >
            <Pencil className="h-3 w-3" />
            <span>{editRateLabel}</span>
          </button>
          {onRefreshRates && (
            <button
              type="button"
              onClick={handleRefresh}
              aria-label="Refresh rates"
              className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-white/70 text-[#7C3F0E] transition hover:bg-white dark:bg-[#212B26] dark:text-[#FCECD9]"
            >
              <RefreshCw className={`h-3 w-3 ${isRefreshing ? 'animate-spin' : ''}`} />
            </button>
          )}
        </div>
      </div>

      {showRateDialog && (
        <div
          className="fixed inset-0 z-[90] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
          onClick={() => setShowRateDialog(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
                {fromCode} → {toCode} Rate
              </h3>
              <button
                type="button"
                onClick={() => setShowRateDialog(false)}
                className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mb-3 text-xs text-[#55625B] dark:text-[#A0B0A7]">
              Enter how many {toCode} equal 1 {fromCode}. The original amount will be saved in Notes.
            </p>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              1 {fromCode} = ? {toCode}
            </label>
            <input
              type="text"
              inputMode="decimal"
              value={rateDraft}
              onChange={(e) => setRateDraft(e.target.value)}
              placeholder={rate != null ? formatPlainRateInput(rate) : 'e.g. 16000'}
              className="font-num mb-3 w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA] dark:focus:border-[#5AD4AC]"
              autoFocus
            />
            {(() => {
              const typedRate = parseUserRate(rateDraft);
              if (typedRate == null || parsedAmount <= 0) return null;
              return (
                <p className="font-num mb-3 text-xs font-semibold text-[#0F6A50] dark:text-[#5AD4AC]">
                  {formatAmount(parsedAmount, fromCode)} → {formatAmount(parsedAmount * typedRate, toCode)}
                </p>
              );
            })()}
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowRateDialog(false)}
                className="min-h-[40px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={parseUserRate(rateDraft) == null || parsedAmount <= 0}
                onClick={() => {
                  const typedRate = parseUserRate(rateDraft);
                  if (typedRate != null && parsedAmount > 0) {
                    handleConvert(typedRate);
                    setShowRateDialog(false);
                  }
                }}
                className="min-h-[40px] rounded-xl bg-[#0F6A50] px-4 text-sm font-semibold text-white transition hover:bg-[#0A4D3A] disabled:opacity-40 dark:bg-[#5AD4AC] dark:text-[#043828]"
              >
                Convert
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
