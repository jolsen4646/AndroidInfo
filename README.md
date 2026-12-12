# AndroidInfo

An Android app that lists everything it can learn about the device it is running on: hardware,
software, and live system state. It needs no runtime permissions and makes no network requests.

## What it shows

Each section is a collapsible card in one scrolling list. Only **Basics** is open at launch; tap any
other card to open it.

| Section | Contents |
|---|---|
| Basics | Summary: device, Android version, API level, processor, memory, storage (measured usable space, totalled across all storage devices, with the advertised size noted), display, battery, NFC presence and state |
| Device | Manufacturer, brand, model, board, hardware, SoC, supported ABIs, uptime |
| Operating system | Release, API level, security patch, build details, bootloader, baseband, kernel, runtime |
| CPU | SoC make and model, cores and clusters, core types, features, per-core live frequency, overall load |
| Memory | Total, used and free (live), advertised RAM, low-memory threshold, swap/zram, heap limits |
| Storage | Per volume: total, used and free (live), filesystem, removable/emulated flags, encryption |
| Displays | Per display: resolution, density, physical size, refresh rates and modes, HDR, colour gamut, cutout |
| Cameras | Per camera: facing, resolution, sensor size, focal length, aperture, ISO, flash, stabilisation, autofocus, capabilities |
| Biometrics | Fingerprint, face and iris hardware, enrolment status, strength class |
| NFC | Presence, state, card-emulation support, antenna positions and an on-screen antenna locator |
| Battery | Level, status, health, temperature, voltage, technology, capacity, cycle count |
| GPU | Vendor, renderer, OpenGL ES version, Vulkan level |
| Sensors | Every sensor with vendor, range, resolution and power draw |
| Connectivity | Wi-Fi, Bluetooth, telephony, UWB, USB and infrared support |
| System features | The full list of declared system features |

Other behaviour:

- **Live values** (CPU, memory, storage, battery, uptime) refresh once a second while the app is in the foreground.
- **Hot-plug**: displays and cameras that are added or removed appear without restarting the app.
- **Units**: storage is shown in decimal units (1 GB = 1,000,000,000 bytes), as drives are sold and as
  Android Settings reports it; memory is shown in binary units (1 GB = 1024³ bytes), as RAM is sold.
- **Copy**: long-press any row to copy its value.
- **Share**: the top-bar share button exports the whole report as plain text.

## NFC antenna locator

On Android 14 and later, where the manufacturer has supplied the data, the NFC section lists each
antenna's position. Tapping **Show antenna location** dims the screen and draws a pulsating blue NFC
logo at the point on the screen that sits over the antenna. Tap anywhere, or press Back, to dismiss it.

The platform reports antenna positions in millimetres from the top-left of the device body. The app
converts them to pixels using the display's reported density and assumes the screen is centred in
the body, so the marker is accurate to within a few millimetres. If an antenna lies outside the
screen area, the marker is pinned to the nearest edge and the caption says so.

Debug builds add a **Preview antenna locator** row with a sample position on devices that report no
antenna, so the overlay can be tried on an emulator. Release builds never show it.

## What Android does not expose

Some details are unavailable to an ordinary app on any Android version. Where a value might be readable on some devices, the app says so rather than
guessing:

- **Memory make, model, type and speed** — no API exists, so the app shows no rows for them.
- **Storage make and model** — read from `/sys/block` where permitted; most devices block it.
- **True CPU utilisation** — `/proc/stat` is unreadable from Android 8 onwards. The app then shows an
  estimate based on how far each core's current frequency sits within its range, and labels it as an estimate.
- **Fingerprint sensor type** — only reported when the device publishes an under-display sensor position.
- **Serial number, IMEI and MAC addresses** — need privileged access, and are deliberately out of scope.

## Requirements

- Android 6.0 (API 23) or later to run
- Android Studio with Android SDK platform 37 and JDK 11 or later to build

## Build and run

```
./gradlew assembleDebug        # build the debug APK
./gradlew installDebug         # install it on a connected device or emulator
./gradlew testDebugUnitTest    # run the unit tests
./gradlew lintDebug            # run lint
```

On Windows use `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`.

`./gradlew assembleRelease` produces an unsigned APK; add a signing configuration before distributing it.

## Project layout

```
app/src/main/java/com/example/androidinfo/
  MainActivity.kt        single activity, hosts the Compose UI
  data/                  section/group/row models, formatters, DeviceReadings (every reading in one object)
  data/readers/          one reader per area; the only code that touches the system
  data/cards/            one card per section; pure formatting of readings, plus Cards.build
  nfc/                   antenna position to screen coordinate mapping
  ui/                    screen, rows, antenna overlay, view model, report export, theme
app/src/test/            unit tests for the antenna mapping, /proc/cpuinfo parsing, formatters,
                         the storage total, the Basics card, and the rule that cards stay pure
```

### Read once, show many

Every value is read from the device once per refresh and then shown by as many cards as need it:

1. **Readers** (`data/readers/`) are the only code allowed to call Android APIs or read `/proc` and
   `/sys`. Each `read()` returns an immutable snapshot of raw values.
2. **`DeviceReadings`** holds every snapshot. The view model fills it: fast-changing readings once a
   second, the rest on resume and on hardware events.
3. **Cards** (`data/cards/`) turn snapshots into rows. They take no `Context` and make no system calls,
   so a value shown in several cards cannot differ between them.
4. **`Cards.build(readings)`** builds every card from the same `DeviceReadings`.

A unit test (`CardsArePureTest`) scans `data/cards/` and fails if a card reaches for the system.

Each row is guarded separately, and newer APIs are checked against the API level before they are
called, so one failing call never blanks a section. A reader that fails outright leaves its card
in place with the reason shown.

## Dependency versions

The app is built with Kotlin and Jetpack Compose (Material 3). Two libraries are pinned below their
latest releases because newer versions require API 24:

- Compose BOM `2026.09.00`
- `androidx.biometric` `1.1.0`

Raising `minSdk` to 24 would allow both to be updated.

## Tested on

Emulators running API 23, 29, 35 and 37, and a Pixel 10 on API 37.
