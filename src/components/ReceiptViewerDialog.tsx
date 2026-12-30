import {Download, Pencil, RotateCcw, Share2, Trash2, X} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';
import type {Expense} from '../types/models';
import {formatAmount} from '../utils/currency';
import {formatFullDate} from '../utils/date';
import {getReceiptBlob, getReceiptObjectUrl, shareOrDownloadBlob} from '../utils/imageStorage';

export function ReceiptViewerDialog({
  t,
  locale,
  expense,
  directImageUrl,
  titleOverride,
  onEdit,
  onDelete,
  onClose,
}: {
  t: TranslationKeys;
  locale: string;
  expense?: Expense | null;
  directImageUrl?: string | null;
  titleOverride?: string;
  onEdit?: () => void;
  onDelete?: () => void;
  onClose: () => void;
}) {
  const [url, setUrl] = useState<string | null>(directImageUrl ?? null);
  const [scale, setScale] = useState(1);
  const [offset, setOffset] = useState({x: 0, y: 0});
  const dragStartRef = useRef<{x: number; y: number; ox: number; oy: number} | null>(null);
  const pinchStartRef = useRef<{dist: number; scale: number} | null>(null);
  const lastTapRef = useRef(0);

  useEffect(() => {
    if (directImageUrl) {
      setUrl(directImageUrl);
      return;
    }
    let active = true;
    if (expense?.receiptImageId) {
      getReceiptObjectUrl(expense.receiptImageId).then((resolved) => {
        if (active) setUrl(resolved);
      });
    } else {
      setUrl(null);
    }
    return () => {
      active = false;
    };
  }, [directImageUrl, expense?.receiptImageId]);

  const resetZoom = () => {
    setScale(1);
    setOffset({x: 0, y: 0});
  };

  const handleDoubleTap = () => {
    const now = Date.now();
    if (now - lastTapRef.current < 300) {
      if (scale > 1.1) resetZoom();
      else setScale(2.5);
    }
    lastTapRef.current = now;
  };

  const handleWheel = (e: React.WheelEvent) => {
    e.preventDefault();
    const delta = e.deltaY < 0 ? 0.35 : -0.35;
    setScale((prev) => {
      const next = Math.min(5, Math.max(1, prev + delta));
      if (next === 1) setOffset({x: 0, y: 0});
      return next;
    });
  };

  const handleTouchStart = (e: React.TouchEvent) => {
    if (e.touches.length === 2) {
      const dx = e.touches[0].clientX - e.touches[1].clientX;
      const dy = e.touches[0].clientY - e.touches[1].clientY;
      pinchStartRef.current = {dist: Math.hypot(dx, dy), scale};
    } else if (e.touches.length === 1 && scale > 1) {
      dragStartRef.current = {
        x: e.touches[0].clientX,
        y: e.touches[0].clientY,
        ox: offset.x,
        oy: offset.y,
      };
    }
  };

  const handleTouchMove = (e: React.TouchEvent) => {
    if (e.touches.length === 2 && pinchStartRef.current) {
      const dx = e.touches[0].clientX - e.touches[1].clientX;
      const dy = e.touches[0].clientY - e.touches[1].clientY;
      const ratio = Math.hypot(dx, dy) / Math.max(1, pinchStartRef.current.dist);
      const next = Math.min(5, Math.max(1, pinchStartRef.current.scale * ratio));
      setScale(next);
      if (next <= 1.05) setOffset({x: 0, y: 0});
    } else if (e.touches.length === 1 && dragStartRef.current && scale > 1) {
      setOffset({
        x: dragStartRef.current.ox + (e.touches[0].clientX - dragStartRef.current.x),
        y: dragStartRef.current.oy + (e.touches[0].clientY - dragStartRef.current.y),
      });
    }
  };

  const handleTouchEnd = () => {
    dragStartRef.current = null;
    pinchStartRef.current = null;
  };

  const handleShareOrDownload = async () => {
    if (expense?.receiptImageId) {
      const blob = await getReceiptBlob(expense.receiptImageId);
      if (blob) {
        const safeName = (expense.merchant || 'receipt').replace(/[^A-Za-z0-9]+/g, '_');
        await shareOrDownloadBlob(blob, `CoinConquest_${safeName}_${expense.date}.jpg`, expense.merchant);
      }
    } else if (url) {
      const a = document.createElement('a');
      a.href = url;
      a.download = `CoinConquest_receipt.jpg`;
      a.click();
    }
  };

  return (
    <div className="fixed inset-0 z-[95] flex flex-col bg-black/95 text-white">
      {/* Top Bar */}
      <div className="safe-top flex shrink-0 items-center justify-between gap-2 px-4 py-3">
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-bold">
            {titleOverride || expense?.merchant || 'Receipt'}
          </p>
          {expense && (
            <p className="font-num text-xs text-white/70">
              {formatFullDate(expense.date, locale)} •{' '}
              {expense.isIncome ? '+' : ''}
              {formatAmount(expense.amount, expense.currency)}
            </p>
          )}
        </div>
        <div className="flex shrink-0 items-center gap-1">
          {url && (
            <button
              type="button"
              onClick={handleShareOrDownload}
              aria-label="Share or download"
              className="flex h-10 w-10 items-center justify-center rounded-full bg-white/10 hover:bg-white/20"
            >
              {typeof navigator.share === 'function' ? (
                <Share2 className="h-4 w-4" />
              ) : (
                <Download className="h-4 w-4" />
              )}
            </button>
          )}
          <button
            type="button"
            onClick={onClose}
            aria-label={t.close}
            className="flex h-10 w-10 items-center justify-center rounded-full bg-white/10 hover:bg-white/20"
          >
            <X className="h-5 w-5" />
          </button>
        </div>
      </div>

      {/* Image Canvas */}
      <div
        className="relative flex flex-1 touch-none items-center justify-center overflow-hidden"
        onClick={handleDoubleTap}
        onWheel={handleWheel}
        onTouchStart={handleTouchStart}
        onTouchMove={handleTouchMove}
        onTouchEnd={handleTouchEnd}
      >
        {url ? (
          <img
            src={url}
            alt={expense?.merchant || 'Receipt'}
            draggable={false}
            style={{
              transform: `translate(${offset.x}px, ${offset.y}px) scale(${scale})`,
            }}
            className="max-h-full max-w-full object-contain transition-transform duration-100 select-none"
          />
        ) : (
          <p className="text-sm text-white/60">Receipt image unavailable</p>
        )}

        {scale > 1.05 && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              resetZoom();
            }}
            className="absolute bottom-4 inline-flex items-center gap-1.5 rounded-full bg-black/75 px-3.5 py-2 text-xs font-semibold text-white ring-1 ring-white/25 backdrop-blur-sm"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            <span>Reset ({scale.toFixed(1)}x)</span>
          </button>
        )}
      </div>

      {/* Bottom Action Bar */}
      {(onEdit || onDelete) && (
        <div className="safe-bottom flex shrink-0 items-center justify-center gap-3 border-t border-white/10 px-4 py-3">
          {onEdit && (
            <button
              type="button"
              onClick={onEdit}
              className="inline-flex min-h-[42px] items-center gap-2 rounded-xl bg-white/15 px-5 text-sm font-semibold hover:bg-white/25"
            >
              <Pencil className="h-4 w-4" />
              <span>{t.edit}</span>
            </button>
          )}
          {onDelete && (
            <button
              type="button"
              onClick={onDelete}
              className="inline-flex min-h-[42px] items-center gap-2 rounded-xl bg-[#B9382C]/80 px-5 text-sm font-semibold hover:bg-[#B9382C]"
            >
              <Trash2 className="h-4 w-4" />
              <span>{t.delete}</span>
            </button>
          )}
        </div>
      )}
    </div>
  );
}
