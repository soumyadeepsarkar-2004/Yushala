"use client";

import { useEffect, useRef, useState } from "react";
import { Play, Square, Sparkles } from "lucide-react";
import {
  PITCH_OPTIONS,
  RAGAS,
  TAALS,
  TANPURA_PRESETS,
  type RagaEntry,
} from "@/lib/catalog";
import { intervalRatio, yushalaAudio, type ScaleMode } from "@/lib/audio";

type TabId = "tanpura" | "tabla" | "harmonium";

const FEATURED_TAALS = TAALS.filter((t) =>
  ["teentaal", "jhaptaal", "ektaal", "rupak", "dadra", "keherwa", "dhamar", "deepchandi"].includes(
    t.id
  )
);

const FEATURED_RAGAS = RAGAS.filter((r) =>
  ["yaman", "bhairav", "malkauns", "darbari", "bageshri", "bhupali", "todi", "desh"].includes(
    r.id
  )
);

const SWARAS = [
  { semi: 0, label: "Sa" },
  { semi: 1, label: "re" },
  { semi: 2, label: "Re" },
  { semi: 3, label: "ga" },
  { semi: 4, label: "Ga" },
  { semi: 5, label: "Ma" },
  { semi: 6, label: "Ma'" },
  { semi: 7, label: "Pa" },
  { semi: 8, label: "dha" },
  { semi: 9, label: "Dha" },
  { semi: 10, label: "ni" },
  { semi: 11, label: "Ni" },
];

export function StudioWorkbench() {
  const [tab, setTab] = useState<TabId>("tanpura");

  // Tanpura state
  const [pitchIdx, setPitchIdx] = useState(1); // C#3 default
  const [presetIdx, setPresetIdx] = useState(0); // Pa Sa Sa Sa
  const [jawari, setJawari] = useState(0.62);
  const [spacingMs, setSpacingMs] = useState(1150);
  const [droneOn, setDroneOn] = useState(false);
  const [pluckIdx, setPluckIdx] = useState<number | null>(null);

  // Tabla state
  const [taalId, setTaalId] = useState(FEATURED_TAALS[0]?.id ?? "teentaal");
  const [bpm, setBpm] = useState(FEATURED_TAALS[0]?.defaultBpm ?? 112);
  const [taalPlaying, setTaalPlaying] = useState(false);
  const [beat, setBeat] = useState(0);
  const taalTimerRef = useRef<number | null>(null);

  // Harmonium state
  const [ragaId, setRagaId] = useState(FEATURED_RAGAS[0]?.id ?? "yaman");
  const [scaleMode, setScaleMode] = useState<ScaleMode>("Natural");
  const [lockRaga, setLockRaga] = useState(true);
  const [activeKey, setActiveKey] = useState<number | null>(null);

  const pitch = PITCH_OPTIONS[pitchIdx];
  const preset = TANPURA_PRESETS[presetIdx];
  const activeTaal =
    FEATURED_TAALS.find((t) => t.id === taalId) ?? FEATURED_TAALS[0];
  const activeRaga: RagaEntry =
    FEATURED_RAGAS.find((r) => r.id === ragaId) ?? FEATURED_RAGAS[0];

  useEffect(() => {
    const off = yushalaAudio.onDronePluck(setPluckIdx);
    return () => {
      off();
      yushalaAudio.stopTanpuraDrone();
      if (taalTimerRef.current !== null) {
        window.clearInterval(taalTimerRef.current);
      }
    };
  }, []);

  // Restart drone when pitch/preset/jawari/spacing change while active
  useEffect(() => {
    if (!droneOn) return;
    yushalaAudio.startTanpuraDrone(
      pitch.saHz440,
      preset.semitones,
      jawari,
      scaleMode,
      spacingMs
    );
  }, [droneOn, pitch.saHz440, preset.semitones, jawari, scaleMode, spacingMs]);

  // Tabla loop timer
  useEffect(() => {
    if (taalTimerRef.current !== null) {
      window.clearInterval(taalTimerRef.current);
      taalTimerRef.current = null;
    }
    if (!taalPlaying || !activeTaal) return;

    let step = 0;
    const ms = Math.max(200, Math.round(60000 / bpm));
    const trigger = () => {
      const idx = step % activeTaal.matras;
      setBeat(idx);
      const isSam = activeTaal.markers[String(idx)] === "Sam";
      yushalaAudio.playTablaBol(
        activeTaal.bols[idx] ?? "Dha",
        isSam,
        pitch.saHz440
      );
      step++;
    };
    trigger();
    taalTimerRef.current = window.setInterval(trigger, ms);
    return () => {
      if (taalTimerRef.current !== null) {
        window.clearInterval(taalTimerRef.current);
      }
    };
  }, [taalPlaying, activeTaal, bpm, pitch.saHz440]);

  const toggleDrone = () => {
    if (droneOn) {
      yushalaAudio.stopTanpuraDrone();
      setDroneOn(false);
    } else {
      setDroneOn(true);
    }
  };

  const playNote = (semi: number) => {
    const freq = pitch.saHz440 * 2 * intervalRatio(semi, 0, scaleMode);
    yushalaAudio.playReedNote(freq, 0.72, 0.16);
    setActiveKey(semi);
    window.setTimeout(() => setActiveKey(null), 260);
  };

  const allowedSemitones = new Set(activeRaga?.arohaSemitones ?? []);

  return (
    <section
      id="workbench"
      className="mx-auto max-w-[1380px] px-6 py-24 md:px-10 md:py-32"
    >
      <div className="mb-10 flex flex-col justify-between gap-6 md:flex-row md:items-end">
        <div>
          <h2 className="font-display text-4xl font-medium tracking-tight text-ink sm:text-5xl">
            Play the engine in your browser
          </h2>
          <p className="mt-3 max-w-xl text-base text-muted">
            Synthesized live with the same just intonation ratios as the Android
            app. No downloads required to audition a drone, taal cycle, or raga.
          </p>
        </div>

        <div
          role="tablist"
          aria-label="Studio instruments"
          className="inline-flex w-fit rounded-pill bg-paper-2 p-1 shadow-[inset_0_0_0_1px_var(--color-rule)]"
        >
          {(
            [
              ["tanpura", "Tanpura"],
              ["tabla", "Tabla cycle"],
              ["harmonium", "Harmonium"],
            ] as Array<[TabId, string]>
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              role="tab"
              aria-selected={tab === id}
              onClick={() => setTab(id)}
              className={`min-h-[40px] rounded-pill px-5 text-sm font-medium transition-colors ${
                tab === id
                  ? "bg-accent text-accent-ink"
                  : "text-muted hover:text-ink"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      <div className="well p-6 sm:p-10">
        {tab === "tanpura" && (
          <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)]">
            <div className="space-y-6">
              <div>
                <label
                  htmlFor="sa-pitch"
                  className="mb-2 block text-sm text-muted"
                >
                  Sa pitch
                </label>
                <div className="grid grid-cols-4 gap-2 sm:grid-cols-6">
                  {PITCH_OPTIONS.map((p, idx) => (
                    <button
                      key={p.label}
                      type="button"
                      onClick={() => setPitchIdx(idx)}
                      className={`min-h-[40px] rounded-lg text-sm font-medium transition-colors ${
                        pitchIdx === idx
                          ? "bg-accent text-accent-ink"
                          : "bg-paper-3 text-ink-2 hover:text-ink"
                      }`}
                    >
                      {p.label}
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <span className="mb-2 block text-sm text-muted">
                  First string tuning
                </span>
                <div className="flex flex-wrap gap-2">
                  {TANPURA_PRESETS.map((pr, idx) => (
                    <button
                      key={pr.id}
                      type="button"
                      onClick={() => setPresetIdx(idx)}
                      className={`min-h-[40px] rounded-pill px-4 text-sm font-medium transition-colors ${
                        presetIdx === idx
                          ? "bg-accent text-accent-ink"
                          : "text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)] hover:bg-paper-3"
                      }`}
                    >
                      {pr.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="grid gap-6 sm:grid-cols-2">
                <div>
                  <div className="mb-2 flex justify-between text-sm">
                    <label htmlFor="jawari" className="text-muted">
                      Jawari shimmer
                    </label>
                    <span className="mono text-ink">
                      {Math.round(jawari * 100)}%
                    </span>
                  </div>
                  <input
                    id="jawari"
                    type="range"
                    min={0.1}
                    max={1}
                    step={0.02}
                    value={jawari}
                    onChange={(e) => setJawari(Number(e.target.value))}
                    className="kiln-range"
                  />
                </div>
                <div>
                  <div className="mb-2 flex justify-between text-sm">
                    <label htmlFor="spacing" className="text-muted">
                      Pluck spacing
                    </label>
                    <span className="mono text-ink">{spacingMs} ms</span>
                  </div>
                  <input
                    id="spacing"
                    type="range"
                    min={700}
                    max={1900}
                    step={50}
                    value={spacingMs}
                    onChange={(e) => setSpacingMs(Number(e.target.value))}
                    className="kiln-range"
                  />
                </div>
              </div>

              <div className="pt-2">
                <button
                  type="button"
                  onClick={toggleDrone}
                  className={`${droneOn ? "btn-ghost" : "btn-ember"} whitespace-nowrap`}
                >
                  {droneOn ? (
                    <>
                      <Square className="h-4 w-4 shrink-0" aria-hidden="true" />
                      Stop
                    </>
                  ) : (
                    <>
                      <Play className="h-4 w-4 shrink-0" aria-hidden="true" />
                      Play
                    </>
                  )}
                </button>
              </div>
            </div>

            <div className="flex flex-col justify-between border-t border-rule pt-8 lg:border-l lg:border-t-0 lg:pl-10 lg:pt-0">
              <div className="flex items-baseline justify-between">
                <div className="figure text-5xl text-ink sm:text-6xl">
                  {pitch.saHz440.toFixed(1)}{" "}
                  <span className="text-2xl text-muted">Hz</span>
                </div>
                <span className="text-sm text-muted">{preset.label}</span>
              </div>

              <div className="mt-8 grid grid-cols-4 gap-4">
                {preset.strings.map((note, idx) => {
                  const active = droneOn && pluckIdx === idx;
                  return (
                    <button
                      key={`${note}-${idx}`}
                      type="button"
                      onClick={() => {
                        const f =
                          pitch.saHz440 *
                          intervalRatio(preset.semitones[idx], 0, scaleMode);
                        yushalaAudio.pluckTanpuraString(f, jawari, 4.0, 0.25);
                        setPluckIdx(idx);
                        window.setTimeout(() => setPluckIdx(null), 500);
                      }}
                      className="flex flex-col items-center gap-4 border-t border-rule pt-5 text-center"
                    >
                      <span
                        className={`block h-28 w-[2px] rounded-full transition-colors ${
                          active ? "bg-accent" : "bg-ink-2/40"
                        }`}
                      />
                      <span className="figure text-2xl text-ink">{note}</span>
                      <span className="text-xs text-muted">
                        String {idx + 1}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {tab === "tabla" && activeTaal && (
          <div className="space-y-8">
            <div className="flex flex-wrap items-center justify-between gap-6">
              <div className="flex flex-wrap gap-2">
                {FEATURED_TAALS.map((t) => (
                  <button
                    key={t.id}
                    type="button"
                    onClick={() => {
                      setTaalId(t.id);
                      setBpm(t.defaultBpm);
                      setBeat(0);
                    }}
                    className={`min-h-[40px] rounded-pill px-4 text-sm font-medium transition-colors ${
                      taalId === t.id
                        ? "bg-accent text-accent-ink"
                        : "text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)] hover:bg-paper-3"
                    }`}
                  >
                    {t.name}
                  </button>
                ))}
              </div>

              <button
                type="button"
                onClick={() => setTaalPlaying((v) => !v)}
                className={taalPlaying ? "btn-ghost" : "btn-ember"}
              >
                {taalPlaying ? (
                  <>
                    <Square className="h-4 w-4" aria-hidden="true" />
                    Stop cycle
                  </>
                ) : (
                  <>
                    <Play className="h-4 w-4" aria-hidden="true" />
                    Play {activeTaal.name}
                  </>
                )}
              </button>
            </div>

            <div className="grid gap-8 border-t border-rule pt-8 md:grid-cols-[280px_minmax(0,1fr)]">
              <div className="space-y-5">
                <div>
                  <div className="figure text-5xl text-ink">
                    {bpm} <span className="text-2xl text-muted">BPM</span>
                  </div>
                  <p className="mt-1 text-sm text-muted">
                    {activeTaal.matras} matras, vibhag{" "}
                    {activeTaal.vibhags.join(" + ")}
                  </p>
                </div>
                <div>
                  <label htmlFor="bpm-range" className="mb-2 block text-sm text-muted">
                    Tempo
                  </label>
                  <input
                    id="bpm-range"
                    type="range"
                    min={44}
                    max={220}
                    step={2}
                    value={bpm}
                    onChange={(e) => setBpm(Number(e.target.value))}
                    className="kiln-range"
                  />
                </div>
              </div>

              <div className="grid grid-cols-4 gap-2 sm:grid-cols-8">
                {activeTaal.bols.map((bol, idx) => {
                  const marker = activeTaal.markers[String(idx)];
                  const isActive = taalPlaying && beat === idx;
                  return (
                    <button
                      key={`${bol}-${idx}`}
                      type="button"
                      onClick={() =>
                        yushalaAudio.playTablaBol(
                          bol,
                          marker === "Sam",
                          pitch.saHz440
                        )
                      }
                      className={`flex min-h-[76px] flex-col items-start justify-between rounded-lg border p-3 text-left transition-colors ${
                        isActive
                          ? "border-accent bg-accent text-accent-ink"
                          : marker === "Sam"
                            ? "border-rule-strong bg-paper-3 text-ink"
                            : "border-rule bg-paper text-ink-2 hover:bg-paper-3"
                      }`}
                    >
                      <span className="mono text-xs opacity-75">
                        {idx + 1}
                        {marker
                          ? ` ${marker === "Sam" ? "Sam" : marker === "Khali" ? "Khali" : `T${marker.slice(-1)}`}`
                          : ""}
                      </span>
                      <span className="text-sm font-medium">{bol}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {tab === "harmonium" && activeRaga && (
          <div className="space-y-8">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex flex-wrap gap-2">
                {FEATURED_RAGAS.map((r) => (
                  <button
                    key={r.id}
                    type="button"
                    onClick={() => setRagaId(r.id)}
                    className={`min-h-[40px] rounded-pill px-4 text-sm font-medium transition-colors ${
                      ragaId === r.id
                        ? "bg-accent text-accent-ink"
                        : "text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)] hover:bg-paper-3"
                    }`}
                  >
                    {r.name}
                  </button>
                ))}
              </div>

              <div className="flex flex-wrap items-center gap-3">
                <button
                  type="button"
                  onClick={() =>
                    setScaleMode((m) =>
                      m === "Natural" ? "Tempered" : "Natural"
                    )
                  }
                  className="btn-ghost min-h-[40px] px-4 text-sm"
                >
                  {scaleMode === "Natural"
                    ? "Just intonation"
                    : "Equal tempered"}
                </button>
                <button
                  type="button"
                  onClick={() => setLockRaga((v) => !v)}
                  className="btn-ghost min-h-[40px] px-4 text-sm"
                >
                  {lockRaga ? "Raga notes only" : "All 12 swaras"}
                </button>
                <button
                  type="button"
                  onClick={() =>
                    yushalaAudio.playSwarmandalSweep(
                      pitch.saHz440,
                      activeRaga.arohaSemitones,
                      scaleMode
                    )
                  }
                  className="btn-ember min-h-[40px] px-4 text-sm"
                >
                  <Sparkles className="h-4 w-4" aria-hidden="true" />
                  Sweep swarmandal
                </button>
              </div>
            </div>

            <div className="grid grid-cols-4 gap-2 sm:grid-cols-6 lg:grid-cols-12">
              {SWARAS.map((sw) => {
                const inRaga = allowedSemitones.has(sw.semi);
                const disabled = lockRaga && !inRaga;
                const active = activeKey === sw.semi;
                return (
                  <button
                    key={sw.semi}
                    type="button"
                    disabled={disabled}
                    onClick={() => playNote(sw.semi)}
                    className={`flex min-h-[120px] flex-col items-center justify-end gap-2 rounded-lg border pb-4 transition-colors ${
                      active
                        ? "border-accent bg-accent text-accent-ink"
                        : disabled
                          ? "cursor-not-allowed border-rule bg-paper opacity-35"
                          : "border-rule-strong bg-paper-3 text-ink hover:bg-paper"
                    }`}
                  >
                    <span className="figure text-xl">{sw.label}</span>
                    <span className="mono text-xs opacity-70">
                      {(
                        pitch.saHz440 *
                        2 *
                        intervalRatio(sw.semi, 0, scaleMode)
                      ).toFixed(0)}
                    </span>
                  </button>
                );
              })}
            </div>

            <p className="text-sm text-muted">
              Aroha: {activeRaga.aroha.join(" ")}. Avaroha:{" "}
              {activeRaga.avaroha.join(" ")} ({activeRaga.thaat} thaat,{" "}
              {activeRaga.timeOfDay.toLowerCase()}).
            </p>
          </div>
        )}
      </div>
    </section>
  );
}
