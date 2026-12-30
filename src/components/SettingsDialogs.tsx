import {Check, ExternalLink, Eye, EyeOff, FileSpreadsheet, Sparkles, WifiOff, X} from 'lucide-react';
import {useState} from 'react';
import {LANGUAGE_OPTIONS, type TranslationKeys} from '../i18n/translations';
import {FALLBACK_GEMINI_MODELS} from '../stores/settingsStore';
import type {
  AppLanguageCode,
  Expense,
  HistoryImportResult,
} from '../types/models';
import {extractGeminiApiKey} from '../utils/apiKeyUtils';
import {formatAmount} from '../utils/currency';
import {currentMonthPrefix, formatMonthCycleTitle, shiftMonth} from '../utils/date';

export function ScanSettingsDialog({
  t,
  apiKey,
  modelName,
  preferOfflineMode,
  onSave,
  onClose,
}: {
  t: TranslationKeys;
  apiKey: string;
  modelName: string;
  preferOfflineMode: boolean;
  onSave: (data: {apiKey: string; modelName: string; preferOfflineMode: boolean}) => void;
  onClose: () => void;
}) {
  const [keyDraft, setKeyDraft] = useState(apiKey);
  const [modelDraft, setModelDraft] = useState(modelName);
  const [offlineDraft, setOfflineDraft] = useState(preferOfflineMode);
  const [showKey, setShowKey] = useState(false);

  const handlePasteKey = (val: string) => {
    const extracted = extractGeminiApiKey(val);
    setKeyDraft(extracted ?? val.trim());
  };

  return (
    <div
      className="fixed inset-0 z-[85] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-t-3xl border border-[#E2E7E3] bg-white p-5 shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between">
          <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {t.scanSettings}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Mode Toggle */}
        <div className="mb-4 grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => setOfflineDraft(true)}
            className={`flex flex-col items-start gap-1 rounded-2xl border p-3 text-left transition ${
              offlineDraft || !keyDraft.trim()
                ? 'border-[#0F6A50] bg-[#D5EDE3]/60 dark:border-[#5AD4AC] dark:bg-[#154C3B]/45'
                : 'border-[#E2E7E3] bg-[#F6F7F5] dark:border-[#28332D] dark:bg-[#212B26]'
            }`}
          >
            <WifiOff className="h-4 w-4 text-[#0F6A50] dark:text-[#5AD4AC]" />
            <span className="text-xs font-bold text-[#141C18] dark:text-[#E9EFEA]">
              {t.fastLocalScan}
            </span>
            <span className="text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
              Offline Tesseract.js OCR
            </span>
          </button>

          <button
            type="button"
            onClick={() => setOfflineDraft(false)}
            className={`flex flex-col items-start gap-1 rounded-2xl border p-3 text-left transition ${
              !offlineDraft && keyDraft.trim()
                ? 'border-[#0F6A50] bg-[#D5EDE3]/60 dark:border-[#5AD4AC] dark:bg-[#154C3B]/45'
                : 'border-[#E2E7E3] bg-[#F6F7F5] dark:border-[#28332D] dark:bg-[#212B26]'
            }`}
          >
            <Sparkles className="h-4 w-4 text-[#C26B27] dark:text-[#F2B066]" />
            <span className="text-xs font-bold text-[#141C18] dark:text-[#E9EFEA]">
              {t.geminiAiScan}
            </span>
            <span className="text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
              Optional higher accuracy
            </span>
          </button>
        </div>

        <div className="space-y-3">
          <div>
            <div className="mb-1 flex items-center justify-between">
              <label className="text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                Optional Gemini API Key (Stored locally)
              </label>
              <a
                href="https://aistudio.google.com/apikey"
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#0F6A50] hover:underline dark:text-[#5AD4AC]"
              >
                <span>Get key</span>
                <ExternalLink className="h-3 w-3" />
              </a>
            </div>
            <div className="relative">
              <input
                type={showKey ? 'text' : 'password'}
                value={keyDraft}
                onChange={(e) => handlePasteKey(e.target.value)}
                placeholder="AIza... (optional)"
                className="font-num w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] py-2.5 pl-3 pr-10 text-xs text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              />
              <button
                type="button"
                onClick={() => setShowKey((v) => !v)}
                className="absolute right-2 top-1/2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-lg text-[#55625B]"
              >
                {showKey ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            <p className="mt-1 text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
              Saved only in this browser&apos;s localStorage and sent directly to Google&apos;s Gemini REST endpoint. Leave blank for 100% offline scanning.
            </p>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              Preferred Model
            </label>
            <select
              value={modelDraft}
              onChange={(e) => setModelDraft(e.target.value)}
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-xs font-semibold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            >
              {FALLBACK_GEMINI_MODELS.map((m) => (
                <option key={m} value={m}>
                  {m}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="mt-5 flex justify-end gap-2">
          {apiKey && (
            <button
              type="button"
              onClick={() => {
                onSave({apiKey: '', modelName: modelDraft, preferOfflineMode: true});
              }}
              className="mr-auto min-h-[42px] rounded-xl px-3 text-xs font-semibold text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
            >
              Clear Key
            </button>
          )}
          <button
            type="button"
            onClick={onClose}
            className="min-h-[42px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="button"
            onClick={() =>
              onSave({
                apiKey: keyDraft.trim(),
                modelName: modelDraft,
                preferOfflineMode: offlineDraft,
              })
            }
            className="min-h-[42px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.save}
          </button>
        </div>
      </div>
    </div>
  );
}

export function LanguagePickerDialog({
  t,
  selectedLanguage,
  onSelect,
  onClose,
}: {
  t: TranslationKeys;
  selectedLanguage: AppLanguageCode;
  onSelect: (code: AppLanguageCode) => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[85] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-3 flex items-center justify-between">
          <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">{t.language}</h3>
          <button
            type="button"
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="space-y-1.5">
          {LANGUAGE_OPTIONS.map((opt) => {
            const active = opt.code === selectedLanguage;
            return (
              <button
                key={opt.code}
                type="button"
                onClick={() => {
                  onSelect(opt.code);
                  onClose();
                }}
                className={`flex min-h-[44px] w-full items-center justify-between rounded-xl px-3.5 text-left transition ${
                  active
                    ? 'bg-[#D5EDE3] text-[#053829] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                    : 'text-[#141C18] hover:bg-[#EDF0EC] dark:text-[#E9EFEA] dark:hover:bg-[#212B26]'
                }`}
              >
                <div>
                  <p className="text-sm font-bold">{opt.nativeLabel}</p>
                  <p className="text-[11px] opacity-75">{opt.englishLabel}</p>
                </div>
                {active && <Check className="h-4 w-4" />}
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}

export function MonthlyStartDayDialog({
  t,
  locale,
  currentDay,
  onSave,
  onClose,
}: {
  t: TranslationKeys;
  locale: string;
  currentDay: number;
  onSave: (day: number) => void;
  onClose: () => void;
}) {
  const [selected, setSelected] = useState(currentDay);
  const thisMonth = currentMonthPrefix();
  const prevMonth = shiftMonth(thisMonth, -1);

  return (
    <div
      className="fixed inset-0 z-[85] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-3 flex items-center justify-between">
          <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {t.monthlyStartDay}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <p className="mb-3 text-xs text-[#55625B] dark:text-[#A0B0A7]">
          Pick your payday or billing cycle start day. Short months clamp automatically so no day is skipped.
        </p>

        <div className="mb-3 grid grid-cols-7 gap-1.5">
          {Array.from({length: 31}, (_, idx) => idx + 1).map((day) => {
            const active = day === selected;
            return (
              <button
                key={day}
                type="button"
                onClick={() => setSelected(day)}
                className={`font-num flex h-9 items-center justify-center rounded-lg text-xs font-bold transition ${
                  active
                    ? 'bg-[#0F6A50] text-white dark:bg-[#5AD4AC] dark:text-[#043828]'
                    : 'bg-[#F6F7F5] text-[#141C18] hover:bg-[#EDF0EC] dark:bg-[#212B26] dark:text-[#E9EFEA]'
                }`}
              >
                {day}
              </button>
            );
          })}
        </div>

        <div className="mb-4 rounded-xl bg-[#EDF0EC] p-3 text-xs dark:bg-[#212B26]">
          <p className="font-semibold text-[#55625B] dark:text-[#A0B0A7]">Live cycle preview</p>
          <p className="font-num mt-1 font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {formatMonthCycleTitle(thisMonth, selected, locale)}
          </p>
          <p className="font-num mt-0.5 text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
            Prev: {formatMonthCycleTitle(prevMonth, selected, locale)}
          </p>
        </div>

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[42px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="button"
            onClick={() => {
              onSave(selected);
              onClose();
            }}
            className="min-h-[42px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.save}
          </button>
        </div>
      </div>
    </div>
  );
}

export function HistoryImportPreviewDialog({
  t,
  preview,
  pockets,
  selectedPocket,
  isImporting,
  onSelectPocket,
  onConfirm,
  onClose,
}: {
  t: TranslationKeys;
  preview: HistoryImportResult;
  pockets: string[];
  selectedPocket: string;
  isImporting: boolean;
  onSelectPocket: (name: string) => void;
  onConfirm: () => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[85] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-2xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-3 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-5 w-5 text-[#0F6A50] dark:text-[#5AD4AC]" />
            <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
              Import Preview
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <p className="truncate text-xs font-medium text-[#55625B] dark:text-[#A0B0A7]">
          {preview.fileName}
        </p>

        {preview.rows.length === 0 ? (
          <p className="my-4 rounded-xl bg-[#FEE2E2]/60 p-3 text-xs font-medium text-[#991B1B] dark:bg-[#461F1B] dark:text-[#FECACA]">
            No valid transactions found. Ensure your file has Date and Amount columns (Money Lover CSV/TSV/XLSX supported).
          </p>
        ) : (
          <div className="my-3 space-y-3">
            <div className="grid grid-cols-2 gap-2 text-xs">
              <div className="rounded-xl bg-[#F6F7F5] p-3 dark:bg-[#212B26]">
                <p className="text-[#55625B] dark:text-[#A0B0A7]">Valid Rows</p>
                <p className="font-num mt-0.5 text-lg font-bold text-[#141C18] dark:text-[#E9EFEA]">
                  {preview.rows.length}
                </p>
              </div>
              <div className="rounded-xl bg-[#F6F7F5] p-3 dark:bg-[#212B26]">
                <p className="text-[#55625B] dark:text-[#A0B0A7]">Skipped</p>
                <p className="font-num mt-0.5 text-lg font-bold text-[#141C18] dark:text-[#E9EFEA]">
                  {preview.skippedRows}
                </p>
              </div>
              <div className="rounded-xl bg-[#F6F7F5] p-3 dark:bg-[#212B26]">
                <p className="text-[#55625B] dark:text-[#A0B0A7]">Expenses</p>
                <p className="font-num mt-0.5 text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                  {formatAmount(preview.totalExpensePrimary, preview.primaryCurrency)}
                </p>
              </div>
              <div className="rounded-xl bg-[#D5EDE3]/60 p-3 dark:bg-[#154C3B]/45">
                <p className="text-[#053829] dark:text-[#C2F2E0]">Income</p>
                <p className="font-num mt-0.5 text-sm font-bold text-[#059669] dark:text-[#4ADE80]">
                  +{formatAmount(preview.totalIncomePrimary, preview.primaryCurrency)}
                </p>
              </div>
            </div>
            <p className="font-num text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
              Range: {preview.minDate} – {preview.maxDate}
              {preview.hasMixedCurrencies ? ' • Multiple currencies detected' : ''}
            </p>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                Target {t.pocket}
              </label>
              <select
                value={selectedPocket}
                onChange={(e) => onSelectPocket(e.target.value)}
                className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm font-semibold text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              >
                {pockets.map((p) => (
                  <option key={p} value={p}>
                    {p}
                  </option>
                ))}
              </select>
            </div>
          </div>
        )}

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            disabled={isImporting}
            className="min-h-[42px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="button"
            disabled={preview.rows.length === 0 || isImporting}
            onClick={onConfirm}
            className="min-h-[42px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white disabled:opacity-40 dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {isImporting ? 'Importing...' : `Import ${preview.rows.length}`}
          </button>
        </div>
      </div>
    </div>
  );
}

export function DeleteExpenseDialog({
  t,
  expense,
  onConfirm,
  onClose,
}: {
  t: TranslationKeys;
  expense: Expense;
  onConfirm: () => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[95] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
          Delete &ldquo;{expense.merchant}&rdquo;?
        </h3>
        <p className="font-num mt-1.5 text-sm text-[#55625B] dark:text-[#A0B0A7]">
          {expense.isIncome ? '+' : ''}
          {formatAmount(expense.amount, expense.currency)} • {expense.date}
        </p>
        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[42px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="button"
            onClick={onConfirm}
            className="min-h-[42px] rounded-xl bg-[#B9382C] px-4 text-sm font-semibold text-white hover:bg-[#992C22]"
          >
            {t.delete}
          </button>
        </div>
      </div>
    </div>
  );
}
