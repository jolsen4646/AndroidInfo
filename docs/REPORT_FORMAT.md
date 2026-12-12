# Shared report format

The share button in the top bar sends the whole report as one block of plain text
(`Intent.ACTION_SEND`, MIME type `text/plain`). The text is in `EXTRA_TEXT`; its first line is
repeated in `EXTRA_SUBJECT`. It is produced by `ReportExporter.toText` in
`app/src/main/java/com/example/androidinfo/ui/ReportExporter.kt`, and `ReportFormatTest` fails if
the code stops matching this page.

The format is meant to be read by people first. It is regular enough to parse, with the limits
listed under [What a parser should not assume](#what-a-parser-should-not-assume).

## Example

```
AndroidInfo report: Google Pixel 10

== Basics ==
Device: Google Pixel 10
Android version: 17
API level: 37

== Location ==
GPS / GNSS receiver: Yes
Location switched on: Yes
[Satellites]
In view: 6
Used in fix: 0
[GNSS hardware]
Chip: Android Studio Emulator GPS
Hardware year: 2023

== Network ==
[Addresses]
Interface: wlan0
IP addresses: 2001:db8::1/64; 192.0.2.1/24
```

## Structure

Lines end with `\n`. The encoding is whatever the receiving app uses for the string (UTF-8 when
saved to a file by most apps). The text ends with a newline.

| Line | Form | Meaning |
|---|---|---|
| First line | `AndroidInfo report: <device>` | Title. `<device>` is the Basics card's "Device" value. It is just `AndroidInfo report` if that value is missing. |
| Blank line | empty | Comes before every card, and nowhere else. |
| Card | `== <title> ==` | Starts a card. Cards come in the order the app shows them, each exactly once. |
| Group | `[<title>]` | Starts a group inside the current card. Rows before the first group line belong to an untitled group. |
| Row | `<label>: <value>` | One value. Split at the **first** `: ` (colon, space). |
| Row without value | `<label>` | A row whose value is empty. Rare. |

All of a card's rows are included whether or not the card is expanded on screen.

### Values

- **Several lines become one.** A value shown on several lines in the app is joined with `; `
  (semicolon, space). Example: the IP address list above. A line break in a label becomes a space.
- **Everything is display text.** Numbers come with their units (`30 Mbps down · 12 Mbps up`,
  `-50 dBm`, `7.4 GB`), booleans are `Yes` / `No`, switches are `On` / `Off`. There are no raw values.
- **Missing data is said in words**, never left out or left blank:
  - `Not exposed by Android` — no public way for an app to read it.
  - `Unavailable` — the read exists but returned nothing or failed on this device.
  - Other explanations in plain words, e.g. `Not reported`, `Not supported`,
    `Reported from Android 7 only`.
- **A card that could not be read** has a single row: `Error: Unavailable: <reason>`.

### Rows that are left out

- **Rows waiting for a permission.** A row that reads "Tap to allow … access" or "Blocked in
  Settings" in the app is omitted, so the report never contains prompt text. After the user allows
  the permission the row appears with its value. A consumer can therefore not tell "permission not
  granted" from "row does not exist on this device"; both look like an absent row.
- **Button rows**, such as "Show antenna location".
- **Rows that do not apply to the Android version**, e.g. Wireless debugging before Android 11.

## What a parser should not assume

- **No format version.** There is no version line. Card titles, group titles, labels and value
  wording can change between app versions.
- **Labels are not unique within a card.** The same label can appear in two groups (Cellular / SIM
  has `Country` under both `[SIM]` and `[Registered network]`). Key a row by card + group + label.
- **Some titles carry a count**, e.g. `== Sensors (16) ==`, `[Paired devices (3)]`.
- **Some labels are data**, e.g. sensor names, codec names, paired Bluetooth device names. A device
  the user named with `: ` in it will split in the wrong place.
- **Live values are a snapshot** of the moment Share was tapped (battery level, CPU frequency,
  memory, satellites).
- **The language is English** regardless of the phone's language.

A minimal parser:

```
card = group = None
for line in text.split("\n")[1:]:
    if line == "":                 continue
    if line.startswith("== ") and line.endswith(" =="): card, group = line[3:-3], None
    elif line.startswith("[") and line.endswith("]"):  group = line[1:-1]
    else:
        label, sep, value = line.partition(": ")
        emit(card, group, label, value)      # value is "" for a row without one
```

## Privacy

The report contains whatever the cards show. Always: IP addresses, DNS servers, SIM carrier. Only
after the user has allowed the matching permission: position, Wi-Fi network name and access-point
address, phone number, paired Bluetooth device names. Treat a received report accordingly.
