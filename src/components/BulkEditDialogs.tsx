import {X} from 'lucide-react';
import {useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  EXPENSE_CATEGORIES,
  type ExpenseCategoryId,
  type Wallet,
} from '../types/models';

export function BulkEditDialog({
  t,
  selectedCount,
  pockets,
  walletsByPocket,
  onApply,
  onClose,
}: {
  t: TranslationKeys;
  selectedCount: number;
  pockets: string[];
  walletsByPocket: Record<string, Wallet[]>;
  onApply: (patch: {
    pocket?: string;
    walletId?: number | null;
    updateWallet: boolean;
    categoryId?: ExpenseCategoryId;
  }) => void;
  onClose: () => void;
}) {
  const [pocket, setPocket] = useState<string>('');
  const [walletChoice, setWalletChoice] = useState<string>('__keep__');
  const [categoryId, setCategoryId] = useState<string>('');

  const targetPocketForWallets = pocket || pockets[0] || '';
  const availableWallets = targetPocketForWallets
    ? walletsByPocket[targetPocketForWallets.toLowerCase()] ?? []
    : [];

  return (
    <div
      className="fixed inset-0 z-[90] flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-3 flex items-center justify-between">
          <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {t.bulkEdit} ({selectedCount})
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              Move to {t.pocket}
            </label>
            <select
              value={pocket}
              onChange={(e) => {
                setPocket(e.target.value);
                setWalletChoice('__keep__');
              }}
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            >
              <option value="">Keep unchanged</option>
              {pockets.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              Assign {t.wallet}
            </label>
            <select
              value={walletChoice}
              onChange={(e) => setWalletChoice(e.target.value)}
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            >
              <option value="__keep__">Keep unchanged</option>
              <option value="__none__">Clear wallet</option>
              {availableWallets.map((w) => (
                <option key={w.id} value={String(w.id)}>
                  {w.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#55625B] dark:text-[#A0B0A7]">
              Set {t.category}
            </label>
            <select
              value={categoryId}
              onChange={(e) => setCategoryId(e.target.value)}
              className="w-full rounded-xl border border-[#C9D1CC] bg-[#F6F7F5] px-3 py-2.5 text-sm text-[#141C18] outline-none dark:border-[#3E4C44] dark:bg-[#0E1411] dark:text-[#E9EFEA]"
            >
              <option value="">Keep unchanged</option>
              {EXPENSE_CATEGORIES.map((c) => (
                <option key={c.id} value={c.id}>
                  {t.categories[c.id]} {c.isIncome ? '(Income)' : ''}
                </option>
              ))}
            </select>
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
            type="button"
            disabled={!pocket && walletChoice === '__keep__' && !categoryId}
            onClick={() => {
              onApply({
                pocket: pocket || undefined,
                updateWallet: walletChoice !== '__keep__',
                walletId:
                  walletChoice === '__none__'
                    ? null
                    : walletChoice !== '__keep__'
                      ? Number(walletChoice)
                      : undefined,
                categoryId: (categoryId as ExpenseCategoryId) || undefined,
              });
            }}
            className="min-h-[42px] rounded-xl bg-[#0F6A50] px-5 text-sm font-semibold text-white disabled:opacity-40 dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            {t.apply}
          </button>
        </div>
      </div>
    </div>
  );
}

export function BulkDeleteConfirmDialog({
  t,
  count,
  onConfirm,
  onClose,
}: {
  t: TranslationKeys;
  count: number;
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
          Delete {count} transaction(s)?
        </h3>
        <p className="mt-2 text-sm text-[#55625B] dark:text-[#A0B0A7]">
          You can undo this immediately from the bottom banner after deleting.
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
