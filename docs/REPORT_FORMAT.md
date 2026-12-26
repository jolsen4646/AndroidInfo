# Shared report format

The share and save buttons in the top bar export the whole report as one JSON document. It is produced by
`ReportExporter.toJson` in `app/src/main/java/com/example/androidinfo/ui/ReportExporter.kt`, and
`ReportFormatTest` fails if the code stops matching this page.

## How it arrives

**Shared:** an `Intent.ACTION_SEND` with:

| Extra | Content |
|---|---|
| `EXTRA_TEXT` | The JSON document, UTF-8 text. |
| `EXTRA_SUBJECT` | The report title, the same string as `title` inside the document. |

The MIME type is `text/plain`, not `application/json`, so that the report can be sent to any app
that accepts text (mail, chat, notes). The text itself is always valid JSON.

**Saved:** a UTF-8 file of type `application/json`, named `androidinfo-<device>-<yyyyMMdd>-<HHmmss>.json` in local
time, with other characters than letters, digits, `-` and `_` in the device name replaced by `-`. On Android 10 and
newer it is in the shared Download folder; on older versions the user chooses the folder and can change the name.
Recognise a report by its `format` field, not by its file name.

## Example

```json
{
  "format": "androidinfo-report",
  "formatVersion": 1,
  "title": "AndroidInfo report: Acme Model 1",
  "generatedAt": "2026-12-12T20:25:03Z",
  "cards": [
    {
      "id": "basics",
      "title": "Basics",
      "groups": [
        {
          "title": null,
          "rows": [
            {"label": "Device", "value": "Acme Model 1"},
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
| `formatVersion` | integer | The version of this format, now `1`. See [Format versions](#format-versions). |
| `title` | string | `AndroidInfo report: <device>`, where `<device>` is the Basics card's "Device" value; `AndroidInfo report` if that is missing. |
| `generatedAt` | string | When the report was shared or saved: ISO-8601, UTC, to the second. |
| `cards` | array | The cards, in the order the app shows them. All rows are included whether or not a card is expanded on screen. |

### Card

| Field | Type | Meaning |
|---|---|---|
| `id` | string | Stable identifier, unique in the document: `basics`, `device`, `os`, `location`, `network`, `cellular`, `bluetooth`, `printers`, `usb`, `battery`, `thermal`, … Prefer it to `title` for lookups. |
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

## Format versions

The report has a version of its own, independent of the app's version. It goes up by one with every change of
structure or format, whether or not existing consumers can still read the report:

- a field added, removed, renamed or given a new meaning, or a new `needsPermission` value
- a card added or removed, or rows moved to another card
- values written in another way: units, numbers, dates and times, separators, or the fixed phrases under [Values](#values)
- another file type, encoding or file name pattern

New or removed rows within a card, and the wording of labels and descriptions, are content and can change without a
new version.

| Version | Since app version | Change |
|---|---|---|
| 1 | 1.0.0 | The format described here. |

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

## What is left out

- **The Barcode scanner card** (`scanner`), on devices whose feature list names no scanner. It is the
  only card with information that can be missing.
- **The Hardware tests card**, always: it holds only buttons. Test results are never in the report.
- **Button rows** in other cards, such as "Show antenna location", and groups that hold nothing else.
- **Rows that do not apply to the Android version**, e.g. Wireless debugging before Android 11.

Rows waiting for a permission are *not* left out: they appear with `"value": null` and
`needsPermission`, so a consumer can tell "not allowed" from "does not exist on this device".

## What a consumer should not assume

- **Labels are not unique within a card.** The same label can appear in two groups (Cellular / SIM
  has `Country` under both `SIM` and `Registered network`). Card `id` + group `title`
  + `label` identifies most rows, but not where labels or group titles come from the hardware: two
  identical USB devices give two groups with the same title, and two unnamed hubs give two `USB hub`
  rows in one group. Go through all the groups and rows of such a card instead of taking the first match.
- **Labels, group titles and descriptions can change** between app versions without a new
  `formatVersion`; the fields above, the set of cards and the way values are written will not.
- **Rows can move to another card**, with a new `formatVersion`. In reports made before app version 1.0.0, thermal status,
  headroom and the temperature sensors can be in the `battery` card, although those also say version 1.
- **Some labels and group titles are data**, e.g. sensor names, temperature sensor names, codec names, paired Bluetooth device
  names, and the USB card's group titles, which are product names.
- **A reading can be marked as improbable**: battery and temperature values that can hardly be true keep
  the device's value, followed by ` (improbable reading)`, e.g. `-40.0 °C (improbable reading)`.
- **The USB list may be incomplete.** Some makers hide built-in USB devices from ordinary apps, and
  nothing in the report can show that.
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
row("basics", null, "Device")?.value;          // "Acme Model 1"
row("network", "Wi-Fi link", "Network name");  // { value: null, needsPermission: "location" } until allowed
```

## Privacy

The report contains whatever the cards show. Always: IP addresses, DNS servers, SIM carrier,
attached USB devices (names and IDs, never serial numbers). Only
after the user has allowed the matching permission: position, Wi-Fi network name and access-point
address, phone number, IMEI (Android 9 and older), paired Bluetooth device names
(printers among them also appear in the Printers card). Treat a received report accordingly.
