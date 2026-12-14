# Antigravity + Gemini Sandboxed Android WebView

A lightweight, dark-mode-only Android WebView wrapper for **`antigravity.google.com`** and **`gemini.google.com`** — built and tested completely inside **Podman** without installing Android Studio, JDK, or the Android SDK on your host machine.

## Highlights

- **Strict Google Account Sandbox:** Uses an app-private `WebView.setDataDirectorySuffix("antigravity_sandbox")` directory (`allowBackup="false"`, `dataExtractionRules` disabling cloud & device-to-device transfers, `usesCleartextTraffic="false"`, `allowFileAccess="false"`, `allowContentAccess="false"`). Both Antigravity and Gemini share this single sandboxed Google login without reading accounts or cookies from device browsers.
- **Origin-Scoped WebView Bridges (`androidx.webkit`):** Injects `document_start` runtime hints and a `WebMessagePort` notification bridge strictly scoped to `https://antigravity.google.com` and `https://gemini.google.com` top-level origins (isolated from cross-origin iframes and external links).
- **Zero-Animation, Fast Performance:** Instant `View.VISIBLE` / `View.GONE` keep-alive WebView switching (Gemini loads lazily on first switch), isolated Compose `TabState` / IME / progress leaves, `drawable-nodpi` lossless WebP brand logos + vector XML UI icons, and `prefers-reduced-motion: reduce` injection.
- **Smart Keyboard (`IME`) Handling:** Edge-to-edge layout resizes the WebView cleanly above the soft keyboard (`WindowInsets.ime`), hides the floating switcher while typing, and keeps focused chat inputs scrolled into view.
- **3-Slot Anchored Vertical Switcher:** Idle `24dp` dimmed gradient circle sits in middle slot `(0,1)`, expands on tap while pinning the active tab right under your thumb, and drags freely across the screen.
- **In-App Notifications:** Requests `POST_NOTIFICATIONS` on Android 13+ and routes `*.google.com` web `Notification` alerts to native Android notifications that open directly into the originating tab. *(Note: closed-app background Web Push is not supported in Android `WebView` without FCM.)*

## Tech Stack

| Setting | Value |
|---|---|
| `minSdk` / `compileSdk` / `targetSdk` | **30 (Android 11)** / **35** / **35** |
| JDK / Gradle / AGP / Kotlin | **17** / **8.10.2** / **8.7.3** / **2.0.21** |
| Container Runtime | **Podman** (`eclipse-temurin:17-jdk-jammy` + Android SDK 35) |

## Quick Start

1. **Build the Podman image** (one-time, ~1.25 GB):
   ```bash
   ./dev build-image
   ```
2. **Build and export the debug APK:**
   ```bash
   ./dev apk
   ```
   Output: `local-artifacts/antigravity-sandbox-debug.apk` (or run `./dev release-apk` for an R8-minified release build).
3. **Run unit tests and Android Lint:**
   ```bash
   ./dev test
   ./dev lint
   ```
4. **Open an interactive container shell:**
   ```bash
   ./dev shell
   ```

All Gradle, Android (`.android/`), and project caches live inside a named Podman volume (`android-gradle-cache`) so no hidden cache directories pollute the project root.

## Installing on Your Android Device

### Option A: Local USB Debugging (`./dev install`)
1. On your phone, enable **Developer options → USB debugging**.
2. Connect via USB and authorize ADB inside Podman:
   ```bash
   ./dev adb devices
   ```
3. Build, install, and launch:
   ```bash
   ./dev install
   ```
   *(If Linux shows `no permissions` under rootless Podman, add a host `udev` rule for your phone's USB vendor ID or use Option B below.)*

### Option B: Wireless Debugging (Android 11+)
Because `./dev` runs ephemeral `--rm` containers, ADB's in-memory wireless connection drops between separate `./dev` invocations. Run pairing, connection, and install inside a single `./dev shell` session:
```bash
./dev shell
adb pair <phone-ip>:<pairing-port>
adb connect <phone-ip>:<debug-port>
gradle --project-cache-dir=/gradle-cache/project-cache installDebug
```

### Option C: Remote ADB Container (Optional)
Create a gitignored `.env.local`:
```bash
REMOTE_HOST="user@host"
REMOTE_SERIAL="DEVICE_SERIAL"
REMOTE_CONTAINER="adb-connector-container"
REMOTE_KEY="${HOME}/.ssh/id_ecdsa"   # optional
```
Then use `./dev remote-status`, `./dev remote-install`, `./dev remote-adb <args...>`, `./dev remote-logcat [args...]`, and `./dev remote-screenshot [file]`.

### Option D: Manual Sideload
Run `./dev apk` and transfer `local-artifacts/antigravity-sandbox-debug.apk` to your phone. Update in-place without uninstalling to preserve your logged-in Google session.

## All `./dev` Commands

```text
./dev build-image               Build the lightweight Podman image
./dev shell                     Open an interactive bash shell inside the container
./dev run <cmd...>              Run an arbitrary command inside the container
./dev apk                       Build the debug APK and copy it to ./local-artifacts/
./dev release-apk               Build the R8-minified release APK and copy it to ./local-artifacts/
./dev test                      Run unit tests (testDebugUnitTest)
./dev lint                      Run Android Lint checks (lintDebug)
./dev install                   Build, install, and launch APK on a locally connected device
./dev wrapper                   Generate ./gradlew wrapper files inside the project
./dev adb <args...>             Run adb inside the container
./dev logcat [args...]          Stream device logs via adb logcat
./dev clean                     Remove project build outputs (keeps Gradle cache volume)
./dev clean-cache               Remove the Gradle cache Podman volume (WARNING: resets debug keystore)
./dev help                      Show usage summary
./dev remote-status             Check remote adb device status (plus optional REMOTE_STATUS_CMD)
./dev remote-install            Build, stream, install, and launch debug APK on the remote device
./dev remote-adb <args...>      Run adb -s <serial> inside the remote connector container
./dev remote-logcat [args...]   Stream remote device logs via adb logcat
./dev remote-screenshot [file]  Capture a PNG screenshot (default: ./local-artifacts/screenshot.png)
```
