package com.gr4nt.island.ui

import android.net.TrafficStats
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gr4nt.island.R
import com.gr4nt.island.core.AdbInfo
import com.gr4nt.island.core.AirDropInfo
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.ChargingEvent
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.NoteAction
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.Spec
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo
import com.gr4nt.island.core.VpnInfo
import com.gr4nt.island.core.WifiEvent
import com.gr4nt.island.core.find
import kotlinx.coroutines.delay

// Exact values from the original cards: p5/k2 (clock), m5/rj (recorders), m5/l1.D/E (hotspot), m5/im (VPN),
// p5/r (AirDrop), m5/l1.i (charging), m5/t (battery), m5/be (status pills + headphones), m5/j8 (flashlight).

private val ClockOrange = Color(0xFFFFAA56)      // k2.f22320a
private val ClockOrangeLight = Color(0xFFFFBD68) // k2.f22321b
private val ClockKey = Color(0xFF69400F).copy(alpha = 0.82f)
private val StopwatchKey = Color(0xFF6B4511).copy(alpha = 0.82f)
private val HotspotGreen = Color(0xFF32D74B)
private val Gray = Color(0xFF8E8E93)
private val Key = Color(0xFF2C2C2E)
private val AcceptBg = Color(0xFF0A2E5C)
private val AcceptText = Color(0xFF2E96FF)
private val RecRed = Color(0xFFFF3B30)
private val VoiceRed = Color(0xFFFF453A)
private val ChargeGreen = Color(0xFF34C759)
private val SubtitleGray = Color(0xFF98989D)

private fun mono(size: TextUnit, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum")

@Composable
private fun Glyph(res: Int, tint: Color, size: Dp, modifier: Modifier = Modifier) =
    Icon(painterResource(res), null, modifier.size(size), tint = tint)

/** Circle with a glyph, pressed like the original's clock buttons (scale 0.88, damping 0.5, stiffness 1500). */
@Composable
private fun KeyButton(icon: ImageVector, bg: Color, tint: Color, size: Dp = 44.dp, iconSize: Dp = 22.dp, onTap: () -> Unit) =
    RoundButton(icon, bg, size, iconSize, tint) { onTap() }

/** Tap the app's own notification button if it has one, else open the app. */
private fun IslandActions.press(btn: NoteAction?, fallback: () -> Unit) = if (btn != null) open(btn.intent) else fallback()

// ================================================================= flashlight

@Composable
fun TorchCompact() = Compact(
    left = { Glyph(R.drawable.ic_activity_flashlight, IOS.Yellow, 18.dp) },
    right = { Text("On", color = IOS.Yellow, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
)

// ================================================================= timer / stopwatch (p5/k2)

/** The original's timer glyph: ic_timer_dial with ic_timer_needle turning as time runs out (m5/l1.N/O). */
@Composable
private fun TimerDial(progress: Float, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_timer_dial), null, Modifier.size(size))
        Image(
            painterResource(R.drawable.ic_timer_needle), null,
            Modifier.size(size).graphicsLayer { rotationZ = 360f * (1f - progress.coerceIn(0f, 1f)) },
        )
    }
}

/** Stopwatch glyph (ic_stopwatch_body/btn/hand); the hand sweeps once a minute. */
@Composable
private fun StopwatchGlyph(elapsedMs: Long, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_stopwatch_body), null, Modifier.size(size))
        Image(painterResource(R.drawable.ic_stopwatch_btn), null, Modifier.size(size))
        Image(
            painterResource(R.drawable.ic_stopwatch_hand), null,
            Modifier.size(size).graphicsLayer { rotationZ = (elapsedMs % 60_000L) / 60_000f * 360f },
        )
    }
}

@Composable
fun TimerCompact(t: TimerInfo, screenOn: Boolean) {
    val now = rememberNow(!t.paused && screenOn)
    val left = t.remaining(now)
    Compact(
        left = { TimerDial(left.toFloat() / t.totalMs.coerceAtLeast(1), 20.dp) },
        right = {
            Text(
                formatCountdown(left), color = if (t.paused) ClockOrange.copy(alpha = 0.6f) else ClockOrange,
                style = mono(15.sp, FontWeight.Medium),
            )
        },
    )
}

/** Expanded clock card: two 44 dp buttons on the left, label 13 sp and a 37 sp light time on the right. */
@Composable
private fun ClockCard(
    label: String, time: String, color: Color, keyBg: Color,
    left: @Composable RowScope.() -> Unit,
) {
    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = left)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            Text(label, color = color, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(bottom = 7.dp))
            Text(
                time, color = color, maxLines = 1,
                style = mono(if (time.length > 5) 31.sp else 37.sp, FontWeight.Light),
            )
        }
    }
}

@Composable
fun TimerExpanded(t: TimerInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(!t.paused && screenOn)
    val open = { if (t.intent != null) actions.open(t.intent) else actions.openApp(t.pkg) }
    ClockCard(if (t.paused) "Paused" else "Timer", formatCountdown(t.remaining(now)), ClockOrange, ClockKey) {
        val toggle = if (t.paused) t.buttons.find("resume", "start", "continue") else t.buttons.find("pause", "stop")
        KeyButton(if (t.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, ClockKey, ClockOrangeLight) { actions.press(toggle, open) }
        KeyButton(Icons.Rounded.Close, Key, Color.White) { actions.press(t.buttons.find("cancel", "delete", "reset", "dismiss"), open) }
    }
}

@Composable
fun StopwatchCompact(s: StopwatchInfo, screenOn: Boolean) {
    val now = rememberNow(!s.paused && screenOn, 200)
    Compact(
        left = { StopwatchGlyph(s.elapsed(now), 21.dp) },
        right = { Text(formatDuration(s.elapsed(now)), color = IOS.StopwatchOrange, style = mono(15.sp, FontWeight.Medium)) },
    )
}

@Composable
fun StopwatchExpanded(s: StopwatchInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(!s.paused && screenOn)
    val open = { if (s.intent != null) actions.open(s.intent) else actions.openApp(s.pkg) }
    ClockCard(if (s.paused) "Paused" else "Stopwatch", formatDuration(s.elapsed(now)), IOS.StopwatchOrange, StopwatchKey) {
        val toggle = if (s.paused) s.buttons.find("resume", "start", "continue") else s.buttons.find("pause", "stop")
        KeyButton(if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, StopwatchKey, IOS.StopwatchOrange) { actions.press(toggle, open) }
        if (s.paused) KeyButton(Icons.Rounded.Refresh, Key, Color.White) { actions.press(s.buttons.find("reset", "cancel"), open) }
        else KeyButton(Icons.Rounded.Flag, Key, Color.White) { actions.press(s.buttons.find("lap"), open) }
    }
}

// ================================================================= recorders (m5/rj, p5/k1)

@Composable
private fun RecPulse(color: Color, size: Dp) {
    val t = rememberInfiniteTransition(label = "rec")
    val a by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "recDot")
    Box(Modifier.size(size).graphicsLayer { alpha = a }.clip(CircleShape).background(color))
}

@Composable
fun RecordingCompact(r: RecordingInfo, screenOn: Boolean) {
    val now = rememberNow(screenOn)
    val color = if (r.type == RecKind.SCREEN) RecRed else VoiceRed
    Compact(
        left = {
            if (r.type == RecKind.SCREEN) Glyph(R.drawable.ic_activity_screen_recorder, color, 18.dp)
            else Glyph(R.drawable.ic_activity_voice_recorder, color, 18.dp)
        },
        right = {
            RecPulse(color, 7.dp)
            Spacer(Modifier.width(5.dp))
            Text(formatDuration(now - r.since), color = color, style = mono(14.sp, FontWeight.SemiBold))
        },
    )
}

@Composable
fun RecordingExpanded(r: RecordingInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(screenOn)
    val screen = r.type == RecKind.SCREEN
    val color = if (screen) RecRed else VoiceRed
    val open = { if (r.intent != null) actions.open(r.intent) else actions.openApp(r.pkg) }
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Glyph(if (screen) R.drawable.ic_activity_screen_recorder else R.drawable.ic_activity_voice_recorder, color, 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (screen) "Screen Recording" else "Voice Memo", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RecPulse(color, 7.dp)
                Spacer(Modifier.width(5.dp))
                Text(formatDuration(now - r.since), color = color, style = mono(14.sp, FontWeight.SemiBold))
            }
        }
        val pause = r.buttons.find("pause", "resume")
        if (pause != null) {
            KeyButton(if (pause.matches("resume")) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, Key, Color.White, 40.dp, 20.dp) { actions.open(pause.intent) }
            Spacer(Modifier.width(8.dp))
        }
        KeyButton(Icons.Rounded.Stop, color, Color.White, 40.dp, 20.dp) { actions.press(r.buttons.find("stop", "end", "finish", "save"), open) }
    }
}

// ================================================================= hotspot (m5/l1.D/E)

@Composable
fun HotspotCompact() = Compact(
    left = { Glyph(R.drawable.ic_activity_hotspot, HotspotGreen, 18.dp) },
    right = { Text("On", color = HotspotGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
)

@Composable
fun HotspotExpanded(h: HotspotInfo, screenOn: Boolean) {
    val now = rememberNow(screenOn, 60_000)
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF4CD964), Color(0xFF28A745)))),
            contentAlignment = Alignment.Center,
        ) { Glyph(R.drawable.ic_activity_hotspot, Color.White, 28.dp) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Personal Hotspot", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(HotspotGreen))
                Spacer(Modifier.width(6.dp))
                Text(
                    "On · ${((now - h.since) / 60_000).coerceAtLeast(0)} min", color = HotspotGreen,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
        }
    }
}

// ================================================================= VPN (m5/im)

@Composable
fun VpnCompact() = Compact(
    left = { Glyph(R.drawable.ic_activity_vpn, IOS.CallGreen, 18.dp) },
    right = { Text("VPN", color = IOS.CallGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
)

private fun speed(bps: Long): String = when {
    bps < 1024 -> "$bps B/s"
    bps < 1024 * 1024 -> "%.0f KB/s".format(bps / 1024f)
    bps < 1024L * 1024 * 1024 -> "%.1f MB/s".format(bps / 1048576f)
    else -> "%.1f GB/s".format(bps / 1073741824f)
}

@Composable
fun VpnExpanded(v: VpnInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(screenOn)
    var rx by remember { mutableLongStateOf(0L) }
    var tx by remember { mutableLongStateOf(0L) }
    LaunchedEffect(screenOn) {
        var lastRx = TrafficStats.getTotalRxBytes(); var lastTx = TrafficStats.getTotalTxBytes()
        while (screenOn) {
            delay(1_000)
            val r = TrafficStats.getTotalRxBytes(); val t = TrafficStats.getTotalTxBytes()
            rx = (r - lastRx).coerceAtLeast(0); tx = (t - lastTx).coerceAtLeast(0)
            lastRx = r; lastTx = t
        }
    }
    // vpn_btn_press_scale: 0.88 with damping 0.5, stiffness 1500
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.88f else 1f, spring(0.5f, 1500f), label = "vpn_btn_press_scale")
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(IOS.CallGreen.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_activity_vpn, IOS.CallGreen, 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("VPN", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(
                "Connected", color = Color.White, fontSize = 17.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                style = TextStyle(letterSpacing = (-0.3).sp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatDuration(now - v.since), color = IOS.CallGreen, style = mono(13.2.sp, FontWeight.SemiBold))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(11.dp), tint = Gray)
                Text(speed(rx), color = Gray, style = mono(11.sp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ArrowUpward, null, Modifier.size(11.dp), tint = Gray)
                Text(speed(tx), color = Gray, style = mono(11.sp))
            }
        }
        Box(
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(Key)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { down = true; tryAwaitRelease(); down = false },
                        onTap = { actions.openSettings(android.provider.Settings.ACTION_VPN_SETTINGS) },
                    )
                }
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) { Text("Disconnect", color = IOS.Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

// ================================================================= ADB (p5/j, p5/k)

private val AdbCyan = Color(0xFF64D2FF)

@Composable
fun AdbCompact() = Compact(
    left = { Glyph(R.drawable.ic_activity_adb_pairing, AdbCyan, 18.dp) },
    right = { Text("ADB", color = AdbCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
)

@Composable
fun AdbExpanded(a: AdbInfo, actions: IslandActions) {
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(AdbCyan.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_activity_adb_pairing, AdbCyan, 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Wireless debugging", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(a.address ?: "Connected", color = AdbCyan, style = mono(13.sp))
        }
        Box(
            Modifier.clip(CircleShape).background(Key)
                .pointerInput(Unit) { detectTapGestures { actions.openSettings(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) } }
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) { Text("Settings", color = AdbCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

// ================================================================= AirDrop (p5/r)

/** AirDrop icon: concentric arcs, spinning while connecting (airdrop_connecting_spin). */
@Composable
private fun AirDropGlyph(size: Dp, spinning: Boolean, incoming: Boolean) {
    val t = rememberInfiniteTransition(label = "airdrop")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "airdrop_spin_angle")
    val pulse by t.animateFloat(0.9f, 1.06f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "airdrop_incoming_pulse")
    Box(
        Modifier.size(size).graphicsLayer { val s = if (incoming) pulse else 1f; scaleX = s; scaleY = s; rotationZ = if (spinning) angle else 0f },
        contentAlignment = Alignment.Center,
    ) { Glyph(R.drawable.ic_activity_wifi, IOS.Blue, size) }
}

@Composable
fun AirDropCompact(a: AirDropInfo) = Compact(
    left = { AirDropGlyph(20.dp, spinning = a.progress == null && !a.isRequest, incoming = a.incoming) },
    right = {
        if (a.progress != null) ProgressRing(a.progress, IOS.Blue, Modifier.size(20.dp), 2.5.dp)
        else Text(if (a.isRequest) "AirDrop" else "Share", color = IOS.Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    },
)

private val AirDropInfo.isRequest get() = buttons.find("accept") != null

@Composable
fun AirDropExpanded(a: AirDropInfo, actions: IslandActions) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(37.dp, 36.dp), contentAlignment = Alignment.Center) {
                AirDropGlyph(30.dp, spinning = a.progress == null && !a.isRequest, incoming = a.incoming)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("AirDrop", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf(a.title, a.text).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { if (a.incoming) "Receiving…" else "Sending…" },
                    color = Gray, fontSize = 13.sp, lineHeight = 16.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (a.progress != null) {
                Spacer(Modifier.width(10.dp))
                Box(contentAlignment = Alignment.Center) {
                    ProgressRing(a.progress, IOS.Blue, Modifier.size(36.dp), 3.5.dp)
                    Text("${(a.progress * 100).toInt()}", color = IOS.Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        val accept = a.buttons.find("accept", "receive", "open")
        val decline = a.buttons.find("decline", "reject", "cancel")
        if (accept != null || decline != null) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (decline != null) Pill("Decline", Key, Color.White, Modifier.weight(1f)) { actions.open(decline.intent) }
                if (accept != null) Pill("Accept", AcceptBg, AcceptText, Modifier.weight(1f)) { actions.open(accept.intent) }
            }
        }
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier, onTap: () -> Unit) {
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.95f else 1f, spring(0.6f, 800f), label = "pill")
    Box(
        modifier.height(44.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { onTap() }) },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

// ================================================================= charging (m5/l1.i) and battery (m5/t)

@Composable
fun ChargingCompact(e: ChargingEvent) = Compact(
    left = {
        Glyph(R.drawable.ic_activity_charging, ChargeGreen, 15.dp)
        Spacer(Modifier.width(4.dp))
        Text("Charging", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    },
    right = {
        Text("${e.level}%", color = ChargeGreen, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(4.dp))
        BatteryGlyph(e.level, ChargeGreen, Modifier.size(29.dp, 14.dp), bolt = true)
    },
)

@Composable
fun ChargingExpanded(e: ChargingEvent) {
    // chargingExpansion: the battery fills from empty to the level (damping 0.825, stiffness 250)
    val fill = remember(e.id) { Animatable(0f) }
    LaunchedEffect(e.id) { fill.animateTo(e.level / 100f, spring(0.825f, 250f)) }
    Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text("Charging", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text("Battery level ${e.level}%", color = Gray, fontSize = 12.sp, maxLines = 1)
        }
        Text("${e.level}%", color = ChargeGreen, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(6.dp))
        BatteryGlyph((fill.value * 100).toInt(), ChargeGreen, Modifier.size(42.dp, 20.dp), bolt = true)
    }
}

/** The original's big low-battery glyph (80×54): dark plate, red body, pink fill, red nib. */
@Composable
private fun LowBatteryGlyph(level: Int, lowPower: Boolean, modifier: Modifier) {
    val body by animateColorAsState(if (lowPower) Color.Black else Color(0xFF7F1D25), tween(350), label = "batteryBody")
    val fillC by animateColorAsState(if (lowPower) IOS.LowPowerYellow else Color(0xFFFF7992), tween(350), label = "batteryFill")
    Canvas(modifier) {
        val nub = size.width * 0.07f
        val bw = size.width - nub - size.width * 0.02f
        val bh = size.height * 0.62f
        val top = (size.height - bh) / 2
        val r = bh * 0.3f
        drawRoundRect(body, Offset(0f, top), Size(bw, bh), CornerRadius(r))
        val inset = bh * 0.1f
        val fw = (bw - inset * 2) * (level.coerceIn(3, 100) / 100f)
        drawRoundRect(fillC, Offset(inset, top + inset), Size(fw, bh - inset * 2), CornerRadius(r * 0.55f))
        drawRoundRect(body, Offset(size.width - nub, size.height * 0.4f), Size(nub, size.height * 0.2f), CornerRadius(nub / 2))
    }
}

@Composable
fun LowBatteryExpanded(e: LowBatteryEvent, actions: IslandActions) {
    val t = rememberInfiniteTransition(label = "batteryPulse")
    val wave by t.animateFloat(0f, 1f, infiniteRepeatable(tween(Spec.BATTERY_SHOCKWAVE_MS, easing = LinearEasing)), label = "shockwave")
    var lowPower by remember { mutableStateOf(actions.isLowPower()) }
    val shockAlpha by animateFloatAsState(if (lowPower) 0f else 1f, tween(300), label = "shockwaveAlpha")
    val subtitle by animateColorAsState(if (lowPower) IOS.LowPowerYellow else SubtitleGray, tween(350), label = "batterySubtitleColor")
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                "Battery Level ${e.level}%", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, style = TextStyle(letterSpacing = (-0.4).sp),
            )
            Spacer(Modifier.height(1.dp))
            AnimatedContent(lowPower, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) }, label = "subtitleTransition") { on ->
                Text(if (on) "Low Power Mode on" else "Low Battery", color = subtitle, fontSize = 13.sp, maxLines = 1)
            }
            if (actions.canToggleLowPower()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.clip(CircleShape).background(if (lowPower) IOS.LowPowerYellow else IOS.LowPowerYellow.copy(alpha = 0.18f))
                        .pointerInput(Unit) { detectTapGestures { lowPower = !lowPower; actions.lowPower(lowPower) } }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) { Text("Low Power Mode", color = if (lowPower) Color.Black else IOS.LowPowerYellow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Box(Modifier.size(80.dp, 54.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    Color(0xFFFF7992).copy(alpha = 0.45f * (1 - wave) * shockAlpha),
                    Offset(size.width * (0.5f - 0.5f * (0.7f + wave * 0.3f)), size.height * (0.5f - 0.5f * (0.62f + wave * 0.38f))),
                    Size(size.width * (0.7f + wave * 0.3f), size.height * (0.62f + wave * 0.38f)),
                    CornerRadius(size.height * 0.25f), style = Stroke(2.dp.toPx()),
                )
            }
            LowBatteryGlyph(e.level, lowPower, Modifier.size(66.dp, 54.dp))
        }
    }
}

// ================================================================= status pills (m5/be.c): icon + 16 sp bold label

@Composable
private fun StatusPill(icon: @Composable () -> Unit, label: String, color: Color, pulse: Boolean = false) {
    // StatusBadgePulsing: ring grows 1 → 2× and fades 0.6 → 0 every 1.2 s
    val t = rememberInfiniteTransition(label = "StatusBadgePulsing")
    val s by t.animateFloat(1f, 2f, infiniteRepeatable(tween(Spec.BADGE_PULSE_MS)), label = "PulseScale")
    val a by t.animateFloat(0.6f, 0f, infiniteRepeatable(tween(Spec.BADGE_PULSE_MS)), label = "PulseAlpha")
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val contentAlpha by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "contentAlpha")
    Compact(
        left = {
            Box(Modifier.graphicsLayer { alpha = contentAlpha }, contentAlignment = Alignment.Center) {
                if (pulse) Box(Modifier.size(22.dp).graphicsLayer { scaleX = s; scaleY = s; alpha = a }.clip(CircleShape).background(color))
                icon()
            }
        },
        right = {
            Text(label, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.graphicsLayer { alpha = contentAlpha })
        },
    )
}

private fun RingerMode.label() = when (this) { RingerMode.RING -> "Ring"; RingerMode.VIBRATE -> "Vibrate"; RingerMode.SILENT -> "Silent" }
private fun RingerMode.color() = if (this == RingerMode.SILENT) RecRed else Color.White

/** RingerIconAnim: the bell swings when the mode changes. */
@Composable
private fun SwingingBell(e: RingerEvent, size: Dp) {
    val rot = remember { Animatable(0f) }
    LaunchedEffect(e.id) {
        rot.animateTo(0f, keyframes {
            durationMillis = 600
            -18f at 80; 16f at 180; -12f at 280; 8f at 380; -4f at 480; 0f at 600
        })
    }
    Box(Modifier.size(size).graphicsLayer { rotationZ = rot.value; transformOrigin = TransformOrigin(0.5f, 0.1f) }, contentAlignment = Alignment.Center) {
        when (e.mode) {
            RingerMode.SILENT -> Glyph(R.drawable.ic_activity_ringer, RecRed, size)
            RingerMode.VIBRATE -> Icon(androidx.compose.material.icons.Icons.Rounded.Vibration, null, Modifier.size(size), tint = Color.White)
            RingerMode.RING -> Icon(androidx.compose.material.icons.Icons.Rounded.NotificationsActive, null, Modifier.size(size), tint = Color.White)
        }
    }
}

@Composable
fun RingerCompact(e: RingerEvent) = Compact(
    left = { SwingingBell(e, 20.dp) },
    right = {
        AnimatedContent(e.mode, transitionSpec = { slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut() }, label = "RingerTextAnim") { m ->
            Text(m.label(), color = m.color(), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    },
)

/** Ringer has no expanded view in the original; a long-press shows the compact pill a little larger. */
@Composable
fun RingerExpanded(e: RingerEvent) = Row(
    Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
) {
    SwingingBell(e, 28.dp)
    Spacer(Modifier.width(12.dp))
    Text(e.mode.label() + " Mode", color = e.mode.color(), fontSize = 17.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun DndCompact(e: DndEvent) = StatusPill(
    { Glyph(R.drawable.ic_activity_dnd, if (e.on) IOS.DndPurple else Gray, 22.dp) },
    if (e.on) "On" else "Off", if (e.on) IOS.DndPurple else Gray, pulse = e.on,
)

@Composable
fun WifiCompact(e: WifiEvent) = StatusPill(
    { Glyph(R.drawable.ic_activity_wifi, if (e.connected) Color(0xFF30A0FF) else Gray, 20.dp) },
    if (e.connected) "Connected" else "Off", if (e.connected) Color(0xFF30A0FF) else Gray, pulse = e.connected,
)

@Composable
fun BluetoothCompact(e: BluetoothEvent) = StatusPill(
    { Glyph(R.drawable.ic_activity_bluetooth, if (e.on) Color(0xFF2E82E3) else Gray, 20.dp) },
    if (e.on) "On" else "Off", if (e.on) Color(0xFF2E82E3) else Gray, pulse = e.on,
)

@Composable
fun LockCompact(e: LockEvent) = Compact(
    left = { LockGlyph(e.unlocked, 1f) },
    right = {},
)

/** Padlock whose shackle lifts and swings open (qc: rotationY 0 → 180, shackleOffset 2.4 dp). */
@Composable
private fun LockGlyph(unlocked: Boolean, scale: Float) {
    val color by animateColorAsState(if (unlocked) Color(0xFF00C853) else Color.White, tween(250), label = "lockColor")
    val rotY by animateFloatAsState(if (unlocked) 180f else 0f, spring(0.75f, 200f), label = "rotationY")
    val lift by animateFloatAsState(if (unlocked) 2.4f else 0f, spring(0.7f, 300f), label = "shackleOffset")
    Canvas(Modifier.size((13 * scale).dp, (17 * scale).dp)) {
        val w = size.width; val h = size.height
        val bodyTop = h * 0.45f
        drawRoundRect(color, Offset(0f, bodyTop), Size(w, h - bodyTop), CornerRadius(w * 0.2f))
        val sw = w * 0.17f
        val sx = w * 0.18f; val sWidth = w * 0.64f
        val lifted = lift.dp.toPx()
        run {
            val p = Path().apply {
                moveTo(sx + sWidth, bodyTop - lifted)
                lineTo(sx + sWidth, h * 0.28f - lifted)
                cubicTo(sx + sWidth, h * 0.02f - lifted, sx, h * 0.02f - lifted, sx, h * 0.28f - lifted)
                if (rotY < 90f) lineTo(sx, bodyTop - lifted) else lineTo(sx, h * 0.36f - lifted)
            }
            drawPath(p, color, style = Stroke(sw))
        }
    }
}

// ================================================================= headphones (m5/be.e–h)

/** airPods3DSpin: the headphones turn around their vertical axis every 4 s. */
@Composable
private fun SpinningHeadphones(size: Dp) {
    val t = rememberInfiniteTransition(label = "airPods3DFrame")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(Spec.AIRPODS_SPIN_MS, easing = LinearEasing)), label = "airPods3DSpin")
    Box(Modifier.graphicsLayer { rotationY = rot; cameraDistance = 12f * density }) {
        Glyph(R.drawable.ic_activity_headphones, Color(0xFFE5E5EA), size)
    }
}

private fun budsColor(level: Int) = when {
    level <= 20 -> Color(0xFFFF453A)
    level <= 50 -> Color(0xFFFF9F0A)
    else -> Color(0xFF34C759)
}

/** headphonesBatterySweep: ring sweeps to the level over 600 ms; the number sits inside (10 sp bold). */
@Composable
private fun BudsBattery(level: Int?, size: Dp) {
    if (level == null) { Box(Modifier.size(8.dp).clip(CircleShape).background(IOS.CallGreen)); return }
    val sweep by animateFloatAsState(level / 100f, tween(600), label = "headphonesBatterySweep")
    val color = budsColor(level)
    Box(contentAlignment = Alignment.Center) {
        ProgressRing(sweep, color, Modifier.size(size), 2.5.dp)
        Text("$level", color = color, fontSize = if (size < 28.dp) 8.sp else 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HeadphonesCompact(e: HeadphonesEvent) = Compact(
    left = { SpinningHeadphones(20.dp) },
    right = { BudsBattery(e.battery, 22.dp) },
)

@Composable
fun HeadphonesExpanded(e: HeadphonesEvent) = Row(
    Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { SpinningHeadphones(26.dp) }
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        Text("Connected", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, maxLines = 1)
        Text(e.name.ifBlank { "AirPods Pro" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    BudsBattery(e.battery, 32.dp)
}
