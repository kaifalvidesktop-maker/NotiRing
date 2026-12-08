package com.codone.notiring

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Drag the violet knob to the right end to confirm. Prevents accidental stops from a pocket/bag. */
@Composable
fun SlideToStop(label: String, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val thumb = 60.dp
    val thumbPx = with(LocalDensity.current) { thumb.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    var offset by remember { mutableFloatStateOf(0f) }
    val maxOffset = (widthPx - thumbPx - 8f).coerceAtLeast(1f)
    val progress = (offset / maxOffset).coerceIn(0f, 1f)

    Box(
        modifier.fillMaxWidth().height(thumb + 8.dp)
            .clip(RoundedCornerShape(40.dp)).background(C.Card2)
            .onSizeChanged { widthPx = it.width.toFloat() }
    ) {
        Text(
            label, Modifier.align(Alignment.Center),
            color = C.Dim.copy(alpha = 1f - progress), fontSize = 16.sp
        )
        Box(
            Modifier
                .offset { IntOffset(offset.roundToInt() + 4.dp.roundToPx(), 0) }
                .padding(vertical = 4.dp).size(thumb).clip(CircleShape).background(C.Violet)
                .pointerInput(maxOffset) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (offset >= maxOffset * 0.85f) onDone() else offset = 0f },
                        onDragCancel = { offset = 0f }
                    ) { change, drag ->
                        change.consume()
                        offset = (offset + drag).coerceIn(0f, maxOffset)
                    }
                },
            contentAlignment = Alignment.Center
        ) { Text("➜", color = Color.White, fontSize = 22.sp) }
    }
}
