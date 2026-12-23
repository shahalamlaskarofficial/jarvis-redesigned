# Installation & Signed Release Guide (Mobile-Only)

## Installing from GitHub Actions Artifacts
1. Open your GitHub repository -> **Actions** tab.
2. Select the latest green workflow run (`Auto Unzip & Build APK` or `Jarvis Release & Security CI`).
3. Under **Artifacts**, download:
   - `jarvis-redesigned-release-apk` (optimized, shrunk, signed Release build + `app-release.apk.sha256`), OR
   - `jarvis-redesigned-debug-apk` (Debug build + `app-debug.apk.sha256`).
4. Extract the `.apk` on your Android device and install (enable *Install unknown apps* for your file manager/browser if prompted).

## Verifying SHA-256 Integrity
Compare the `.sha256` file from GitHub Artifacts against your downloaded APK using any Android hash checker app or Termux (`sha256sum app-release.apk`).

## Configuring Your Permanent Release Keystore (GitHub Secrets)
By default, CI signs the release APK with a fallback key if no secrets are configured. To sign with your own permanent release key (recommended so future updates install smoothly without uninstalling):
1. Generate a keystore once (or run the `generate-keystore` helper in any Linux/Termux shell):
   ```bash
   keytool -genkey -v -keystore jarvis-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias jarvis
   base64 -w 0 jarvis-release.jks > keystore.b64
   ```
2. In your GitHub repo go to **Settings -> Secrets and variables -> Actions -> New repository secret** and add:
   - `JARVIS_KEYSTORE_BASE64`: contents of `keystore.b64`
   - `JARVIS_KEYSTORE_PASSWORD`: your keystore password
   - `JARVIS_KEY_ALIAS`: `jarvis`
   - `JARVIS_KEY_PASSWORD`: your key password
3. Trigger **Jarvis Release & Security CI** — your Release APK will now be signed with your permanent key.
