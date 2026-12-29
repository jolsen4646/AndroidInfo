# AndroidInfo

An Android app that lists everything it can learn about the device it is running on: hardware,
software, and live system state. It asks for a permission only when you tap a row that needs one, and
makes no network requests.

## What it shows

Each section is a collapsible card in one scrolling list. Only **Basics** is open at launch; tap any
other card to open it.

| Section | Contents |
|---|---|
| Basics | Summary: device, Android version, API level, processor, memory, storage (measured usable space, totalled across all storage devices, with the advertised size noted), display, battery, NFC presence and state, developer options, USB debugging and wireless debugging on or off |
| Hardware tests | Every test described under [Hardware tests](#hardware-tests), as far as the device has the hardware |
| Device | Manufacturer, brand, model, board, hardware, SoC, supported ABIs, uptime |
| Operating system | Release, API level, security patch, build details, bootloader, baseband, kernel, runtime |
| Platform components | Google Play services and WebView versions, SDK extension versions, updatable system (Mainline) modules, system shared libraries |
| Security | Security patch and its age, screen lock, encryption, verified boot and bootloader state where readable, keystore and StrongBox, Widevine DRM level, developer options, USB debugging, root indicators |
| CPU | SoC make and model, cores and clusters, core types, features, per-core live frequency, overall load |
| GPU | Vendor, renderer, OpenGL ES version, Vulkan level |
| Memory | Total, used and free (live), advertised RAM, low-memory threshold, swap/zram, heap limits |
| Storage | Per volume: total, used and free (live), filesystem, removable/emulated flags, encryption |
| Displays | Per display: resolution, density, physical size, refresh rates and modes, HDR, colour gamut, cutout |
| Cameras | Per camera: facing, resolution, sensor size, focal length, aperture, ISO, flash, stabilisation, autofocus, capabilities |
| Audio | Output and input devices, microphones, native sample rate and buffer size, low-latency and pro-audio support, spatial audio, volume levels |
| Media codecs | Every video and audio decoder and encoder: format, hardware or software, maximum resolution and frame rate or channels and sample rate |
| Input and haptics | Touchscreen and multi-touch level, every input device (touchscreen, stylus, keyboard, mouse, gamepad), built-in barcode scanner, vibrator capabilities |
| Barcode scanner | Model of the built-in scanner. Shown only where the device's own feature list names one, since Android has no standard way to report it |
| Printers | Document printing support and installed print services, USB printers; with permission: paired Bluetooth printers, which is how payment terminals commonly present a built-in receipt printer |
| USB | USB host support and every attached device: kind, manufacturer, product, ID, USB version, power, interfaces and address; hubs listed separately |
| Biometrics | Fingerprint, face and iris hardware, enrolment status, strength class |
| NFC | Presence, state, card-emulation support, antenna positions and an on-screen antenna locator |
| Location | Location switch, GNSS chip model and year, frequency bands and dual-frequency support, GNSS capabilities, location providers; with permission: position and satellites |
| Network | Active connection type, internet access, metered state, data saver, IP addresses, gateway, DNS, private DNS, MTU, Wi-Fi band, generation, link speed and signal; with permission: Wi-Fi name and access point |
| Cellular / SIM | Phone type, voice/SMS/data capability, SIM slots and state, SIM carrier and country, network operator, network type, signal strength, roaming, eSIM; with permission: phone number, per-SIM details, and the IMEI on Android 9 and older |
| Bluetooth | Presence, on/off, Low Energy features; with permission: device name and paired devices |
| Connectivity | Wi-Fi, Bluetooth, telephony, UWB, USB and infrared support; what little Android reveals about satellite messaging |
| Battery | Level, status, health, temperature, voltage, technology, capacity, cycle count; battery saver and doze state |
| Thermal | Throttling status, headroom, and every temperature sensor the device lets apps read, under the maker's own names |
| Sensors | Every sensor with vendor, range, resolution and power draw |
| System features | The full list of declared system features |

Other behaviour:

- **Live values** (CPU, memory, storage, battery, thermal state, uptime) refresh every 5 seconds while the app is in the foreground.
- **Hot-plug**: displays, cameras, audio devices and input devices that are added or removed, and network
  changes, appear without restarting the app.
- **Improbable readings**: battery and temperature values that can hardly be true, such as a sensor at -40 °C in a
  warm device, are shown as the device reports them and marked "(improbable reading)".
- **Switches**: turning Bluetooth, NFC or location on or off, or plugging in a USB device, is picked up while the app is open.
- **Pull down** at the top of the list to re-read everything at once.
- **Units**: storage is shown in decimal units (1 GB = 1,000,000,000 bytes), as drives are sold and as
  Android Settings reports it; memory is shown in binary units (1 GB = 1024³ bytes), as RAM is sold.
- **Copy**: long-press any row to copy its value.
- **Share**: the top-bar share button exports the whole report as JSON. The format is
  documented in [docs/REPORT_FORMAT.md](docs/REPORT_FORMAT.md) for anyone who wants to read it by program.
- **Save**: the button to the right of Share saves the same JSON as a file. On Android 10 and newer it goes
  straight to the **Download** folder; on older versions Android asks where to put it. Neither needs a permission.

## Permissions: only when you tap

The app never asks for a permission on its own, at install or at launch. Information that needs one
has its own row, in its normal place, reading **Tap to allow … access**. Android's dialog appears only
when you tap such a row. Once you allow it, every row that needed that permission, in every card,
shows the real value and no longer mentions the permission.

**Allow everything at once:** while any row is still waiting for a permission, a small key button
sits in the top bar next to Share. Tapping it asks for every permission the rows still need, one
Android dialog after another; you can refuse any of them. It disappears once nothing is waiting.

Every permission the app uses, with the Android versions it applies to and what it is for, is listed
in one file: `app/src/main/java/com/example/androidinfo/data/AppPermissions.kt`. The gated rows, the
button and the requests are all derived from it, and a unit test fails if the manifest differs.

| Permission | Rows it unlocks |
|---|---|
| Location | Location: position and accuracy; satellites in view and used, per constellation (needs *precise*). Network: Wi-Fi network name and access-point address (needs *precise*) |
| Phone | Cellular / SIM: phone number, per-SIM details; network type (4G / 5G) on Android 12 and older; IMEI on Android 9 and older |
| Nearby devices (Android 12+) | Bluetooth: device name, paired devices. Printers: paired Bluetooth printers. Hardware tests: Bluetooth printer tests |
| Camera | Hardware tests: the *Camera preview* test. Asked for only when you tap that test, never by the key button |
| Microphone | Hardware tests: the *Microphone test*. Asked for only when you tap that test, never by the key button |

- If you choose *approximate* location, Position is shown and the rows needing precise location keep
  their prompt; tapping one offers the upgrade.
- If you refuse twice, Android stops showing the dialog. The rows then read **Blocked in Settings — tap
  to open**, and a tap opens this app's page in Settings.
- If you later revoke a permission in Settings, its rows go back to the prompt.
- The GPS receiver is switched on only while the Location card is open and the app is in front.

Granted without asking (install-time permissions): `NFC`, `USE_BIOMETRIC`, `ACCESS_NETWORK_STATE`,
`ACCESS_WIFI_STATE`, `READ_BASIC_PHONE_STATE` (Android 13+: network type), `BLUETOOTH` (Android 11 and
older), `VIBRATE` (the vibration test).

The app itself sends nothing over the network. The **shared or saved report** (JSON) contains whatever the cards
show: always the device's IP addresses, DNS servers, SIM carrier and attached USB devices, and, for permissions you have
allowed, your position, Wi-Fi network name, phone number, IMEI (Android 9 and older) and paired device names. Rows still waiting
for a permission are listed without a value, marked with the permission they need. Read it before
passing it on. A saved report stays on the device, even after the app is uninstalled, until you delete it; file managers
and anyone who connects the device over USB can read it.

## Hardware tests

Tests that show the hardware works, not only that it is declared. They are together in the **Hardware tests** card,
right below Basics, and each is there only if the device has the hardware.
Nothing runs until you tap it. The camera preview and the microphone test ask for access the first time; a Bluetooth printer uses the
same Bluetooth access as the Printers card, and for a USB printer Android shows its own dialog.

- **Identify displays** shows each display's number, name and resolution on it, over a dimmed
  picture of what was there. It stays until any screen is touched.
- **Test patterns** fills every display at once with plain colours, gradients, a grid and one-pixel lines, for
  finding faulty pixels, banding and cut-off edges. Tap any display for the next one; Back closes the test. A text at
  the bottom says so for the first 3 seconds, and nothing covers the patterns after that. What to look for:
  - Black: bright dots are stuck pixels; bright edges are light leaking in.
  - White: dark dots are dead pixels; look for stains and uneven light.
  - Red, green, blue: dots of another colour are faulty pixels.
  - Grey gradient: even steps above, a smooth change below, no tint of colour.
  - Colour gradient: smooth red, green and blue, without stripes.
  - Grid: the red border shows on all four sides, and the circle is round.
  - Fine lines: sharp lines one pixel wide, without colour or flicker.
- **Touch test**, one for each display, turns the squares of a grid green as they are touched, and counts fingers. Edge
  swipes do not count as Back; hold one finger still for 2 seconds to close it. Meanwhile every other display is
  black with a notice, and touching it closes the test. Without that, touches on a display that mirrors the main one
  would count too.
  On a second display, such as a customer display, these need its consent to show content from apps.
  Android itself may explain how to leave full screen the first time.
- **Camera preview** shows a camera's live picture. Nothing is recorded or saved.
- **Microphone test** shows how loud the sound is now and the loudest so far. Nothing is recorded or saved.
- **Flashlight test** switches a camera's light on and off. It goes off when the test closes.
- **Speaker test** plays a tone that you change while it sounds. On a grid, left and right move it between the
  speakers, and up and down set the pitch, from 50 Hz to 20 kHz; Center goes back to 1 kHz on both sides. The slider
  sets the device's media volume, which goes back to what it was when the test closes. It names the output Android used.
- **Key and scanner test** shows each key with the input device that sent it, and the text a
  barcode scanner types, or copies to the clipboard while the test is open. It cannot see Home and Power, nor scanners that hand over codes in the maker's own way.
- **Vibration test** vibrates until you stop it: steadily, or in short or long pulses. Where the motor has strength
  control, a slider sets it. Where it also has frequency control (Android 16 and later), a grid takes the slider's
  place: up and down set the frequency within the motor's range, left and right the strength, compared with the most the
  motor can do at that frequency. On Android 11 and later, buttons play once each built-in effect (click, tick, …) and
  each building block for effects that the device says it supports, at their normal strength. Android does not tell apps when the vibration settings keep it silent.
- **Test NFC reader** waits up to 30 seconds for a card, then shows its technologies, ID, MIFARE type and
  size, and any stored NDEF text or links. It sends no commands to payment applications and tries no keys
  on protected memory. If a card is already on the reader and is not found, lift it and hold it there again.
- **Live sensor values** shows what every sensor reports while the test is open.
- **Print text test** and **Print image test** send the Android logo to a receipt printer, as ASCII
  characters or as a raster image, using ESC/POS commands. Android cannot say whether a printer
  understands them, and printers rarely confirm anything, so the app says "Sent" and you check the paper.
  Some devices list a built-in printer they do not have. The listing alone cannot reveal that, but the test
  asks a Bluetooth printer about its paper and tells you if it answers that there is none.
- **Open cash drawer** sends a receipt printer the standard command that opens a drawer connected to it. Nothing is
  printed, and the printer does not say whether there is a drawer.
- **Print a test page** opens Android's print dialog, for network printers or saving
  as PDF.

Results appear on screen only. They are not logged and not in the shared report.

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

## Diagnostics

The app never crashes on a reading the device refuses; it shows "Unavailable" or an explanation
instead. To see why, read its log:

```
adb logcat -s AndroidInfo
```

| Level | What it records |
|---|---|
| Error | A card could not be built (a bug in this app), with stack trace |
| Warning | A whole reader failed; an unexpected exception inside a single reading; two sources that disagree (for example settings saying USB debugging is off while the USB configuration includes `adb`) |
| Info | Permission requests and their outcome by group, Settings opened, GPS listening started and stopped, report shared or saved (size only), or why saving failed, hardware tests and whether they succeeded (never what a card said, what was typed or scanned, what a sensor or the microphone picked up, or which printer) |
| Debug | Readings the device refused, as expected on many devices (no permission, no such file), and how long each refresh took. Debug builds only |

Each distinct failure is logged once per run, with the code location or file path and the exception.
**Values read from the device are never logged**: no position, numbers, names, addresses or
identifiers. The logger is `data/AppLog.kt`; `guarded { }` and `SysFs` report to it automatically.

## What Android does not expose

Some details are unavailable to an ordinary app on any Android version. Where a value might be readable on some devices, the app says so rather than
guessing:

- **Memory make, model, type and speed** — no API exists, so the app shows no rows for them.
- **Storage make and model** — read from `/sys/block` where permitted; most devices block it.
- **True CPU utilization** — `/proc/stat` is unreadable from Android 8 onwards. The app then shows an
  estimate based on how far each core's current frequency sits within its range, and labels it as an estimate.
- **Fingerprint sensor type** — only reported when the device publishes an under-display sensor position.
- **Satellite SOS** — there is no public call that says whether a device supports it. Pixel's Satellite SOS
  is a Google app feature, so the Connectivity card can only show whether that app is installed, whether
  the device declares a satellite feature, and whether the current connection is by satellite.
- **Verified boot, bootloader lock and SELinux mode** — read from system properties, which many devices
  hide from apps; the rows appear only where they can be read.
- **Kernel temperature sensors** — `/sys/class/thermal` is blocked on most devices; shown only where readable.
- **USB devices the maker hides** — some devices keep certain built-in USB hardware from ordinary apps. Nothing tells
  the app that something was left out, so the USB card cannot say so.
- **USB serial numbers and connection speed** — a serial number needs a separate permission dialog for each device, so
  the app does not ask; no API reports the speed. The version shown is the USB specification the device declares.
- **Serial number, IMEI and the device's own MAC addresses** — closed to ordinary apps since Android 10, whatever
  permission is granted. On Android 9 and older the Cellular / SIM card shows the IMEI once phone access is allowed.

## Requirements

- Android 6.0 (API 23) or later to run. Android 6 support is intentional and should be kept: do not
  raise `minSdk` above 23 to take a library update (see [Dependency versions](#dependency-versions)).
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
Judge speed with a release build: a debug build scrolls far less smoothly, above all on slower devices.

## Versions and releases

Work happens on the `development` branch. `main` receives it by pull request, for releases only.

The version is `major.minor.patch`, set in one place, `appVersion` in `app/build.gradle.kts`; Android's version code
is worked out from it. Raise *major* when something existing changes in an incompatible way,
*minor* for new features, and *patch* for fixes only. `CHANGELOG.md` lists what changed in each version.
The app shows its version under its title. The report format has a version of its own, see
[docs/REPORT_FORMAT.md](docs/REPORT_FORMAT.md#format-versions).

## Project layout

```
app/src/main/java/com/example/androidinfo/
  MainActivity.kt        single activity, hosts the Compose UI
  data/                  section/group/row models, formatters, DeviceReadings (every reading in one object)
  data/readers/          one reader per area; the only code that touches the system
  data/cards/            one card per section; pure formatting of readings, plus Cards.build
  nfc/                   antenna position to screen coordinate mapping
  tests/                 hardware tests started by a tap: displays, NFC card, receipt printer, document page
  ui/                    screen, rows, antenna overlay, test screens and dialogs, view model, report export, theme
app/src/test/            unit tests for the antenna mapping, /proc/cpuinfo parsing, formatters,
                         the storage total, the Basics card, the permission-row rule, the naming helpers (GNSS bands, codecs,
                         input kinds, patch age), the test print bytes and NDEF decoding, and the rule that cards stay pure
```

### Read once, show many

Every value is read from the device once per refresh and then shown by as many cards as need it:

1. **Readers** (`data/readers/`) are the only code allowed to call Android APIs or read `/proc` and
   `/sys`. Each `read()` returns an immutable snapshot of raw values.
2. **`DeviceReadings`** holds every snapshot. The view model fills it: fast-changing readings every
   5 seconds, the rest on resume and on hardware events.
3. **Cards** (`data/cards/`) turn snapshots into rows. They take no `Context` and make no system calls,
   so a value shown in several cards cannot differ between them.
4. **`Cards.build(readings)`** builds every card from the same `DeviceReadings`.

A unit test (`CardsArePureTest`) scans `data/cards/` and fails if a card reaches for the system.

Each row is guarded separately, and newer APIs are checked against the API level before they are
called, so one failing call never blanks a section. A reader that fails outright leaves its card
in place with the reason shown.

## Dependency versions

The app is built with Kotlin and Jetpack Compose (Material 3), and uses only Google's AndroidX
libraries; JUnit is used for the unit tests and is not packaged into the app.

Android Studio reports newer versions of two libraries. They are deliberately held back, because
the app supports Android 6.0 (API 23) and the newer releases require API 24:

- **Compose BOM `2026.09.00`** — the last one that supports API 23. From `2026.11.01` the Compose
  libraries (first seen in `material3-ripple` 1.5.0) declare a minimum of API 24, and the build
  fails with "minSdkVersion 23 cannot be smaller than version 24". Those releases also need
  Android SDK platform 37.1 to compile against.
- **`androidx.biometric` `1.1.0`** — the next stable release, `1.4.0`, also requires API 24.

Raising `minSdk` to 24 would allow both to be updated, but it would drop Android 6, which the app
is meant to keep supporting for now. Leave these two versions pinned until that decision changes.
Kotlin and the Gradle wrapper do not affect the minimum version and are kept current.

## Tested on

Emulators running API 23, 29, 35 and 37, and a Pixel 10 on API 37. The Location, Network, Cellular, Bluetooth,
Security, Platform components, Audio, Media codecs and Input cards have so far been run on the
emulators only, as have the permission rows.
