import {Pencil, Plus, Trash2, X} from 'lucide-react';
import type {TranslationKeys} from '../i18n/translations';
import type {Wallet, WalletSummary} from '../types/models';
import {formatAmount} from '../utils/currency';
import {BudgetHealthBar} from './BudgetHealthBar';

export function ManageWalletsSheet({
  t,
  pocketName,
  wallets,
  currency,
  onCreateWallet,
  onEditWallet,
  onDeleteWallet,
  onClose,
}: {
  t: TranslationKeys;
  pocketName: string;
  wallets: WalletSummary[];
  currency: string;
  onCreateWallet: () => void;
  onEditWallet: (wallet: Wallet) => void;
  onDeleteWallet: (wallet: Wallet) => void;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-[75] flex items-end justify-center bg-black/50 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[82dvh] w-full max-w-md overflow-y-auto rounded-t-3xl border border-[#E2E7E3] bg-white p-5 shadow-2xl sm:rounded-3xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h2 className="text-lg font-bold text-[#141C18] dark:text-[#E9EFEA]">
              {t.manageWallets}
            </h2>
            <p className="text-xs text-[#55625B] dark:text-[#A0B0A7]">{pocketName}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {wallets.length === 0 ? (
          <p className="rounded-2xl border border-dashed border-[#C9D1CC] p-6 text-center text-sm text-[#55625B] dark:border-[#3E4C44] dark:text-[#A0B0A7]">
            No sub-wallets in this Pocket yet. Add bank accounts, e-wallets, or cash to track share &amp; budgets.
          </p>
        ) : (
          <div className="space-y-2.5">
            {wallets.map((ws) => (
              <div
                key={ws.wallet.id}
                className="rounded-2xl border border-[#E2E7E3] bg-[#F6F7F5] p-3 dark:border-[#28332D] dark:bg-[#212B26]"
              >
                <div className="flex items-center gap-3">
                  <span
                    className="h-3.5 w-3.5 shrink-0 rounded-full"
                    style={{backgroundColor: ws.wallet.colorHex}}
                  />
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-bold text-[#141C18] dark:text-[#E9EFEA]">
                      {ws.wallet.name}
                    </p>
                    <p className="font-num text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
                      {formatAmount(ws.monthlySpent, currency)}
                      {ws.hasBudget
                        ? ` / ${formatAmount(ws.budgetAmount, currency)} (${Math.round(ws.budgetRatio * 100)}%)`
                        : ` • ${t.noBudget}`}
                    </p>
                  </div>
                  <div className="flex shrink-0 items-center gap-1">
                    <button
                      type="button"
                      onClick={() => onEditWallet(ws.wallet)}
                      aria-label={t.editWallet}
                      className="flex h-8 w-8 items-center justify-center rounded-lg text-[#55625B] hover:bg-white dark:text-[#A0B0A7] dark:hover:bg-[#161E1A]"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteWallet(ws.wallet)}
                      aria-label={t.deleteWallet}
                      className="flex h-8 w-8 items-center justify-center rounded-lg text-[#B9382C] hover:bg-[#FEE2E2] dark:text-[#F28B82] dark:hover:bg-[#461F1B]"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
                {ws.hasBudget && (
                  <div className="mt-2">
                    <BudgetHealthBar ratio={ws.budgetRatio} status={ws.budgetStatus} />
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        <button
          type="button"
          onClick={onCreateWallet}
          className="mt-4 inline-flex min-h-[46px] w-full items-center justify-center gap-2 rounded-2xl bg-[#0F6A50] text-sm font-semibold text-white transition hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
        >
          <Plus className="h-4 w-4" />
          <span>{t.newWallet}</span>
        </button>
      </div>
    </div>
  );
}
