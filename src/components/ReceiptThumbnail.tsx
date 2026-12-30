import {useEffect, useState} from 'react';
import {getReceiptObjectUrl} from '../utils/imageStorage';

export function ReceiptThumbnail({
  receiptImageId,
  alt = 'Receipt',
  className = 'h-full w-full object-cover',
}: {
  receiptImageId: string;
  alt?: string;
  className?: string;
}) {
  const [url, setUrl] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getReceiptObjectUrl(receiptImageId).then((resolved) => {
      if (active) setUrl(resolved);
    });
    return () => {
      active = false;
    };
  }, [receiptImageId]);

  if (!url) return null;
  return <img src={url} alt={alt} className={className} />;
}
