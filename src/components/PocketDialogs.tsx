import {X} from 'lucide-react';
import {useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  POCKET_COLORS,
  POCKET_ICONS,
  type PocketColorId,
  type PocketIconId,
  type PocketSummary,
} from '../types/models';
import {
  CURRENCY_OPTIONS,
  currencyDisplayLabel,
  formatInputAmount,
  parseAmount,
} from '../utils/currency';
import {PocketIcon} from './Icons';

export interface PocketDialogState {
  editingName: string | null;
  initialName: string;
  initialIconId: PocketIconId;
  initialColorId: PocketColorId;
  initialCurrency: string;
  initialBudget: number;
}

export function PocketEditorDialog({
  t,
  state,
  existingNames,
  onSave,
  onClose,
}: {
  t: TranslationKeys;
  state: PocketDialogState;
  existingNames: string[];
  onSave: (data: {
    editingName: string | null;
    name: string;
    iconId: PocketIconId;
    colorId: PocketColorId;
    currency: string;
    monthlyBudget: number;
  }) => void;
  onClose: () => void;
}) {
  const [name, setName] = useState(state.initialName);
  const [iconId, setIconId] = useState<PocketIconId>(state.initialIconId);
  const [colorId, setColorId] = useState<PocketColorId>(state.initialColorId);
  const [currency, setCurrency] = useState(state.initialCurrency || 'IDR');
  const [budgetInput, setBudgetInput] = useState(
    state.initialBudget > 0 ? formatInputAmount(state.initialBudget, state.initialCurrency) : '',
  );
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = name.trim().replace(/\s+/g, ' ');
    if (!cleaned) {
      setError('Pocket name is required.');
      return;
    }
    if (cleaned.toLowerCase() === 'all' || cleaned.toLowerCase() === 'all pockets') {
      setError('Please choose a different Pocket name.');
      return;
    }
    const conflict = existingNames.some(
      (n) =>
        n.toLowerCase() === cleaned.toLowerCase() &&
        (!state.editingName || n.toLowerCase() !== state.editingName.toLowerCase()),
    );
    if (conflict) {
      setError('A Pocket with this name already exists.');
      return;
    }
    const parsedBudget = budgetInput.trim() ? parseAmount(budgetInput) ?? 0 : 0;
    onSave({
      editingName: state.editingName,
      name: cleaned,
      iconId,
      colorId,
      currency,
      monthlyBudget: parsedBudget > 0 ? parsedBudget : 0,
    });
  };

  return (
    <div
      className="fixed inset-0 z-[85] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <form
        onSubmit={handleSubmit}
        onClick={(e) => e.stopPropagation()}
        className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-t-3xl border border-[#E2E7E3] bg-white p-5 shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
      >
        <div className="mb-4 flex items-center justify-between">
          <h3 className="text-lg font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {state.editingName ? t.editPocket : t.newPocket}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.name}
            </label>
            <input
              type="text"
              value={name}
              onChange={(e) => {
                setName(e.target.value);
                setError(null);
              }}
              placeholder="e.g. Travel, Work, Groceries"
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA] dark:focus:border-[#5AD4AC]"
              autoFocus
            />
            {error && <p className="mt-1 text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">{error}</p>}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.currency}
              </label>
              <select
                value={currency}
                onChange={(e) => setCurrency(e.target.value)}
                className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              >
                {CURRENCY_OPTIONS.map((opt) => (
                  <option key={opt.code} value={opt.code}>
                    {currencyDisplayLabel(opt)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
                {t.optionalBudget}
              </label>
              <input
                type="text"
                inputMode="decimal"
                value={budgetInput}
                onChange={(e) => setBudgetInput(e.target.value)}
                placeholder="0"
                className="font-num w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              />
            </div>
          </div>

          <div>
            <label className="mb-2 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.icon}
            </label>
            <div className="grid grid-cols-6 gap-2">
              {POCKET_ICONS.map((opt) => {
                const active = opt.id === iconId;
                return (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setIconId(opt.id)}
                    title={opt.label}
                    className={`flex h-11 items-center justify-center rounded-xl border transition ${
                      active
                        ? 'border-[#0F6A50] bg-[#D5EDE3] text-[#053829] dark:border-[#5AD4AC] dark:bg-[#154C3B] dark:text-[#C2F2E0]'
                        : 'border-[#E2E7E3] bg-[#F6F7F5] text-[#55625B] dark:border-[#28332D] dark:bg-[#212B26] dark:text-[#A0B0A7]'
                    }`}
                  >
                    <PocketIcon iconId={opt.id} className="h-4.5 w-4.5" />
                  </button>
                );
              })}
            </div>
          </div>

          <div>
            <label className="mb-2 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.color}
            </label>
            <div className="grid grid-cols-8 gap-2">
              {POCKET_COLORS.map((opt) => {
                const active = opt.id === colorId;
                return (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setColorId(opt.id)}
                    title={opt.label}
                    className={`flex h-9 w-9 items-center justify-center rounded-full transition ${
                      active ? 'ring-2 ring-[#141C18] ring-offset-2 dark:ring-white dark:ring-offset-[#161E1A]' : ''
                    }`}
                    style={{backgroundColor: opt.accent}}
                  />
                );
              })}
            </div>
          </div>
        </div>

        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[44px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="submit"
            className="min-h-[44px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white transition hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.save}
          </button>
        </div>
      </form>
    </div>
  );
}

export function DeletePocketDialog({
  t,
  pocket,
  onConfirm,
  onClose,
}: {
  t: TranslationKeys;
  pocket: PocketSummary;
  onConfirm: () => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[90] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
          {t.deletePocket} &ldquo;{pocket.name}&rdquo;?
        </h3>
        <p className="mt-2 text-sm text-[#55625B] dark:text-[#A0B0A7]">
          Existing transactions ({pocket.transactionCount}) will be safely moved to your primary Pocket. Sub-wallets inside this Pocket will be removed.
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
