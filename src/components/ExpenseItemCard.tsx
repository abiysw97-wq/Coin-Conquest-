import {Camera, Check} from 'lucide-react';
import {useRef} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import {
  CATEGORY_BY_ID,
  categoryFromLabel,
  type Expense,
  type Wallet,
} from '../types/models';
import {formatAmount} from '../utils/currency';
import {formatShortDate} from '../utils/date';
import {CategoryIcon} from './Icons';
import {ReceiptThumbnail} from './ReceiptThumbnail';

export function ExpenseItemCard({
  expense,
  t,
  locale,
  showPocketBadge,
  wallet,
  isSelectionMode,
  isSelected,
  onClick,
  onLongPress,
  onThumbnailClick,
}: {
  expense: Expense;
  t: TranslationKeys;
  locale: string;
  showPocketBadge: boolean;
  wallet?: Wallet | null;
  isSelectionMode: boolean;
  isSelected: boolean;
  onClick: () => void;
  onLongPress: () => void;
  onThumbnailClick?: () => void;
}) {
  const catId = categoryFromLabel(expense.category, expense.isIncome);
  const cat = CATEGORY_BY_ID[catId];
  const timerRef = useRef<number | null>(null);
  const longPressedRef = useRef(false);

  const startPress = () => {
    longPressedRef.current = false;
    cancelPress();
    timerRef.current = window.setTimeout(() => {
      longPressedRef.current = true;
      onLongPress();
    }, 520);
  };

  const cancelPress = () => {
    if (timerRef.current != null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const handleClick = () => {
    if (longPressedRef.current) {
      longPressedRef.current = false;
      return;
    }
    onClick();
  };

  return (
    <div
      role="button"
      tabIndex={0}
      onClick={handleClick}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onClick();
        }
      }}
      onPointerDown={startPress}
      onPointerUp={cancelPress}
      onPointerLeave={cancelPress}
      onPointerCancel={cancelPress}
      onContextMenu={(e) => {
        e.preventDefault();
        onLongPress();
      }}
      className={`group flex min-h-[68px] items-center gap-3 rounded-2xl border p-3 transition select-none active:scale-[0.99] ${
        isSelected
          ? 'border-[#0F6A50] bg-[#D5EDE3]/50 dark:border-[#5AD4AC] dark:bg-[#154C3B]/45'
          : 'border-[#E2E7E3] bg-white hover:border-[#0F6A50]/35 dark:border-[#28332D] dark:bg-[#161E1A] dark:hover:border-[#5AD4AC]/35'
      }`}
    >
      {/* Multi-select checkbox */}
      {isSelectionMode && (
        <div
          className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-lg border-2 transition ${
            isSelected
              ? 'border-[#0F6A50] bg-[#0F6A50] text-white dark:border-[#5AD4AC] dark:bg-[#5AD4AC] dark:text-[#043828]'
              : 'border-[#C9D1CC] bg-transparent dark:border-[#3E4C44]'
          }`}
        >
          {isSelected && <Check className="h-3.5 w-3.5 stroke-[3]" />}
        </div>
      )}

      {/* Thumbnail / Category icon */}
      <div
        onClick={(e) => {
          if (expense.receiptImageId && !isSelectionMode && onThumbnailClick) {
            e.stopPropagation();
            onThumbnailClick();
          }
        }}
        className="relative flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-xl"
        style={{backgroundColor: cat.containerHexLight}}
      >
        <div
          className="absolute inset-0 flex items-center justify-center dark:hidden"
          style={{backgroundColor: cat.containerHexLight, color: cat.accentHex}}
        >
          <CategoryIcon categoryId={catId} className="h-5 w-5" />
        </div>
        <div
          className="absolute inset-0 hidden items-center justify-center dark:flex"
          style={{backgroundColor: cat.containerHexDark, color: cat.accentHex}}
        >
          <CategoryIcon categoryId={catId} className="h-5 w-5" />
        </div>
        {expense.receiptImageId && (
          <>
            <div className="relative z-10 h-full w-full">
              <ReceiptThumbnail receiptImageId={expense.receiptImageId} alt={expense.merchant} />
            </div>
            <span
              className="absolute bottom-0.5 right-0.5 z-20 flex h-4 w-4 items-center justify-center rounded-full border border-white text-white shadow-sm"
              style={{backgroundColor: cat.accentHex}}
            >
              <CategoryIcon categoryId={catId} className="h-2.5 w-2.5" />
            </span>
          </>
        )}
      </div>

      {/* Main Details */}
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-1.5">
          <p className="truncate text-sm font-semibold text-[#141C18] dark:text-[#E9EFEA]">
            {expense.merchant || t.categories[catId]}
          </p>
        </div>
        <div className="mt-0.5 flex flex-wrap items-center gap-1.5 text-[11px] text-[#55625B] dark:text-[#A0B0A7]">
          <span>{t.categories[catId]}</span>
          <span>•</span>
          <span>{formatShortDate(expense.date, locale)}</span>
          {showPocketBadge && (
            <span className="rounded-md bg-[#EDF0EC] px-1.5 py-0.5 text-[10px] font-semibold text-[#55625B] dark:bg-[#212B26] dark:text-[#A0B0A7]">
              {expense.folder}
            </span>
          )}
          {wallet && (
            <span className="inline-flex items-center gap-1 rounded-md bg-[#EDF0EC] px-1.5 py-0.5 text-[10px] font-semibold text-[#141C18] dark:bg-[#212B26] dark:text-[#E9EFEA]">
              <span
                className="h-1.5 w-1.5 rounded-full"
                style={{backgroundColor: wallet.colorHex}}
              />
              {wallet.name}
            </span>
          )}
          {expense.receiptImageId && (
            <Camera className="h-3 w-3 text-[#0F6A50] dark:text-[#5AD4AC]" />
          )}
        </div>
        {expense.notes && (
          <p className="mt-0.5 truncate text-[11px] text-[#55625B]/85 dark:text-[#A0B0A7]/85">
            {expense.notes}
          </p>
        )}
      </div>

      {/* Amount */}
      <div className="shrink-0 text-right">
        <p
          className={`font-num text-sm font-bold ${
            expense.isIncome
              ? 'text-[#059669] dark:text-[#4ADE80]'
              : 'text-[#141C18] dark:text-[#E9EFEA]'
          }`}
        >
          {expense.isIncome ? '+' : ''}
          {formatAmount(expense.amount, expense.currency)}
        </p>
      </div>
    </div>
  );
}
