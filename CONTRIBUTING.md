# Contributing to Yushala

Thank you for helping improve **Yushala**, an open-source Indian classical music (*riyaz*) studio for Android!

## How to Contribute
1. Fork the repository and create a branch from `main` (`git checkout -b feat/your-feature`).
2. Keep changes focused, clean, and consistent with the existing Kotlin / Jetpack Compose style.
3. Run unit tests and a debug build before opening a pull request:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. For backend changes (`backend/`), run the smoke test:
   ```bash
   cd backend && node server.js &
   node test-api.js
   ```
5. Open a Pull Request describing **what changed**, **why**, and how you verified it.

## Good First Areas
- Additional rare ragas in `RagaCatalog.kt` and taals in `TaalCatalog.kt` (verified automatically by `MusicMathTest.kt`).
- Acoustic refinements to `YushalaAudioEngine.kt` synthesis voices.
- Supabase Postgres adapter wiring for `backend/server.js`.
- UI accessibility and localization strings.
