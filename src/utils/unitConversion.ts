import { NormalizedConversionResult, UnitConversionDraft } from '../types/pos';

function gcd(a: number, b: number): number {
  let x = Math.max(1, Math.abs(Math.trunc(a)));
  let y = Math.abs(Math.trunc(b));
  while (y !== 0) {
    const t = x % y;
    x = y;
    y = t;
  }
  return Math.max(1, x);
}

function lcm(a: number, b: number): number {
  if (a <= 0 || b <= 0) return 1;
  return Math.trunc(a / gcd(a, b)) * b;
}

export function resolveConversionsRelativeToDefault(
  drafts: UnitConversionDraft[]
): NormalizedConversionResult {
  if (drafts.length === 0) {
    return { stockScale: 1, unitFactors: [] };
  }

  const numerators = new Array<number>(drafts.length).fill(1);
  const denominators = new Array<number>(drafts.length).fill(1);

  numerators[0] = 1;
  denominators[0] = 1;

  for (let i = 1; i < drafts.length; i++) {
    let num = 1;
    let den = 1;
    let curr = i;
    let steps = 0;
    const visited = new Set<number>();

    while (curr >= 1 && curr < drafts.length && steps <= drafts.length) {
      if (visited.has(curr)) break;
      visited.add(curr);
      const row = drafts[curr];
      const factor = Math.max(1, Math.trunc(row.value));
      if (row.isInverted) {
        den = Math.min(1_000_000, den * factor);
      } else {
        num = Math.min(1_000_000, num * factor);
      }
      const common = gcd(num, den);
      num = Math.trunc(num / common);
      den = Math.trunc(den / common);

      const ref = row.referenceIndex;
      if (ref <= 0 || ref >= drafts.length) break;
      curr = ref;
      steps++;
    }
    numerators[i] = num;
    denominators[i] = den;
  }

  let commonDen = 1;
  for (const d of denominators) {
    commonDen = Math.min(1_000_000, lcm(commonDen, d));
  }

  const stockScale = Math.max(1, Math.min(1_000_000, commonDen));
  const unitFactors = drafts.map((_, i) => {
    const raw = numerators[i] * Math.trunc(commonDen / denominators[i]);
    return Math.max(1, Math.min(1_000_000, raw));
  });

  return { stockScale, unitFactors };
}
