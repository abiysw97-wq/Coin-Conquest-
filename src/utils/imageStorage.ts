import {db} from '../db/database';

export const MAX_IMAGE_DIM = 1024;
export const JPEG_QUALITY = 0.8;

const urlCache = new Map<string, string>();

/**
 * Compresses an image File/Blob to a JPEG <= 1024px longest edge at 80% quality.
 */
export async function compressReceiptImage(input: Blob): Promise<Blob> {
  if (typeof createImageBitmap === 'function') {
    try {
      const bitmap = await createImageBitmap(input);
      const {width, height} = bitmap;
      const maxEdge = Math.max(width, height);
      const scale = maxEdge > MAX_IMAGE_DIM ? MAX_IMAGE_DIM / maxEdge : 1;
      const targetW = Math.max(1, Math.round(width * scale));
      const targetH = Math.max(1, Math.round(height * scale));
      const canvas = document.createElement('canvas');
      canvas.width = targetW;
      canvas.height = targetH;
      const ctx = canvas.getContext('2d');
      if (!ctx) {
        bitmap.close();
        return input;
      }
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, targetW, targetH);
      ctx.drawImage(bitmap, 0, 0, targetW, targetH);
      bitmap.close();
      const blob = await new Promise<Blob | null>((resolve) =>
        canvas.toBlob(resolve, 'image/jpeg', JPEG_QUALITY),
      );
      if (blob) return blob;
    } catch {
      // Fallback to HTMLImageElement below
    }
  }

  return new Promise<Blob>((resolve) => {
    const img = new Image();
    const objectUrl = URL.createObjectURL(input);
    img.onload = () => {
      try {
        const {naturalWidth: width, naturalHeight: height} = img;
        const maxEdge = Math.max(width, height);
        const scale = maxEdge > MAX_IMAGE_DIM ? MAX_IMAGE_DIM / maxEdge : 1;
        const targetW = Math.max(1, Math.round(width * scale));
        const targetH = Math.max(1, Math.round(height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = targetW;
        canvas.height = targetH;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          resolve(input);
          return;
        }
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(0, 0, targetW, targetH);
        ctx.drawImage(img, 0, 0, targetW, targetH);
        canvas.toBlob(
          (blob) => resolve(blob ?? input),
          'image/jpeg',
          JPEG_QUALITY,
        );
      } finally {
        URL.revokeObjectURL(objectUrl);
      }
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      resolve(input);
    };
    img.src = objectUrl;
  });
}

export async function saveReceiptBlob(input: Blob): Promise<string> {
  const compressed = await compressReceiptImage(input);
  const id = `rcpt_${Date.now()}_${Math.random().toString(36).slice(2, 9)}`;
  await db.receipts.put({
    id,
    blob: compressed,
    mimeType: compressed.type || 'image/jpeg',
    createdAt: Date.now(),
  });
  return id;
}

export async function getReceiptBlob(id?: string | null): Promise<Blob | null> {
  if (!id) return null;
  const record = await db.receipts.get(id);
  return record?.blob ?? null;
}

export async function deleteReceiptBlob(id?: string | null): Promise<void> {
  if (!id) return;
  const cached = urlCache.get(id);
  if (cached) {
    URL.revokeObjectURL(cached);
    urlCache.delete(id);
  }
  await db.receipts.delete(id);
}

export async function getReceiptObjectUrl(id?: string | null): Promise<string | null> {
  if (!id) return null;
  const cached = urlCache.get(id);
  if (cached) return cached;
  const blob = await getReceiptBlob(id);
  if (!blob) return null;
  const url = URL.createObjectURL(blob);
  urlCache.set(id, url);
  return url;
}

export async function blobToDataUrl(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => {
      if (typeof reader.result === 'string') resolve(reader.result);
      else reject(new Error('Failed to convert blob to data URL'));
    };
    reader.onerror = () => reject(reader.error ?? new Error('Read error'));
    reader.readAsDataURL(blob);
  });
}

export async function blobToBase64(blob: Blob): Promise<string> {
  const dataUrl = await blobToDataUrl(blob);
  const idx = dataUrl.indexOf(',');
  return idx >= 0 ? dataUrl.slice(idx + 1) : dataUrl;
}

export function triggerBlobDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

export async function shareOrDownloadBlob(
  blob: Blob,
  filename: string,
  title: string,
): Promise<boolean> {
  try {
    const file = new File([blob], filename, {type: blob.type || 'application/octet-stream'});
    if (
      typeof navigator.share === 'function' &&
      typeof navigator.canShare === 'function' &&
      navigator.canShare({files: [file]})
    ) {
      await navigator.share({files: [file], title});
      return true;
    }
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') return false;
  }
  triggerBlobDownload(blob, filename);
  return true;
}
