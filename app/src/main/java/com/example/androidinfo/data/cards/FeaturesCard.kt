package com.example.androidinfo.data.cards

import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.FeaturesSnapshot

object FeaturesCard {
    fun section(features: FeaturesSnapshot): InfoSection = InfoSection(
        id = "features",
        title = "System features (${features.versions.size})",
        groups = listOf(
            group {
                for (name in features.sortedNames) {
                    val version = features.version(name) ?: 0
                    item(InfoItem(name, if (version > 0) "v$version" else ""))
                }
            },
        ),
    )
}
