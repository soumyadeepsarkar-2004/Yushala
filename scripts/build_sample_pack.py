#!/usr/bin/env python3
"""
Yushala Sample Pack QA & Compression Builder
--------------------------------------------
Validates raw contributor recordings (WAV/FLAC/M4A/OGG), measures clipping,
noise floor, and fundamental pitch, trims dead silence, peak-normalizes, encodes
compact Ogg Vorbis assets via FFmpeg (~6x smaller than PCM WAV), computes SHA-256
hashes, and packages manifest.json + audio files into a release-ready .zip pack.

Usage:
  python scripts/build_sample_pack.py ^
    --input path/to/raw_folder ^
    --out dist/tanpura_miraj_pack ^
    --id tanpura-miraj-v1 ^
    --name "Miraj Tanpura (C#3 / F#3 / A3)" ^
    --instrument tanpura ^
    --contributor "Artist Name" ^
    --credit-url "https://youtube.com/@artist" ^
    --license "CC-BY-4.0"
"""
import argparse
import hashlib
import json
import math
import os
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
import zipfile
from pathlib import Path

AUDIO_EXTS = {".wav", ".flac", ".m4a", ".mp3", ".ogg", ".aif", ".aiff"}
DEFAULT_FFMPEG = shutil.which("ffmpeg") or (
    r"C:\Users\shann\AppData\Local\Microsoft\WinGet\Packages"
    r"\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe"
    r"\ffmpeg-9.1-full_build\bin\ffmpeg.exe"
)


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def analyze_wav(wav_path: Path):
    with wave.open(str(wav_path), "rb") as w:
        sr = w.getframerate()
        n = w.getnframes()
        raw = w.readframes(n)
    shorts = struct.unpack(f"<{n}h", raw)
    samples = [s / 32768.0 for s in shorts]
    if not samples:
        return {"duration_s": 0.0, "peak_db": -99.0, "noise_db": -99.0, "clipped": False, "est_hz": 0.0}

    peak = max(abs(x) for x in samples)
    peak_db = 20.0 * math.log10(max(peak, 1e-6))
    clipped = sum(1 for x in samples if abs(x) >= 0.998) > 3

    # Estimate noise floor from quietest 100ms window
    win = max(1, int(0.1 * sr))
    rms_vals = []
    for i in range(0, max(1, len(samples) - win), win):
        seg = samples[i : i + win]
        rms = math.sqrt(sum(x * x for x in seg) / len(seg))
        rms_vals.append(rms)
    noise_rms = min(rms_vals) if rms_vals else 1e-6
    noise_db = 20.0 * math.log10(max(noise_rms, 1e-6))

    # Coarse fundamental pitch via autocorrelation (80..450 Hz)
    start = min(int(0.08 * sr), max(0, len(samples) - 4096))
    seg = samples[start : start + min(int(0.45 * sr), len(samples) - start)]
    est_hz = 0.0
    if len(seg) >= 2048:
        mean = sum(seg) / len(seg)
        seg = [x - mean for x in seg]
        half = len(seg) // 2
        e0 = sum(x * x for x in seg[:half:2])
        if e0 > 1e-6:
            best_lag, best_corr = 0, -1.0
            for lag in range(max(1, int(sr / 450)), min(half, int(sr / 80))):
                c = sum(seg[i] * seg[i + lag] for i in range(0, half, 2))
                e1 = sum(seg[i + lag] * seg[i + lag] for i in range(0, half, 2))
                score = c / math.sqrt(e0 * e1 + 1e-12)
                if score > best_corr:
                    best_corr, best_lag = score, lag
            if best_lag > 0 and best_corr > 0.35:
                est_hz = round(sr / best_lag, 2)

    return {
        "duration_s": round(len(samples) / sr, 3),
        "peak_db": round(peak_db, 1),
        "noise_db": round(noise_db, 1),
        "clipped": clipped,
        "est_hz": est_hz,
    }


def main():
    parser = argparse.ArgumentParser(description="Build a Yushala Ogg Vorbis sample pack with QA metrics.")
    parser.add_argument("--input", required=True, help="Folder of raw audio files")
    parser.add_argument("--out", required=True, help="Output folder (zip written alongside)")
    parser.add_argument("--id", required=True, help="Pack slug id, e.g. tanpura-miraj-v1")
    parser.add_argument("--name", required=True, help="Human-readable pack name")
    parser.add_argument("--instrument", required=True, choices=["tanpura", "tabla", "harmonium", "swarmandal", "manjeera"])
    parser.add_argument("--contributor", required=True, help="Contributor display name")
    parser.add_argument("--credit-url", default="", help="Optional contributor link (YouTube/Instagram/site)")
    parser.add_argument("--license", default="CC-BY-4.0", help="CC0, CC-BY-4.0, MIT, or ISC")
    parser.add_argument("--format", default="ogg", choices=["ogg", "wav"], help="Output format (default: ogg)")
    parser.add_argument("--ffmpeg", default=DEFAULT_FFMPEG, help="Path to ffmpeg executable")
    args = parser.parse_args()

    src_dir = Path(args.input)
    if not src_dir.is_dir():
        sys.exit(f"Input directory not found: {src_dir}")
    if not Path(args.ffmpeg).exists() and not shutil.which(str(args.ffmpeg)):
        sys.exit(f"FFmpeg not found at: {args.ffmpeg}")

    files = sorted([p for p in src_dir.iterdir() if p.is_file() and p.suffix.lower() in AUDIO_EXTS])
    if not files:
        sys.exit(f"No audio files found in {src_dir}")

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    entries = []
    warnings = []

    with tempfile.TemporaryDirectory() as tmp:
        for f in files:
            tmp_wav = Path(tmp) / f"{f.stem}.wav"
            # Decode -> mono 44.1 kHz 16-bit PCM, remove DC, trim leading/trailing dead silence, peak normalize
            subprocess.run(
                [
                    args.ffmpeg, "-y", "-v", "error", "-i", str(f),
                    "-ac", "1", "-ar", "44100",
                    "-af", "highpass=f=24,silenceremove=start_periods=1:start_threshold=-45dB:stop_periods=-1:stop_threshold=-50dB,loudnorm=I=-16:TP=-1.0:LRA=11",
                    "-c:a", "pcm_s16le", str(tmp_wav),
                ],
                check=True,
            )
            stats = analyze_wav(tmp_wav)
            if stats["clipped"]:
                warnings.append(f"{f.name}: clipping detected after normalization")
            if stats["noise_db"] > -36.0:
                warnings.append(f"{f.name}: elevated noise floor ({stats['noise_db']} dBFS)")

            out_name = f"{f.stem}.{args.format}"
            out_file = out_dir / out_name
            if args.format == "ogg":
                subprocess.run(
                    [args.ffmpeg, "-y", "-v", "error", "-i", str(tmp_wav), "-c:a", "libvorbis", "-q:a", "5", str(out_file)],
                    check=True,
                )
            else:
                shutil.copy2(tmp_wav, out_file)

            entries.append({
                "key": f.stem.lower(),
                "file": out_name,
                "sizeBytes": out_file.stat().st_size,
                "sha256": sha256_file(out_file),
                "durationSec": stats["duration_s"],
                "estHz": stats["est_hz"],
                "noiseDb": stats["noise_db"],
                "clipped": stats["clipped"],
            })
            print(f"OK  {out_name:<24} {stats['duration_s']:5.2f}s  est={stats['est_hz']:6.1f} Hz  noise={stats['noise_db']:5.1f} dB  {out_file.stat().st_size/1024:6.1f} KB")

    manifest = {
        "schemaVersion": 1,
        "id": args.id,
        "name": args.name,
        "instrument": args.instrument,
        "format": args.format,
        "sampleRate": 44100,
        "contributor": args.contributor,
        "creditUrl": args.credit_url,
        "license": args.license,
        "totalSizeBytes": sum(e["sizeBytes"] for e in entries),
        "warnings": warnings,
        "samples": entries,
    }
    manifest_path = out_dir / "manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2), encoding="utf-8")

    zip_path = out_dir.with_suffix(".zip")
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        zf.write(manifest_path, "manifest.json")
        for e in entries:
            zf.write(out_dir / e["file"], e["file"])

    print(f"\nPACK READY: {zip_path} ({zip_path.stat().st_size/1024:.1f} KB, {len(entries)} samples, {len(warnings)} warnings)")
    if warnings:
        for w in warnings:
            print(f"  WARN: {w}")


if __name__ == "__main__":
    main()
