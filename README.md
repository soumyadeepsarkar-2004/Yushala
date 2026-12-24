<div align="center">
  <img src="docs/assets/yushala-logo.svg" alt="Yushala Logo" width="96" height="96" />
  <h1>Yushala</h1>
  <p><strong>Open-source Hindustani classical music accompaniment studio for Android and the web.</strong></p>
  <p>
    <a href="https://yushala.vercel.app"><strong>Live Web Studio</strong></a> ·
    <a href="https://soumyadeepsarkar-2004.github.io/Yushala/"><strong>Documentation</strong></a> ·
    <a href="https://github.com/soumyadeepsarkar-2004/Yushala/releases/latest"><strong>Download APK</strong></a> ·
    <a href="https://yushala-cloud-backend.onrender.com/api/health"><strong>API Status</strong></a>
  </p>
</div>

<p align="center">
  <img src="docs/assets/yushala-promo.gif" alt="Yushala app preview animation" width="800" />
</p>

## Overview

Yushala is an offline-first, zero-paywall Indian classical (*Hindustani riyaz*) accompaniment studio pairing bundled open-source acoustic recordings (MIT `oormicreations/naad` Tabla/Tanpura/Manjeera + ISC/MIT `midi-harmonium`/`harmonium-companion` multi-sampled Harmonium reeds) with real-time physical-modeling stereo DSP and room reverb — no proprietary sample packs, no ads, and no forced login.

| Surface | Technology | Location | Live Link |
| --- | --- | --- | --- |
| **Android App** | Kotlin, Jetpack Compose, Hybrid `AudioTrack` Sampler + DSP | [`app/`](app/) | [GitHub Releases](https://github.com/soumyadeepsarkar-2004/Yushala/releases/latest) |
| **Web Studio** | Next.js 15, Tailwind CSS, Web Audio API | [`web/`](web/) | [yushala.vercel.app](https://yushala.vercel.app) |
| **Cloud Backend** | Zero-dependency Node.js `http`, Supabase Postgres | [`backend/`](backend/) | [API Health](https://yushala-cloud-backend.onrender.com/api/health) |
| **Docs Portal** | Technical documentation (GitHub Pages) | [`docs/`](docs/) | [Documentation Hub](https://soumyadeepsarkar-2004.github.io/Yushala/) |

## Key Features

- **112 classical ragas** with aroha, avaroha, thaat, prahar, vadi/samvadi, microtonal shruti cent offsets, and custom raga editor
- **61 traditional taals** across 7 tempo families (*Ati Vilambit* to *Ati Drut*) with Sam/Taali/Khali indicators, Tap Tempo, BPM ÷2/×2, and Auto-Accelerate
- **Dual Tanpura 1 & 2** — 10 models, `Pa/Ma/Ni/Dha/Sa` presets, pluck spacing, string order switch, stereo pan, per-string gain/decay, and jawari shimmer
- **Tabla & Manjeera** — 3 Tabla models, visual dual Dagga/Dayan drumheads, manual bol pads, custom loop recorder, and 6 Manjeera models (`x1`–`x4`)
- **Harmonium, Lehra, Swarmandal & Vibraphone** — Just Intonation (`Natural`) and Equal Tempered (`440/432 Hz`), bellows pumping, octave coupler, sustained chords, and 1–3 octave Swarmandal
- **FX, Pitch Tuner, WAV & MIDI** — Per-instrument FX routing (EQ, Reverb, Compressor, ADSR), live mic autocorrelation Pitch Tuner, 44.1 kHz mic-mixed stereo `.wav` recording saved locally on-device, and USB/Bluetooth MIDI input
- **Optional Free Cloud Sync** — Zero login needed for offline play; sign in anytime to back up sessions, custom ragas, and custom loops to Supabase Postgres or pull community presets
- **Localization & In-App Updates** — English, Hindi, and French UI strings, Indian sargam and Western notation, plus one-tap signed APK updates directly from GitHub Releases (Settings → App Updates)

## Documentation

Read the full technical docs at **[soumyadeepsarkar-2004.github.io/Yushala](https://soumyadeepsarkar-2004.github.io/Yushala/)**:

- **[Overview & Architecture Map](https://soumyadeepsarkar-2004.github.io/Yushala/index.html)**
- **[Audio Engine & Just Intonation DSP](https://soumyadeepsarkar-2004.github.io/Yushala/instruments.html)**
- **[REST API Reference, Supabase Schema & Build Guide](https://soumyadeepsarkar-2004.github.io/Yushala/guide.html)**
- **[Contributing & System Design](https://soumyadeepsarkar-2004.github.io/Yushala/contributing.html)**

## Quick Build

```bash
# Android debug APK (requires JDK 17 + Android SDK)
./gradlew testDebugUnitTest assembleDebug

# Next.js web studio
cd web && npm install && npm run build

# Cloud backend (zero npm dependencies; auto-uses Supabase when env vars are set)
node backend/server.js
node backend/test-api.js
```

## Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and the [Contributing docs page](https://soumyadeepsarkar-2004.github.io/Yushala/contributing.html) before opening a pull request.
