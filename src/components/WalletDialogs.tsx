import {X} from 'lucide-react';
import {useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  WALLET_COLOR_DEFAULT,
  WALLET_COLOR_SWATCHES,
  type Wallet,
} from '../types/models';
import {formatInputAmount, parseAmount} from '../utils/currency';

export interface WalletDialogState {
  editingWalletId: number | null;
  pocketName: string;
  initialName: string;
  initialBudget: number | null;
  initialColorHex: string;
}

export function WalletEditorDialog({
  t,
  state,
  currency,
  onSave,
  onClose,
}: {
  t: TranslationKeys;
  state: WalletDialogState;
  currency: string;
  onSave: (data: {
    editingWalletId: number | null;
    pocketName: string;
    name: string;
    monthlyBudget: number | null;
    colorHex: string;
  }) => void;
  onClose: () => void;
}) {
  const [name, setName] = useState(state.initialName);
  const [budgetInput, setBudgetInput] = useState(
    state.initialBudget && state.initialBudget > 0
      ? formatInputAmount(state.initialBudget, currency)
      : '',
  );
  const [colorHex, setColorHex] = useState(state.initialColorHex || WALLET_COLOR_DEFAULT);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = name.trim();
    if (!cleaned) {
      setError('Wallet name is required.');
      return;
    }
    const parsed = budgetInput.trim() ? parseAmount(budgetInput) : null;
    onSave({
      editingWalletId: state.editingWalletId,
      pocketName: state.pocketName,
      name: cleaned,
      monthlyBudget: parsed && parsed > 0 ? parsed : null,
      colorHex,
    });
  };

  return (
    <div
      className="fixed inset-0 z-[90] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <form
        onSubmit={handleSubmit}
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
      >
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
              {state.editingWalletId != null ? t.editWallet : t.newWallet}
            </h3>
            <p className="text-xs text-[#55625B] dark:text-[#A0B0A7]">{state.pocketName}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-3.5">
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
              placeholder="e.g. BCA, GoPay, SeaBank, Cash"
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
              autoFocus
            />
            {error && <p className="mt-1 text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">{error}</p>}
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.optionalBudget} ({currency})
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

          <div>
            <label className="mb-2 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              {t.color}
            </label>
            <div className="grid grid-cols-8 gap-2">
              {WALLET_COLOR_SWATCHES.map((sw) => {
                const active = sw.hex.toLowerCase() === colorHex.toLowerCase();
                return (
                  <button
                    key={sw.hex}
                    type="button"
                    onClick={() => setColorHex(sw.hex)}
                    title={sw.label}
                    className={`h-8 w-8 rounded-full transition ${
                      active ? 'ring-2 ring-[#141C18] ring-offset-2 dark:ring-white dark:ring-offset-[#161E1A]' : ''
                    }`}
                    style={{backgroundColor: sw.hex}}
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
            className="min-h-[42px] rounded-xl px-4 text-sm font-semibold text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            {t.cancel}
          </button>
          <button
            type="submit"
            className="min-h-[42px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.save}
          </button>
        </div>
      </form>
    </div>
  );
}

export function DeleteWalletDialog({
  t,
  wallet,
  onConfirm,
  onClose,
}: {
  t: TranslationKeys;
  wallet: Wallet;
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
          {t.deleteWallet} &ldquo;{wallet.name}&rdquo;?
        </h3>
        <p className="mt-2 text-sm text-[#55625B] dark:text-[#A0B0A7]">
          Transactions linked to this wallet will remain in your Pocket without a wallet tag.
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
