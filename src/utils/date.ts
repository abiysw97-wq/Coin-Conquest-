const ISO_REGEX = /^\d{4}-\d{2}-\d{2}$/;

function pad2(n: number): string {
  return String(n).padStart(2, '0');
}

function makeLocalDate(year: number, month1: number, day: number): Date {
  return new Date(year, month1 - 1, day, 12, 0, 0, 0);
}

function toIsoLocal(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

export function parseIsoParts(iso: string): [number, number, number] {
  const parts = iso.split('-');
  const now = new Date();
  const y = Number.parseInt(parts[0] ?? '', 10) || now.getFullYear();
  const m = Math.min(12, Math.max(1, Number.parseInt(parts[1] ?? '', 10) || now.getMonth() + 1));
  const d = Math.min(31, Math.max(1, Number.parseInt(parts[2] ?? '', 10) || now.getDate()));
  return [y, m, d];
}

export function todayIso(): string {
  return toIsoLocal(new Date());
}

export function currentMonthPrefix(): string {
  return todayIso().slice(0, 7);
}

export function daysInMonth(year: number, month1Based: number): number {
  const safeMonth = Math.min(12, Math.max(1, month1Based));
  return new Date(year, safeMonth, 0).getDate();
}

export function clampedIsoDate(year: number, month1Based: number, desiredDay: number): string {
  const safeMonth = Math.min(12, Math.max(1, month1Based));
  const maxDay = daysInMonth(year, safeMonth);
  const safeDay = Math.min(maxDay, Math.max(1, desiredDay));
  return `${String(year).padStart(4, '0')}-${pad2(safeMonth)}-${pad2(safeDay)}`;
}

export function isValidIsoDate(value?: string | null): boolean {
  const trimmed = (value ?? '').trim();
  if (!ISO_REGEX.test(trimmed)) return false;
  const [y, m, d] = trimmed.split('-').map((v) => Number.parseInt(v, 10));
  if (m < 1 || m > 12) return false;
  if (d < 1 || d > daysInMonth(y, m)) return false;
  return true;
}

export function sanitizeIsoDateOrToday(raw?: string | null): string {
  const candidate = (raw ?? '').trim();
  return isValidIsoDate(candidate) ? candidate : todayIso();
}

export function shiftMonth(monthPrefix: string, deltaMonths: number): string {
  const parts = monthPrefix.split('-');
  const now = new Date();
  const y = Number.parseInt(parts[0] ?? '', 10) || now.getFullYear();
  const m = (Number.parseInt(parts[1] ?? '', 10) || now.getMonth() + 1) - 1;
  const date = new Date(y, m + deltaMonths, 1, 12, 0, 0, 0);
  return `${String(date.getFullYear()).padStart(4, '0')}-${pad2(date.getMonth() + 1)}`;
}

export function shiftDays(isoDate: string, deltaDays: number): string {
  const [y, m, d] = parseIsoParts(isoDate);
  const date = makeLocalDate(y, m, d);
  date.setDate(date.getDate() + deltaDays);
  return toIsoLocal(date);
}

/**
 * Returns the YYYY-MM prefix representing the start month of the billing cycle
 * containing isoDate, given a custom monthly cycle startDay (1..31).
 */
export function cycleStartMonthForDate(isoDate: string, startDay: number): string {
  const safeStartDay = Math.min(31, Math.max(1, startDay));
  const safeIso = sanitizeIsoDateOrToday(isoDate);
  const [y, m, d] = parseIsoParts(safeIso);
  const thisMonthPrefix = `${String(y).padStart(4, '0')}-${pad2(m)}`;
  if (safeStartDay <= 1) return thisMonthPrefix;
  const effectiveStartDay = Math.min(safeStartDay, daysInMonth(y, m));
  return d >= effectiveStartDay ? thisMonthPrefix : shiftMonth(thisMonthPrefix, -1);
}

/**
 * Returns inclusive [startIso, endIso] range for billing cycle starting in monthPrefix on startDay (1..31).
 * Invariant: endIso(m) + 1 day == startIso(m + 1) across all months and leap years.
 */
export function monthCycleRange(monthPrefix: string, startDay = 1): [string, string] {
  const safeStartDay = Math.min(31, Math.max(1, startDay));
  const parts = monthPrefix.split('-');
  const now = new Date();
  const year = Number.parseInt(parts[0] ?? '', 10) || now.getFullYear();
  const month = Math.min(12, Math.max(1, Number.parseInt(parts[1] ?? '', 10) || now.getMonth() + 1));
  const normalizedPrefix = `${String(year).padStart(4, '0')}-${pad2(month)}`;

  const startIso = clampedIsoDate(year, month, safeStartDay);
  const nextMonthPrefix = shiftMonth(normalizedPrefix, 1);
  const [ny, nm] = nextMonthPrefix.split('-').map((v) => Number.parseInt(v, 10));
  const nextStartIso = clampedIsoDate(ny, nm, safeStartDay);
  const endIso = shiftDays(nextStartIso, -1);
  return [startIso, endIso];
}

/**
 * Returns Monday..Sunday 7-day inclusive ISO range containing isoDate.
 */
export function weekRange(isoDate: string): [string, string] {
  const [y, m, d] = parseIsoParts(isoDate);
  const date = makeLocalDate(y, m, d);
  const dow = date.getDay(); // 0=Sun..6=Sat
  const offsetFromMonday = dow === 0 ? -6 : 1 - dow;
  date.setDate(date.getDate() + offsetFromMonday);
  const startIso = toIsoLocal(date);
  date.setDate(date.getDate() + 6);
  const endIso = toIsoLocal(date);
  return [startIso, endIso];
}

export function formatMonthTitle(monthPrefix: string, locale?: string): string {
  const parts = monthPrefix.split('-');
  const y = Number.parseInt(parts[0] ?? '', 10);
  const m = Number.parseInt(parts[1] ?? '', 10);
  if (!y || !m) return monthPrefix;
  const date = makeLocalDate(y, m, 1);
  try {
    return new Intl.DateTimeFormat(locale, {month: 'long', year: 'numeric'}).format(date);
  } catch {
    return monthPrefix;
  }
}

export function formatFullDate(isoDate: string, locale?: string): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = parseIsoParts(isoDate);
  try {
    return new Intl.DateTimeFormat(locale, {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(makeLocalDate(y, m, d));
  } catch {
    return isoDate;
  }
}

export function formatShortDate(isoDate: string, locale?: string): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = parseIsoParts(isoDate);
  try {
    return new Intl.DateTimeFormat(locale, {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    }).format(makeLocalDate(y, m, d));
  } catch {
    return isoDate;
  }
}

export function formatDayMonth(isoDate: string, locale?: string): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = parseIsoParts(isoDate);
  try {
    return new Intl.DateTimeFormat(locale, {day: 'numeric', month: 'short'}).format(
      makeLocalDate(y, m, d),
    );
  } catch {
    return isoDate;
  }
}

export function formatDayMonthYear(isoDate: string, locale?: string): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = parseIsoParts(isoDate);
  try {
    return new Intl.DateTimeFormat(locale, {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    }).format(makeLocalDate(y, m, d));
  } catch {
    return isoDate;
  }
}

export function formatMonthCycleTitle(monthPrefix: string, startDay = 1, locale?: string): string {
  const safeStartDay = Math.min(31, Math.max(1, startDay));
  if (safeStartDay <= 1) return formatMonthTitle(monthPrefix, locale);
  const [startIso, endIso] = monthCycleRange(monthPrefix, safeStartDay);
  return `${formatDayMonthYear(startIso, locale)} – ${formatDayMonthYear(endIso, locale)}`;
}

export function formatWeekTitle(isoDate: string, locale?: string): string {
  const [startIso, endIso] = weekRange(isoDate);
  const [sy] = parseIsoParts(startIso);
  const [ey] = parseIsoParts(endIso);
  const startLabel = sy === ey ? formatDayMonth(startIso, locale) : formatDayMonthYear(startIso, locale);
  const endLabel = formatDayMonthYear(endIso, locale);
  return `${startLabel} – ${endLabel}`;
}

export function excelSerialToIso(serial: number): string {
  const wholeDays = Math.floor(serial);
  const baseMs = Date.UTC(1899, 11, 30, 12, 0, 0);
  const date = new Date(baseMs + wholeDays * 86_400_000);
  return `${String(date.getUTCFullYear()).padStart(4, '0')}-${pad2(date.getUTCMonth() + 1)}-${pad2(date.getUTCDate())}`;
}
