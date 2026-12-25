package com.example.androidinfo.data

/**
 * Every permission the app uses, in one place. The manifest has to repeat the names (Android
 * requires that), and AppPermissionsTest fails if the two ever differ.
 *
 * To add a permission: add it here, add its line to AndroidManifest.xml, and use
 * `gatedRow(label, gates.of(group))` for the rows it unlocks.
 */

/** One Android permission and the API levels on which the app uses it. */
data class AndroidPermission(val name: String, val minSdk: Int = 1, val maxSdk: Int = Int.MAX_VALUE) {
    fun appliesTo(sdk: Int): Boolean = sdk in minSdk..maxSdk
}

/**
 * Runtime permissions, grouped the way Android asks for them: one dialog per group. The app
 * asks only when the user taps a gated row, a test that needs one, or the "Allow all" button.
 */
enum class PermissionGroup(
    /** Stable name, used to remember that Android has stopped showing this group's dialog. */
    val key: String,
    /** What the prompt calls it: "Tap to allow [access] access". */
    val access: String,
    val unlocks: String,
    val permissions: List<AndroidPermission>,
) {
    LOCATION(
        key = "location",
        access = "location",
        unlocks = "Position, satellites in view, Wi-Fi network name and access-point address",
        permissions = listOf(
            AndroidPermission("android.permission.ACCESS_FINE_LOCATION"),
            AndroidPermission("android.permission.ACCESS_COARSE_LOCATION"),
        ),
    ),
    PHONE(
        key = "phone",
        access = "phone",
        unlocks = "Phone number, per-SIM details, network type on Android 12 and older, IMEI on Android 9 and older",
        permissions = listOf(
            AndroidPermission("android.permission.READ_PHONE_STATE"),
            AndroidPermission("android.permission.READ_PHONE_NUMBERS", minSdk = Api.O),
        ),
    ),
    BLUETOOTH(
        key = "bluetooth",
        access = "Bluetooth",
        unlocks = "Bluetooth device name and paired devices, including built-in printers",
        // Before Android 12 the install-time BLUETOOTH permission covers this, so there is nothing to ask.
        permissions = listOf(AndroidPermission("android.permission.BLUETOOTH_CONNECT", minSdk = Api.S)),
    ),

    // These are needed by a test, not by a row with information, so the "Allow all" button does not ask for them.
    CAMERA(
        key = "camera",
        access = "camera",
        unlocks = "Camera preview",
        permissions = listOf(AndroidPermission("android.permission.CAMERA")),
    ),
    MICROPHONE(
        key = "microphone",
        access = "microphone",
        unlocks = "Microphone test",
        permissions = listOf(AndroidPermission("android.permission.RECORD_AUDIO")),
    ),
    ;

    /** What to ask Android for on API level [sdk]. Empty means no dialog is needed there. */
    fun toRequest(sdk: Int): List<String> = permissions.filter { it.appliesTo(sdk) }.map { it.name }
}

/** Install-time permissions: Android grants these without asking the user. */
enum class InstallPermission(val permission: AndroidPermission, val purpose: String) {
    NFC(AndroidPermission("android.permission.NFC"), "NFC state and antenna positions"),
    BIOMETRIC(AndroidPermission("android.permission.USE_BIOMETRIC"), "Which biometrics are available and enrolled"),
    NETWORK_STATE(AndroidPermission("android.permission.ACCESS_NETWORK_STATE"), "Active connection, addresses, DNS"),
    WIFI_STATE(AndroidPermission("android.permission.ACCESS_WIFI_STATE"), "Wi-Fi band, link speed, signal"),
    BASIC_PHONE_STATE(AndroidPermission("android.permission.READ_BASIC_PHONE_STATE", minSdk = Api.T), "Network type on Android 13 and later"),
    BLUETOOTH_LEGACY(AndroidPermission("android.permission.BLUETOOTH", maxSdk = Api.R), "Bluetooth name and paired devices up to Android 11"),
    VIBRATE(AndroidPermission("android.permission.VIBRATE"), "Vibration test"),
}

/*
 * IDENTIFIERS-CARD — written and tested, but switched off: nothing in the app reads or shows
 * these identifiers. Everything that belongs to the feature is listed here so it can be turned
 * on, or removed, in one pass.
 *
 * Code that stays compiled but is never called while the feature is off:
 *   data/readers/IdentifierReader.kt   reads the identifiers
 *   data/cards/IdentifiersCard.kt      formats the card
 *   IdentifiersCardTest                its unit tests (still run)
 *
 * Lines commented out, each marked "IDENTIFIERS-CARD:" (search for that text to find them all):
 *   data/DeviceReadings.kt             the `identifiers` field of StaticReadings, and its import
 *   data/readers/Readers.kt            the read into that field
 *   data/cards/Cards.kt                the card itself, placed after Device
 *   GatedRowsTest (test)               the fixture line that fills the field
 *
 * Permissions: the card needs no permission of its own, and adds nothing to the manifest. On
 * Android 9 and older it uses the PHONE group above for two tap-to-allow rows (IMEI and SIM
 * serial). When turning the feature on, extend that group's description:
 *
 *   PHONE( ...
 *       unlocks = "Phone number, per-SIM details, network type on Android 12 and older, " +
 *           "IMEI and SIM serial on Android 9 and older",
 *
 * Also when turning it on: remove the "Identifiers" group (the IMEI row) from
 * data/cards/CellularCard.kt, since this card shows the same thing; add the card to the README's
 * table and privacy section; and add `identifiers` to the card ids and privacy section of
 * docs/REPORT_FORMAT.md.
 */
