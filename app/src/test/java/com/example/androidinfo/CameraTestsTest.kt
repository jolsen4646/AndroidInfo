package com.example.androidinfo

import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PermissionState
import com.example.androidinfo.data.cards.Cards
import com.example.androidinfo.data.cards.HardwareTestsCard
import com.example.androidinfo.data.readers.CameraSnapshot
import com.example.androidinfo.data.readers.PermissionsSnapshot
import com.example.androidinfo.tests.PreviewFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraTestsTest {
    private fun camera(flash: Boolean) = CameraSnapshot(
        "0", 1, null, null, null, null, null, null, null, null, null, null, flash, null, null, listOf(), null, null, null, null, null,
    )

    private fun rows(flash: Boolean, state: PermissionState) =
        HardwareTestsCard.cameras(listOf(camera(flash)), Gates(PermissionsSnapshot(mapOf(PermissionGroup.CAMERA to state), state)))

    @Test
    fun theLightIsTestedOnlyWhereThereIsOne() {
        fun actions(flash: Boolean) = rows(flash, PermissionState.GRANTED).map { it.action }
        assertEquals(listOf(InfoAction.TestCamera("0"), InfoAction.TestFlashlight("0")), actions(true))
        assertEquals(listOf(InfoAction.TestCamera("0")), actions(false))
    }

    /** It unlocks a test, not information, so "Allow all" does not ask for it. */
    @Test
    fun thePreviewSaysWhatItNeedsButIsNotALockedRow() {
        val rows = rows(false, PermissionState.NOT_GRANTED)
        assertEquals("Camera 0 (Back): Tap to allow camera access", rows.single().value)
        assertTrue(Cards.lockedGroups(listOf(InfoSection("tests", "", listOf(InfoGroup(null, rows))))).isEmpty())
        assertEquals(PermissionGroup.CAMERA, InfoAction.TestCamera("0").needs)
        assertNull(InfoAction.TestFlashlight("0").needs)
    }

    /** The size on screen after scaling and turning, in pixels. */
    private fun shown(fit: PreviewFit, viewWidth: Int, viewHeight: Int): Pair<Int, Int> {
        val width = Math.round(fit.scaleX * viewWidth)
        val height = Math.round(fit.scaleY * viewHeight)
        return if (fit.degrees.toInt() % 180 == 0) width to height else height to width
    }

    @Test
    fun thePictureKeepsItsShapeHoweverTheDeviceIsHeld() {
        // A phone: the sensor lies on its side, and the picture is 1280 by 960.
        assertEquals(720 to 960, shown(PreviewFit.of(720, 1600, 1280, 960, 90, 0), 720, 1600))
        assertEquals(960 to 720, shown(PreviewFit.of(1600, 720, 1280, 960, 90, 1), 1600, 720))
        assertEquals(-90f, PreviewFit.of(1600, 720, 1280, 960, 90, 1).degrees)
        // A camera fixed upright on a landscape device.
        assertEquals(1440 to 1080, shown(PreviewFit.of(1920, 1080, 640, 480, 0, 0), 1920, 1080))
    }

    @Test
    fun aSmoothPreviewSizeIsChosen() {
        val sizes = listOf(4000 to 3000, 1920 to 1080, 640 to 480)
        assertEquals(1920 to 1080, PreviewFit.chooseSize(sizes) { it.first * it.second })
        assertEquals(4000 to 3000, PreviewFit.chooseSize(sizes.take(1)) { it.first * it.second })
        assertNull(PreviewFit.chooseSize(listOf<Pair<Int, Int>>()) { it.first })
    }
}
