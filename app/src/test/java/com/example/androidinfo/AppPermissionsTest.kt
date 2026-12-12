package com.example.androidinfo

import com.example.androidinfo.data.AndroidPermission
import com.example.androidinfo.data.InstallPermission
import com.example.androidinfo.data.PermissionGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** AppPermissions.kt is the one list of permissions; the manifest must say exactly the same. */
class AppPermissionsTest {
    private val listed: List<AndroidPermission> =
        PermissionGroup.entries.flatMap { it.permissions } + InstallPermission.entries.map { it.permission }

    /** Permission name to maxSdkVersion (null when the manifest sets none). */
    private fun manifest(): Map<String, Int?> {
        val file = listOf("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml").map(::File).first { it.exists() }
        return Regex("<uses-permission\\b[^>]*>").findAll(file.readText()).associate { tag ->
            val name = Regex("android:name=\"([^\"]+)\"").find(tag.value)!!.groupValues[1]
            name to Regex("android:maxSdkVersion=\"(\\d+)\"").find(tag.value)?.groupValues?.get(1)?.toInt()
        }
    }

    @Test
    fun theManifestDeclaresExactlyTheListedPermissions() {
        assertEquals(listed.map { it.name }.sorted(), manifest().keys.sorted())
    }

    @Test
    fun noPermissionIsListedTwice() {
        assertEquals(listed.size, listed.map { it.name }.toSet().size)
    }

    @Test
    fun theManifestStopsAPermissionWhereTheListDoes() {
        val declared = manifest()
        for (permission in listed) {
            assertEquals(permission.name, permission.maxSdk.takeIf { it != Int.MAX_VALUE }, declared[permission.name])
        }
    }

    @Test
    fun eachAndroidVersionIsAskedOnlyForWhatItHas() {
        assertEquals(listOf("android.permission.READ_PHONE_STATE"), PermissionGroup.PHONE.toRequest(23))
        assertEquals(2, PermissionGroup.PHONE.toRequest(26).size)
        assertTrue(PermissionGroup.BLUETOOTH.toRequest(30).isEmpty())
        assertEquals(listOf("android.permission.BLUETOOTH_CONNECT"), PermissionGroup.BLUETOOTH.toRequest(31))
        assertEquals(2, PermissionGroup.LOCATION.toRequest(23).size)
    }

    @Test
    fun groupKeysAreDistinct() {
        assertEquals(PermissionGroup.entries.size, PermissionGroup.entries.map { it.key }.toSet().size)
    }
}
