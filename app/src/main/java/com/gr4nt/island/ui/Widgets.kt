package com.gr4nt.island.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gr4nt.island.core.Spec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

// ---------------------------------------------------------------- layout helpers

/** Compact pill: one item left of the camera, one right. */
@Composable
fun Compact(left: @Composable RowScope.() -> Unit, right: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = left)
        Row(verticalAlignment = Alignment.CenterVertically, content = right)
    }
}

@Composable
fun T(
    text: String, size: TextUnit = 13.sp, color: Color = Color.White, weight: FontWeight = FontWeight.Medium,
    lines: Int = 1, modifier: Modifier = Modifier, mono: Boolean = false,
) = Text(
    text, modifier = modifier, color = color, fontSize = size, fontWeight = weight, maxLines = lines,
    overflow = TextOverflow.Ellipsis,
    style = if (mono) androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum") else androidx.compose.ui.text.TextStyle.Default,
)

@Composable
fun Ic(icon: ImageVector, tint: Color = Color.White, size: Dp = 18.dp, modifier: Modifier = Modifier) =
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size(size))

/** iOS-style coloured badge: white glyph on a vivid circle. */
@Composable
fun Badge(icon: ImageVector, color: Color, size: Dp = 24.dp, iconSize: Dp = size * 0.6f, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.darken(0.18f)))),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, Color.White, iconSize) }
}

fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)

/** Round button with the original media-control press spring (damping 0.5, stiffness 1500). */
@Composable
fun RoundButton(
    icon: ImageVector, bg: Color, size: Dp = 48.dp, iconSize: Dp = 24.dp, tint: Color = Color.White,
    nudge: Float = 0f, onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.86f else 1f, spring(Spec.MEDIA_PRESS_DAMPING, Spec.MEDIA_PRESS_STIFFNESS), label = "btn")
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { down = true; tryAwaitRelease(); down = false },
                    onTap = {
                        tap()
                        if (nudge != 0f) scope.launch {
                            // next_nudge / prev_nudge: glyph hops in its direction and springs back
                            offset.snapTo(nudge)
                            offset.animateTo(0f, spring(0.5f, Spec.MEDIA_NUDGE_STIFFNESS))
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) { Ic(icon, tint, iconSize, Modifier.offset(x = offset.value.dp)) }
}

/** Round button with a drawable glyph (the original's ic_apple_* call controls). */
@Composable
fun RoundButton(
    painter: androidx.compose.ui.graphics.painter.Painter, bg: Color, size: Dp = 48.dp, iconSize: Dp = 22.dp,
    tint: Color = Color.White, desc: String? = null, onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.86f else 1f, spring(Spec.MEDIA_PRESS_DAMPING, Spec.MEDIA_PRESS_STIFFNESS), label = "btn")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { tap() }) },
        contentAlignment = Alignment.Center,
    ) { Icon(painter, desc, Modifier.size(iconSize), tint = tint) }
}

@Composable
fun Art(bitmap: Bitmap?, size: Dp, shape: Shape, modifier: Modifier = Modifier) {
    val img = remember(bitmap) { bitmap?.asImageBitmap() }
    if (img != null) {
        Image(img, null, modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.size(size).clip(shape).background(IOS.Fill), contentAlignment = Alignment.Center) {
            Ic(Icons.Rounded.MusicNote, IOS.Gray, size * 0.55f)
        }
    }
}

// ---------------------------------------------------------------- time

/** Ticks every [periodMs] while [active]; nothing runs otherwise. */
@Composable
fun rememberNow(active: Boolean, periodMs: Long = 1_000): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active, periodMs) {
        now = System.currentTimeMillis()
        while (active) {
            now = System.currentTimeMillis()
            delay(periodMs - now % periodMs)
        }
    }
    return now
}

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Countdowns round up so "0:00" only shows when it's actually done. */
fun formatCountdown(ms: Long) = formatDuration(((ms + 999) / 1000) * 1000)

// ---------------------------------------------------------------- graphics

/** Equalizer bars, stepped ~9×/s so music doesn't keep the display drawing every frame. */
@Composable
fun Equalizer(playing: Boolean, animate: Boolean, color: Color, modifier: Modifier = Modifier.size(20.dp, 14.dp)) {
    val bars = remember { mutableStateListOf(0.35f, 0.6f, 0.45f, 0.75f, 0.3f) }
    LaunchedEffect(playing, animate) {
        if (playing && animate) {
            while (true) {
                for (i in bars.indices) bars[i] = 0.2f + Random.nextFloat() * 0.8f
                delay(110)
            }
        } else {
            for (i in bars.indices) bars[i] = if (playing) 0.5f else 0.18f
        }
    }
    Canvas(modifier) {
        val n = bars.size
        val gap = size.width * 0.1f
        val bw = (size.width - gap * (n - 1)) / n
        bars.forEachIndexed { i, v ->
            val bh = size.height * v
            drawRoundRect(
                Brush.verticalGradient(listOf(color, color.copy(alpha = 0.7f))),
                Offset(i * (bw + gap), (size.height - bh) / 2), Size(bw, bh), CornerRadius(bw / 2),
            )
        }
    }
}

/** Circular progress (timer, downloads, AirDrop, headphones battery sweep). */
@Composable
fun ProgressRing(progress: Float, color: Color, modifier: Modifier, stroke: Dp = 3.dp, track: Color = color.copy(alpha = 0.25f)) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "ring")
    Canvas(modifier) {
        val sw = stroke.toPx()
        val inset = sw / 2
        val sz = Size(size.width - sw, size.height - sw)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(sw))
        drawArc(color, -90f, 360f * p, false, Offset(inset, inset), sz, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** Battery glyph (m5/b0 battery-charging-bolt): outline, fill and optional bolt. */
@Composable
fun BatteryGlyph(level: Int, fill: Color, modifier: Modifier, bolt: Boolean = false) {
    Canvas(modifier) {
        val nub = size.width * 0.08f
        val bodyW = size.width - nub - size.width * 0.03f
        val r = size.height * 0.28f
        val stroke = size.height * 0.08f
        drawRoundRect(Color(0x66FFFFFF), Offset.Zero, Size(bodyW, size.height), CornerRadius(r), style = Stroke(stroke))
        val inset = stroke * 1.6f
        val fw = (bodyW - inset * 2) * (level.coerceIn(0, 100) / 100f)
        drawRoundRect(fill, Offset(inset, inset), Size(fw, size.height - inset * 2), CornerRadius(r * 0.6f))
        drawRoundRect(Color(0x66FFFFFF), Offset(size.width - nub, size.height * 0.32f), Size(nub, size.height * 0.36f), CornerRadius(nub / 2))
        if (bolt) {
            val cx = bodyW / 2; val h = size.height
            val path = Path().apply {
                moveTo(cx + h * 0.08f, h * 0.12f); lineTo(cx - h * 0.22f, h * 0.56f); lineTo(cx - h * 0.02f, h * 0.56f)
                lineTo(cx - h * 0.1f, h * 0.88f); lineTo(cx + h * 0.22f, h * 0.44f); lineTo(cx + h * 0.02f, h * 0.44f); close()
            }
            drawPath(path, Color.White)
        }
    }
}

/** StatusBadgePulsing (m5/be): a ring that grows 1→2× and fades 0.6→0 every 1.2 s. */
@Composable
fun PulseBehind(color: Color, size: Dp, content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "badge")
    val scale by t.animateFloat(1f, 2f, infiniteRepeatable(tween(Spec.BADGE_PULSE_MS)), label = "PulseScale")
    val alpha by t.animateFloat(0.6f, 0f, infiniteRepeatable(tween(Spec.BADGE_PULSE_MS)), label = "PulseAlpha")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }.clip(CircleShape).background(color))
        content()
    }
}

/** Blinking recording dot. */
@Composable
fun RecDot(color: Color = IOS.Red, size: Dp = 8.dp) {
    val t = rememberInfiniteTransition(label = "rec")
    val a by t.animateFloat(1f, 0.25f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "recAlpha")
    Box(Modifier.size(size).graphicsLayer { alpha = a }.clip(CircleShape).background(color))
}

/** Siri orb: a rotating multicolour sweep with a soft glow. */
@Composable
fun SiriOrb(size: Dp, colors: List<Color> = IOS.SiriColors, speedMs: Int = 2400) {
    val t = rememberInfiniteTransition(label = "orb")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(speedMs, easing = LinearEasing)), label = "orbRot")
    val breathe by t.animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(Spec.SIRI_THINK_MS), RepeatMode.Reverse), label = "SiriThinkingPulse")
    Canvas(Modifier.size(size).graphicsLayer { scaleX = breathe; scaleY = breathe }) {
        rotate(rot) {
            drawCircle(Brush.sweepGradient(colors), radius = this.size.minDimension / 2)
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)), radius = this.size.minDimension / 3)
    }
}

/** Gemini sparkle: four-point star in the Gemini gradient. */
@Composable
fun GeminiSpark(size: Dp) {
    val t = rememberInfiniteTransition(label = "spark")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "sparkRot")
    Canvas(Modifier.size(size)) {
        val c = this.size.width / 2
        val path = Path().apply {
            moveTo(c, 0f); quadraticTo(c, c, this@Canvas.size.width, c)
            quadraticTo(c, c, c, this@Canvas.size.height); quadraticTo(c, c, 0f, c); quadraticTo(c, c, c, 0f); close()
        }
        rotate(rot / 8) { drawPath(path, Brush.sweepGradient(IOS.GeminiColors)) }
    }
}
