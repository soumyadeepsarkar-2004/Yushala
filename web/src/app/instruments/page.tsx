import Link from "next/link";

const ENGINES = [
  {
    name: "Tanpura 1 and 2",
    detail: "10 models, dual stereo",
    body: "Independent acoustic drones supporting Pa, Ma, Ni, Dha, and Sa presets, adjustable pluck spacing, string order switch, jawari buzz modulation, stereo pan, and per-string gain and decay.",
  },
  {
    name: "Tabla",
    detail: "3 models, 61 taals",
    body: "Independent dayan and bayan tuning and volume, visual dual Dagga and Dayan drumheads, manual bol pads, custom loop recorder, and cloud publishing across seven tempo families.",
  },
  {
    name: "Harmonium and lehra",
    detail: "Just intonation and equal tempered",
    body: "Supports 440 Hz and 432 Hz reference tuning, octave coupler, bellows pumping, sustained chords (Sa-Pa-Sa and Sa-Ma-Sa), and raga-locked sargam keyboard in Indian or Western notation.",
  },
  {
    name: "Swarmandal and vibraphone",
    detail: "1 to 3 octaves",
    body: "Interactive string board with tilt and rotate controls that cascades across the active raga notes for alap openings, bandish transitions, and ambient textures.",
  },
  {
    name: "Manjeera",
    detail: "6 models, x1 to x4 speed",
    body: "Cymbal accompaniment locked directly to the active taal cycle with selectable rhythmic patterns and speed multipliers.",
  },
  {
    name: "FX, tuner, WAV and MIDI",
    detail: "44.1 kHz stereo DSP",
    body: "Per-instrument EQ, reverb, compressor, and ADSR envelopes, live microphone autocorrelation pitch tuner, real-time mic-mixed WAV session recording, headphone feedback interlock, and USB or Bluetooth MIDI keyboard support.",
  },
];

export default function InstrumentsPage() {
  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="border-b border-rule pb-8">
        <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
          Instruments and DSP
        </h1>
        <p className="mt-3 max-w-2xl text-base text-muted">
          Real-time 44.1 kHz stereo synthesis in Kotlin, zero sample packs.
        </p>
      </header>

      <div className="mt-6 divide-y divide-rule">
        {ENGINES.map((e) => (
          <article
            key={e.name}
            className="grid gap-4 py-10 md:grid-cols-[minmax(0,0.8fr)_minmax(0,1.2fr)] md:gap-12"
          >
            <div>
              <h2 className="font-display text-3xl font-medium text-ink">
                {e.name}
              </h2>
              <p className="mt-1 text-sm text-muted">{e.detail}</p>
            </div>
            <p className="max-w-2xl text-base leading-relaxed text-ink-2">
              {e.body}
            </p>
          </article>
        ))}
      </div>

      <div className="mt-12 flex flex-wrap gap-3 border-t border-rule pt-8">
        <Link href="/ragas" className="btn-ember">
          Explore 112 ragas
        </Link>
        <Link href="/taals" className="btn-ghost">
          Explore 61 taals
        </Link>
      </div>
    </div>
  );
}
