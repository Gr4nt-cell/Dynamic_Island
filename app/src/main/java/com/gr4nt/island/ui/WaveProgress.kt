package com.gr4nt.island.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** A stable "waveform" per track, smoothed so neighbouring bars flow into each other. */
private fun waveFor(seed: String, n: Int): FloatArray {
    val r = Random(seed.hashCode())
    val raw = FloatArray(n) { 0.25f + r.nextFloat() * 0.75f }
    // Gentle envelope: quieter intro/outro, louder middle, like a real song.
    return FloatArray(n) { i ->
        val avg = (raw[(i - 1).coerceAtLeast(0)] + raw[i] * 2 + raw[(i + 1).coerceAtMost(n - 1)]) / 4f
        val t = i / (n - 1f)
        val env = 0.55f + 0.45f * sin(PI * t).toFloat()
        (avg * env).coerceIn(0.18f, 1f)
    }
}

/**
 * Music progress as a waveform:
 *  - played bars glow in the artwork's two colours, the rest are dim;
 *  - bars around the playhead ripple while playing (driven at ~16 fps, only while visible & playing);
 *  - a glowing playhead dot;
 *  - drag or tap to seek ([onSeek] gets a 0..1 fraction on release).
 */
@Composable
fun WaveProgress(
    seed: String,
    progress: Float,
    playing: Boolean,
    animate: Boolean,
    accent: Color,
    accent2: Color,
    modifier: Modifier,
    onScrub: (Float?) -> Unit = {},
    onSeek: (Float) -> Unit,
) {
    val bars = remember(seed) { waveFor(seed, 46) }
    var phase by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val scrub by rememberUpdatedState(onScrub)

    LaunchedEffect(playing, animate) {
        while (playing && animate) {
            phase += 0.55f
            delay(60)
        }
    }

    val p = (drag ?: progress).coerceIn(0f, 1f)
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { o -> seek((o.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f); scrub(drag) },
                    onHorizontalDrag = { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f); scrub(drag) },
                    onDragEnd = { drag?.let { seek(it) }; drag = null; scrub(null) },
                    onDragCancel = { drag = null; scrub(null) },
                )
            },
    ) {
        val n = bars.size
        val gap = size.width * 0.012f
        val bw = (size.width - gap * (n - 1)) / n
        val head = p * size.width
        val played = Brush.horizontalGradient(listOf(accent2, accent), startX = 0f, endX = head.coerceAtLeast(1f))
        val mid = size.height / 2
        for (i in 0 until n) {
            val x = i * (bw + gap)
            val centre = x + bw / 2
            // Ripple strongest right at the playhead, fading over ~6 bars.
            val dist = abs(centre - head) / (bw + gap)
            val near = exp(-(dist * dist) / 10f)
            val wobble = if (playing && animate) 1f + 0.45f * near * sin(phase + i * 0.9f) else 1f
            val h = (size.height * bars[i] * wobble).coerceIn(size.height * 0.14f, size.height)
            val isPlayed = centre <= head
            val top = Offset(x, mid - h / 2)
            if (isPlayed) drawRoundRect(played, top, Size(bw, h), CornerRadius(bw / 2))
            else drawRoundRect(Color.White.copy(alpha = 0.18f + 0.12f * near), top, Size(bw, h), CornerRadius(bw / 2))
        }
        // Playhead: soft halo in the accent, bright core.
        val r = size.height * (if (drag != null) 0.42f else 0.3f)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), Offset(head, mid), r * 2.6f), r * 2.6f, Offset(head, mid))
        drawCircle(Color.White, r * 0.55f, Offset(head, mid))
    }
}
