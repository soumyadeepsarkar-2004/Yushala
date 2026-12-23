<p align="center">
  <img src="docs/assets/yushala-logo.svg" width="110" alt="Yushala Logo" />
</p>

<h1 align="center">Yushala</h1>

<p align="center">
  <strong>Open-source Indian classical music (Hindustani <em>riyaz</em>) accompaniment studio for Android.</strong><br/>
  Zero paywalls. Offline-first. Real-time stereo DSP synthesis.
</p>

<p align="center">
  <a href="https://github.com/soumyadeepsarkar-2004/Yushala/releases/latest">
    <img src="https://img.shields.io/github/v/release/soumyadeepsarkar-2004/Yushala?color=F2A007&label=Download%20APK" alt="Latest Release" />
  </a>
  <a href="https://yushala-cloud-backend.onrender.com/api/health">
    <img src="https://img.shields.io/badge/Cloud%20API-Live%20on%20Render-2ED573" alt="Cloud API Status" />
  </a>
  <a href="CONTRIBUTING.md">
    <img src="https://img.shields.io/badge/PRs-Welcome-E0A23A" alt="PRs Welcome" />
  </a>
</p>

---

## Promo Video
<p align="center">
  <video src="https://raw.githubusercontent.com/soumyadeepsarkar-2004/Yushala/main/docs/assets/yushala-promo.mp4" controls width="720"></video>
</p>
<p align="center">
  <a href="https://raw.githubusercontent.com/soumyadeepsarkar-2004/Yushala/main/docs/assets/yushala-promo.mp4">Watch / Download yushala-promo.mp4 (1080p)</a>
</p>

---

## Download & Install
1. Grab the latest APK from **[GitHub Releases (v1.0.1)](https://github.com/soumyadeepsarkar-2004/Yushala/releases/tag/v1.0.1)**.
2. Open the APK on your Android device (Android 7.0+ / API 24+).
3. **No login required** — every instrument, raga, taal, tuner, and local `.wav` recording works immediately offline.

---

## Features
| Category | Included in Yushala |
|---|---|
| **Raga Library** | **112 ragas** with aroha/avaroha, thaat, time of day, vadi/samvadi, and a **Microtonal Shruti Editor** (`PLAY RAGA`, `RESET 0¢`, save custom ragas) |
| **Taal Library** | **61 taals** across 7 tempo families (*Ati Vilambit* → *Ati Drut*) with live **Sam / Taali / Khali / Matra** display |
| **Tanpura 1 & 2** | 10 tonal profiles, `Pa / Ma / Ni / Dha / Sa` presets, pluck spacing, `SWITCH ORDER`, per-string Gain & Decay, jawari buzz, stereo pan |
| **Tabla / Rhythm** | 3 tabla models, independent Dayan/Bayan volumes & tuning, fills toggle, visual dual **Dagga / Dayan** drumheads, manual bol pads, custom loop recorder |
| **Harmonium / Lehra** | Raga-synced lehra, **Just Intonation** (`Natural`) vs `Tempered`, octave stepper, `Play at Octave` coupler, bellows pumping, sustained chords, manual keyboard (`Indian` / `Western`) |
| **Swarmandal & Vibraphone** | Segmented toggle, 1–3 octave span, auto-arpeggio interval, `ASC` / `DESC` strums, tilt & rotate toggles, interactive string board |
| **Manjeera** | 6 cymbal variants, cycle selector, `x1–x4` speed multiplier, manual strike pad |
| **FX & Mixer** | Per-instrument FX routing (`EQ`, `Reverb`, `Compressor`, `ADSR`), master volume, Mic & Recording Mix overlay with headphone feedback interlock |
| **Practice Tools** | Live microphone autocorrelation **Pitch Tuner** + `AUTOTUNE SA`, real-time mic + accompaniment **44.1 kHz stereo `.wav` recording**, USB/Bluetooth **MIDI input** |
| **Cloud Sync (Optional)** | Pre-configured live backend (`https://yushala-cloud-backend.onrender.com`) for account login, session/raga/loop backup & restore, and community presets |

---

## Architecture
- **Android Client (`app/`):** Kotlin, Jetpack Compose, Material 3, pure-Kotlin real-time stereo `AudioTrack` PCM synthesizer (`YushalaAudioEngine.kt`), `AudioRecord` pitch detector & WAV mixer.
- **Cloud Backend (`backend/`):** Zero-dependency Node.js `http` REST API (`server.js`), `scrypt` password hashing, signed bearer tokens, `Dockerfile`, Render blueprint (`render.yaml`), and Supabase Postgres schema (`supabase-schema.sql`).
- **Keep-Alive (`.github/workflows/keep-alive.yml`):** Automated 12-minute health ping using the `YUSHALA_HEALTH_URL` repository secret.

---

## Build Locally
```bash
git clone https://github.com/soumyadeepsarkar-2004/Yushala.git
cd Yushala
./gradlew testDebugUnitTest assembleDebug
```
The compiled APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Contributing
Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
