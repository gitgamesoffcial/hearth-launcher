# Hearth

A fast, quiet home screen for Android TV, Google TV and Android phones that
feels a little like a game console front end: dark navy, one accent colour, big
focusable tiles, and a recently-used row.

Hearth is a launcher, not a store. It lists the apps already on your device and
opens them. It collects nothing and sends nothing anywhere.

## Features

- Registers as a HOME app, so you can pick it as your default launcher
- Lists every app that has a launcher entry, no hardcoded package names
- Recently-used row, newest first
- Full D-pad focus graph (left/right stay in the row, up/down stay in the column)
- Works on TV remotes and on touchscreens; banner and icon are vector assets
- Theme: navy `#0B0F15` to `#141B25`, cyan accent `#38BDF8`

## Build

Open the project folder in Android Studio and run it, or from a shell:

```bash
gradle :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

This repo does not commit `gradle/wrapper/gradle-wrapper.jar` (a binary). If you
want `./gradlew` to work locally, run this once:

```bash
gradle wrapper --gradle-version 8.11.1
```

Requirements: JDK 17, Android SDK 35. AGP 8.10.1, Kotlin 2.1.0, Gradle 8.11.1.

## Install on a TV

1. Turn on developer options and USB/network debugging on the TV.
2. Connect over ADB: `adb connect <tv-ip>:5555`.
3. Install: `adb install -r app-debug.apk`.
4. Press HOME and choose Hearth, or set it under Settings, Apps, Default apps.

To go back to the stock launcher, choose it again in the same place. Nothing is
modified or removed.

## License

MIT. See [LICENSE](LICENSE).
