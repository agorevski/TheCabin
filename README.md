# The Cabin: Last Light

An offline Android puzzle adventure written in Kotlin. A dark hearth, a silent radio, and a lookout beacon stand between you and rescue. Read the room, inspect its clue, and work the controls by touch. Your progress is saved on the device.

## Run on Android

Open `android/` in Android Studio, or build from a terminal with JDK 17 and Android SDK Platform 35:

```sh
cd android
./gradlew testDebugUnitTest assembleDebug
adb -s <device-serial> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <device-serial> shell am start -n dev.thecabin.game/.MainActivity
```

Requires Android 6.0 (API 23) or newer. Gameplay needs no account, microphone, or network permission.

This is a new, standalone campaign, not a port of the voice parser or the five original story packs. The [legacy .NET edition](README-legacy.md) remains in this repository.
