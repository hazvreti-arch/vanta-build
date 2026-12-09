# Third-party notices

VANTA includes third-party open-source components. Their respective copyright
and license terms continue to apply.

## yt-dlp-android

- Project: https://github.com/ffmpegkit-maintained/yt-dlp-android
- Artifact: `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2`
- License: MIT
- License text: https://github.com/ffmpegkit-maintained/yt-dlp-android/blob/main/LICENSE

This library bundles yt-dlp, CPython and supporting components. Their own
licenses and notices are included by the dependency and remain applicable.

## Media muxing

VANTA does not bundle or invoke FFmpeg/FFmpegKit. Video downloads use a single
source format that already contains audio and video, so the app does not run a
local stream-muxing or re-encoding step.

## AndroidX and Jetpack Compose

AndroidX and Jetpack Compose dependencies are distributed under their
respective Android Open Source Project licenses. See:
https://developer.android.com/jetpack/androidx

## curl_cffi

- Project: https://github.com/lexiforest/curl_cffi
- Package: `curl_cffi==0.16.3`
- License: MIT
- License text: https://github.com/lexiforest/curl_cffi/blob/main/LICENSE

The Android ARM64 wheel includes the curl-impersonate transport libraries and
their upstream notices. See the wheel metadata and bundled license files for
the complete third-party component notices.
