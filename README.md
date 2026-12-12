# JARVIS – Redesigned (Phases 1–3 Complete)

Free-first, modular Android AI Assistant built for **100% mobile-only development** using Android + GitHub + GitHub Actions.

## Included in This Archive (Version `3.0.0-phase3`)
- **Phase 1 (Foundation & Core):** Glassmorphism & liquid-glass Compose UI, AMOLED/Dark/Light themes, 4 accent spectra, animated Holographic Core, all 7 screens, Room database, DataStore preferences, offline Layer A Native Command Engine (apps, flashlight, volume, brightness, timers, alarms, diagnostics, memory), Permission Dashboard.
- **Phase 2 (AI Brain, Voice & Multilingual):** 3-layer free-first `AiRouter` (Native -> Local LiteRT/MediaPipe -> Optional Cloud), Gemini free-tier REST provider, custom OpenAI-compatible provider (Groq/OpenRouter/Ollama), on-device `.task`/`.bin` model importer/downloader, Android STT/TTS, transparent Foreground Wake-Word Service, English/Hindi/Assamese/Bengali detection and offline aliases, explicit Cloud Consent gate & Safe Action Proposal confirmation.
- **Phase 3 (Automation & Context):** Visual Custom Command Studio (multi-step workflows, conditions, delays, confirmations, JSON import/export), Sandboxed Skills Marketplace (built-in, custom, third-party manifest scopes, JSON import/export), Gaming/Study/Driving/Night context modes, configurable assistant personalities, Daily Briefing + WorkManager + free Open-Meteo weather, Document/File Analyzer, Smart Notifications Listener (OTP redaction), Authorized Screen Understanding (password fields skipped), and Draggable Floating Overlay Orb.

## Building Your APK on GitHub Mobile
1. Extract this ZIP into your GitHub repository root (overwriting older Phase 1–3 files so all modules match cleanly).
2. Push/commit to the `main` branch.
3. Open the **Actions** tab -> **Jarvis Android CI** -> wait for `Test & Build Debug APK` to pass green.
4. Download `jarvis-redesigned-debug-apk` from **Artifacts**, extract `app-debug.apk`, and install it on your Android device.

## Developer
- **Author:** Shah Alam Laskar
- **Contact:** shahalamlaskar.official@gmail.com
