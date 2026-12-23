# Security & Privacy Architecture — JARVIS Redesigned

## 1. Credential Storage (Android Keystore)
- All user-provided API keys (Gemini and Custom OpenAI-compatible providers) are encrypted using a non-exportable **AES-256-GCM** key inside the Android Hardware Keystore (`SecureVault.kt`).
- No API keys are hardcoded in source code or embedded in distributed APKs.
- **Important Client Security Note:** Distributing an APK with an embedded developer API key is inherently insecure because client binaries can be decompiled. JARVIS therefore uses a **user-provided runtime key** model with Keystore encryption at rest.

## 2. Biometric & Confirmation Controls
- When **Biometric Lock** is enabled in Settings, `BiometricPrompt` (fingerprint/face/device PIN) guards sensitive operations: clearing all memories, wiping audit logs, wiping credentials, disabling Emergency Stop, and confirming sensitive external proposals.
- Cloud AI models cannot directly execute Android APIs. Any proposed device action must match a validated native command and receive explicit user approval.

## 3. Sandboxed Skills & Permissions
- Third-party and custom skills are strictly bounded by their manifest permission scopes (`SkillSandboxValidator`).
- `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` are enforced in `AndroidManifest.xml`.
- **Smart Notifications** redacts OTP/password alerts and stays in-memory only.
- **Screen Understanding** skips all `isPassword` nodes and operates strictly on user demand.
- **Wake-Word & Floating Bubble** run transparently via visible Android Foreground Services with instant Stop controls.
