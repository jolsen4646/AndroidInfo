package com.example.androidinfo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.androidinfo.tests.OverlayStyle

/** Text over a whole screen, in the [OverlayStyle]: the outline is the same text drawn behind the white one. */
@Composable
fun OverlayCaption(text: String, style: TextStyle = MaterialTheme.typography.bodyMedium) {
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
