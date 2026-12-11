# BiliPai Custom Edition

An Android client for Bilibili based on [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai). This repository maintains a separate package and its own customizations. The current upstream base is 0.13.0 (664).

[简体中文](README.md) · [English](README_EN.md)

## Customizations

- The home feed uses 4:3 covers with play counts, comment counts, and durations. Publish dates are hidden by default. The bottom bar has four tabs for recommendations, activity, history, and the user profile.
- The video page has fewer fullscreen controls and more compact description and comment tabs. Playback gestures vibrate at the start and end.
- Video playback keeps its current audio output in the background while releasing video decoding resources. On return, an extra surface rebind is skipped if a frame has already rendered.

See the [customization record](docs/CUSTOMIZATION_REQUIREMENTS.md) and [changelog](CHANGELOG.md).

## Build and install

With the Android SDK and JDK 21 installed, run these commands on Windows:

- Debug build: `.\gradlew.bat :app:assembleDebug`
- Local installation build: `.\gradlew.bat :app:assembleSmooth`

The installation build supports Android 8.0 and later and uses the package `io.github.bh4gmi.bilipai`. An in-place update requires the same signing certificate as the installed copy. The older `com.android.purebilibili` package can coexist with this build and keeps its own sign-in state.

See the [upstream project](https://github.com/jay3-yy/BiliPai) and the [GPL-3.0 license](LICENSE).
