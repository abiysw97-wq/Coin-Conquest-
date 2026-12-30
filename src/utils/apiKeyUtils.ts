const GEMINI_KEY_REGEX = /AIza[0-9A-Za-z\-_]{31,}/;

export function extractGeminiApiKey(text?: string | null): string | null {
  if (!text) return null;
  const trimmed = text.trim();
  if (!trimmed) return null;
  const match = trimmed.match(GEMINI_KEY_REGEX);
  return match ? match[0] : null;
}
