import {SUPPORTED_CURRENCIES, formatInputAmount} from '../utils/currency';

export const EXCHANGE_CACHE_TTL_MS = 24 * 60 * 60 * 1000;
const JSDELIVR_URL =
  'https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json';
const OPEN_ER_API_URL = 'https://open.er-api.com/v6/latest/USD';
const SUPPORTED_SET = new Set(SUPPORTED_CURRENCIES);

function parseJsDelivrUsdJson(data: unknown): Record<string, number> {
  if (!data || typeof data !== 'object') return {};
  const usdObj = (data as Record<string, unknown>).usd;
  if (!usdObj || typeof usdObj !== 'object') return {};
  const out: Record<string, number> = {USD: 1};
  const record = usdObj as Record<string, unknown>;
  for (const code of SUPPORTED_SET) {
    const val = Number(record[code.toLowerCase()]);
    if (Number.isFinite(val) && val > 0) {
      out[code] = val;
    }
  }
  return out;
}

function parseOpenErApiJson(data: unknown): Record<string, number> {
  if (!data || typeof data !== 'object') return {};
  const ratesObj = (data as Record<string, unknown>).rates;
  if (!ratesObj || typeof ratesObj !== 'object') return {};
  const out: Record<string, number> = {USD: 1};
  const record = ratesObj as Record<string, unknown>;
  for (const code of SUPPORTED_SET) {
    const val = Number(record[code.toUpperCase()]);
    if (Number.isFinite(val) && val > 0) {
      out[code] = val;
    }
  }
  return out;
}

async function fetchJsonWithTimeout(url: string, timeoutMs = 10_000): Promise<unknown | null> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  try {
    const resp = await fetch(url, {
      method: 'GET',
      headers: {Accept: 'application/json'},
      signal: controller.signal,
    });
    if (!resp.ok) return null;
    return await resp.json();
  } catch {
    return null;
  } finally {
    window.clearTimeout(timer);
  }
}

export async function fetchExchangeRatesIfStale(
  currentRates: Record<string, number>,
  updatedAtMs: number,
  force = false,
): Promise<{rates: Record<string, number>; updatedAtMs: number} | null> {
  const now = Date.now();
  const isFresh =
    Object.keys(currentRates).length > 0 &&
    updatedAtMs > 0 &&
    now - updatedAtMs < EXCHANGE_CACHE_TTL_MS;
  if (!force && isFresh) return null;

  const primary = await fetchJsonWithTimeout(JSDELIVR_URL);
  const parsedPrimary = parseJsDelivrUsdJson(primary);
  if (Object.keys(parsedPrimary).length > 1) {
    return {rates: parsedPrimary, updatedAtMs: now};
  }

  const fallback = await fetchJsonWithTimeout(OPEN_ER_API_URL);
  const parsedFallback = parseOpenErApiJson(fallback);
  if (Object.keys(parsedFallback).length > 1) {
    return {rates: parsedFallback, updatedAtMs: now};
  }
  return null;
}

export function computeCrossRate(
  ratesFromUsd: Record<string, number>,
  fromCurrency: string,
  toCurrency: string,
): number | null {
  const from = fromCurrency.trim().toUpperCase();
  const to = toCurrency.trim().toUpperCase();
  if (!from || !to) return null;
  if (from === to) return 1;
  const fromRate = from === 'USD' ? 1 : ratesFromUsd[from];
  const toRate = to === 'USD' ? 1 : ratesFromUsd[to];
  if (
    typeof fromRate !== 'number' ||
    typeof toRate !== 'number' ||
    !Number.isFinite(fromRate) ||
    !Number.isFinite(toRate) ||
    fromRate <= 0 ||
    toRate <= 0
  ) {
    return null;
  }
  return toRate / fromRate;
}

export function formatRate(rate: number): string {
  if (!Number.isFinite(rate) || rate <= 0) return '';
  const abs = Math.abs(rate);
  if (abs >= 100) {
    return new Intl.NumberFormat('en-US', {maximumFractionDigits: 2}).format(rate);
  }
  if (abs >= 1) {
    return new Intl.NumberFormat('en-US', {maximumFractionDigits: 4}).format(rate);
  }
  return new Intl.NumberFormat('en-US', {maximumFractionDigits: 6}).format(rate);
}

export function formatPlainRateInput(rate: number): string {
  if (!Number.isFinite(rate) || rate <= 0) return '';
  const abs = Math.abs(rate);
  if (abs >= 100) return String(Number(rate.toFixed(2)));
  if (abs >= 1) return String(Number(rate.toFixed(4)));
  return String(Number(rate.toFixed(6)));
}

export function parseUserRate(input: string): number | null {
  const cleaned = input.trim().replace(/\s+/g, '').replace(',', '.');
  if (!cleaned) return null;
  const val = Number(cleaned);
  return Number.isFinite(val) && val > 0 ? val : null;
}

export function buildOrigNoteSuffix(
  originalAmount: number,
  originalCurrency: string,
  rate: number,
): string {
  const formattedOrig = formatInputAmount(originalAmount, originalCurrency);
  const formattedRate = formatRate(rate);
  return `(Orig: ${formattedOrig} ${originalCurrency.toUpperCase()} @ ${formattedRate})`;
}

export function appendNotePreservingOriginal(existingNotes: string, suffix: string): string {
  const trimmed = existingNotes.trim();
  if (!trimmed) return suffix;
  if (trimmed.includes(suffix)) return trimmed;
  return `${trimmed} ${suffix}`;
}
