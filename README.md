# VANTA Android

VANTA is a native Android media downloader. The user interface is built with Jetpack Compose; downloads, queue state, media merging and file saving run on the device.

**There is no dependency on the VANTA Flask website or the Render service.** The app does not load a website in a WebView and does not send download jobs to a VANTA server.

## Features

- Native dark interface with purple accent
- Video and audio download modes
- Best available quality or a selected maximum video resolution
- Local, sequential download queue and saved history
- Foreground notification with progress
- Adaptive video and audio stream downloads, merged on-device
- Saves completed media to `Downloads/VANTA`
- Share links into VANTA from compatible Android apps

## Technical details

- Application ID: `com.vanta.app.debug` for the test build
- Minimum Android version: Android 10 (API 29)
- ABI: `arm64-v8a`
- UI: Kotlin + Jetpack Compose
- Extractor: yt-dlp embedded through the community `yt-dlp-android` library
- Stream muxing: community-maintained FFmpegKit LGPL build

The app needs internet access to retrieve media from the original source. It does not use Render as a proxy or backend. Source websites can change or restrict access; not every URL is guaranteed to work. The bundled free extractor uses the standard HTTP stack and does not include browser TLS-fingerprint impersonation.

The video mode downloads the best available video stream up to the chosen maximum resolution and the best audio stream, then attempts to merge them without re-encoding. It produces MP4 where compatible and falls back to MKV when needed. Audio mode saves the best available audio stream in the source format.

Use the app only for media you own or have permission to download, and follow the source platform's terms and applicable law.

## Build a test APK

1. Open the **Actions** tab in this repository.
2. Select **Build VANTA Standalone APK**.
3. Open the newest successful run.
4. Download the `VANTA-Standalone-Android-APK` artifact.
5. Extract the ZIP and install `app-debug.apk`.

The workflow creates a debug-signed APK for device testing, not a Play Store release. Since the test app uses the package ID `com.vanta.app.debug`, it can be installed alongside the earlier WebView test app.

## Third-party components

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for component names, source links and license information.


Build workflow: `.github/workflows/android-apk.yml` (manual and main-branch CI).
