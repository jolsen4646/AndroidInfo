# Shared report format

The share button in the top bar sends the whole report as one JSON document. It is produced by
`ReportExporter.toJson` in `app/src/main/java/com/example/androidinfo/ui/ReportExporter.kt`, and
`ReportFormatTest` fails if the code stops matching this page.

## How it arrives

An `Intent.ACTION_SEND` with:

| Extra | Content |
|---|---|
| `EXTRA_TEXT` | The JSON document, UTF-8 text. |
| `EXTRA_SUBJECT` | The report title, the same string as `title` inside the document. |

The MIME type is `text/plain`, not `application/json`, so that the report can be sent to any app
that accepts text (mail, chat, notes). The text itself is always valid JSON.

## Example

```json
{
  "format": "androidinfo-report",
  "formatVersion": 1,
  "title": "AndroidInfo report: Google Pixel 10",
  "generatedAt": "2026-12-12T20:25:03Z",
  "cards": [
    {
      "id": "basics",
      "title": "Basics",
      "groups": [
        {
          "title": null,
          "rows": [
            {"label": "Device", "value": "Google Pixel 10"},
            {"label": "Android version", "value": "17"},
            {"label": "Battery", "value": "82% · Charging", "fraction": 0.820}
          ]
        }
      ]
    },
    {
      "id": "network",
      "title": "Network",
      "groups": [
        {
          "title": "Wi-Fi link",
          "rows": [
            {"label": "Network name", "value": null, "needsPermission": "location"},
            {"label": "Band", "value": "5 GHz (5300 MHz)"}
          ]
        },
        {
          "title": "Addresses",
          "rows": [
            {"label": "IP addresses", "value": "2001:db8::1/64\n192.0.2.1/24"}
          ]
        }
      ]
    }
  ]
}
```

## Fields

### Document

| Field | Type | Meaning |
|---|---|---|
| `format` | string | Always `"androidinfo-report"`. Use it to recognise the document. |
| `formatVersion` | integer | `1`. Raised when a change would break a consumer written for the previous shape (a field removed, renamed or given a new meaning). New optional fields do not raise it, so ignore fields you do not know. |
| `title` | string | `AndroidInfo report: <device>`, where `<device>` is the Basics card's "Device" value; `AndroidInfo report` if that is missing. |
| `generatedAt` | string | When Share was tapped: ISO-8601, UTC, to the second. |
| `cards` | array | The cards, in the order the app shows them. All rows are included whether or not a card is expanded on screen. |

### Card

| Field | Type | Meaning |
|---|---|---|
| `id` | string | Stable identifier, unique in the document: `basics`, `device`, `identifiers`, `os`, `location`, `network`, `cellular`, `bluetooth`, … Prefer it to `title` for lookups. |
| `title` | string | The heading shown in the app. Some carry a count, e.g. `Sensors (16)`. |
| `groups` | array | The card's groups, in display order. |

### Group

| Field | Type | Meaning |
|---|---|---|
| `title` | string or null | The group heading. `null` for the untitled group at the top of a card. Some carry a count, e.g. `Paired devices (3)`. |
| `rows` | array | The rows, in display order. May be empty. |

### Row

| Field | Type | Present | Meaning |
|---|---|---|---|
| `label` | string | always | The row's label. |
| `value` | string or null | always | The text the app shows. Lines of a multi-line value are separated by `\n`. `null` only when `needsPermission` is present. |
| `needsPermission` | string | only on locked rows | The row exists on this device but the user has not allowed the permission it needs: `location`, `phone` or `bluetooth`. A row waiting for *precise* location also says `location`. |
| `fraction` | number | only on rows with a usage bar | 0 to 1, three decimals: the filled part of the bar (battery level, volume levels, and similar). |

## Values

- **Everything is display text.** Numbers come with their units (`30 Mbps down · 12 Mbps up`,
  `-50 dBm`, `7.4 GB`), booleans are `Yes` / `No`, switches are `On` / `Off`. Apart from
  `fraction` there are no raw numeric values.
- **Missing data is said in words**, never left blank:
  - `Not exposed by Android` — no public way for an app to read it.
  - `Unavailable` — the read exists but returned nothing or failed on this device.
  - Other explanations in plain words, e.g. `Not reported`, `Not supported`,
    `Reported from Android 7 only`.
- **A card that could not be read** has one group with one row: label `Error`, value
  `Unavailable: <reason>`.
- **The language is English** regardless of the phone's language.

## Rows that are left out

- **Button rows**, such as "Show antenna location".
- **Rows that do not apply to the Android version**, e.g. Wireless debugging before Android 11.

Rows waiting for a permission are *not* left out: they appear with `"value": null` and
`needsPermission`, so a consumer can tell "not allowed" from "does not exist on this device".

## What a consumer should not assume

- **Labels are not unique within a card.** The same label can appear in two groups (Cellular / SIM
  has `Country` under both `SIM` and `Registered network`). Key a row by card `id` + group `title`
  + `label`.
- **Labels, group titles and value wording can change** between app versions without a new
  `formatVersion`; card `id`s and the field names above will not.
- **Some labels are data**, e.g. sensor names, codec names, paired Bluetooth device names.
- **Live values are a snapshot** of the moment in `generatedAt` (battery level, CPU frequency,
  memory, satellites).

Reading a value:

```js
const report = JSON.parse(text);
if (report.format !== "androidinfo-report" || report.formatVersion !== 1) throw new Error("unknown report");
const row = (cardId, groupTitle, label) =>
  report.cards.find(c => c.id === cardId)
    ?.groups.find(g => g.title === groupTitle)
    ?.rows.find(r => r.label === label);
row("basics", null, "Device")?.value;          // "Google Pixel 10"
row("network", "Wi-Fi link", "Network name");  // { value: null, needsPermission: "location" } until allowed
```

## Privacy

The report contains whatever the cards show. Always: IP addresses, DNS servers, SIM carrier, and the
identifiers the device gives to apps (the `identifiers` card: device name, boot ID, Android ID,
Widevine ID; on old Android versions also serial number and Wi-Fi MAC address). Only
after the user has allowed the matching permission: position, Wi-Fi network name and access-point
address, phone number, paired Bluetooth device names, and on Android 9 and older IMEI and SIM serial.
Treat a received report accordingly.

Note that `Android ID` and `Widevine device ID` are different in every app, so they identify this
app's install on the device, not the device itself; do not match them against values from another app.
