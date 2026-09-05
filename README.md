# 007 Q-watch

A Wear OS watch face project for round smartwatches, built around a live compass bezel, a stopwatch sub-dial, and custom complication support.

![Dial preview](app/src/main/res/drawable-nodpi/preview.png)

## Overview

This project is an Android Wear watch face designed for sideloading on supported Galaxy Watch hardware. The main dial uses a rotating compass rose instead of a fixed set of clock markers, making the heading visually clear at a glance.

### Included features

- Live magnetic compass bezel
- Stopwatch / chronograph sub-dial
- Customizable dial accent colours
- Complication support for weather, moon phase, and heart rate
- Round-display-first layout tuned for Samsung Galaxy Watch screens

## Compatibility

- Min SDK: 30
- Target SDK: 36
- Wear OS 3.5+ / modern Galaxy Watch devices
- Round watch displays only
- Requires a geomagnetic sensor for live heading updates

## Build

Requires Android Studio and the Android SDK with platform 36.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

## Install on a watch

1. Enable Developer options on the watch.
2. Turn on ADB debugging and Wi-Fi debug mode.
3. Pair and connect the watch from your computer.
4. Run:

```bash
adb pair <watch-ip>:<pairing-port>
adb connect <watch-ip>:5555
./gradlew installDebug
```

Then long-press the current watch face and select this one from the list.

## Project layout

```text
app/
  src/main/java/com/tacticalcompass/watchface/
    CompassWatchFaceService.kt
    Slots.kt
    render/
    sensor/
    chrono/
    complication/
    editor/
    util/
```

## Notes

- This project is intended for learning, experimentation, and local sideloading on supported Wear OS devices.
- Google Play no longer accepts legacy watch faces of this type for submission; this app is meant for direct installation rather than store distribution.
- The source is kept free of personal credentials, machine-specific paths, and user data.

## License

This project is released under a custom personal-use license. Individuals may use, run, and modify the project for personal, non-commercial purposes. Commercial use, including monetizing, selling, licensing, or distributing it for profit, is not allowed without a separate paid commercial license from the author.

For the full legal text, see [LICENSE](LICENSE).

### Commercial licensing

If a company or other organization wants to use this project in a commercial product, service, or revenue-generating workflow, they must contact the author and obtain a separate commercial license before doing so.
