package com.example.androidinfo.ui

import android.util.DisplayMetrics
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.androidinfo.R
import com.example.androidinfo.nfc.AntennaPlacement
import com.example.androidinfo.nfc.NfcAntennaData
import com.example.androidinfo.nfc.NfcAntennaMapper
import com.example.androidinfo.tests.OverlayStyle
import com.example.androidinfo.ui.theme.NfcBlue
import kotlin.math.roundToInt

private val LOGO_SIZE = 56.dp
private val RING_MAX_RADIUS = 96.dp
private const val RING_COUNT = 3

/**
 * Full-screen scrim with a pulsating blue NFC logo at each antenna position.
 * A tap anywhere, or system back, dismisses it.
 */
@Composable
fun NfcAntennaOverlay(data: NfcAntennaData, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)

    val view = LocalView.current
    val configuration = LocalConfiguration.current // Re-map when the device rotates.
    val placements = remember(data, configuration) { placeAntennas(view, data) }
    // Placements are in display coordinates; the overlay may not start at the display origin.
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }

    val transition = rememberInfiniteTransition(label = "nfc-pulse")
    val ringPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_000, easing = LinearEasing)),
        label = "rings",
    )
    val logoScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "logo",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.positionOnScreen() }
            .background(Color.Black.copy(alpha = OverlayStyle.DIM))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            for (placement in placements) {
                val center = Offset(placement.x, placement.y) - overlayOrigin
                repeat(RING_COUNT) { ring ->
                    val phase = (ringPhase + ring.toFloat() / RING_COUNT) % 1f
                    drawCircle(
                        color = NfcBlue.copy(alpha = 1f - phase),
                        radius = LOGO_SIZE.toPx() / 2 + (RING_MAX_RADIUS.toPx() - LOGO_SIZE.toPx() / 2) * phase,
                        center = center,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }

        val logoPx = with(LocalDensity.current) { LOGO_SIZE.toPx() }
        for (placement in placements) {
            Image(
                painter = painterResource(R.drawable.ic_nfc),
                contentDescription = "NFC antenna location",
                colorFilter = ColorFilter.tint(NfcBlue),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (placement.x - overlayOrigin.x - logoPx / 2).roundToInt(),
                            (placement.y - overlayOrigin.y - logoPx / 2).roundToInt(),
                        )
                    }
                    .size(LOGO_SIZE)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    },
            )
        }

        // Keep the caption out of the marker's way: opposite half of the screen.
        val markerInLowerHalf = placements.firstOrNull()?.let {
            it.y - overlayOrigin.y > view.height / 2f
        } ?: false
        Column(
            modifier = Modifier
                .align(if (markerInLowerHalf) Alignment.TopCenter else Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(OverlayStyle.MARGIN_DP.dp),
            verticalArrangement = Arrangement.spacedBy(OverlayStyle.LINE_GAP_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Caption("The NFC antenna is behind this point", MaterialTheme.typography.titleMedium)
            if (data.sample) {
                Caption("Sample position: this device does not report where its antenna is")
            }
            if (placements.any { it.clamped }) {
                Caption("The antenna sits outside the screen area; the marker is at the nearest edge")
            }
            if (data.foldable) {
                Caption("Foldable: the position applies to the unfolded device")
            }
            Caption("Tap anywhere to dismiss")
        }
    }
}

/** In the [OverlayStyle]: the outline is the same text drawn behind the white one. */
@Composable
private fun Caption(text: String, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    val outline = with(LocalDensity.current) { Stroke(OverlayStyle.OUTLINE_DP.dp.toPx(), join = StrokeJoin.Round) }
    Box {
        Text(
            text = text,
            style = style.copy(drawStyle = outline),
            color = Color.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {}, // Or a screen reader would read it twice.
        )
        Text(text = text, style = style, color = Color.White, textAlign = TextAlign.Center)
    }
}

/**
 * Maps every antenna to display pixels for the display [view] is on.
 *
 * The platform defines antenna coordinates with the device in portrait. Displays whose natural
 * orientation is landscape (some tablets) are treated the same way, which may be off by a
 * quarter turn there; the platform gives no way to tell.
 */
@Suppress("DEPRECATION") // getRealMetrics: needed for full-display size plus xdpi/ydpi pre-API 30.
private fun placeAntennas(view: View, data: NfcAntennaData): List<AntennaPlacement> {
    val display = view.display ?: return emptyList()
    val metrics = DisplayMetrics().also(display::getRealMetrics)
    val rotation = display.rotation
    val quarterTurned = rotation % 2 == 1
    val naturalWidth = if (quarterTurned) metrics.heightPixels else metrics.widthPixels
    val naturalHeight = if (quarterTurned) metrics.widthPixels else metrics.heightPixels
    if (metrics.xdpi <= 0f || metrics.ydpi <= 0f) return emptyList()

    return data.antennas.map { [x, y] ->
        NfcAntennaMapper.map(
            antennaXMm = x,
            antennaYMm = y,
            deviceWidthMm = data.deviceWidthMm,
            deviceHeightMm = data.deviceHeightMm,
            naturalWidthPx = naturalWidth,
            naturalHeightPx = naturalHeight,
            xdpi = metrics.xdpi,
            ydpi = metrics.ydpi,
            rotation = rotation,
        )
    }
}
