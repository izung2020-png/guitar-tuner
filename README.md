# Guitar Tuner 🎸

A simple Android guitar tuner built with Java and Android SDK.

## Features
- Detects the pitch through the phone microphone.
- Shows the nearest musical note, measured frequency (Hz), and tuning offset (cents).
- Indicates whether the string is flat (tighten) or sharp (loosen).
- Standard guitar tuning reference: E2, A2, D3, G3, B3, E4.

## Build APK
The project is built automatically by GitHub Actions when code is pushed to `main`.

1. Open the **Actions** tab in this repository.
2. Select **Build Android APK**.
3. Download the artifact named **Guitar-Tuner-APK** after the workflow succeeds.

The debug APK is also generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Run locally
Open this repository in Android Studio, allow Gradle sync, then run the app on an Android phone. Grant microphone permission when prompted.

## Notes
- Use a quiet environment and play one string at a time.
- Keep the phone microphone near the guitar.
- This is a basic tuner; background noise and phone microphone quality can affect readings.
