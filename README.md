<div align="center">

<img src="docs/q-watch.png" width="100%" alt="007 Q-Watch Classic for Wear OS. Black wave dial with a white compass scale and rose-gold chronograph." />

**[Downloads](#downloads)**　 ·　 **[Controls](#controls)**　 ·　 **[Installation](#installation)**　 ·　 **[Technical details](#technical-details)**

</div>

# 007 Q-Watch

## Downloads

**[Download 007 for Wear OS 5–7](https://github.com/darkpowerxo/007/releases/download/v2.2.0/007-WearOS-2.2.0.apk)**　 ·　 [Optional 007 Tools](https://github.com/darkpowerxo/007/releases/download/v2.2.0/007-Tools-2.2.0.apk)　 ·　 [All files and checksums](https://github.com/darkpowerxo/007/releases/tag/v2.2.0)

Install **007-WearOS** on the watch. The face works on its own. Add **007-Tools** for a live magnetic compass and stopwatch, then tap the rose-gold dial at three o’clock. The compass scale on the face itself is fixed.

| Download | What it does |
| --- | --- |
| [007-WearOS-2.2.0.apk](https://github.com/darkpowerxo/007/releases/download/v2.2.0/007-WearOS-2.2.0.apk) | Round Watch Face Format 2 dial. Includes a 24-hour clock, date, analog local time, battery, temperature or steps, moon phase and a customizable short-text complication. |
| [007-Tools-2.2.0.apk](https://github.com/darkpowerxo/007/releases/download/v2.2.0/007-Tools-2.2.0.apk) | Optional watch app. Shows magnetic heading and a stopwatch with start, pause, resume and reset. Requires a suitable sensor for heading. |
| [007-Classic-2.2.0.apk](https://github.com/darkpowerxo/007/releases/download/v2.2.0/007-Classic-2.2.0.apk) | Alternate legacy face with the rotating bezel, integrated chronograph and six finishes. Only for watches that still allow AndroidX watch face services. |

### December 2026 compatibility

**Tested on Galaxy Watch6 Classic** with Wear OS 6. The signed Wear OS face and Tools were tested together. Classic was tested as a development build.

The modern edition targets round Wear OS 5 or later watches. These models meet the platform requirement, but have not been individually tested.

- [Samsung Galaxy Watch9 and Galaxy Watch Ultra2](https://news.samsung.com/us/samsung-galaxy-watch-ultra2-watch9-health-companion/)
- [Google Pixel Watch 5, both sizes](https://store.google.com/us/product/pixel_watch_5_specs?hl=en-US)
- [OnePlus Watch 4](https://www.oneplus.com/mm/oneplus-watch-4/specs)

Use the modern edition on Galaxy Watch7, Watch8, Watch8 Classic, Watch Ultra and Pixel Watch 3 or 4 running Wear OS 5 or later as well. Provider availability, sensors and sideloading policies vary by model and region. These APKs do not run on Apple Watch, Garmin or other non-Wear OS platforms. [Google’s format requirements](https://developer.android.com/training/wearables/wff) explain why the two editions differ.

## The dial

The artwork below shows the Classic edition. The modern edition keeps the same wave dial and opens its instruments in Tools.

<img src="docs/details.png" width="100%" alt="Close views of the north marker, the rose-gold minute and hour register, and the lunar illumination display." />

**Classic compass**<br>
Hold the watch level and read your magnetic heading at the triangle. The numbered marks represent tens of degrees, so **12** means **120°**. Move away from magnets and the charging puck before taking a reading. The always-on display holds the last heading until the screen wakes.

**Classic chronograph**<br>
Two hands at three o’clock count hours and minutes. A marker on the outer scale tracks seconds, while the digital readout below the date shows tenths. To read the tachymeter, time one kilometre or mile. At 30 seconds the marker points to **120**, giving your average speed in kilometres or miles per hour.

**The moon**<br>
The disc at six shows the illuminated portion of the Moon. The percentage is the estimated fraction lit, so a quarter moon reads about **50%**. The calculation runs on the watch.

## Installation

Install the APK **on the watch**. You do not need Android Studio or the source code.

1. Download the Wear OS APK above. Download Tools too if you want the compass and stopwatch.
2. Install [Android SDK Platform Tools](https://developer.android.com/tools/releases/platform-tools) on your computer. Connect the watch and computer to the same Wi-Fi network.
3. On the watch, enable Developer options, then **ADB debugging** and **Wireless debugging**. Open **Pair new device**.
4. Open a terminal in the download folder with `adb` on your PATH. Replace the example host and ports below. Use the pairing port from the code screen first and the connection port from the main Wireless debugging screen second. Enter the code when prompted.

```sh
adb pair WATCH_IP:PAIRING_PORT
adb connect WATCH_IP:CONNECTION_PORT
adb -s WATCH_IP:CONNECTION_PORT install -r 007-WearOS-2.2.0.apk
```

For the optional instruments, run this additional command.

```sh
adb -s WATCH_IP:CONNECTION_PORT install -r 007-Tools-2.2.0.apk
```

Hold the current face, tap **Add watch face**, then select **007 Q-Watch**. Launch **007 Tools** from the app list if the right-dial shortcut is unavailable. Turn off wireless and ADB debugging after installation. [Wear OS pairing guide](https://developer.android.com/training/wearables/get-started/debugging).

For Classic, substitute `007-Classic-2.2.0.apk` in the install command and select **Tactical Compass**. An existing debug build may have a different signature. Uninstalling it clears its local settings, so keep the existing build if you need those settings. The modern face and Tools use separate package IDs.

## Controls

### Modern controls

Tap the date for the calendar, the battery percentage for battery status, or the right dial for Tools. Hold the face and use **Customize** to change the left complication. Weather falls back to steps when temperature data is unavailable. The moon percentage is an estimate based on the lunar day.

### Classic controls

| Gesture | Result |
| --- | --- |
| Tap the right dial | Start, pause or resume the chronograph |
| Tap the large digital time while paused | Reset the chronograph |
| Hold the face and tap **Customize** | Open the on-watch editor |
| Tap a highlighted slot | Choose a complication provider |
| Swipe across the editor | Change the accent, bezel, right dial or seconds arc |

Choose **Rose Gold** for the black wave dial pictured above. The other finishes are **Amber**, **Field Green**, **Ice Blue**, **Alert Red** and **Arctic White**. If you assign a complication to the right dial, switch it back to **Chronograph** to use the stopwatch.

<details>
<summary><strong>Classic heart rate, weather and missing readings</strong></summary>

The built-in heart-rate dial needs wrist contact and heart-rate permission. It takes short measurements while the face is visible and skips new measurements on the charger. After 30 seconds, a saved reading dims and shows its age. After five minutes, two dashes indicate there is no recent sample.

The two small centre slots use providers installed on the watch. To replace a pressure reading with precipitation, open **Customize**, tap the centre-left slot and choose your weather provider’s precipitation complication if available.

</details>

## Technical details

The [modern XML face](modern/src/main/res/raw/watchface.xml) has no executable code. The [Tools activity](tools/src/main/java/com/tacticalcompass/tools/Instruments.kt) and Classic share [heading and stopwatch logic](shared/src/main/java/com/tacticalcompass/watchface). The table describes Classic.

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
./gradlew :modern:assembleRelease :tools:assembleRelease :app:assembleRelease :app:testDebugUnitTest
```

Unsigned builds appear under each module’s `build/outputs/apk/release/` directory. Sign with your own Android key before sideloading. Build the modern face in release mode to strip generated code. Tests cover bearing changes, elapsed-time formatting and lunar phases.

- [Dial rendering and styles](app/src/main/java/com/tacticalcompass/watchface/render)
- [Heart-rate sampling](app/src/main/java/com/tacticalcompass/watchface/sensor)
- [Chronograph](shared/src/main/java/com/tacticalcompass/watchface/chrono)
- [Complication providers](app/src/main/java/com/tacticalcompass/watchface/complication)
- [On-watch editor](app/src/main/java/com/tacticalcompass/watchface/editor)
- [Unit tests](app/src/test/java/com/tacticalcompass/watchface)

</details>

---

The black dial and rose-gold register take inspiration from the [OMEGA Seamaster Diver 300M 007 First Light](https://www.omegawatches.com/en-ca/watch-omega-seamaster-diver-300m-co-axial-master-chronometer-chronograph-44-mm-21032445101002). This is an independent Wear OS project, unaffiliated with OMEGA. The illustrations use sample readings.

[Personal-use license](LICENSE) · Commercial use requires a separate written agreement.
