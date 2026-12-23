<div align="center">

<img src="docs/q-watch.png" width="100%" alt="007 Q-Watch 2.1 for Wear OS. Black wave dial with a white compass scale and rose-gold chronograph." />

**[The dial](#the-dial)**　 ·　 **[Controls](#controls)**　 ·　 **[Installation](#installation)**　 ·　 **[Technical details](#technical-details)**

</div>

# 007 Q-Watch

A compass chronograph for round Wear OS watches. The white triangle at twelve stays fixed as the compass turns beneath it. Tap the rose-gold dial at three and the bezel becomes a tachymeter. Pause the stopwatch and your heading returns, with the elapsed time still in view.

## The dial

<img src="docs/details.png" width="100%" alt="Close views of the north marker, the rose-gold minute and hour register, and the lunar illumination display." />

**The compass**<br>
Hold the watch level and read your magnetic heading at the triangle. The numbered marks represent tens of degrees, so **12** means **120°**. Move away from magnets and the charging puck before taking a reading. The always-on display holds the last heading until the screen wakes.

**The chronograph**<br>
Two hands at three o’clock count hours and minutes. A marker on the outer scale tracks seconds, while the digital readout below the date shows tenths. To read the tachymeter, time one kilometre or mile. At 30 seconds the marker points to **120**, giving your average speed in kilometres or miles per hour.

**The moon**<br>
The disc at six shows the illuminated portion of the Moon. The percentage is the estimated fraction lit, so a quarter moon reads about **50%**. The calculation runs on the watch.

## Controls

| Gesture | Result |
| --- | --- |
| Tap the right dial | Start, pause or resume the chronograph |
| Tap the large digital time while paused | Reset the chronograph |
| Hold the face and tap **Customize** | Open the on-watch editor |
| Tap a highlighted slot | Choose a complication provider |
| Swipe across the editor | Change the accent, bezel, right dial or seconds arc |

Choose **Rose Gold** for the black wave dial pictured above. The other finishes are **Amber**, **Field Green**, **Ice Blue**, **Alert Red** and **Arctic White**. If you assign a complication to the right dial, switch it back to **Chronograph** to use the stopwatch.

## Installation

This project builds a sideloadable watch face. Version 2.1 was tested on a **Galaxy Watch6 Classic** with a 480 × 480 display. The watch must support AndroidX watch face services.

1. Open the project in Android Studio with Android SDK 36 installed.
2. Enable wireless debugging on your watch and pair it with Android Studio. Check that the watch appears in `adb devices`.
3. From the repository root, build and install the debug version.

```sh
./gradlew :app:installDebug
```

On Windows, use `.\gradlew.bat :app:installDebug`. If several Android devices are connected, select the watch in Android Studio or install the built APK with `adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk`.

**On the watch** — Hold the current watch face, choose **Add watch face**, then select **Tactical Compass**.

<details>
<summary><strong>Heart rate, weather and missing readings</strong></summary>

The built-in heart-rate dial needs wrist contact and heart-rate permission. It takes short measurements while the face is visible and skips new measurements on the charger. After 30 seconds, a saved reading dims and shows its age. After five minutes, two dashes indicate there is no recent sample.

The two small centre slots use providers installed on the watch. To replace a pressure reading with precipitation, open **Customize**, tap the centre-left slot and choose your weather provider’s precipitation complication if available.

</details>

## Technical details

| Component | Implementation |
| --- | --- |
| Platform | Wear OS, minimum API 30, target API 36 |
| Rendering | Kotlin, AndroidX Watch Face and hardware-accelerated Canvas |
| Heading | Rotation vector with geomagnetic fallback and smoothing across magnetic north |
| Stopwatch | Monotonic elapsed time with saved pause state |
| Complications | Four slots, plus a fifth when the chronograph is replaced |

<details>
<summary><strong>Build, test and explore the source</strong></summary>

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Tests cover bearing changes, elapsed-time formatting and lunar phases.

- [Dial rendering and styles](app/src/main/java/com/tacticalcompass/watchface/render)
- [Compass and heart-rate sensors](app/src/main/java/com/tacticalcompass/watchface/sensor)
- [Chronograph](app/src/main/java/com/tacticalcompass/watchface/chrono)
- [Complication providers](app/src/main/java/com/tacticalcompass/watchface/complication)
- [On-watch editor](app/src/main/java/com/tacticalcompass/watchface/editor)
- [Unit tests](app/src/test/java/com/tacticalcompass/watchface)

</details>

---

The black dial and rose-gold register take inspiration from the [OMEGA Seamaster Diver 300M 007 First Light](https://www.omegawatches.com/en-ca/watch-omega-seamaster-diver-300m-co-axial-master-chronometer-chronograph-44-mm-21032445101002). This is an independent Wear OS project, unaffiliated with OMEGA. The illustrations use sample readings.

[Personal-use license](LICENSE) · Commercial use requires a separate written agreement.
