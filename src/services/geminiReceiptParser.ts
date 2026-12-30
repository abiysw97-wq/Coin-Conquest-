import {
  EXPENSE_CATEGORIES,
  categoryFromLabel,
  type ParsedReceipt,
} from '../types/models';
import {FALLBACK_GEMINI_MODELS} from '../stores/settingsStore';
import {parseAmount} from '../utils/currency';
import {sanitizeIsoDateOrToday, todayIso} from '../utils/date';
import {blobToBase64} from '../utils/imageStorage';

export class GeminiApiError extends Error {
  httpCode?: number;
  constructor(message: string, httpCode?: number) {
    super(message);
    this.name = 'GeminiApiError';
    this.httpCode = httpCode;
  }
}

const RETRY_DELAYS_MS = [2000, 4000];

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => window.setTimeout(resolve, ms));
}

function buildCandidateList(selectedModel: string): string[] {
  const cleaned = selectedModel.trim().replace(/^models\//, '');
  const list = cleaned ? [cleaned, ...FALLBACK_GEMINI_MODELS] : [...FALLBACK_GEMINI_MODELS];
  return Array.from(new Set(list));
}

function buildPrompt(today: string): string {
  return [
    'Analyze this receipt, invoice, or payment confirmation screenshot (e.g., Indonesian QRIS, GoPay, OVO, Dana, ShopeePay, BCA, Mandiri, BNI, BRI, SeaBank, BI-FAST, payroll slip, bank credit alert, or retail receipt).',
    'Extract the exact transaction details as JSON:',
    '- isIncome: Boolean. Set to TRUE if money was RECEIVED / CREDITED into the user\'s account (e.g., "Transfer Masuk", "Dana Masuk", "Uang Masuk", "Kredit", "Gaji", "Salary", "Payroll", "Incoming Transfer", "Received from", "You received", bonus, freelance invoice paid to user, refund received). Set to FALSE for all outgoing payments, purchases, QRIS payments, retail receipts, bills, or outgoing transfers ("Transfer Keluar", "Pembayaran Berhasil", "Total Bayar", etc.). Default to false when unclear.',
    '- merchant: Exact store, business, app, sender (if isIncome=true), or recipient (if isIncome=false). For bank/e-wallet transfers, return the counterparty name (not the bank name or status text like "Pembayaran Berhasil" / "Transfer Berhasil").',
    '- amount: Final total amount actually PAID or RECEIVED as a plain number with NO thousand separators (for example "Rp 50.000" -> 50000, "IDR 1.250.000" -> 1250000, "Rp 15.000,00" -> 15000). CRITICAL: Ignore account balances (Saldo/Balance), reference/RRN/transaction numbers, phone numbers, account numbers, cash tendered (Tunai), and change (Kembali). If there is a subtotal plus tax/service/admin fee, return the final grand total.',
    '- currency: 3-letter ISO currency code. Default to "IDR" for Rp/Rupiah or if unclear. Detect any of these 20 currencies if shown: IDR, USD, SGD, EUR, JPY, MYR, GBP, AUD, CAD, KRW, CNY, INR, THB, PHP, VND, BRL, MXN, CHF, AED, SAR.',
    `- date: Transaction date in YYYY-MM-DD format. If not visible on the image, use "${today}".`,
    '- category:',
    '  * When isIncome is FALSE (Expense), classify strictly into one of: "Food & Drink", "Transport", "Shopping", "Bills & Utilities", "Transfer", or "Other".',
    '  * When isIncome is TRUE (Income), classify strictly into one of: "Salary", "Business / Freelance", "Incoming Transfer", "Bonus / Gift", or "Other Income".',
    '- notes: Brief summary of purchased items, income source, or payment method (e.g., "QRIS • m-BCA", "GoPay", "BI-FAST Incoming", or key items).',
    '- paymentMethod: Exact funding source / destination bank / e-wallet / card name (e.g., "SeaBank", "GoPay", "Mandiri", "BCA", "OVO", "DANA", "ShopeePay", "Cash", "Credit Card"). Empty string "" if not visible.',
  ].join('\n');
}

function buildRequestBody(base64Image: string, mimeType: string, today: string) {
  return {
    contents: [
      {
        parts: [
          {text: buildPrompt(today)},
          {
            inline_data: {
              mime_type: mimeType || 'image/jpeg',
              data: base64Image,
            },
          },
        ],
      },
    ],
    generationConfig: {
      temperature: 0.1,
      responseMimeType: 'application/json',
      responseSchema: {
        type: 'OBJECT',
        properties: {
          isIncome: {type: 'BOOLEAN'},
          merchant: {type: 'STRING'},
          amount: {type: 'NUMBER'},
          currency: {type: 'STRING'},
          date: {type: 'STRING'},
          category: {
            type: 'STRING',
            enum: EXPENSE_CATEGORIES.map((c) => c.label),
          },
          notes: {type: 'STRING'},
          paymentMethod: {type: 'STRING'},
        },
        required: [
          'isIncome',
          'merchant',
          'amount',
          'currency',
          'date',
          'category',
          'notes',
          'paymentMethod',
        ],
      },
    },
  };
}

function parseGeminiResponse(raw: unknown): ParsedReceipt {
  const root = raw as {
    candidates?: Array<{
      content?: {parts?: Array<{text?: string; thought?: boolean}>};
    }>;
  };
  const parts = root?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts) || parts.length === 0) {
    throw new GeminiApiError('Gemini returned no extracted content for this receipt.');
  }
  const textPart = parts.find((p) => !p.thought && typeof p.text === 'string' && p.text.trim());
  const textPayload = textPart?.text?.trim() ?? '';
  if (!textPayload) {
    throw new GeminiApiError('Gemini did not extract readable text from this receipt.');
  }
  const cleanJson = textPayload
    .replace(/^```json\s*/i, '')
    .replace(/^```\s*/, '')
    .replace(/\s*```$/, '')
    .trim();

  let parsed: Record<string, unknown>;
  try {
    parsed = JSON.parse(cleanJson) as Record<string, unknown>;
  } catch {
    throw new GeminiApiError('Could not parse structured JSON from Gemini response.');
  }

  const rawIncome = parsed.isIncome;
  const isIncome =
    typeof rawIncome === 'boolean'
      ? rawIncome
      : typeof rawIncome === 'string'
        ? rawIncome.trim().toLowerCase() === 'true'
        : false;

  const merchant = typeof parsed.merchant === 'string' ? parsed.merchant.trim() : '';
  const currency =
    (typeof parsed.currency === 'string' ? parsed.currency.trim().toUpperCase() : '') || 'IDR';

  let amount = 0;
  if (typeof parsed.amount === 'number' && Number.isFinite(parsed.amount) && parsed.amount >= 0) {
    amount = parsed.amount;
  } else if (typeof parsed.amount === 'string') {
    amount = parseAmount(parsed.amount) ?? 0;
  }

  const date = sanitizeIsoDateOrToday(typeof parsed.date === 'string' ? parsed.date : '');
  const category = categoryFromLabel(
    typeof parsed.category === 'string' ? parsed.category : '',
    isIncome,
  );
  const notes = typeof parsed.notes === 'string' ? parsed.notes.trim() : '';
  const paymentMethod =
    typeof parsed.paymentMethod === 'string' ? parsed.paymentMethod.trim() : '';

  return {merchant, amount, currency, date, category, notes, paymentMethod, isIncome};
}

export async function scanReceiptWithGemini(
  imageBlob: Blob,
  apiKey: string,
  modelName: string,
): Promise<ParsedReceipt> {
  const key = apiKey.trim();
  if (!key) {
    throw new GeminiApiError('Enter your Gemini API key in Settings to use AI scanning.');
  }
  const base64Image = await blobToBase64(imageBlob);
  const body = JSON.stringify(
    buildRequestBody(base64Image, imageBlob.type || 'image/jpeg', todayIso()),
  );
  const candidates = buildCandidateList(modelName);
  let lastError: GeminiApiError | null = null;

  for (const model of candidates) {
    let attempt = 0;
    while (true) {
      try {
        const controller = new AbortController();
        const timer = window.setTimeout(() => controller.abort(), 25_000);
        let resp: Response;
        try {
          resp = await fetch(
            `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`,
            {
              method: 'POST',
              headers: {
                'Content-Type': 'application/json; charset=UTF-8',
                'x-goog-api-key': key,
              },
              body,
              signal: controller.signal,
            },
          );
        } finally {
          window.clearTimeout(timer);
        }

        if (!resp.ok) {
          let detail = '';
          try {
            const errJson = (await resp.json()) as {error?: {message?: string}};
            detail = errJson?.error?.message?.trim() ?? '';
          } catch {
            // ignore
          }
          const err = new GeminiApiError(
            detail
              ? `HTTP ${resp.status} (${model}): ${detail}`
              : `HTTP ${resp.status} (${model}): Gemini API request failed.`,
            resp.status,
          );
          lastError = err;
          if ((resp.status === 429 || resp.status === 503) && attempt < RETRY_DELAYS_MS.length) {
            await delay(RETRY_DELAYS_MS[attempt]);
            attempt++;
            continue;
          }
          if ([404, 429, 503, 504].includes(resp.status)) {
            break;
          }
          throw err;
        }

        const json = await resp.json();
        return parseGeminiResponse(json);
      } catch (err) {
        if (err instanceof GeminiApiError) {
          if (err.httpCode && [404, 429, 503, 504].includes(err.httpCode)) {
            lastError = err;
            break;
          }
          throw err;
        }
        const netErr = new GeminiApiError('Network error while reaching Gemini API.');
        lastError = netErr;
        if (attempt < RETRY_DELAYS_MS.length) {
          await delay(RETRY_DELAYS_MS[attempt]);
          attempt++;
          continue;
        }
        throw netErr;
      }
    }
  }

  throw lastError ?? new GeminiApiError('Failed to analyze receipt with Gemini Vision.');
}
