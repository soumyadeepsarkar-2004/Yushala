import math
import os
import shutil
import struct
import subprocess
import wave
from pathlib import Path
from playwright.sync_api import sync_playwright

BASE = Path(r"C:\projects\Yushala\brag-output")
OUT_ASSETS = Path(r"C:\projects\Yushala\docs\assets")
FFMPEG = r"C:\Users\shann\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.1-full_build\bin\ffmpeg.exe"

def synth_audio(path: Path, duration: float, sr: int = 44100):
    """Warm C# (138.59 Hz) tanpura drone + subtle Teentaal pulse bed."""
    n_samples = int(duration * sr)
    sa = 138.5913
    pa = sa * 1.5
    sa_hi = sa * 2.0
    beat_len = 60.0 / 120.0  # 120 BPM soft pulse

    with wave.open(str(path), "w") as wf:
        wf.setnchannels(2)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for i in range(n_samples):
            t = i / sr
            # Soft fade in/out
            env = 1.0
            if t < 0.8:
                env = t / 0.8
            elif t > duration - 1.2:
                env = max(0.0, (duration - t) / 1.2)

            # Tanpura drone harmonics
            drone = (
                0.26 * math.sin(2 * math.pi * sa * t)
                + 0.14 * math.sin(2 * math.pi * sa_hi * t)
                + 0.16 * math.sin(2 * math.pi * pa * t) * (0.65 + 0.35 * math.sin(2 * math.pi * 0.25 * t))
                + 0.08 * math.sin(2 * math.pi * sa * 3.0 * t) * (0.5 + 0.5 * math.sin(2 * math.pi * 0.33 * t))
            )

            # Soft low tabla-like pulse every beat
            bt = t % beat_len
            pulse = 0.0
            if bt < 0.14:
                p_env = math.exp(-bt * 24.0)
                freq = 92.0 + 48.0 * math.exp(-bt * 40.0)
                pulse = 0.22 * p_env * math.sin(2 * math.pi * freq * bt)

            val = (drone + pulse) * env * 0.55
            s = max(-1.0, min(1.0, val))
            pcm = int(s * 32767)
            frames += struct.pack("<hh", pcm, pcm)
        wf.writeframes(frames)

def render_video(html_path: Path, width: int, height: int, duration: float, fps: int, out_mp4: Path, out_gif: Path = None):
    frames_dir = BASE / f"frames_{html_path.stem}"
    if frames_dir.exists():
        shutil.rmtree(frames_dir)
    frames_dir.mkdir(parents=True)

    total = int(duration * fps)
    print(f"Rendering {html_path.name}: {width}x{height} @ {fps}fps ({total} frames)...")
    with sync_playwright() as p:
        browser = p.chromium.launch()
        page = browser.new_page(viewport={"width": width, "height": height})
        page.goto(html_path.as_uri())
        page.wait_for_timeout(150)
        for i in range(total):
            t = i / fps
            page.evaluate(f"window.setFrameTime({t:.5f})")
            page.screenshot(path=str(frames_dir / f"frame_{i:04d}.png"))
        browser.close()

    audio_wav = BASE / f"audio_{html_path.stem}.wav"
    synth_audio(audio_wav, duration)

    cmd_mp4 = [
        FFMPEG, "-y",
        "-framerate", str(fps),
        "-i", str(frames_dir / "frame_%04d.png"),
        "-i", str(audio_wav),
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-preset", "medium", "-crf", "20",
        "-c:a", "aac", "-b:a", "128k",
        "-shortest",
        str(out_mp4),
    ]
    subprocess.run(cmd_mp4, check=True)
    print(f"Saved MP4: {out_mp4} ({out_mp4.stat().st_size / 1024 / 1024:.2f} MB)")

    if out_gif:
        cmd_gif = [
            FFMPEG, "-y",
            "-i", str(out_mp4),
            "-vf", "fps=12,scale=800:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=128[p];[s1][p]paletteuse=dither=bayer",
            "-loop", "0",
            str(out_gif),
        ]
        subprocess.run(cmd_gif, check=True)
        print(f"Saved GIF: {out_gif} ({out_gif.stat().st_size / 1024 / 1024:.2f} MB)")

    shutil.rmtree(frames_dir, ignore_errors=True)
    audio_wav.unlink(missing_ok=True)

if __name__ == "__main__":
    OUT_ASSETS.mkdir(parents=True, exist_ok=True)
    render_video(
        BASE / "promo-landscape.html",
        width=1280, height=720, duration=20.0, fps=24,
        out_mp4=OUT_ASSETS / "yushala-promo.mp4",
        out_gif=OUT_ASSETS / "yushala-promo.gif",
    )
    render_video(
        BASE / "promo-reel.html",
        width=1080, height=1920, duration=24.0, fps=24,
        out_mp4=OUT_ASSETS / "yushala-reel.mp4",
    )
    print("ALL RENDERS COMPLETE.")
