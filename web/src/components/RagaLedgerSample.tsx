"use client";

import { useState } from "react";
import Link from "next/link";
import { Play } from "lucide-react";
import { RAGAS, type RagaEntry } from "@/lib/catalog";
import { yushalaAudio } from "@/lib/audio";
import { RagaSparkline } from "./RagaSparkline";

const SAMPLE_IDS = [
  "yaman",
  "bhairav",
  "malkauns",
  "darbari",
  "bageshri",
  "todi",
  "bhupali",
  "desh",
];

const SAMPLE_RAGAS: RagaEntry[] = SAMPLE_IDS.map((id) =>
  RAGAS.find((r) => r.id === id)
).filter((r): r is RagaEntry => Boolean(r));

export function RagaLedgerSample() {
  const [playingId, setPlayingId] = useState<string | null>(null);
  const [activeNoteIdx, setActiveNoteIdx] = useState<number | null>(null);

  const audition = (raga: RagaEntry) => {
    setPlayingId(raga.id);
    yushalaAudio.playRagaAroha(138.5913, raga.arohaSemitones, "Natural", (i) => {
      setActiveNoteIdx(i);
      if (i === null) setPlayingId(null);
    });
  };

  return (
    <section className="mx-auto max-w-[1380px] px-6 py-24 md:px-10">
      <div className="mb-10 flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h2 className="font-display text-4xl font-medium tracking-tight text-ink sm:text-5xl">
            Every raga, charted and playable
          </h2>
          <p className="mt-3 max-w-xl text-base text-muted">
            Contours are plotted from the actual melodic sequences bundled in
            Yushala. Audition any row in just intonation.
          </p>
        </div>
        <Link href="/ragas" className="btn-ghost w-fit">
          Browse all 112 ragas
        </Link>
      </div>

      <div className="overflow-x-auto">
        <table className="kiln-table w-full min-w-[680px]">
          <thead>
            <tr>
              <th>Raga</th>
              <th>Thaat</th>
              <th>Prahar</th>
              <th>Vadi / samvadi</th>
              <th>Contour</th>
              <th className="text-right">Audition</th>
            </tr>
          </thead>
          <tbody>
            {SAMPLE_RAGAS.map((r) => {
              const isPlaying = playingId === r.id;
              return (
                <tr key={r.id}>
                  <td className="font-display text-2xl font-medium text-ink">
                    {r.name}
                  </td>
                  <td className="text-sm text-ink-2">{r.thaat}</td>
                  <td className="text-sm text-muted">{r.timeOfDay}</td>
                  <td className="text-sm text-ink-2">
                    {r.vadi} / {r.samvadi}
                  </td>
                  <td>
                    <RagaSparkline
                      degrees={r.lehraDegrees}
                      activeIndex={isPlaying ? activeNoteIdx : null}
                    />
                  </td>
                  <td className="text-right">
                    <button
                      type="button"
                      onClick={() => audition(r)}
                      className={`inline-flex min-h-[36px] items-center gap-1.5 rounded-pill px-4 text-xs font-medium transition-colors ${
                        isPlaying
                          ? "bg-accent text-accent-ink"
                          : "text-ink shadow-[inset_0_0_0_1px_var(--color-rule-strong)] hover:bg-paper-2"
                      }`}
                    >
                      <Play className="h-3.5 w-3.5" aria-hidden="true" />
                      {isPlaying ? "Playing" : "Listen"}
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}
