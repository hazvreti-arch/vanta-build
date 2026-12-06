# VANTA Android 3.1

VANTA is a native Android media downloader. The interface is built with Jetpack Compose; extraction, queue state, single-stream extraction and file saving run on the phone.

**No VANTA Flask/Render backend and no WebView.** The app does not send media URLs or download tasks to a VANTA server.

## What's new in 3.1

- Redesigned dark interface with a restrained purple palette and subtle motion
- Separate Home, Downloads and Settings screens
- Local persistent download queue and history
- Sticky foreground download service with a partial CPU wake lock
- Recovery after Android reclaims the app process: pending tasks are placed back into the queue when the service or app restarts
- Keeps yt-dlp partial files and reuses the same task ID/output path on retry
- Uses one combined audio/video source stream for video downloads; no local muxing step
- Saves completed files to `Downloads/VANTA`
- Share links into VANTA from compatible Android apps

## Technical details

- Test application ID: `com.vanta.app.v3`
- Minimum Android version: Android 10 (API 29)
- ABI: `arm64-v8a`
- UI: Kotlin + Jetpack Compose
- Extractor: yt-dlp embedded via the community `yt-dlp-android` library
- No FFmpeg/FFmpegKit dependency is shipped; video is saved as the source's combined A/V format
- No VANTA backend is required

The app needs internet access to retrieve media from the original source. Android can still stop processes in exceptional cases, and a user force-stop prevents automatic service restarts until the app is opened again. VANTA stores queue state and keeps partial files so it can attempt to continue the same task after reopening.

The free yt-dlp Android wrapper uses standard HTTP and does not include browser TLS-fingerprint impersonation. Some source sites may reject that connection method or change their extraction formats; no downloader can guarantee every URL. Video mode now chooses a single format which already contains both audio and video, avoiding a local FFmpeg merge. This is more stable and reduces native memory use, but some sites (including YouTube in many cases) may expose a lower maximum resolution for a combined single-file format than for separate video/audio streams. Audio-only mode saves the best audio stream in the source format.

The download service records its last stage in the local queue so an interrupted task can show where it stopped.

Use the app only for media you own or have permission to download, and follow the source platform's terms and applicable law.

## Build the APK

1. Open the **Actions** tab in this repository.
2. Select **Build VANTA Standalone APK**.
3. Open the newest successful run.
4. Download the `VANTA-Standalone-Android-APK` artifact.
5. Extract the ZIP and install `app-debug.apk`.

The workflow creates a debug-signed APK for device testing, not a Play Store release. Package ID `com.vanta.app.v3` keeps it separate from the earlier test packages.

## Third-party components

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
