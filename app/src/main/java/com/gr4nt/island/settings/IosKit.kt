package com.gr4nt.island.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** iOS system colours for grouped settings, light and dark. */
data class IosColors(
    val background: Color,
    val card: Color,
    val label: Color,
    val secondary: Color,
    val separator: Color,
    val tint: Color,
    val switchOn: Color,
    val switchOff: Color,
    val pressed: Color,
    val red: Color,
    val green: Color,
)

val LightIos = IosColors(
    background = Color(0xFFF2F2F7), card = Color.White, label = Color.Black, secondary = Color(0x993C3C43),
    separator = Color(0xFFC6C6C8), tint = Color(0xFF007AFF), switchOn = Color(0xFF34C759), switchOff = Color(0xFFE9E9EA),
    pressed = Color(0xFFD1D1D6), red = Color(0xFFFF3B30), green = Color(0xFF34C759),
)

val DarkIos = IosColors(
    background = Color.Black, card = Color(0xFF1C1C1E), label = Color.White, secondary = Color(0x99EBEBF5),
    separator = Color(0xFF38383A), tint = Color(0xFF0A84FF), switchOn = Color(0xFF30D158), switchOff = Color(0xFF39393D),
    pressed = Color(0xFF2C2C2E), red = Color(0xFFFF453A), green = Color(0xFF30D158),
)

val LocalIos = staticCompositionLocalOf { LightIos }

@Composable
fun IosTheme(dark: Boolean, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalIos provides if (dark) DarkIos else LightIos, content = content)

// ---------------------------------------------------------------- structure

/** Navigation bar: back button + small centred title that fades in as the large title scrolls away. */
@Composable
fun NavBar(title: String, back: String?, collapsed: Float, onBack: (() -> Unit)?) {
    val c = LocalIos.current
    Box(
        Modifier.fillMaxWidth().background(c.background.copy(alpha = 0.94f)).padding(top = 6.dp).height(44.dp),
    ) {
        if (back != null && onBack != null) {
            Row(
                Modifier.align(Alignment.CenterStart).padding(start = 6.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { onBack() }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, null, tint = c.tint, modifier = Modifier.size(20.dp))
                Text(back, color = c.tint, fontSize = 17.sp)
            }
        }
        Text(
            title, color = c.label.copy(alpha = collapsed), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Center),
        )
        if (collapsed > 0.5f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.5.dp).background(c.separator.copy(alpha = collapsed)))
    }
}

@Composable
fun LargeTitle(text: String) {
    Text(
        text, color = LocalIos.current.label, fontSize = 34.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 8.dp),
    )
}

@Composable
fun Section(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalIos.current
    Column(Modifier.fillMaxWidth().padding(top = if (header == null) 20.dp else 22.dp)) {
        if (header != null) Text(
            header.uppercase(), color = c.secondary, fontSize = 13.sp,
            modifier = Modifier.padding(start = 36.dp, bottom = 7.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card), content = content)
        if (footer != null) Text(
            footer, color = c.secondary, fontSize = 13.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(start = 36.dp, end = 32.dp, top = 7.dp),
        )
    }
}

/** Coloured rounded-square icon like iOS Settings. */
@Composable
fun IconTile(icon: ImageVector, color: Color, size: Dp = 29.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(listOf(color, Color(color.red * 0.85f, color.green * 0.85f, color.blue * 0.85f)))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.66f)) }
}

/** A grouped-list row. Separators are drawn under every row but the last. */
@Composable
fun ListRow(
    title: String,
    icon: ImageVector? = null,
    iconColor: Color = Color.Gray,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    titleColor: Color? = null,
    chevron: Boolean = false,
    last: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalIos.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(if (pressed && onClick != null) c.pressed else c.card, tween(if (pressed) 0 else 250), label = "rowPress")
    Column(
        Modifier.fillMaxWidth().background(bg)
            .then(if (onClick != null && enabled) Modifier.clickable(interaction, null) { onClick() } else Modifier),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 16.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) { IconTile(icon, iconColor); Spacer(Modifier.width(14.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, color = (titleColor ?: c.label).copy(alpha = if (enabled) 1f else 0.4f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, color = c.secondary, fontSize = 13.sp, lineHeight = 16.sp)
            }
            if (value != null) Text(value, color = valueColor ?: c.secondary, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
            trailing?.invoke()
            if (chevron) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = c.secondary.copy(alpha = 0.45f), modifier = Modifier.size(14.dp))
            }
        }
        if (!last) Box(Modifier.padding(start = if (icon != null) 59.dp else 16.dp).fillMaxWidth().height(0.5.dp).background(c.separator))
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, icon: ImageVector? = null, iconColor: Color = Color.Gray, subtitle: String? = null, last: Boolean = false, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    ListRow(title, icon, iconColor, subtitle, last = last, enabled = enabled, onClick = { if (enabled) onChange(!checked) }) {
        IosSwitch(checked, enabled) { onChange(it) }
    }

// ---------------------------------------------------------------- controls

/** UISwitch: 51×31 pill, white knob that stretches while pressed. */
@Composable
fun IosSwitch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = LocalIos.current
    val change by rememberUpdatedState(onChange)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val track by animateColorAsState(if (checked) c.switchOn else c.switchOff, tween(220), label = "track")
    val knobW by animateDpAsState(if (pressed) 33.dp else 27.dp, spring(0.8f, 600f), label = "knobW")
    val x by animateDpAsState(if (checked) 51.dp - 2.dp - knobW else 2.dp, spring(0.72f, 500f), label = "knobX")
    Box(
        Modifier.size(51.dp, 31.dp).clip(CircleShape).background(track.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(interaction, null, enabled = enabled) { change(!checked) },
    ) {
        Box(
            Modifier.offset(x = x, y = 2.dp).size(knobW, 27.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)
        )
    }
}

/** UISlider: thin track, tint fill, white knob with shadow. */
@Composable
fun IosSlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val c = LocalIos.current
    val change by rememberUpdatedState(onChange)
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp)) {
        val widthPx = with(density) { (maxWidth - 28.dp).toPx() }
        fun at(px: Float) = range.start + (px / widthPx).coerceIn(0f, 1f) * (range.endInclusive - range.start)
        Box(
            Modifier.fillMaxWidth().height(34.dp)
                .pointerInput(range) {
                    detectTapGestures { change(at(it.x - 14.dp.toPx())) }
                }
                .pointerInput(range) {
                    var px = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { px = it.x - 14.dp.toPx() },
                        onHorizontalDrag = { _, dx -> px += dx; change(at(px)) },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(c.switchOff))
            Box(Modifier.padding(start = 14.dp).width(with(density) { (widthPx * frac).toDp() }).height(4.dp).clip(CircleShape).background(c.tint))
            Box(
                Modifier.offset(x = with(density) { (widthPx * frac).toDp() }).size(28.dp)
                    .shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White)
            )
        }
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String = "dp", last: Boolean = false, onChange: (Float) -> Unit) {
    val c = LocalIos.current
    Column(Modifier.fillMaxWidth().background(c.card)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = c.label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text("%.1f %s".format(value, unit), color = c.secondary, fontSize = 15.sp)
            }
            IosSlider(value, range, onChange)
        }
        if (!last) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(c.separator))
    }
}

/** Small capsule button (e.g. "Check", "Enable"). */
@Composable
fun Capsule(text: String, color: Color = LocalIos.current.tint, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (filled) color else color.copy(alpha = 0.14f))
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 6.dp),
    ) { Text(text, color = if (filled) Color.White else color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

