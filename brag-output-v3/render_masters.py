"""
Renders Yushala's one-of-one 21.0s @ 30fps launch film in BOTH formats:
  1. 1920x1080 Landscape Master -> docs/assets/yushala-promo.mp4 (+ lean README GIF docs/assets/yushala-promo.gif)
  2. 1080x1920 Vertical Reel/Short Master -> docs/assets/yushala-reel.mp4
Bakes the strongest scroll-stopping poster frame (1.75s "Stop paying for Sa.") as frame 0
so idle thumbnails across X, YouTube, Instagram, and GitHub stop the scroll immediately,
while preserving exact 630 frames, 21.00s duration, and millisecond audio sync.
"""
import shutil
import subprocess
from pathlib import Path
from playwright.sync_api import sync_playwright
from PIL import Image

BASE = Path(r"C:\projects\Yushala\brag-output-v3")
WORK = BASE / "work"
OUT = Path(r"C:\projects\Yushala\docs\assets")
MASTER_WAV = WORK / "master.wav"
HTML_URI = (BASE / "film.html").as_uri()
FFMPEG = r"C:\Users\shann\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.1-full_build\bin\ffmpeg.exe"

FPS = 30
DURATION = 21.0
TOTAL_FRAMES = int(FPS * DURATION)  # 630 exact frames
POSTER_T = 1.75  # "Stop paying for Sa." over 4 glowing amber strings


def render_format(mode: str, width: int, height: int, out_mp4: Path, out_gif: Path = None, out_poster: Path = None):
    frames_dir = WORK / f"frames_{mode}"
    if frames_dir.exists():
        shutil.rmtree(frames_dir)
    frames_dir.mkdir(parents=True)

    print(f"[{mode}] Rendering {TOTAL_FRAMES} frames @ {width}x{height} ({FPS}fps)...")
    with sync_playwright() as p:
        browser = p.chromium.launch()
        page = browser.new_page(viewport={"width": width, "height": height})
        page.goto(f"{HTML_URI}?mode={mode}", wait_until="networkidle")
        page.evaluate("document.fonts.ready")
        page.wait_for_timeout(350)

        for i in range(TOTAL_FRAMES):
            t = i / FPS
            page.evaluate(f"window.setFrameTime({t:.5f})")
            page.screenshot(path=str(frames_dir / f"frame_{i:04d}.png"), type="png")
            if i % 90 == 0:
                print(f"  [{mode}] frame {i}/{TOTAL_FRAMES} ({t:.2f}s)")

        # Save poster frame and bake as frame 0 (replace, do NOT add!)
        poster_frame = int(round(POSTER_T * FPS))
        src_poster = frames_dir / f"frame_{poster_frame:04d}.png"
        if out_poster:
            Image.open(src_poster).convert("RGB").save(out_poster, quality=94)
        shutil.copy2(src_poster, frames_dir / "frame_0000.png")
        browser.close()

    # Encode cinema-grade H.264 MP4 + 48 kHz AAC 192 kbps + faststart
    cmd_mp4 = [
        FFMPEG, "-y", "-v", "error",
        "-framerate", str(FPS),
        "-i", str(frames_dir / "frame_%04d.png"),
        "-i", str(MASTER_WAV),
        "-frames:v", str(TOTAL_FRAMES),
        "-c:v", "libx264", "-profile:v", "high", "-pix_fmt", "yuv420p",
        "-preset", "medium", "-crf", "19",
        "-c:a", "aac", "-b:a", "192k", "-ar", "48000",
        "-movflags", "+faststart",
        "-shortest",
        str(out_mp4),
    ]
    subprocess.run(cmd_mp4, check=True)
    print(f"[{mode}] MP4 READY: {out_mp4} ({out_mp4.stat().st_size/1024/1024:.2f} MB)")

    if out_gif:
        # Lean, razor-sharp README preview GIF (~5-7 MB)
        cmd_gif = [
            FFMPEG, "-y", "-v", "error",
            "-i", str(out_mp4),
            "-vf", "fps=12,scale=800:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=96:stats_mode=diff[p];[s1][p]paletteuse=dither=bayer:bayer_scale=4",
            "-loop", "0",
            str(out_gif),
        ]
        subprocess.run(cmd_gif, check=True)
        print(f"[{mode}] GIF READY: {out_gif} ({out_gif.stat().st_size/1024/1024:.2f} MB)")

    shutil.rmtree(frames_dir, ignore_errors=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    render_format(
        mode="landscape",
        width=1920, height=1080,
        out_mp4=OUT / "yushala-promo.mp4",
        out_gif=OUT / "yushala-promo.gif",
        out_poster=WORK / "poster_landscape.jpg",
    )
    render_format(
        mode="vertical",
        width=1080, height=1920,
        out_mp4=OUT / "yushala-reel.mp4",
        out_poster=WORK / "poster_vertical.jpg",
    )
    print("ALL V3 MASTER RENDERS COMPLETE.")


if __name__ == "__main__":
    main()
