/**
 * Browser Web Audio synthesizer matching Yushala's Kotlin DSP ratios
 * (Just Intonation ratios from YushalaAudioEngine.kt + jawari shimmer).
 */

export type ScaleMode = "Natural" | "Tempered";

const JUST_RATIOS = [
  1.0, // Sa
  16.0 / 15.0, // komal Re
  9.0 / 8.0, // shuddh Re
  6.0 / 5.0, // komal Ga
  5.0 / 4.0, // shuddh Ga
  4.0 / 3.0, // shuddh Ma
  45.0 / 32.0, // tivra Ma
  3.0 / 2.0, // Pa
  8.0 / 5.0, // komal Dha
  5.0 / 3.0, // shuddh Dha
  9.0 / 5.0, // komal Ni
  15.0 / 8.0, // shuddh Ni
];

export function intervalRatio(
  semitone: number,
  centsOffset = 0,
  mode: ScaleMode = "Natural"
): number {
  const norm = ((semitone % 12) + 12) % 12;
  const octave = (semitone - norm) / 12;
  const base =
    mode === "Natural" ? JUST_RATIOS[norm] : Math.pow(2, norm / 12);
  return base * Math.pow(2, octave + centsOffset / 1200);
}

class YushalaWebAudio {
  private ctx: AudioContext | null = null;
  private masterGain: GainNode | null = null;
  private droneTimer: number | null = null;
  private droneStep = 0;
  private activeDroneListeners = new Set<(idx: number | null) => void>();

  private ensureContext(): AudioContext | null {
    if (typeof window === "undefined") return null;
    if (!this.ctx) {
      const AC =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext })
          .webkitAudioContext;
      if (!AC) return null;
      this.ctx = new AC();
      this.masterGain = this.ctx.createGain();
      this.masterGain.gain.value = 0.72;
      this.masterGain.connect(this.ctx.destination);
    }
    if (this.ctx.state === "suspended") {
      this.ctx.resume().catch(() => {});
    }
    return this.ctx;
  }

  onDronePluck(cb: (idx: number | null) => void): () => void {
    this.activeDroneListeners.add(cb);
    return () => {
      this.activeDroneListeners.delete(cb);
    };
  }

  private emitPluck(idx: number | null) {
    this.activeDroneListeners.forEach((cb) => cb(idx));
  }

  /** Pluck a single acoustic tanpura string with jawari overtone shimmer. */
  pluckTanpuraString(freqHz: number, jawari = 0.6, durationSec = 4.2, gainLevel = 0.24) {
    const ctx = this.ensureContext();
    if (!ctx || !this.masterGain) return;

    const now = ctx.currentTime;
    const out = ctx.createGain();
    out.gain.setValueAtTime(0.0001, now);
    out.gain.linearRampToValueAtTime(gainLevel, now + 0.035);
    out.gain.exponentialRampToValueAtTime(0.0008, now + durationSec);

    const filter = ctx.createBiquadFilter();
    filter.type = "lowpass";
    filter.frequency.setValueAtTime(900 + jawari * 2400, now);
    filter.frequency.exponentialRampToValueAtTime(320 + jawari * 420, now + durationSec);
    filter.Q.value = 1.6 + jawari * 2.2;

    const harmonics: Array<[number, number, OscillatorType]> = [
      [1, 0.58, "triangle"],
      [2, 0.34, "sawtooth"],
      [3, 0.24 * (0.4 + jawari), "triangle"],
      [4, 0.14 * jawari, "sawtooth"],
    ];

    harmonics.forEach(([mult, amp, type]) => {
      const osc = ctx.createOscillator();
      osc.type = type;
      osc.frequency.setValueAtTime(freqHz * mult, now);
      // Subtle jawari pitch drift on upper partials
      if (mult >= 3) {
        osc.detune.setValueAtTime((Math.random() - 0.5) * 3.5, now);
      }
      const g = ctx.createGain();
      g.gain.value = amp;
      osc.connect(g);
      g.connect(filter);
      osc.start(now);
      osc.stop(now + durationSec + 0.05);
    });

    // Subtle 1.4 Hz jawari shimmer LFO matching Kotlin engine
    const lfo = ctx.createOscillator();
    const lfoGain = ctx.createGain();
    lfo.frequency.value = 1.4;
    lfoGain.gain.value = 260 * jawari;
    lfo.connect(lfoGain);
    lfoGain.connect(filter.frequency);
    lfo.start(now);
    lfo.stop(now + durationSec + 0.05);

    filter.connect(out);
    out.connect(this.masterGain);
  }

  startTanpuraDrone(
    rootHz: number,
    semitones: [number, number, number, number],
    jawari: number,
    mode: ScaleMode = "Natural",
    spacingMs = 1150
  ) {
    this.stopTanpuraDrone();
    this.ensureContext();
    this.droneStep = 0;

    const tick = () => {
      const idx = this.droneStep % 4;
      const freq = rootHz * intervalRatio(semitones[idx], 0, mode);
      const gain = idx === 3 ? 0.28 : 0.2;
      this.pluckTanpuraString(freq, jawari, 4.6, gain);
      this.emitPluck(idx);
      this.droneStep++;
    };

    tick();
    this.droneTimer = window.setInterval(tick, spacingMs);
  }

  stopTanpuraDrone() {
    if (this.droneTimer !== null) {
      window.clearInterval(this.droneTimer);
      this.droneTimer = null;
    }
    this.emitPluck(null);
  }

  /** Play a warm harmonium reed note. */
  playReedNote(freqHz: number, durationSec = 0.85, gainLevel = 0.16) {
    const ctx = this.ensureContext();
    if (!ctx || !this.masterGain) return;
    const now = ctx.currentTime;

    const out = ctx.createGain();
    out.gain.setValueAtTime(0.0001, now);
    out.gain.linearRampToValueAtTime(gainLevel, now + 0.03);
    out.gain.setValueAtTime(gainLevel * 0.86, now + durationSec * 0.65);
    out.gain.exponentialRampToValueAtTime(0.0008, now + durationSec);

    const lp = ctx.createBiquadFilter();
    lp.type = "lowpass";
    lp.frequency.setValueAtTime(1450, now);
    lp.Q.value = 0.9;

    [-4, 4].forEach((det) => {
      const osc = ctx.createOscillator();
      osc.type = "sawtooth";
      osc.frequency.setValueAtTime(freqHz, now);
      osc.detune.value = det;
      const g = ctx.createGain();
      g.gain.value = 0.4;
      osc.connect(g);
      g.connect(lp);
      osc.start(now);
      osc.stop(now + durationSec + 0.05);
    });

    lp.connect(out);
    out.connect(this.masterGain);
  }

  /** Audition an entire raga's aroha sequence using real Just Intonation. */
  playRagaAroha(
    rootHz: number,
    semitones: number[],
    mode: ScaleMode = "Natural",
    onNote?: (index: number | null) => void
  ) {
    this.ensureContext();
    const stepMs = 360;
    let prev = -1;
    let oct = 0;
    const freqs = semitones.map((s) => {
      if (prev >= 0 && s <= prev) oct += 12;
      prev = s;
      return rootHz * 2 * intervalRatio(s + oct, 0, mode);
    });

    freqs.forEach((f, idx) => {
      window.setTimeout(() => {
        this.playReedNote(f, 0.55, 0.14);
        onNote?.(idx);
      }, idx * stepMs);
    });

    window.setTimeout(() => onNote?.(null), freqs.length * stepMs + 300);
  }

  /** Play a synthesized Swarmandal cascade across a raga's notes. */
  playSwarmandalSweep(rootHz: number, semitones: number[], mode: ScaleMode = "Natural") {
    this.ensureContext();
    let prev = -1;
    let oct = 0;
    const notes = semitones.map((s) => {
      if (prev >= 0 && s <= prev) oct += 12;
      prev = s;
      return rootHz * 2 * intervalRatio(s + oct, 0, mode);
    });
    notes.forEach((f, i) => {
      window.setTimeout(() => {
        this.pluckTanpuraString(f, 0.72, 1.9, 0.12);
      }, i * 75);
    });
  }

  /** Synthesize an authentic Tabla stroke (Dayan + Bayan). */
  playTablaBol(bol: string, isSam = false, rootHz = 138.5913) {
    const ctx = this.ensureContext();
    if (!ctx || !this.masterGain) return;
    const b = bol.toLowerCase();
    if (b === "—" || b === "rest") return;
    const now = ctx.currentTime;
    const accent = isSam ? 1.3 : 1.0;

    // Bass Bayan (Dagga) for Dha, Dhin, Dhi, Ge, Ghe, Dum, Ga
    if (["dha", "dhin", "dhi", "ge", "ghe", "dum", "ga"].includes(b)) {
      const osc = ctx.createOscillator();
      const g = ctx.createGain();
      osc.type = "sine";
      osc.frequency.setValueAtTime(118, now);
      osc.frequency.exponentialRampToValueAtTime(72, now + 0.14);
      osc.frequency.exponentialRampToValueAtTime(64, now + 0.34);
      g.gain.setValueAtTime(0.001, now);
      g.gain.linearRampToValueAtTime(0.32 * accent, now + 0.01);
      g.gain.exponentialRampToValueAtTime(0.0008, now + 0.36);
      osc.connect(g);
      g.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + 0.38);
    }

    // Treble Dayan tuned to Sa for open resonant bols
    if (["dha", "dhin", "dhi", "tin", "ti", "ta", "na", "tun", "di", "da", "thun"].includes(b)) {
      const dayanHz = rootHz * 2;
      const open = ["dha", "dhin", "tin", "tun", "na", "ta"].includes(b);
      const decay = open ? 0.34 : 0.11;
      const osc = ctx.createOscillator();
      osc.type = "triangle";
      osc.frequency.setValueAtTime(dayanHz * 1.02, now);
      osc.frequency.exponentialRampToValueAtTime(dayanHz, now + 0.03);
      const g = ctx.createGain();
      g.gain.setValueAtTime(0.001, now);
      g.gain.linearRampToValueAtTime(0.22 * accent, now + 0.004);
      g.gain.exponentialRampToValueAtTime(0.0008, now + decay);
      osc.connect(g);
      g.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + decay + 0.03);
    }

    // Crisp rim/palm transient for Te, Re, Kat, Ke, Ti
    if (["te", "re", "kat", "ke", "ti", "ta", "dir", "trk", "kda"].includes(b)) {
      const bufSize = Math.floor(ctx.sampleRate * 0.045);
      const buf = ctx.createBuffer(1, bufSize, ctx.sampleRate);
      const data = buf.getChannelData(0);
      for (let i = 0; i < bufSize; i++) {
        data[i] = (Math.random() * 2 - 1) * Math.exp(-i / (bufSize * 0.28));
      }
      const noise = ctx.createBufferSource();
      noise.buffer = buf;
      const hp = ctx.createBiquadFilter();
      hp.type = "bandpass";
      hp.frequency.value = b === "kat" || b === "ke" ? 650 : 1850;
      hp.Q.value = 1.8;
      const g = ctx.createGain();
      g.gain.value = 0.22 * accent;
      noise.connect(hp);
      hp.connect(g);
      g.connect(this.masterGain);
      noise.start(now);
    }
  }
}

export const yushalaAudio = new YushalaWebAudio();
