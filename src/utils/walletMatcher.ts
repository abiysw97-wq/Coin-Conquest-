import type {Wallet} from '../types/models';

const NON_ALNUM_REGEX = /[^a-z0-9]+/g;

function normalize(value: string): string {
  return value.toLowerCase().replace(NON_ALNUM_REGEX, ' ').trim();
}

export function matchWalletId(
  walletsInPocket: Wallet[],
  paymentMethod?: string | null,
  notes?: string | null,
): number | null {
  if (!walletsInPocket.length) return null;

  const candidateHints = [paymentMethod?.trim(), notes?.trim()].filter(
    (s): s is string => Boolean(s && s.length > 0),
  );
  if (!candidateHints.length) return null;

  const normalizedWallets = walletsInPocket
    .filter((w): w is Wallet & {id: number} => typeof w.id === 'number')
    .map((wallet) => ({wallet, normName: normalize(wallet.name)}))
    .filter((entry) => entry.normName.length >= 2);

  if (!normalizedWallets.length) return null;

  for (const rawHint of candidateHints) {
    const normHint = normalize(rawHint);
    if (!normHint) continue;

    // 1. Exact normalized match
    const exact = normalizedWallets.find((entry) => entry.normName === normHint);
    if (exact) return exact.wallet.id;

    // 2. Word-boundary / phrase match, preferring longest Wallet name
    const paddedHint = ` ${normHint} `;
    const boundaryMatches = normalizedWallets.filter(({normName}) => {
      const paddedName = ` ${normName} `;
      return paddedHint.includes(paddedName) || (normHint.length >= 3 && paddedName.includes(paddedHint));
    });
    if (boundaryMatches.length > 0) {
      boundaryMatches.sort((a, b) => b.normName.length - a.normName.length);
      return boundaryMatches[0].wallet.id;
    }

    // 3. Compact alphanumeric substring match (e.g. "m-BCA" -> "mbca", "Sea Bank" -> "seabank")
    const compactHint = normHint.replace(/ /g, '');
    const compactMatches = normalizedWallets.filter(({normName}) => {
      const compactName = normName.replace(/ /g, '');
      return compactName.length >= 3 && compactHint.includes(compactName);
    });
    if (compactMatches.length > 0) {
      compactMatches.sort((a, b) => b.normName.length - a.normName.length);
      return compactMatches[0].wallet.id;
    }
  }

  return null;
}
