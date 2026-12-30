export interface AlankarPattern {
  id: string;
  label: string;
  shortLabel: string;
  description: string;
  build: (arohaSemitones: number[]) => number[];
}

function buildWindowed(scale: number[], size: number, reverse = false): number[] {
  const s = scale.length > 0 ? scale : [0, 2, 4, 5, 7, 9, 11, 12];
  if (s.length <= size) return reverse ? [...s].reverse() : [...s];
  const out: number[] = [];
  for (let i = 0; i <= s.length - size; i++) {
    const chunk = s.slice(i, i + size);
    if (reverse) chunk.reverse();
    out.push(...chunk);
  }
  return out;
}

export const ALANKAR_PATTERNS: AlankarPattern[] = [
  {
    id: "straight",
    label: "Straight Aroha (Sa Re Ga…)",
    shortLabel: "Straight",
    description: "Ascending scale notes once through the octave.",
    build: (s) => [...s],
  },
  {
    id: "pair",
    label: "2-Note Alankar (Sa Re, Re Ga…)",
    shortLabel: "2-note",
    description: "Overlapping pairs ascending across the raga.",
    build: (s) => buildWindowed(s, 2, false),
  },
  {
    id: "triplet",
    label: "3-Note Alankar (Sa Re Ga, Re Ga Ma…)",
    shortLabel: "3-note",
    description: "Three-note groups for vocal agility and tuning.",
    build: (s) => buildWindowed(s, 3, false),
  },
  {
    id: "quad",
    label: "4-Note Alankar (Sa Re Ga Ma…)",
    shortLabel: "4-note",
    description: "Four-note palta groups through the octave.",
    build: (s) => buildWindowed(s, 4, false),
  },
  {
    id: "reverse_pair",
    label: "Reverse 2-Note (Re Sa, Ga Re…)",
    shortLabel: "Rev 2-note",
    description: "Descending pairs moving upward step by step.",
    build: (s) => buildWindowed(s, 2, true),
  },
  {
    id: "skip",
    label: "Skip Alankar (Sa Ga, Re Ma…)",
    shortLabel: "Skip",
    description: "Alternating third-interval leaps across the raga.",
    build: (s) => {
      const out: number[] = [];
      for (let i = 0; i < s.length - 2; i++) {
        out.push(s[i], s[i + 2]);
      }
      return out.length > 0 ? out : [...s];
    },
  },
];
