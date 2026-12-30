import {Download, PlusSquare, Share, WifiOff, X} from 'lucide-react';
import {useState} from 'react';
import {useOnlineStatus} from '../hooks/useOnlineStatus';
import {usePWAInstall} from '../hooks/usePWAInstall';

export function OfflineBanner({label}: {label: string}) {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;
  return (
    <div className="flex items-center justify-center gap-2 bg-[#472C12] px-3 py-1.5 text-xs font-medium text-[#FCECD9]">
      <WifiOff className="h-3.5 w-3.5 shrink-0" />
      <span>{label}</span>
    </div>
  );
}

export function PWAInstallButton({label}: {label: string}) {
  const {canPromptInstall, promptInstall} = usePWAInstall();
  const [showIosGuide, setShowIosGuide] = useState(false);

  if (!canPromptInstall) return null;

  const handleClick = async () => {
    const result = await promptInstall();
    if (result === 'ios') setShowIosGuide(true);
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className="inline-flex min-h-[36px] shrink-0 items-center gap-1.5 rounded-full border border-[#0F6A50]/25 bg-[#D5EDE3] px-3 text-xs font-semibold text-[#053829] transition hover:bg-[#C3E5D7] dark:border-[#5AD4AC]/30 dark:bg-[#154C3B] dark:text-[#C2F2E0]"
      >
        <Download className="h-3.5 w-3.5" />
        <span className="whitespace-nowrap">{label}</span>
      </button>

      {showIosGuide && (
        <div
          className="fixed inset-0 z-[100] flex items-end justify-center bg-black/50 p-4 sm:items-center"
          onClick={() => setShowIosGuide(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl border border-[#E2E7E3] bg-white p-5 shadow-xl dark:border-[#28332D] dark:bg-[#161E1A]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-base font-bold text-[#141C18] dark:text-[#E9EFEA]">
                Install Coin Conquest
              </h3>
              <button
                type="button"
                onClick={() => setShowIosGuide(false)}
                className="flex h-8 w-8 items-center justify-center rounded-full text-[#55625B] hover:bg-[#EDF0EC] dark:text-[#A0B0A7] dark:hover:bg-[#212B26]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="space-y-3 text-sm text-[#141C18] dark:text-[#E9EFEA]">
              <div className="flex items-start gap-3">
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <Share className="h-4 w-4" />
                </div>
                <p className="pt-1">
                  1. Tap the <strong>Share</strong> button in Safari&apos;s toolbar.
                </p>
              </div>
              <div className="flex items-start gap-3">
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#D5EDE3] text-[#0F6A50] dark:bg-[#154C3B] dark:text-[#5AD4AC]">
                  <PlusSquare className="h-4 w-4" />
                </div>
                <p className="pt-1">
                  2. Scroll down and select <strong>Add to Home Screen</strong>.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setShowIosGuide(false)}
              className="mt-5 min-h-[44px] w-full rounded-xl bg-[#0F6A50] text-sm font-semibold text-white dark:bg-[#5AD4AC] dark:text-[#043828]"
            >
              Got it
            </button>
          </div>
        </div>
      )}
    </>
  );
}
