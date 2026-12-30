"use client";

import { useMemo, useState } from "react";
import { Play, Search } from "lucide-react";
import { PITCH_OPTIONS, RAGAS, THAATS, type RagaEntry } from "@/lib/catalog";
import { yushalaAudio } from "@/lib/audio";
import { RagaSparkline } from "@/components/RagaSparkline";

import { useDebouncedValue } from "@/lib/useDebouncedValue";
import { ALANKAR_PATTERNS } from "@/lib/alankars";

const PAGE_SIZE = 25;

export default function RagasPage() {
  const [query, setQuery] = useState("");
  const debouncedQuery = useDebouncedValue(query, 180);
  const [thaat, setThaat] = useState("All");
  const [visibleCount, setVisibleCount] = useState(PAGE_SIZE);
  const [pitchIdx, setPitchIdx] = useState(1);
  const [alankarId, setAlankarId] = useState("straight");
  const [playingId, setPlayingId] = useState<string | null>(null);
  const [noteIdx, setNoteIdx] = useState<number | null>(null);

  const pitch = PITCH_OPTIONS[pitchIdx];
  const alankar =
    ALANKAR_PATTERNS.find((a) => a.id === alankarId) ?? ALANKAR_PATTERNS[0];

  const filtered = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    return RAGAS.filter((r) => {
      if (thaat !== "All" && r.thaat !== thaat) return false;
      if (!q) return true;
      return (
        r.name.toLowerCase().includes(q) ||
        r.thaat.toLowerCase().includes(q) ||
        r.timeOfDay.toLowerCase().includes(q) ||
        r.aroha.join(" ").toLowerCase().includes(q)
      );
    });
  }, [debouncedQuery, thaat]);

  const visibleRagas = filtered.slice(0, visibleCount);
  const hasMore = filtered.length > visibleCount;

  const audition = (raga: RagaEntry) => {
    setPlayingId(raga.id);
    const phrase = alankar.build(raga.arohaSemitones);
    yushalaAudio.playRagaAroha(pitch.saHz440, phrase, "Natural", (i) => {
      setNoteIdx(i);
      if (i === null) setPlayingId(null);
    });
  };

  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="border-b border-rule pb-8">
        <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
          112 ragas
        </h1>
        <p className="mt-3 max-w-2xl text-base text-muted">
          Search every bundled raga and audition in just intonation.
        </p>

        <div className="mt-8 flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div className="relative w-full max-w-md">
            <Search
              className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-muted"
              aria-hidden="true"
            />
            <input
              type="search"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search raga, thaat, or prahar"
              aria-label="Search ragas"
              className="h-12 w-full rounded-pill border border-rule bg-paper-2 pl-11 pr-5 text-sm text-ink placeholder:text-muted"
            />
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <label htmlFor="raga-pitch" className="text-sm text-muted">
              Audition Sa
            </label>
            <select
              id="raga-pitch"
              value={pitchIdx}
              onChange={(e) => setPitchIdx(Number(e.target.value))}
              className="h-11 rounded-pill border border-rule bg-paper-2 px-4 text-sm text-ink"
            >
              {PITCH_OPTIONS.map((p, i) => (
                <option key={p.label} value={i}>
                  {p.label} ({p.saHz440.toFixed(1)} Hz)
                </option>
              ))}
            </select>
            <label htmlFor="raga-alankar" className="text-sm text-muted">
              Alankar
            </label>
            <select
              id="raga-alankar"
              value={alankarId}
              onChange={(e) => setAlankarId(e.target.value)}
              className="h-11 rounded-pill border border-rule bg-paper-2 px-4 text-sm text-ink"
            >
              {ALANKAR_PATTERNS.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.label}
                </option>
              ))}
            </select>
            <span className="mono text-sm text-muted">
              {filtered.length} shown
            </span>
          </div>
        </div>

        <div className="mt-5 flex flex-wrap gap-2">
          {["All", ...THAATS].map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setThaat(t)}
              className={`min-h-[36px] rounded-pill px-4 text-xs font-medium transition-colors ${
                thaat === t
                  ? "bg-accent text-accent-ink"
                  : "text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)] hover:bg-paper-2"
              }`}
            >
              {t}
            </button>
          ))}
        </div>
      </header>

      <div className="mt-6 overflow-x-auto">
        <table className="kiln-table w-full min-w-[780px]">
          <thead>
            <tr>
              <th>Raga</th>
              <th>Thaat</th>
              <th>Prahar</th>
              <th>Aroha</th>
              <th>Vadi / samvadi</th>
              <th>Contour</th>
              <th className="text-right">Listen</th>
            </tr>
          </thead>
          <tbody>
            {visibleRagas.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-12 text-center">
                  <p className="font-display text-2xl text-ink">No matching ragas</p>
                  <p className="mt-1 text-sm text-muted">
                    Try a different name, thaat, or clear your search filter.
                  </p>
                  <button
                    type="button"
                    onClick={() => {
                      setQuery("");
                      setThaat("All");
                      setVisibleCount(PAGE_SIZE);
                    }}
                    className="btn-ghost mt-4"
                  >
                    Clear filters
                  </button>
                </td>
              </tr>
            ) : (
              visibleRagas.map((r) => {
              const isPlaying = playingId === r.id;
              return (
                <tr key={r.id}>
                  <td className="font-display text-2xl font-medium text-ink">
                    {r.name}
                    {Object.keys(r.swaraCents).length > 0 && (
                      <span className="mt-0.5 block font-sans text-xs font-normal text-muted">
                        Shruti:{" "}
                        {Object.entries(r.swaraCents)
                          .map(([k, v]) => `${k} ${v > 0 ? `+${v}` : v}¢`)
                          .join(", ")}
                      </span>
                    )}
                  </td>
                  <td className="text-sm text-ink-2">{r.thaat}</td>
                  <td className="text-sm text-muted">{r.timeOfDay}</td>
                  <td className="text-sm text-ink-2">
                    {r.aroha.join(" ")}
                  </td>
                  <td className="text-sm text-muted">
                    {r.vadi} / {r.samvadi}
                  </td>
                  <td>
                    <RagaSparkline
                      degrees={r.lehraDegrees}
                      activeIndex={isPlaying ? noteIdx : null}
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
            })
            )}
          </tbody>
        </table>
      </div>

      {hasMore && (
        <div className="mt-8 flex items-center justify-center gap-4">
          <button
            type="button"
            onClick={() => setVisibleCount((c) => c + PAGE_SIZE)}
            className="btn-ghost"
          >
            Show more ({filtered.length - visibleCount} remaining)
          </button>
        </div>
      )}
    </div>
  );
}
