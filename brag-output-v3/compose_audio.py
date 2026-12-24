"""
Yushala One-of-One Launch Film — Master Acoustic Audio Composer (48 kHz Stereo)
Uses Yushala's OWN REAL MIT/ISC/CC0 recorded instruments:
  - CC0 Swar Sangam Tanpura C#3 + Swarmandal harp strums (luckylittleraven)
  - MIT Tabla round-robin bols & Manjeera (oormicreations/naad)
  - ISC/MIT real Indian Harmonium anchor reeds (midi-harmonium / harmonium-companion)
Plus stereo concert-hall convolution reverb, cinematic sub-bass drops, exact silence vacuums,
and exports frame-accurate 30 FPS audio reactivity (RMS, Bass, Mid, High, Beat markers)
to audio_env.json so every pixel in the film dances to the TRUE waveform.
"""
import json
import math
import subprocess
import wave
from pathlib import Path
import numpy as np
from scipy.signal import fftconvolve, butter, sosfilt

SR = 48000
DURATION = 21.0
FPS = 30
N_SAMPLES = int(SR * DURATION)
N_FRAMES = int(DURATION * FPS)

SAMPLES_DIR = Path(r"C:\projects\Yushala\app\src\main\assets\samples")
CC0_DIR = Path(r"C:\Users\shann\.gemini\antigravity\brain\a994b8de-6ba6-4d2d-b227-75ad95dece91\scratch\tanpura-swarmandal-cc0-v1")
OUT_DIR = Path(r"C:\projects\Yushala\brag-output-v3\work")
FFMPEG = r"C:\Users\shann\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.1-full_build\bin\ffmpeg.exe"

OUT_DIR.mkdir(parents=True, exist_ok=True)


def load_audio(path: Path, target_sr: int = SR) -> np.ndarray:
    """Decode any WAV/OGG cleanly to mono float32 at 48 kHz via FFmpeg."""
    raw = subprocess.check_output(
        [FFMPEG, "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(target_sr), "-f", "f32le", "-"]
    )
    arr = np.frombuffer(raw, dtype=np.float32).copy()
    # Gentle DC remove
    arr -= np.mean(arr)
    peak = np.max(np.abs(arr)) + 1e-8
    return arr / peak


def pitch_shift_linear(x: np.ndarray, ratio: float) -> np.ndarray:
    """Resample x by pitch ratio (>1 higher pitch, <1 lower pitch)."""
    n_out = max(1, int(len(x) / ratio))
    idx = np.linspace(0, len(x) - 1, n_out)
    return np.interp(idx, np.arange(len(x)), x).astype(np.float32)


def add_stereo(mix: np.ndarray, sig: np.ndarray, start_s: float, gain: float = 1.0, pan: float = 0.0):
    i0 = int(round(start_s * SR))
    if i0 >= N_SAMPLES or len(sig) == 0:
        return
    if i0 < 0:
        sig = sig[-i0:]
        i0 = 0
    n = min(len(sig), N_SAMPLES - i0)
    ang = (np.clip(pan, -1.0, 1.0) + 1.0) * 0.25 * math.pi
    gl = math.cos(ang) * gain
    gr = math.sin(ang) * gain
    mix[i0 : i0 + n, 0] += sig[:n] * gl
    mix[i0 : i0 + n, 1] += sig[:n] * gr


def fade_edges(x: np.ndarray, fi_s: float = 0.004, fo_s: float = 0.04) -> np.ndarray:
    y = x.copy()
    fi = min(int(fi_s * SR), len(y))
    fo = min(int(fo_s * SR), len(y))
    if fi > 1:
        y[:fi] *= np.linspace(0.0, 1.0, fi)
    if fo > 1:
        y[-fo:] *= np.linspace(1.0, 0.0, fo)
    return y


def synth_sub_drop(dur: float = 0.85, f_start: float = 96.0, f_end: float = 34.0) -> np.ndarray:
    t = np.arange(int(dur * SR)) / SR
    freqs = f_end + (f_start - f_end) * np.exp(-t * 9.0)
    phase = 2.0 * np.pi * np.cumsum(freqs) / SR
    env = (1.0 - np.exp(-t * 140.0)) * np.exp(-t * 3.8)
    s = np.sin(phase) + 0.18 * np.sin(phase * 2.0)
    return (s * env).astype(np.float32)


def synth_riser(dur: float = 0.65) -> np.ndarray:
    t = np.arange(int(dur * SR)) / SR
    rng = np.random.default_rng(7)
    n = rng.standard_normal(len(t)).astype(np.float32)
    sos = butter(2, [400, 4500], btype="bandpass", fs=SR, output="sos")
    n = sosfilt(sos, n)
    env = (t / dur) ** 2.4
    s = n * 0.25 * env + np.sin(2 * np.pi * np.cumsum(220 + 660 * (t / dur) ** 2) / SR) * 0.12 * env
    return fade_edges(s.astype(np.float32), 0.02, 0.01)


def make_hall_ir(dur: float = 1.65) -> np.ndarray:
    rng = np.random.default_rng(42)
    n = int(dur * SR)
    t = np.arange(n) / SR
    predelay = int(0.018 * SR)
    ir = np.zeros((n, 2), dtype=np.float32)
    decay = np.exp(-t * 3.6)
    noise_l = rng.standard_normal(n).astype(np.float32) * decay
    noise_r = rng.standard_normal(n).astype(np.float32) * decay
    sos = butter(2, 3400, btype="lowpass", fs=SR, output="sos")
    ir[predelay:, 0] = sosfilt(sos, noise_l[: n - predelay])
    ir[predelay:, 1] = sosfilt(sos, noise_r[: n - predelay])
    ir /= (np.max(np.abs(ir)) + 1e-8)
    return ir


def main():
    print("Loading Yushala's real acoustic MIT/ISC/CC0 samples...")
    tanp_cs = load_audio(CC0_DIR / "tanpura_csharp.ogg")
    tanp_g = load_audio(SAMPLES_DIR / "tanpura_g.wav")
    tanp_cs_bed = pitch_shift_linear(tanp_g, 138.5913 / 130.8128)  # shift C3 -> exact C#3!
    swarm_1 = load_audio(CC0_DIR / "swarmandal_strum_1.ogg")
    swarm_2 = load_audio(CC0_DIR / "swarmandal_strum_2.ogg")

    dha = [load_audio(SAMPLES_DIR / f"dha_{i}.wav") for i in (1, 2, 3)]
    dhin = [load_audio(SAMPLES_DIR / f"dhin_{i}.wav") for i in (1, 2, 3)]
    tin = [load_audio(SAMPLES_DIR / f"tin_{i}.wav") for i in (1, 2)]
    ta = [load_audio(SAMPLES_DIR / f"ta_{i}.wav") for i in (1, 2, 3)]
    ge = [load_audio(SAMPLES_DIR / f"ge_{i}.wav") for i in (1, 2)]
    manj = [load_audio(SAMPLES_DIR / f"manjeera_{i}.wav") for i in (1, 2)]

    harm_c3 = load_audio(SAMPLES_DIR / "harm_c3.wav")
    harm_f3 = load_audio(SAMPLES_DIR / "harm_f3.wav")
    harm_b3 = load_audio(SAMPLES_DIR / "harm_b3.wav")
    harm_d4 = load_audio(SAMPLES_DIR / "harm_d4.wav")

    # Tune Dayan samples (C4 ~ 262.5 Hz) slightly up to C#4 (277.18 Hz) for harmonic unity with C#3 Tanpura!
    dayan_ratio = 277.18 / 262.5
    dha = [pitch_shift_linear(x, dayan_ratio) for x in dha]
    dhin = [pitch_shift_linear(x, dayan_ratio) for x in dhin]
    tin = [pitch_shift_linear(x, dayan_ratio) for x in tin]
    ta = [pitch_shift_linear(x, dayan_ratio) for x in ta]

    # Warm acoustic filters (remove harsh mid-high buzz from pitch-shifted reeds & drones!)
    sos_lp_tanp = butter(2, 2100, btype="lowpass", fs=SR, output="sos")
    sos_lp_harm = butter(2, 1500, btype="lowpass", fs=SR, output="sos")
    sos_hp_harm = butter(2, 120, btype="highpass", fs=SR, output="sos")
    sos_hp_swarm = butter(2, 260, btype="highpass", fs=SR, output="sos")

    tanp_cs = sosfilt(sos_lp_tanp, tanp_cs).astype(np.float32)
    tanp_cs_bed = sosfilt(sos_lp_tanp, tanp_cs_bed).astype(np.float32)
    swarm_1 = sosfilt(sos_hp_swarm, swarm_1).astype(np.float32)
    swarm_2 = sosfilt(sos_hp_swarm, swarm_2).astype(np.float32)

    # Tune Harmonium Yaman chord — velvet wood warmth, zero piercing buzz!
    h_sa = sosfilt(sos_lp_harm, sosfilt(sos_hp_harm, fade_edges(pitch_shift_linear(harm_c3, 138.59 / 130.81), 0.16, 0.70))).astype(np.float32)
    h_ga = sosfilt(sos_lp_harm, sosfilt(sos_hp_harm, fade_edges(pitch_shift_linear(harm_f3, 173.24 / 174.61), 0.18, 0.72))).astype(np.float32)
    h_pa = sosfilt(sos_lp_harm, sosfilt(sos_hp_harm, fade_edges(pitch_shift_linear(harm_f3, 207.89 / 174.61), 0.20, 0.75))).astype(np.float32)
    h_ni = sosfilt(sos_lp_harm, sosfilt(sos_hp_harm, fade_edges(pitch_shift_linear(harm_b3, 259.86 / 246.94), 0.22, 0.75))).astype(np.float32)
    h_sa_hi = sosfilt(sos_lp_harm, sosfilt(sos_hp_harm, fade_edges(pitch_shift_linear(harm_d4, 277.18 / 293.66), 0.18, 0.80))).astype(np.float32)

    mix_dry = np.zeros((N_SAMPLES, 2), dtype=np.float32)
    mix_send = np.zeros((N_SAMPLES, 2), dtype=np.float32)  # Reverb send bus

    beat_events = []

    def hit(sig, t, gain, pan=0.0, rev=0.22, label=None, kind="hit", matra=None):
        add_stereo(mix_dry, sig, t, gain, pan)
        if rev > 0:
            add_stereo(mix_send, sig, t, gain * rev, pan)
        if label:
            beat_events.append({"t": round(t, 4), "label": label, "kind": kind, "matra": matra})

    # === ACT I: 0.00s - 2.20s — THE PATTERN INTERRUPT ("STOP PAYING FOR SA.") ===
    # Frame 0: Intimate warm CC0 Tanpura C#3 pluck rips cleanly out of pure silence!
    hit(fade_edges(tanp_cs[: int(1.6 * SR)], 0.008, 0.55), 0.04, 0.42, pan=0.0, rev=0.38, label="Sa", kind="pluck")
    # Tension sub pulse rising right before the receipt rip
    hit(synth_riser(0.55), 0.56, 0.24, pan=0.0, rev=0.20)
    # 1.12s: Brutal ₹499/mo tear — punchy dhin + sub-bass drop + shimmer cymbal!
    hit(synth_sub_drop(0.75, 110, 36), 1.12, 0.85, pan=0.0, rev=0.08, label="DROP", kind="drop")
    hit(dhin[0], 1.12, 0.92, pan=0.0, rev=0.22)
    hit(manj[0], 1.12, 0.26, pan=0.35, rev=0.36)
    # Subtle warm C#3 acoustic tanpura bed (sits behind, never buzzes over Tabla!)
    hit(fade_edges(tanp_cs_bed[: int(1.1 * SR)], 0.08, 0.25), 1.15, 0.08, pan=-0.18, rev=0.30)

    # === 2.20s - 2.42s: PSYCHOLOGICAL SILENCE VACUUM (0.22s!) ===
    vac_a, vac_b = int(2.20 * SR), int(2.42 * SR)
    mix_dry[vac_a:vac_b] *= 0.015
    mix_send[vac_a:vac_b] *= 0.015

    # === ACT II: 2.42s - 5.20s — REAL WOOD. REAL SKIN. ZERO PAYWALL. ===
    hit(synth_sub_drop(0.60, 92, 35), 2.42, 0.70, pan=0.0, rev=0.08, label="REVEAL", kind="drop")
    hit(dha[0], 2.42, 0.95, pan=-0.05, rev=0.22)
    hit(manj[1], 2.42, 0.24, pan=-0.3, rev=0.34)
    hit(fade_edges(swarm_1[: int(2.4 * SR)], 0.02, 0.55), 2.55, 0.24, pan=0.22, rev=0.45)
    tanp_long = np.tile(tanp_cs_bed, 2)[: int(8.6 * SR)]
    hit(fade_edges(tanp_long, 0.25, 0.6), 2.50, 0.07, pan=0.0, rev=0.28)
    hit(ge[0], 3.80, 0.68, pan=-0.22, rev=0.20)
    hit(tin[0], 4.25, 0.55, pan=0.24, rev=0.26)
    hit(ta[0], 4.70, 0.58, pan=0.18, rev=0.20)
    hit(synth_riser(0.45), 4.75, 0.22, pan=0.0, rev=0.18)

    # === ACT III: 5.20s - 11.42s — THE 16-BEAT REAL TEENTAAL CASCADE! ===
    # Exact 16-matra Teentaal grid: Dha Dhin Dhin Dha | Dha Dhin Dhin Dha | Dha Tin Tin Ta | Ta Dhin Dhin Dha
    bol_names = ["DHA", "DHIN", "DHIN", "DHA", "DHA", "DHIN", "DHIN", "DHA", "DHA", "TIN", "TIN", "TA", "TA", "DHIN", "DHIN", "DHA"]
    bol_pools = {
        "DHA": dha,
        "DHIN": dhin,
        "TIN": tin,
        "TA": ta,
    }
    # Beat duration tightens slightly during beats 13-16 (authentic Drut build!)
    beat_times = []
    cur = 5.20
    for m in range(16):
        beat_times.append(cur)
        if m < 8:
            cur += 0.40   # 150 BPM crisp Madhya-Drut
        elif m < 12:
            cur += 0.38   # slight forward lean on Khali!
        else:
            cur += 0.35   # accelerating Drut rush into SAM!

    for m, bt in enumerate(beat_times):
        bname = bol_names[m]
        pool = bol_pools[bname]
        sig = pool[m % len(pool)]
        is_khali = m == 8
        is_taali = m in (0, 4, 12)
        if is_khali:
            # Strip low-end on Khali beats 9-12: light treble crisp snap!
            sos_hp = butter(2, 240, btype="highpass", fs=SR, output="sos")
            sig_use = sosfilt(sos_hp, sig).astype(np.float32)
            gain = 0.72
            kind = "khali"
        elif m == 0:
            gain = 0.90
            sig_use = sig
            hit(synth_sub_drop(0.45, 88, 36), bt, 0.50, rev=0.06)
            kind = "sam1"
        elif is_taali:
            gain = 0.84
            sig_use = sig
            hit(manj[m % 2], bt, 0.24, pan=0.32 if m % 8 == 0 else -0.32, rev=0.34)
            kind = "taali"
        else:
            gain = 0.68 if m < 12 else 0.76 + (m - 12) * 0.04
            sig_use = sig
            kind = "bol"
        pan = -0.18 if m % 2 == 0 else 0.18
        hit(sig_use, bt, gain, pan=pan, rev=0.24 if m < 8 else 0.32, label=bname, kind=kind, matra=m + 1)
        # Double-time metallic accent fill during beats 13-16!
        if m >= 12:
            sub_t = bt + 0.175
            hit(ta[(m + 1) % len(ta)], sub_t, 0.34, pan=-pan, rev=0.20)
            hit(manj[m % 2], sub_t, 0.14, pan=pan, rev=0.32)

    # Khali velvet Harmonium Raga Yaman bloom (8.40s - 11.35s) — clean & breathable!
    khali_t = beat_times[8]
    hit(h_sa[: int(2.85 * SR)], khali_t, 0.095, pan=-0.30, rev=0.40)
    hit(h_ga[: int(2.55 * SR)], khali_t + 0.25, 0.085, pan=0.25, rev=0.42)
    hit(h_pa[: int(2.35 * SR)], khali_t + 0.55, 0.080, pan=-0.15, rev=0.42)
    hit(h_ni[: int(2.05 * SR)], khali_t + 0.88, 0.070, pan=0.32, rev=0.44)

    # === 11.20s - 11.60s: BREATH / SWARMANDAL UPWARD RUSH TO SAM DROP ===
    sam_t = 11.60
    vac2_a, vac2_b = int(11.35 * SR), int(11.60 * SR)
    mix_dry[vac2_a:vac2_b] *= 0.02
    mix_send[vac2_a:vac2_b] *= 0.02
    hit(fade_edges(swarm_2[: int(1.4 * SR)], 0.02, 0.45), 11.00, 0.28, pan=-0.22, rev=0.46)

    # === ACT IV: 11.60s - 16.40s — MASSIVE SAM (X) DROP & TWO-DEVICE FLAGSHIP ===
    hit(synth_sub_drop(1.10, 118, 32), sam_t, 0.96, pan=0.0, rev=0.10, label="SAM", kind="sam_drop", matra=1)
    hit(dha[0], sam_t, 1.0, pan=0.0, rev=0.28)
    hit(manj[0], sam_t, 0.34, pan=0.38, rev=0.44)
    hit(manj[1], sam_t + 0.02, 0.24, pan=-0.38, rev=0.44)

    # Subtle velvet bed underneath Act IV so Tabla groove hits clean!
    hit(fade_edges(tanp_cs_bed[: int(5.0 * SR)], 0.08, 1.1), sam_t, 0.09, pan=-0.12, rev=0.35)
    hit(fade_edges(h_sa[: int(4.6 * SR)], 0.12, 1.2), sam_t + 0.08, 0.075, pan=-0.25, rev=0.42)
    hit(fade_edges(h_pa[: int(4.3 * SR)], 0.16, 1.2), sam_t + 0.22, 0.065, pan=0.25, rev=0.42)
    hit(fade_edges(h_sa_hi[: int(4.0 * SR)], 0.22, 1.2), sam_t + 0.36, 0.055, pan=0.0, rev=0.44)

    for k, gt in enumerate([12.40, 13.20, 14.00, 14.80, 15.60]):
        hit(dhin[k % 3], gt, 0.78, pan=-0.15 if k % 2 == 0 else 0.15, rev=0.24, label="PULSE", kind="pulse")
        hit(manj[k % 2], gt, 0.18, pan=0.28, rev=0.32)

    # === ACT V: 16.40s - 21.00s — THE CHORDAL BREATH & INFINITE LOOP OUTRO ===
    hit(fade_edges(swarm_1[: int(2.8 * SR)], 0.02, 0.8), 16.40, 0.26, pan=0.0, rev=0.48, label="OUTRO", kind="outro")
    hit(fade_edges(tanp_cs[: int(3.0 * SR)], 0.02, 1.1), 16.55, 0.28, pan=0.0, rev=0.44)
    hit(fade_edges(h_sa[: int(3.6 * SR)], 0.18, 1.4), 16.45, 0.075, pan=-0.22, rev=0.48)
    hit(fade_edges(h_pa[: int(3.4 * SR)], 0.24, 1.4), 16.60, 0.060, pan=0.22, rev=0.48)
    hit(fade_edges(tanp_cs[: int(1.30 * SR)], 0.02, 0.60), 19.65, 0.24, pan=0.0, rev=0.40)

    # === CONVOLUTION REVERB + CLEAN DYNAMIC MASTER ===
    print("Applying stereo concert-hall convolution reverb...")
    ir = make_hall_ir(1.50)
    wet_l = fftconvolve(mix_send[:, 0], ir[:, 0], mode="full")[:N_SAMPLES]
    wet_r = fftconvolve(mix_send[:, 1], ir[:, 1], mode="full")[:N_SAMPLES]
    master = mix_dry + np.stack([wet_l, wet_r], axis=1) * 0.42

    tail_fade = int(0.22 * SR)
    master[-tail_fade:] *= np.linspace(1.0, 0.0, tail_fade)[:, None]
    # Gentle headroom (no squashing!) so dynamics breathe cleanly
    peak = np.max(np.abs(master)) + 1e-8
    master = master * (0.90 / peak)

    raw_wav = OUT_DIR / "master_raw.wav"
    norm_wav = OUT_DIR / "master.wav"
    pcm16 = np.clip(master * 32767.0, -32767, 32767).astype(np.int16)
    with wave.open(str(raw_wav), "wb") as wf:
        wf.setnchannels(2)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm16.tobytes())

    # Broadcast loudness normalize (-14 LUFS for Instagram Reels / YouTube Shorts)
    subprocess.run(
        [FFMPEG, "-y", "-v", "error", "-i", str(raw_wav),
         "-af", "loudnorm=I=-14:TP=-1.0:LRA=11",
         "-ar", str(SR), "-ac", "2", str(norm_wav)],
        check=True,
    )
    raw_wav.unlink(missing_ok=True)

    # Extract true frame-accurate audio reactivity (630 frames @ 30 FPS)
    mono = np.mean(master, axis=1)
    hop = SR // FPS
    rms_list, bass_list, mid_list, high_list, wave_bars = [], [], [], [], []
    sos_bass = butter(2, 160, btype="lowpass", fs=SR, output="sos")
    sos_mid = butter(2, [220, 2200], btype="bandpass", fs=SR, output="sos")
    sos_high = butter(2, 2600, btype="highpass", fs=SR, output="sos")
    m_bass = sosfilt(sos_bass, mono)
    m_mid = sosfilt(sos_mid, mono)
    m_high = sosfilt(sos_high, mono)

    for f in range(N_FRAMES):
        a = f * hop
        b = min(N_SAMPLES, a + hop)
        seg = mono[a:b]
        rms_list.append(float(np.sqrt(np.mean(seg ** 2))))
        bass_list.append(float(np.sqrt(np.mean(m_bass[a:b] ** 2))))
        mid_list.append(float(np.sqrt(np.mean(m_mid[a:b] ** 2))))
        high_list.append(float(np.sqrt(np.mean(m_high[a:b] ** 2))))
        # 24 real spectrum/envelope bins for live waveform visualizers
        win = np.abs(np.fft.rfft(seg * np.hanning(len(seg))))
        bins = []
        edges = np.geomspace(1, max(2, len(win) - 1), 25).astype(int)
        for k in range(24):
            lo, hi = edges[k], max(edges[k] + 1, edges[k + 1])
            bins.append(float(np.mean(win[lo:hi])))
        wave_bars.append(bins)

    def norm_arr(arr):
        mx = max(arr) + 1e-8
        return [round(v / mx, 4) for v in arr]

    bar_mx = max(max(row) for row in wave_bars) + 1e-8
    norm_bars = [[round(min(1.0, (v / bar_mx) ** 0.65 * 1.45), 3) for v in row] for row in wave_bars]

    env_data = {
        "duration": DURATION,
        "fps": FPS,
        "nFrames": N_FRAMES,
        "beatTimes": [round(t, 4) for t in beat_times],
        "bolNames": bol_names,
        "samTime": sam_t,
        "khaliTime": round(khali_t, 4),
        "events": beat_events,
        "rms": norm_arr(rms_list),
        "bass": norm_arr(bass_list),
        "mid": norm_arr(mid_list),
        "high": norm_arr(high_list),
        "bars": norm_bars,
    }
    env_path = OUT_DIR / "audio_env.json"
    env_path.write_text(json.dumps(env_data), encoding="utf-8")
    print(f"MASTER AUDIO READY: {norm_wav} ({norm_wav.stat().st_size/1024/1024:.2f} MB)")
    print(f"AUDIO ENV READY:    {env_path} ({N_FRAMES} frames, {len(beat_events)} events)")
    print(f"TEENTAAL RANGE:     {beat_times[0]:.2f}s .. {beat_times[-1]:.2f}s (SAM @ {sam_t:.2f}s)")


if __name__ == "__main__":
    main()
