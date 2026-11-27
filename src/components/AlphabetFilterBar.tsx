import React, { useMemo } from 'react';

const ALPHABET_LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('');

export function getInitialBucket(name: string): string {
  const first = name.trim().charAt(0).toUpperCase();
  return /^[A-Z]$/.test(first) ? first : '#';
}

export function matchesAlphabetFilter(name: string, selectedLetter: string): boolean {
  if (!selectedLetter || selectedLetter === 'ALL') return true;
  return getInitialBucket(name) === selectedLetter;
}

interface AlphabetFilterBarProps {
  selectedLetter: string;
  onSelectLetter: (letter: string) => void;
  names: string[];
  label?: string;
}

export const AlphabetFilterBar: React.FC<AlphabetFilterBarProps> = ({
  selectedLetter,
  onSelectLetter,
  names,
  label = 'Filter Alfabet',
}) => {
  const { availableSet, hasNonAlpha } = useMemo(() => {
    const set = new Set<string>();
    let nonAlpha = false;
    for (const rawName of names) {
      if (!rawName.trim()) continue;
      const bucket = getInitialBucket(rawName);
      set.add(bucket);
      if (bucket === '#') nonAlpha = true;
    }
    return { availableSet: set, hasNonAlpha: nonAlpha };
  }, [names]);

  const letters = hasNonAlpha ? [...ALPHABET_LETTERS, '#'] : ALPHABET_LETTERS;

  return (
    <div className="flex items-center gap-2 overflow-x-auto pb-1">
      <span className="shrink-0 text-[11px] font-bold text-[var(--pos-on-surface-variant)]">
        {label}:
      </span>
      <div className="flex items-center gap-1">
        <button
          type="button"
          onClick={() => onSelectLetter('ALL')}
          className={`h-7 shrink-0 rounded-lg border px-2.5 text-xs font-bold whitespace-nowrap transition ${
            selectedLetter === 'ALL'
              ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
              : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] hover:border-[var(--pos-outline)]'
          }`}
        >
          Semua
        </button>

        {letters.map((letter) => {
          const isSelected = selectedLetter === letter;
          const hasItems = availableSet.has(letter);
          return (
            <button
              key={letter}
              type="button"
              onClick={() => onSelectLetter(isSelected ? 'ALL' : letter)}
              className={`flex h-7 min-w-7 shrink-0 items-center justify-center rounded-lg border px-1.5 font-mono-num text-xs font-bold whitespace-nowrap transition ${
                isSelected
                  ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                  : hasItems
                    ? 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] hover:border-[var(--pos-primary)]/60'
                    : 'border-[var(--pos-outline-variant)]/60 bg-[var(--pos-surface)] text-[var(--pos-on-surface-variant)] opacity-45 hover:opacity-80'
              }`}
              aria-pressed={isSelected}
              title={
                hasItems
                  ? `Tampilkan awalan ${letter}`
                  : `Tidak ada data berawalan ${letter}`
              }
            >
              {letter}
            </button>
          );
        })}
      </div>
    </div>
  );
};
