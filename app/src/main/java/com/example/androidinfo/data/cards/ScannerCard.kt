package com.example.androidinfo.data.cards

import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.FeaturesSnapshot

/**
 * Built-in barcode scanners. Android has no standard way to report one, so this is known only
 * from the device's own feature list, and the card is left out where that names none.
 */
object ScannerCard {
    const val ID = "scanner"
    const val TITLE = "Barcode scanner"

    fun section(features: FeaturesSnapshot?): InfoSection? {
        val scanners = Names.barcodeScanners(features?.sortedNames.orEmpty()).ifEmpty { return null }
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = scanners.map { [model, feature] ->
                group(if (scanners.size > 1) model else null) {
                    row("Model") { model }
                    row("Declared by the device as") { feature }
                }
            },
        )
    }
}
