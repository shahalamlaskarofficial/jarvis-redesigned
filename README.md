# JARVIS – Redesigned (v4.0.0 — Final Release)

A modular, free-first, eye-comfortable Android AI assistant built for **100% mobile-only development** with Android + GitHub + GitHub Actions.

## Architecture Overview (All 4 Phases Complete)

### Layer A — Native Android & Smart Offline Intelligence (100% Free & Offline)
- **Natural-Language Device Control:** Understands conversational phrasing (`"can you open YouTube"`, `"wake me up at 6:30"`, `"dim screen to 30%"`, `"turn sound up"`, `"share ..."`, `"search google/youtube for ..."`).
- **Offline Smart Engine:** Real recursive-descent scientific calculator (`(45 + 15) * 3 / 2`, `18% of 2450`, `sqrt(144)`), unit converter (distance, weight, temperature, storage, speed), smart memory extraction (`"my name is ..."`, `"i live in ..."`), offline quick-study & general reference, password generator, coin/dice tools.
- **Multilingual Offline Support:** Automatic detection and offline commands for **English, Hindi (हिन्दी), Assamese (অসমীয়া), and Bengali (বাংলা)**.

### Layer B — On-Device Local AI (LiteRT / MediaPipe GenAI)
- Imports or downloads compatible `.task` / `.bin` quantized models into app-private storage.
- Adaptive context token sizing and automatic RAM unload on low-memory trims or low battery.

### Layer C — Optional Cloud AI
- **Gemini Free-Tier Provider** (`gemini-2.5-flash` with automatic fallback) and **Custom OpenAI-Compatible Provider** (Groq, OpenRouter, Mistral, local Ollama).
- **One-tap Connection Tester**, explicit user consent before chargeable or online calls, and strict structured `[[ACTION_PROPOSAL: ...]]` validation so Cloud AI can never execute arbitrary Android actions.

### Automation, Skills & Context
- **Visual Custom Command Studio:** Voice/text triggers, condition gates, multi-step chains, delays, per-step confirmation gates, JSON import/export.
- **Sandboxed Skills Marketplace:** Built-in, custom, and third-party skills restricted by declared permission manifests (`OPEN_APP`, `FLASHLIGHT`, `AUDIO`, `CLOCK`, `READ_TELEMETRY`, `READ_MEMORY`, `SPEAK_TEXT`).
- **Context Modes & Personalities:** Standard, Gaming, Study, Driving, Night modes + Classic JARVIS, Tactical Concise, Warm Mentor, Playful Companion tones.
- **Daily Briefing, File Analyzer, Smart Notifications (OTP redaction), Authorized Screen Understanding (password fields excluded), & Draggable Floating Overlay Orb.**

### Phase 4 Security, Performance & Release Hardening
- **Android Keystore AES-256-GCM Vault:** Hardware-backed encryption for saved API keys (automatically migrates & wipes any legacy plaintext keys).
- **BiometricPrompt Protection:** Protects sensitive actions (clearing memories/logs, unlocking Emergency Disable, viewing/clearing vault keys, sensitive external proposals).
- **Eye-Friendly Obsidian Glass UI:** Calm Frost Sapphire, Sage Mist, Warm Sand, and Soft Lilac palettes with low-glare hairline frosted glass and adaptive animation budgets (`LOW_END`, `BALANCED`, `HIGH_END`).
- **Automated Security Scan & Signed Release CI:** Unit tests, secret leak scan, Android Lint, Debug + Release APKs, and SHA-256 checksums.

## Developer
- **Author:** Shah Alam Laskar
- **Contact:** shahalamlaskar.official@gmail.com
