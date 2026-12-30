import {ClipboardPaste, Image as ImageIcon, X} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import type {TranslationKeys} from '../i18n/translations';

export function PasteZoneModal({
  t,
  onImagePasted,
  onClose,
}: {
  t: TranslationKeys;
  onImagePasted: (files: Blob[]) => void;
  onClose: () => void;
}) {
  const [error, setError] = useState<string | null>(null);
  const [isDragOver, setIsDragOver] = useState(false);
  const zoneRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    zoneRef.current?.focus();
  }, []);

  const handlePasteEvent = (e: React.ClipboardEvent) => {
    const items = Array.from(e.clipboardData?.items ?? []);
    const images: Blob[] = [];
    for (const item of items) {
      if (item.type.startsWith('image/')) {
        const f = item.getAsFile();
        if (f) images.push(f);
      }
    }
    if (images.length > 0) {
      e.preventDefault();
      setError(null);
      onImagePasted(images);
      onClose();
    } else {
      setError('No image found in pasted content. Copy a screenshot or photo and try again.');
    }
  };

  const handleClipboardRead = async () => {
    setError(null);
    if (!navigator.clipboard || typeof navigator.clipboard.read !== 'function') {
      setError('Tap inside the dashed box above and choose Paste from the menu.');
      zoneRef.current?.focus();
      return;
    }
    try {
      const clipItems = await navigator.clipboard.read();
      const images: Blob[] = [];
      for (const item of clipItems) {
        const imgType = item.types.find((type) => type.startsWith('image/'));
        if (imgType) {
          images.push(await item.getType(imgType));
        }
      }
      if (images.length > 0) {
        onImagePasted(images);
        onClose();
      } else {
        setError('Your clipboard does not contain an image.');
      }
    } catch {
      setError('Browser blocked clipboard access. Tap inside the dashed box and select Paste.');
      zoneRef.current?.focus();
    }
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragOver(false);
    const files = Array.from(e.dataTransfer.files).filter((f) => f.type.startsWith('image/'));
    if (files.length > 0) {
      onImagePasted(files);
      onClose();
    }
  };

  return (
    <div
      className="fixed inset-0 z-[80] flex items-end justify-center bg-black/50 p-4 backdrop-blur-[2px] sm:items-center"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md rounded-3xl border border-[#E2E7E3] bg-white p-5 shadow-2xl dark:border-[#28332D] dark:bg-[#161E1A]"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mb-3 flex items-center justify-between">
          <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
            {t.pasteZoneTitle}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label={t.close}
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* One-tap paste surface for iOS Safari native paste menu */}
        <div
          ref={zoneRef}
          contentEditable
          suppressContentEditableWarning
          tabIndex={0}
          onPaste={handlePasteEvent}
          onInput={(e) => {
            (e.currentTarget as HTMLDivElement).innerHTML = '';
          }}
          onDragOver={(e) => {
            e.preventDefault();
            setIsDragOver(true);
          }}
          onDragLeave={() => setIsDragOver(false)}
          onDrop={handleDrop}
          className={`flex min-h-[150px] flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed p-5 text-center outline-none transition caret-transparent ${
            isDragOver
              ? 'border-[#0F6A50] bg-[#D5EDE3]/60 dark:border-[#5AD4AC] dark:bg-[#154C3B]/50'
              : 'border-[#C9D1CC] bg-[#F6F7F5] focus:border-[#0F6A50] dark:border-[#3E4C44] dark:bg-[#0E1411] dark:focus:border-[#5AD4AC]'
          }`}
        >
          <div className="pointer-events-none flex h-12 w-12 items-center justify-center rounded-2xl bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
            <ImageIcon className="h-6 w-6" />
          </div>
          <p className="pointer-events-none text-sm font-semibold text-[#141C18] dark:text-[#E9EFEA]">
            Tap here &amp; paste receipt image
          </p>
          <p className="pointer-events-none max-w-xs text-xs text-[#55625B] dark:text-[#A0B0A7]">
            {t.pasteZoneHint}
          </p>
        </div>

        {error && (
          <p className="mt-2.5 text-center text-xs font-medium text-[#B9382C] dark:text-[#F28B82]">
            {error}
          </p>
        )}

        <div className="mt-4 flex gap-2">
          <button
            type="button"
            onClick={handleClipboardRead}
            className="inline-flex min-h-[44px] flex-1 items-center justify-center gap-2 rounded-xl bg-[#0F6A50] px-4 text-sm font-semibold text-white transition hover:bg-[#0A4D3A] dark:bg-[#5AD4AC] dark:text-[#043828]"
          >
            <ClipboardPaste className="h-4 w-4" />
            <span>{t.pasteClipboardBtn}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
