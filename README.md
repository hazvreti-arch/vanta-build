# VANTA Android 3.0

VANTA is a native Android media downloader. The interface is built with Jetpack Compose; extraction, queue state, stream merging and file saving run on the phone.

**No VANTA Flask/Render backend and no WebView.** The app does not send media URLs or download tasks to a VANTA server.

## What's new in 3.0

- Redesigned dark interface with a restrained purple palette and subtle motion
- Separate Home, Downloads and Settings screens
- Local persistent download queue and history
- Sticky foreground download service with a partial CPU wake lock
- Recovery after Android reclaims the app process: pending tasks are placed back into the queue when the service or app restarts
- Keeps yt-dlp partial files and reuses the same task ID/output path on retry
- Downloads video and audio streams concurrently, then muxes them locally without re-encoding
- Saves completed files to `Downloads/VANTA`
- Share links into VANTA from compatible Android apps

## Technical details

- Test application ID: `com.vanta.app.v3`
- Minimum Android version: Android 10 (API 29)
- ABI: `arm64-v8a`
- UI: Kotlin + Jetpack Compose
- Extractor: yt-dlp embedded via the community `yt-dlp-android` library
- Muxer: community-maintained FFmpegKit LGPL build
- No VANTA backend is required

The app needs internet access to retrieve media from the original source. Android can still stop processes in exceptional cases, and a user force-stop prevents automatic service restarts until the app is opened again. VANTA stores queue state and keeps partial files so it can attempt to continue the same task after reopening.

The free yt-dlp Android wrapper uses standard HTTP and does not include browser TLS-fingerprint impersonation. Some source sites may reject that connection method or change their extraction formats; no downloader can guarantee every URL. When a source permits access, the app selects the best available format within the chosen resolution limit. Video and audio are fetched in parallel and merged on the device.

For audio-only mode, the app saves the best audio stream in the source format. For video, it attempts MP4 stream-copy muxing and falls back to MKV when required.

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
