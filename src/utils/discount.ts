export const TANPA_PERSENAN_RATE_PERCENT = 9;
export const TANPA_PERSENAN_THRESHOLD = 1_000_000;
export const TANPA_PERSENAN_STEP_SMALL = 5_000;
export const TANPA_PERSENAN_STEP_LARGE = 10_000;

export function computeTanpaPersenanRawDiscount(baseTotal: number): number {
  if (baseTotal <= 0) return 0;
  return Math.floor((baseTotal * TANPA_PERSENAN_RATE_PERCENT) / 100);
}

export function roundDownTanpaPersenanDiscount(
  rawDiscount: number,
  baseTotal: number
): number {
  if (rawDiscount <= 0 || baseTotal <= 0) return 0;
  const step =
    baseTotal <= TANPA_PERSENAN_THRESHOLD
      ? TANPA_PERSENAN_STEP_SMALL
      : TANPA_PERSENAN_STEP_LARGE;
  return Math.floor(rawDiscount / step) * step;
}

export function calculateTanpaPersenanDiscount(baseTotal: number): number {
  if (baseTotal <= 0) return 0;
  const raw = computeTanpaPersenanRawDiscount(baseTotal);
  const rounded = roundDownTanpaPersenanDiscount(raw, baseTotal);
  return Math.max(0, Math.min(baseTotal, rounded));
}

export function computeTanpaPersenanFinalTotal(baseTotal: number): number {
  if (baseTotal <= 0) return 0;
  return Math.max(0, baseTotal - calculateTanpaPersenanDiscount(baseTotal));
}

export function calculateEffectiveDiscount(
  subtotal: number,
  manualDiscount: number,
  isTanpaPersenan: boolean
): number {
  if (subtotal <= 0) return 0;
  if (isTanpaPersenan) {
    return calculateTanpaPersenanDiscount(subtotal);
  }
  return Math.max(0, Math.min(subtotal, Math.floor(manualDiscount)));
}
