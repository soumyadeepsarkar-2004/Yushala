import ragasRaw from "@/data/ragas.json";
import taalsRaw from "@/data/taals.json";

export interface RagaEntry {
  id: string;
  name: string;
  thaat: string;
  timeOfDay: string;
  vadi: string;
  samvadi: string;
  tanpura: string;
  aroha: string[];
  arohaSemitones: number[];
  avaroha: string[];
  lehraDegrees: number[];
  swaraCents: Record<string, number>;
}

export interface TaalEntry {
  id: string;
  name: string;
  matras: number;
  vibhags: number[];
  category: string;
  defaultBpm: number;
  bols: string[];
  markers: Record<string, string>;
}

export const RAGAS: RagaEntry[] = ragasRaw as unknown as RagaEntry[];
export const TAALS: TaalEntry[] = taalsRaw as unknown as TaalEntry[];

export const THAATS = Array.from(new Set(RAGAS.map((r) => r.thaat))).sort();
export const TAAL_CATEGORIES = Array.from(
  new Set(TAALS.map((t) => t.category))
).sort();

export const PITCH_OPTIONS: Array<{ label: string; saHz440: number }> = [
  { label: "C3", saHz440: 130.8128 },
  { label: "C#3", saHz440: 138.5913 },
  { label: "D3", saHz440: 146.8324 },
  { label: "D#3", saHz440: 155.5635 },
  { label: "E3", saHz440: 164.8138 },
  { label: "F3", saHz440: 174.6141 },
  { label: "F#3", saHz440: 184.9972 },
  { label: "G3", saHz440: 195.9977 },
  { label: "G#3", saHz440: 207.6523 },
  { label: "A3", saHz440: 220.0 },
  { label: "A#3", saHz440: 233.0819 },
  { label: "B3", saHz440: 246.9417 },
];

export const TANPURA_PRESETS: Array<{
  id: string;
  label: string;
  semitones: [number, number, number, number];
  strings: [string, string, string, string];
}> = [
  { id: "pa", label: "Pa Sa Sa Sa", semitones: [-5, 0, 0, -12], strings: ["Pa", "Sa", "Sa", "Sa"] },
  { id: "ma", label: "Ma Sa Sa Sa", semitones: [-7, 0, 0, -12], strings: ["Ma", "Sa", "Sa", "Sa"] },
  { id: "ni", label: "Ni Sa Sa Sa", semitones: [-1, 0, 0, -12], strings: ["Ni", "Sa", "Sa", "Sa"] },
  { id: "dha", label: "Dha Sa Sa Sa", semitones: [-3, 0, 0, -12], strings: ["Dha", "Sa", "Sa", "Sa"] },
  { id: "sa", label: "Sa Sa Sa Sa", semitones: [0, 0, 0, -12], strings: ["Sa", "Sa", "Sa", "Sa"] },
];

export const RELEASES_URL =
  "https://github.com/soumyadeepsarkar-2004/Yushala/releases/latest";
export const REPO_URL = "https://github.com/soumyadeepsarkar-2004/Yushala";
export const API_BASE = "https://yushala-cloud-backend.onrender.com";
export const HEALTH_URL = `${API_BASE}/api/health`;
