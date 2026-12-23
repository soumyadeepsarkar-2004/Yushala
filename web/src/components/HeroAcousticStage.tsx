"use client";

import { useEffect, useRef, useState } from "react";
import { Volume2, VolumeX } from "lucide-react";
import { yushalaAudio } from "@/lib/audio";
import { TANPURA_PRESETS } from "@/lib/catalog";

/**
 * Hero signature visual: cursor-reactive Hairline-style acoustic canvas
 * paired with an overlapping smoked readout well (inspired by Kiln + Hairline).
 */
export function HeroAcousticStage() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const pointerRef = useRef<{ x: number; y: number; active: boolean }>({
    x: 0.5,
    y: 0.5,
    active: false,
  });
  const pluckAmpRef = useRef<number[]>([0.22, 0.14, 0.14, 0.28]);
  const [playing, setPlaying] = useState(false);
  const [activeString, setActiveString] = useState<number | null>(null);

  useEffect(() => {
    const off = yushalaAudio.onDronePluck((idx) => {
      setActiveString(idx);
      if (idx !== null) {
        pluckAmpRef.current[idx] = 1.0;
      }
    });
    return () => {
      off();
      yushalaAudio.stopTanpuraDrone();
    };
  }, []);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const reduce = window.matchMedia(
      "(prefers-reduced-motion: reduce)"
    ).matches;
    let visible = true;
    let raf = 0;
    let start = performance.now();

    const resize = () => {
      const rect = canvas.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.max(1, Math.floor(rect.width * dpr));
      canvas.height = Math.max(1, Math.floor(rect.height * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    resize();
    window.addEventListener("resize", resize);

    const obs = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
    });
    obs.observe(canvas);

    const draw = (now: number) => {
      const rect = canvas.getBoundingClientRect();
      const w = rect.width;
      const h = rect.height;
      const t = (now - start) / 1000;

      ctx.clearRect(0, 0, w, h);

      // Hairline acoustic grid (subtle horizontal resonance lines)
      ctx.strokeStyle = "rgba(244, 238, 226, 0.055)";
      ctx.lineWidth = 1;
      for (let g = 1; g < 8; g++) {
        const y = (h / 8) * g;
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(w, y);
        ctx.stroke();
      }

      // 4 vertical Tanpura strings anchored right of the readout card
      const stringXs = (w < 500 ? [0.74, 0.82, 0.89, 0.95] : [0.62, 0.72, 0.82, 0.92]).map((r) => r * w);
      const stringFreqs = [3.1, 4.2, 4.25, 2.05];
      const stringColors = [
        "rgba(244, 238, 226, 0.42)",
        "rgba(244, 238, 226, 0.65)",
        "rgba(244, 238, 226, 0.65)",
        "rgba(235, 134, 48, 0.88)",
      ];

      stringXs.forEach((baseX, idx) => {
        if (!reduce) {
          pluckAmpRef.current[idx] *= 0.985;
          if (playing) {
            pluckAmpRef.current[idx] = Math.max(
              pluckAmpRef.current[idx],
              0.18
            );
          } else {
            pluckAmpRef.current[idx] = Math.max(
              pluckAmpRef.current[idx],
              0.08
            );
          }
        }

        // Cursor proximity pluck influence (Hairline-style response)
        const ptrX = pointerRef.current.x * w;
        const ptrY = pointerRef.current.y * h;
        const dist = pointerRef.current.active ? Math.abs(ptrX - baseX) : 999;
        const hoverPull = dist < 44 ? (1 - dist / 44) * 14 : 0;

        ctx.beginPath();
        ctx.strokeStyle =
          activeString === idx ? "#eb8630" : stringColors[idx];
        ctx.lineWidth = idx === 3 ? 1.8 : 1.15;

        const steps = 64;
        for (let i = 0; i <= steps; i++) {
          const u = i / steps;
          const y = u * h;
          const envelope = Math.sin(Math.PI * u);
          const wave = reduce
            ? Math.sin(u * Math.PI * 2) * 3
            : Math.sin(u * Math.PI * stringFreqs[idx] + t * (9 + idx * 1.4)) *
              (pluckAmpRef.current[idx] * 16 + hoverPull * 0.4) *
              envelope;
          const pullAtY =
            hoverPull > 0
              ? Math.exp(-Math.pow((y - ptrY) / 90, 2)) *
                (ptrX - baseX) *
                0.32
              : 0;
          const x = baseX + wave + pullAtY;
          if (i === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.stroke();

        // Bridge peg tick at bottom
        ctx.fillStyle =
          activeString === idx ? "#eb8630" : "rgba(244, 238, 226, 0.36)";
        ctx.beginPath();
        ctx.arc(baseX, h - 22, 3, 0, Math.PI * 2);
        ctx.fill();
      });

      // Harmonic envelope curve sweeping softly behind the strings
      ctx.beginPath();
      const grad = ctx.createLinearGradient(w * 0.44, h, w * 0.96, h * 0.1);
      grad.addColorStop(0, "rgba(122, 34, 18, 0.1)");
      grad.addColorStop(0.5, "rgba(235, 134, 48, 0.55)");
      grad.addColorStop(1, "rgba(255, 226, 173, 0.72)");
      ctx.strokeStyle = grad;
      ctx.lineWidth = 1.4;
      for (let i = 0; i <= 80; i++) {
        const u = i / 80;
        const x = w * 0.42 + u * w * 0.56;
        const y =
          h * 0.62 -
          Math.sin(u * Math.PI * 1.15) * h * 0.28 +
          (reduce ? 0 : Math.sin(u * 10 - t * 2.2) * (playing ? 10 : 4));
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.stroke();

      if (!reduce && visible) {
        raf = window.requestAnimationFrame(draw);
      }
    };

    if (reduce) {
      draw(performance.now());
    } else {
      raf = window.requestAnimationFrame(draw);
    }

    return () => {
      window.cancelAnimationFrame(raf);
      window.removeEventListener("resize", resize);
      obs.disconnect();
    };
  }, [playing, activeString]);

  const toggleDrone = () => {
    if (playing) {
      yushalaAudio.stopTanpuraDrone();
      setPlaying(false);
    } else {
      const preset = TANPURA_PRESETS[0];
      yushalaAudio.startTanpuraDrone(138.5913, preset.semitones, 0.62, "Natural");
      setPlaying(true);
    }
  };

  return (
    <div
      className="relative min-h-[430px] w-full overflow-hidden rounded-card bg-paper-2 sm:min-h-[470px]"
      style={{ boxShadow: "var(--shadow-card)" }}
      onPointerMove={(e) => {
        const r = e.currentTarget.getBoundingClientRect();
        pointerRef.current = {
          x: (e.clientX - r.left) / r.width,
          y: (e.clientY - r.top) / r.height,
          active: true,
        };
      }}
      onPointerLeave={() => {
        pointerRef.current.active = false;
      }}
    >
      <canvas
        ref={canvasRef}
        aria-label="Interactive tanpura harmonic strings"
        className="absolute inset-0 h-full w-full"
      />

      {/* Overlapping smoked telemetry well (Kiln signature pattern) */}
      <div className="relative z-10 flex h-full min-h-[430px] flex-col justify-between p-6 sm:min-h-[470px] sm:p-7">
        <div
          className="max-w-[292px] rounded-well border border-rule bg-paper p-5"
          style={{ boxShadow: "var(--shadow-readout)" }}
        >
          <div className="flex items-center justify-between gap-4 text-xs text-muted">
            <span className="whitespace-nowrap">Tanpura drone</span>
            <span className="whitespace-nowrap">Just intonation</span>
          </div>

          <div className="figure mt-3 text-[44px] leading-none text-ink">
            138.6 <span className="text-[22px] text-ink-2">Hz</span>
          </div>

          <div className="mono mt-2 flex items-center gap-4 text-xs text-muted">
            <span>C#3 Sa</span>
            <span>Pa Sa Sa Sa</span>
          </div>

          {/* Real harmonic energy curve */}
          <svg
            viewBox="0 0 220 68"
            fill="none"
            aria-label="Harmonic resonance curve"
            className="mt-5 h-[68px] w-full"
          >
            <defs>
              <linearGradient id="jawariRamp" x1="0" y1="64" x2="220" y2="8" gradientUnits="userSpaceOnUse">
                <stop offset="0%" stopColor="var(--heat-2)" />
                <stop offset="55%" stopColor="var(--heat-3)" />
                <stop offset="100%" stopColor="var(--heat-5)" />
              </linearGradient>
            </defs>
            <line x1="0" y1="62" x2="220" y2="62" stroke="var(--color-rule)" />
            <path
              d="M4 60 Q 62 52 108 32 T 192 14 L 216 12"
              stroke="url(#jawariRamp)"
              strokeWidth="2"
              strokeLinecap="round"
            />
            <circle cx="192" cy="14" r="4" fill="var(--color-accent)" />
          </svg>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-4 pt-6">
          <div className="rounded-well border border-rule bg-paper/90 px-4 py-3 text-sm">
            <span className="block font-medium text-ink">
              {playing
                ? activeString !== null
                  ? `String ${activeString + 1} (${TANPURA_PRESETS[0].strings[activeString]}) ringing`
                  : "Drone active"
                : "Move across the strings"}
            </span>
            <span className="text-xs text-muted">
              {playing
                ? "Real-time Web Audio synthesis"
                : "Or start the acoustic C#3 drone"}
            </span>
          </div>

          <button
            type="button"
            onClick={toggleDrone}
            className={`${playing ? "btn-ember" : "btn-ghost bg-paper"} whitespace-nowrap`}
          >
            {playing ? (
              <>
                <VolumeX className="h-4 w-4 shrink-0" aria-hidden="true" />
                Stop drone
              </>
            ) : (
              <>
                <Volume2 className="h-4 w-4 shrink-0" aria-hidden="true" />
                Play drone
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
