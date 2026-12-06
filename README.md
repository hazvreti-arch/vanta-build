# VANTA Android

This repository wraps the existing VANTA website in an installable Android app.

- Website: https://vantabuild.onrender.com
- Android application ID: `com.vanta.app`
- Minimum Android version: Android 6.0 (API 23)

## Build an APK

1. Open the **Actions** tab in this GitHub repository.
2. Select **Build VANTA APK**.
3. Press **Run workflow**.
4. When the workflow finishes, open its run and download the `VANTA-Android-APK` artifact.
5. Extract the ZIP and install `app-debug.apk` on your Android phone.

The app uses the existing website interface and backend. Completed downloads are handed to Android Download Manager and saved in Downloads.

This workflow creates a debug-signed APK for testing, not a Play Store release.
