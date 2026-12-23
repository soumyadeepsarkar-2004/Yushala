# Yushala

A free, clean-room Android accompaniment studio for Indian classical music (*Hindustani riyaz*), inspired by the layout and workflow of **iShala**.

## Highlights
- **iShala-Inspired Maroon & Saffron-Gold Studio UI:** Top header (`yushala`, `REC` pill, `PRO` badge, options menu), sub-header (`SESSION | FX | MIC`), and a 7-tile left vertical instrument rail.
- **Zero Proprietary Assets / Real-Time DSP Audio Engine:** Synthesizes all instruments in pure Kotlin via stereo `AudioTrack` PCM (44.1 kHz).
  - **Tanpura 1 & 2:** 10 tonal profiles, `Pa/Ma/Ni/Dha/Sa` string layouts, real-time per-string gain & decay editor, pluck speed, jawari buzz, stereo pan.
  - **Tabla / Rhythm:** 13 foundational taals (`Teentaal`, `Jhaptaal`, `Ektaal`, `Rupak`, `Dadra`, `Keherwa`, `Chautaal`, `Dhamar`, `Deepchandi`, `Sultaal`, `Tilwada`, `Bhajani`, `Punjabi`), animated **Sam / Taali / Khali / Matra** display, independent **Dayan & Bayan** volume sliders, tuning, and manual touch-play bol pads.
  - **Melody / Harmonium (Lehra):** Auto-synced melodic lehra locked to active Raga & Taal/BPM, sustain slider, and full-octave manual sargam keyboard.
  - **Swarmandal / Vibraphone:** Segmented toggle, auto-arpeggio interval control, ascending/descending strum triggers, and raga-locked interactive string board.
  - **Manjeera:** 6 cymbal variants locked to Sam/Taali accents + manual tap pad.
  - **FX Pane:** Per-instrument & master EQ (`Low`/`Mid`/`High`), Reverb mix, and ADSR envelope controls.
  - **Pitch Meter / Tuner:** Real-time microphone autocorrelation pitch detector displaying detected Swara, Hz, cents deviation bar, and `AUTOTUNE SA`.
  - **Session Manager & Custom Ragas:** Save/load/delete practice sessions and create custom microtonal (*shruti*) ragas persisted locally.
  - **Preferences:** `A4 = 440 Hz / 432 Hz`, global `±100 cents` fine-tuning, master & mic monitor levels.

## Project Location
`C:\projects\Yushala`

## How to Build & Run
1. Install JDK 17 (e.g., Eclipse Temurin 17) or open `C:\projects\Yushala` directly in **Android Studio** (which bundles a JBR JDK).
2. Let Gradle sync using the Android SDK at `C:\Users\shann\AppData\Local\Android\Sdk` (already configured in `local.properties`).
3. Run unit tests: `.\gradlew testDebugUnitTest`
4. Build debug APK: `.\gradlew assembleDebug`
5. Install to a connected device/emulator and enjoy your *riyaaz*!

## Note on Local Machine
Android SDK platforms (`33`, `34`, `36`) and build-tools (`34.0.0`, `35.0.0`) were detected on this machine, along with cached Gradle wrapper distributions, **but no `java.exe` JDK was found on `PATH`**. Opening the project in Android Studio or installing JDK 17 will enable immediate APK compilation.
