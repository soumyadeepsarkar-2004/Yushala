"use client";

import { useEffect, useRef, useState } from "react";
import { Mic, MicOff } from "lucide-react";

export function MicNoiseCheck() {
  const [active, setActive] = useState(false);
  const [db, setDb] = useState<number>(-90);
  const [error, setError] = useState<string | null>(null);
  const rafRef = useRef<number | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const ctxRef = useRef<AudioContext | null>(null);

  const stop = () => {
    if (rafRef.current !== null) cancelAnimationFrame(rafRef.current);
    rafRef.current = null;
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    if (ctxRef.current) {
      ctxRef.current.close().catch(() => {});
      ctxRef.current = null;
    }
    setActive(false);
  };

  useEffect(() => () => stop(), []);

  const toggle = async () => {
    if (active) {
      stop();
      return;
    }
    setError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      const ctx = new AudioContext();
      ctxRef.current = ctx;
      const src = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 1024;
      src.connect(analyser);
      const buf = new Float32Array(analyser.fftSize);
      setActive(true);

      const tick = () => {
        analyser.getFloatTimeDomainData(buf);
        let sum = 0;
        for (let i = 0; i < buf.length; i++) sum += buf[i] * buf[i];
        const rms = Math.sqrt(sum / buf.length);
        const level = Math.max(-90, 20 * Math.log10(Math.max(rms, 1e-5)));
        setDb(Math.round(level));
        rafRef.current = requestAnimationFrame(tick);
      };
      tick();
    } catch {
      setError("Microphone access was blocked. Check browser permissions to test room noise.");
    }
  };

  const pct = Math.max(0, Math.min(100, ((db + 80) / 80) * 100));
  const verdict = !active
    ? "Stay silent for five seconds while checking."
    : db <= -50
      ? "Studio quiet. Ideal for recording open plucks."
      : db <= -38
        ? "Usable room. Close windows and turn off ceiling fans for cleaner tails."
        : "Room is too loud. Move away from fans, traffic, or AC vents.";

  return (
    <div className="well p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="font-display text-2xl font-medium text-ink">
            Room noise check
          </h2>
          <p className="mt-1 text-sm text-muted">
            Runs locally in your browser. Nothing is recorded or uploaded.
          </p>
        </div>
        <button type="button" onClick={toggle} className="btn-ghost shrink-0 whitespace-nowrap">
          {active ? (
            <>
              <MicOff className="h-4 w-4" aria-hidden="true" />
              Stop
            </>
          ) : (
            <>
              <Mic className="h-4 w-4" aria-hidden="true" />
              Test mic
            </>
          )}
        </button>
      </div>

      <div className="mt-6">
        <div className="flex items-baseline justify-between">
          <span className="figure text-3xl text-ink">
            {active ? `${db} dBFS` : "-- dBFS"}
          </span>
          <span className="text-xs text-muted">Target floor below -50 dBFS</span>
        </div>
        <div
          className="mt-3 h-2 w-full overflow-hidden rounded-pill bg-paper"
          role="meter"
          aria-valuemin={-80}
          aria-valuemax={0}
          aria-valuenow={active ? db : -80}
          aria-label="Room noise floor in dBFS"
        >
          <div
            className="h-full w-full origin-left bg-ember transition-transform duration-100"
            style={{ transform: `scaleX(${active ? pct / 100 : 0})` }}
          />
        </div>
        <p className="mt-3 text-sm text-ink-2">{verdict}</p>
        {error && <p className="mt-2 text-sm text-ember">{error}</p>}
      </div>
    </div>
  );
}
