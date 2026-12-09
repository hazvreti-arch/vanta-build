# VANTA Android 3.8.2

VANTA is a native Android media downloader. The interface is built with Jetpack Compose; extraction, queue state, single-stream extraction and file saving run on the phone.

**No VANTA Flask/Render backend and no WebView.** The app does not send media URLs or download tasks to a VANTA server.

## What's new in 3.8.2

- Applies the resolution cap through yt-dlp's `res` sort field, which uses the shorter dimension and therefore treats portrait and landscape video consistently
- Prioritizes H.264 before resolution, reducing the chance of selecting a higher-resolution codec that a phone may decode less smoothly
- Throttles even end-of-stream progress callbacks to avoid repeated persistence and UI updates
- Caches home-screen summary calculations and download-filter counts between unrelated recompositions
- Runs a CI regression check for the portrait-safe format policy and rebuilds when the yt-dlp submodule changes
- Uses versionCode 17 and publishes `VANTA-3.8.2-Android-APK`

## What's new in 3.8.1

- Passes yt-dlp format-sort values as a list and checks the conversion in CI
- Keeps failed downloads visible when completed files are cleared
- Wakes the queue when a new task arrives during a source cooldown
- Separates lightweight navigation summary state from per-screen download state
- Keeps a last-known-good history backup and restores it if the main JSON becomes unreadable
- Fixes save-stage progress so it advances from 97% through the file copy
- Uses versionCode 17 and publishes `VANTA-3.8.2-Android-APK`

## What's new in 3.8.0

- Adds yt-dlp format-sort and format-sort-force option forwarding; value-list handling is corrected in 3.8.1
- Starts the foreground service before every early-return path and closes a queue-idle race
- Preserves active queue items even when download history grows beyond 80 entries
- Avoids clearing saved history if its local JSON cannot be parsed
- Throttles progress persistence and uses lifecycle-aware Compose state collection to reduce unnecessary UI work
- Uses versionCode 15 and publishes `VANTA-3.8.0-Android-APK`

## What's new in 3.7.2

- Treats portrait and landscape dimensions separately so vertical 1080p videos are not incorrectly capped to 720p
- Uses versionCode 14 and publishes `VANTA-3.7.2-Android-APK`

## What's new in 3.7.1

- Caps the default **best** video choice at 1080p for phone-friendly playback
- Adds resolution, codec and bitrate sorting (the bridge list conversion is corrected in 3.8.1)
- Applies the same bitrate-aware selection to manual resolution choices
- Uses versionCode 13 and publishes `VANTA-3.7.1-Android-APK`

## What's new in 3.7.0

- Improves yt-dlp retry and timeout configuration and retains extractor diagnostics
- Applies per-source cooldowns after rate-limit responses
- Uses versionCode 12 and publishes `VANTA-3.7.0-Android-APK`

## What's new in 3.6

- Adds curl_cffi 0.16.3 Android ARM64 wheel so yt-dlp can use its supported browser transport for extractors which request impersonation
- Updates embedded yt-dlp to 2026.12.06
- Keeps conservative retry and per-host cooldown handling
- Keeps the existing Compose interface unchanged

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

VANTA 3.8.2 bundles yt-dlp 2026.12.06 with curl_cffi 0.16.3 for Android ARM64. This enables yt-dlp's supported browser-impersonation transport when an extractor requests it. It does not bypass IP blocks, login walls, private content, or platform rate limits, and no downloader can guarantee every URL. The x86_64 emulator ABI is not included in this build because the published Android curl_cffi wheel is ARM64-only. Video mode now chooses a single format which already contains both audio and video, avoiding a local FFmpeg merge. This is more stable and reduces native memory use, but some sites (including YouTube in many cases) may expose a lower maximum resolution for a combined single-file format than for separate video/audio streams. Audio-only mode saves the best audio stream in the source format.

The download service records its last stage in the local queue so an interrupted task can show where it stopped.

Use the app only for media you own or have permission to download, and follow the source platform's terms and applicable law.

## Build the APK

1. Open the **Actions** tab in this repository.
2. Select **Build VANTA 3.8.2 Android APK**.
3. Open the newest successful run.
4. Download the `VANTA-3.8.1-Android-APK` artifact.
5. Extract the ZIP and install `app-debug.apk`.

The workflow creates a debug-signed APK for device testing, not a Play Store release. Package ID `com.vanta.app.v3` keeps it separate from the earlier test packages.

## Third-party components

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
