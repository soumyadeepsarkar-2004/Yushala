"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import { Play, Search, Square } from "lucide-react";
import { TAALS, TAAL_CATEGORIES, type TaalEntry } from "@/lib/catalog";
import { yushalaAudio } from "@/lib/audio";

import { useDebouncedValue } from "@/lib/useDebouncedValue";

export default function TaalsPage() {
  const [query, setQuery] = useState("");
  const debouncedQuery = useDebouncedValue(query, 180);
  const [category, setCategory] = useState("All");
  const [selectedId, setSelectedId] = useState<string>(TAALS[0]?.id ?? "teentaal");
  const [playing, setPlaying] = useState(false);
  const [bpm, setBpm] = useState<number>(TAALS[0]?.defaultBpm ?? 112);
  const [beat, setBeat] = useState(0);
  const timerRef = useRef<number | null>(null);

  const selected: TaalEntry =
    TAALS.find((t) => t.id === selectedId) ?? TAALS[0];

  const filtered = useMemo(() => {
    const q = debouncedQuery.trim().toLowerCase();
    return TAALS.filter((t) => {
      if (category !== "All" && t.category !== category) return false;
      if (!q) return true;
      return (
        t.name.toLowerCase().includes(q) ||
        t.category.toLowerCase().includes(q) ||
        String(t.matras).includes(q)
      );
    });
  }, [debouncedQuery, category]);

  useEffect(() => {
    if (timerRef.current !== null) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    if (!playing || !selected) return;
    let step = 0;
    const ms = Math.max(190, Math.round(60000 / bpm));
    const tick = () => {
      const idx = step % selected.matras;
      setBeat(idx);
      yushalaAudio.playTablaBol(
        selected.bols[idx] ?? "Dha",
        selected.markers[String(idx)] === "Sam"
      );
      step++;
    };
    tick();
    timerRef.current = window.setInterval(tick, ms);
    return () => {
      if (timerRef.current !== null) window.clearInterval(timerRef.current);
    };
  }, [playing, selected, bpm]);

  const selectTaal = (t: TaalEntry) => {
    setSelectedId(t.id);
    setBpm(t.defaultBpm);
    setBeat(0);
  };

  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="border-b border-rule pb-8">
        <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
          61 taals
        </h1>
        <p className="mt-3 max-w-2xl text-base text-muted">
          From 6-beat Dadra to 21-beat Ganesh Taal, playable live.
        </p>
      </header>

      {/* Active Taal Player Well */}
      {selected && (
        <section className="well mt-8 p-6 sm:p-8">
          <div className="flex flex-col justify-between gap-6 sm:flex-row sm:items-end">
            <div>
              <h2 className="font-display text-4xl font-medium text-ink">
                {selected.name}
              </h2>
              <p className="mt-1 text-sm text-muted">
                {selected.matras} matras, vibhag {selected.vibhags.join(" + ")},{" "}
                {selected.category}
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-4">
              <div className="w-44">
                <div className="mb-1 flex justify-between text-xs text-muted">
                  <span>Tempo</span>
                  <span className="mono text-ink">{bpm} BPM</span>
                </div>
                <input
                  type="range"
                  min={40}
                  max={220}
                  step={2}
                  value={bpm}
                  aria-label="Tempo BPM"
                  onChange={(e) => setBpm(Number(e.target.value))}
                  className="kiln-range"
                />
              </div>
              <button
                type="button"
                onClick={() => setPlaying((v) => !v)}
                className={playing ? "btn-ghost" : "btn-ember"}
              >
                {playing ? (
                  <>
                    <Square className="h-4 w-4" aria-hidden="true" />
                    Stop
                  </>
                ) : (
                  <>
                    <Play className="h-4 w-4" aria-hidden="true" />
                    Play cycle
                  </>
                )}
              </button>
            </div>
          </div>

          <div className="mt-6 grid grid-cols-4 gap-2 sm:grid-cols-6 md:grid-cols-8">
            {selected.bols.map((bol, idx) => {
              const marker = selected.markers[String(idx)];
              const active = playing && beat === idx;
              return (
                <button
                  key={`${bol}-${idx}`}
                  type="button"
                  onClick={() =>
                    yushalaAudio.playTablaBol(bol, marker === "Sam")
                  }
                  className={`flex min-h-[70px] flex-col items-start justify-between rounded-lg border p-3 text-left transition-colors ${
                    active
                      ? "border-accent bg-accent text-accent-ink"
                      : marker === "Sam"
                        ? "border-rule-strong bg-paper-3 text-ink"
                        : "border-rule bg-paper text-ink-2 hover:bg-paper-3"
                  }`}
                >
                  <span className="mono text-xs opacity-75">
                    {idx + 1}
                    {marker ? ` ${marker}` : ""}
                  </span>
                  <span className="text-sm font-medium">{bol}</span>
                </button>
              );
            })}
          </div>
        </section>
      )}

      {/* Search & Filter */}
      <div className="mt-10 flex flex-col gap-4">
        <div className="relative w-full max-w-md">
          <Search
            className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-muted"
            aria-hidden="true"
          />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search taal, category, or matras"
            aria-label="Search taals"
            className="h-12 w-full rounded-pill border border-rule bg-paper-2 pl-11 pr-5 text-sm text-ink placeholder:text-muted"
          />
        </div>

        <div className="flex flex-wrap gap-2">
          {["All", ...TAAL_CATEGORIES].map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setCategory(cat)}
              className={`min-h-[36px] rounded-pill px-4 text-xs font-medium transition-colors ${
                category === cat
                  ? "bg-accent text-accent-ink"
                  : "text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)] hover:bg-paper-2"
              }`}
            >
              {cat}
            </button>
          ))}
        </div>
      </div>

      {/* Table */}
      <div className="mt-6 overflow-x-auto">
        <table className="kiln-table w-full min-w-[680px]">
          <thead>
            <tr>
              <th>Taal</th>
              <th>Matras</th>
              <th>Vibhag</th>
              <th>Category</th>
              <th>Default BPM</th>
              <th className="text-right">Action</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={6} className="py-12 text-center">
                  <p className="font-display text-2xl text-ink">No matching taals</p>
                  <p className="mt-1 text-sm text-muted">
                    Try searching by matra count, category, or clear filters.
                  </p>
                  <button
                    type="button"
                    onClick={() => {
                      setQuery("");
                      setCategory("All");
                    }}
                    className="btn-ghost mt-4"
                  >
                    Clear filters
                  </button>
                </td>
              </tr>
            ) : (
              filtered.map((t) => (
              <tr key={t.id}>
                <td className="font-display text-2xl font-medium text-ink">
                  {t.name}
                </td>
                <td className="mono text-sm text-ink-2">{t.matras}</td>
                <td className="text-sm text-muted">
                  {t.vibhags.join(" + ")}
                </td>
                <td className="text-sm text-ink-2">{t.category}</td>
                <td className="mono text-sm text-muted">{t.defaultBpm}</td>
                <td className="text-right">
                  <button
                    type="button"
                    onClick={() => {
                      selectTaal(t);
                      setPlaying(true);
                    }}
                    className={`inline-flex min-h-[36px] items-center gap-1.5 rounded-pill px-4 text-xs font-medium transition-colors ${
                      selectedId === t.id && playing
                        ? "bg-accent text-accent-ink"
                        : "text-ink shadow-[inset_0_0_0_1px_var(--color-rule-strong)] hover:bg-paper-2"
                    }`}
                  >
                    <Play className="h-3.5 w-3.5" aria-hidden="true" />
                    Load
                  </button>
                </td>
              </tr>
            ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
