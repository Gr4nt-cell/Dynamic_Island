package com.gr4nt.island.ui

import android.net.TrafficStats
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gr4nt.island.core.AdbInfo
import com.gr4nt.island.core.AirDropInfo
import com.gr4nt.island.core.AssistantInfo
import com.gr4nt.island.core.AssistantKind
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.ChargingEvent
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.FocusInfo
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.IslandEvent
import com.gr4nt.island.core.LiveInfo
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.MusicInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.Spec
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo
import com.gr4nt.island.core.TorchInfo
import com.gr4nt.island.core.VpnInfo
import com.gr4nt.island.core.WifiEvent
import kotlinx.coroutines.delay

// ================================================================= dispatch

@Composable
fun IslandContent(ev: IslandEvent?, expanded: Boolean, animate: Boolean, screenOn: Boolean, actions: IslandActions) {
    when (ev) {
        null -> Box(Modifier.fillMaxSize())
        is MusicInfo -> if (expanded) MusicExpanded(ev, animate, actions) else MusicCompact(ev, animate)
        is CallInfo -> if (expanded) CallExpanded(ev, actions) else CallCompact(ev)
        is TorchInfo -> if (expanded) TorchExpanded(ev, actions) else TorchCompact()
        is TimerInfo -> if (expanded) TimerExpanded(ev, screenOn, actions) else TimerCompact(ev, screenOn)
        is StopwatchInfo -> if (expanded) StopwatchExpanded(ev, screenOn, actions) else StopwatchCompact(ev, screenOn)
        is RecordingInfo -> if (expanded) RecordingExpanded(ev, screenOn, actions) else RecordingCompact(ev, screenOn)
        is HotspotInfo -> if (expanded) HotspotExpanded(ev, screenOn) else HotspotCompact()
        is VpnInfo -> if (expanded) VpnExpanded(ev, screenOn, actions) else VpnCompact()
        is MapsInfo -> if (expanded) MapsExpanded(ev, actions) else MapsCompact(ev)
        is LiveInfo -> if (expanded) LiveExpanded(ev, actions) else LiveCompact(ev)
        is DownloadInfo -> if (expanded) DownloadExpanded(ev, actions) else DownloadCompact(ev)
        is AssistantInfo -> if (expanded) AssistantExpanded(ev) else AssistantCompact(ev)
        is AirDropInfo -> if (expanded) AirDropExpanded(ev) else AirDropCompact(ev)
        is AdbInfo -> if (expanded) AdbExpanded(ev, actions) else AdbCompact()
        is FocusInfo -> if (expanded) FocusExpanded(ev, screenOn) else FocusCompact(ev, screenOn)
        is NoteEvent -> NoteExpanded(ev)
        is ChargingEvent -> if (expanded) ChargingExpanded(ev) else ChargingCompact(ev)
        is LowBatteryEvent -> LowBatteryExpanded(ev, actions)
        is RingerEvent -> if (expanded) RingerExpanded(ev) else RingerCompact(ev)
        is DndEvent -> DndCompact(ev)
        is HeadphonesEvent -> if (expanded) HeadphonesExpanded(ev) else HeadphonesCompact(ev)
        is WifiEvent -> WifiCompact(ev)
        is BluetoothEvent -> BluetoothCompact(ev)
        is LockEvent -> LockCompact(ev)
        is FaceIdEvent -> if (expanded) FaceIdExpanded(ev) else FaceIdCompact(ev)
    }
}

/** Tap on empty space in an expanded card opens the app (or settings page) behind the activity. */
fun openTarget(e: IslandEvent, actions: IslandActions) {
    when (e) {
        is CallInfo -> actions.showCall()
        is MusicInfo -> actions.openApp(e.pkg)
        is TimerInfo -> if (e.intent != null) actions.open(e.intent) else actions.openApp(e.pkg)
        is StopwatchInfo -> if (e.intent != null) actions.open(e.intent) else actions.openApp(e.pkg)
        is RecordingInfo -> if (e.intent != null) actions.open(e.intent) else actions.openApp(e.pkg)
        is MapsInfo -> actions.open(e.intent)
        is LiveInfo -> actions.open(e.intent)
        is DownloadInfo -> actions.open(e.intent)
        is AirDropInfo -> actions.open(e.intent)
        is AssistantInfo -> actions.openApp(e.pkg)
        is FocusInfo -> if (e.intent != null) actions.open(e.intent) else actions.openApp(e.pkg)
        is NoteEvent -> actions.open(e.intent)
        is VpnInfo -> actions.openSettings(android.provider.Settings.ACTION_VPN_SETTINGS)
        is HotspotInfo -> actions.openSettings(android.provider.Settings.ACTION_WIRELESS_SETTINGS)
        is AdbInfo -> actions.openSettings(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        is ChargingEvent, is LowBatteryEvent -> actions.openSettings(android.content.Intent.ACTION_POWER_USAGE_SUMMARY)
        is RingerEvent -> actions.openSettings(android.provider.Settings.ACTION_SOUND_SETTINGS)
        is DndEvent -> actions.openSettings("android.settings.ZEN_MODE_SETTINGS")
        is HeadphonesEvent, is BluetoothEvent -> actions.openSettings(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
        is WifiEvent -> actions.openSettings(android.provider.Settings.ACTION_WIFI_SETTINGS)
        is TorchInfo, is LockEvent, is FaceIdEvent -> Unit
    }
}

// ================================================================= music

@Composable
fun MusicCompact(m: MusicInfo, animate: Boolean) {
    val accent = remember(m.art) { accentOf(m.art) }
    // art_scale: artwork shrinks a little while paused
    val artScale by animateFloatAsState(if (m.playing) 1f else 0.86f, spring(0.6f, 300f), label = "art_scale")
    Compact(
        left = { Art(m.art, 24.dp, RoundedCornerShape(Spec.MUSIC_ART_CORNER_PCT), Modifier.graphicsLayer { scaleX = artScale; scaleY = artScale }) },
        right = { Equalizer(m.playing, animate, accent) },
    )
}

@Composable
fun MusicExpanded(m: MusicInfo, animate: Boolean, actions: IslandActions) {
    val accent = remember(m.art) { accentOf(m.art) }
    val now = rememberNow(m.playing)
    val pos = m.livePosition(now)
    val artScale by animateFloatAsState(if (m.playing) 1f else 0.88f, spring(0.6f, 300f), label = "art_scale")
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Art(m.art, 56.dp, RoundedCornerShape(14.dp), Modifier.graphicsLayer { scaleX = artScale; scaleY = artScale })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(m.title, 15.sp, weight = FontWeight.SemiBold)
                T(m.artist, 13.sp, accent.copy(alpha = 0.85f))
            }
            Spacer(Modifier.width(8.dp))
            Equalizer(m.playing, animate, accent, Modifier.size(26.dp, 18.dp))
        }
        Spacer(Modifier.weight(1f))
        if (m.durationMs > 0) {
            val accent2 = remember(m.art) { artColors(m.art, IOS.Pink).deep }
            var scrubbing by remember { mutableStateOf<Float?>(null) }
            val shown = scrubbing?.let { (it * m.durationMs).toLong() } ?: pos
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(formatDuration(shown), 11.sp, if (scrubbing != null) Color.White else IOS.Secondary, mono = true)
                WaveProgress(
                    seed = m.pkg + m.title,
                    progress = pos.toFloat() / m.durationMs,
                    playing = m.playing,
                    animate = animate,
                    accent = accent,
                    accent2 = accent2,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp).height(22.dp),
                    onScrub = { scrubbing = it },
                    onSeek = { f -> actions.media(m.token, "seek:" + (f * m.durationMs).toLong()) },
                )
                T("-" + formatDuration(m.durationMs - shown), 11.sp, if (scrubbing != null) Color.White else IOS.Secondary, mono = true)
            }
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.FastRewind, Color.Transparent, 44.dp, 30.dp, nudge = -6f) { actions.media(m.token, "prev") }
            // play/pause morph (320 ms)
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(m.playing, transitionSpec = { fadeIn(tween(Spec.PLAY_MORPH_MS)) togetherWith fadeOut(tween(Spec.PLAY_MORPH_MS)) }, label = "morph_progress") { playing ->
                    RoundButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Color.Transparent, 52.dp, 40.dp) { actions.media(m.token, "toggle") }
                }
            }
            RoundButton(Icons.Rounded.FastForward, Color.Transparent, 44.dp, 30.dp, nudge = 6f) { actions.media(m.token, "next") }
        }
    }
}

// ================================================================= calls

private fun callStatus(c: CallInfo, now: Long): String = when {
    c.ringing -> "Incoming call"
    c.answeredAt == null -> "Calling…"
    else -> formatDuration(now - c.answeredAt)
}

@Composable
fun CallCompact(c: CallInfo) {
    // The timer only ticks once the call is answered (outgoing calls show "Calling…" until then).
    val now = rememberNow(c.answeredAt != null)
    Compact(
        left = {
            if (c.ringing) PulseBehind(IOS.CallGreen, 22.dp) { Badge(Icons.Rounded.Call, IOS.CallGreen, 22.dp) }
            else Badge(Icons.Rounded.Call, IOS.CallGreen, 22.dp)
        },
        right = { T(callStatus(c, now), 13.sp, if (c.answeredAt != null) IOS.CallGreen else IOS.Secondary, FontWeight.SemiBold, mono = true) },
    )
}

@Composable
fun CallExpanded(c: CallInfo, actions: IslandActions) {
    val now = rememberNow(c.answeredAt != null)
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFA2A2B0), Color(0xFF5E5E6C)))),
            contentAlignment = Alignment.Center,
        ) {
            T(c.label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", 21.sp, weight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(callStatus(c, now), 12.sp, if (c.answeredAt != null) IOS.CallGreen else IOS.Secondary, mono = true)
            T(c.label, 17.sp, weight = FontWeight.SemiBold)
        }
        if (c.ringing) {
            RoundButton(Icons.Rounded.CallEnd, IOS.Red) { actions.hangUp() }
            Spacer(Modifier.width(12.dp))
            PulseBehind(IOS.CallGreen, 48.dp) { RoundButton(Icons.Rounded.Call, IOS.CallGreen) { actions.answer() } }
        } else {
            RoundButton(Icons.Rounded.CallEnd, IOS.Red) { actions.hangUp() }
        }
    }
}

// ================================================================= flashlight

@Composable
fun TorchCompact() = Compact(
    left = { Badge(Icons.Rounded.FlashlightOn, IOS.Yellow, 22.dp) },
    right = { T("On", 13.sp, IOS.Yellow, FontWeight.SemiBold) },
)

@Composable
fun TorchExpanded(t: TorchInfo, actions: IslandActions) {
    val adjustable = t.maxLevel > 1
    var fraction by remember(t.maxLevel) { mutableFloatStateOf(t.level.toFloat() / t.maxLevel) }
    val act by rememberUpdatedState(actions)
    Column(Modifier.fillMaxSize().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.width(96.dp).weight(1f).clip(RoundedCornerShape(28.dp)).background(IOS.Fill)
                .pointerInput(adjustable) {
                    if (!adjustable) return@pointerInput
                    detectVerticalDragGestures { _, dy ->
                        fraction = (fraction - dy / size.height).coerceIn(1f / t.maxLevel, 1f)
                        val lvl = (fraction * t.maxLevel).toInt().coerceAtLeast(1)
                        if (lvl != t.level) act.torchLevel(lvl)
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(if (adjustable) fraction else 1f)
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFF4B0), IOS.Yellow)))
            )
        }
        Spacer(Modifier.height(14.dp))
        RoundButton(Icons.Rounded.FlashlightOn, IOS.Yellow, 52.dp, 26.dp, tint = Color.Black) { act.torch(false) }
    }
}

// ================================================================= timer / stopwatch

@Composable
fun TimerCompact(t: TimerInfo, screenOn: Boolean) {
    val now = rememberNow(!t.paused && screenOn)
    val left = t.remaining(now)
    Compact(
        left = {
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(left.toFloat() / t.totalMs.coerceAtLeast(1), IOS.Orange, Modifier.size(22.dp), 2.5.dp)
                Ic(Icons.Rounded.HourglassTop, IOS.Orange, 12.dp)
            }
        },
        right = { T(formatCountdown(left), 14.sp, if (t.paused) IOS.Orange.copy(alpha = 0.6f) else IOS.Orange, FontWeight.SemiBold, mono = true) },
    )
}

@Composable
fun TimerExpanded(t: TimerInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(!t.paused && screenOn)
    val left = t.remaining(now)
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            ProgressRing(left.toFloat() / t.totalMs.coerceAtLeast(1), IOS.Orange, Modifier.size(44.dp), 4.dp)
            Ic(if (t.paused) Icons.Rounded.Pause else Icons.Rounded.HourglassTop, IOS.Orange, 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        T(if (t.paused) "Paused" else "Timer", 14.sp, IOS.Orange.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
        T(formatCountdown(left), 30.sp, IOS.Orange, FontWeight.Light, mono = true)
        Spacer(Modifier.width(10.dp))
        RoundButton(Icons.Rounded.OpenInNew, IOS.Orange.copy(alpha = 0.25f), 34.dp, 17.dp, tint = IOS.Orange) {
            if (t.intent != null) actions.open(t.intent) else actions.openApp(t.pkg)
        }
    }
}

@Composable
fun StopwatchCompact(s: StopwatchInfo, screenOn: Boolean) {
    val now = rememberNow(!s.paused && screenOn)
    Compact(
        left = { Ic(Icons.Rounded.Timer, IOS.StopwatchOrange, 20.dp) },
        right = { T(formatDuration(s.elapsed(now)), 14.sp, IOS.StopwatchOrange, FontWeight.SemiBold, mono = true) },
    )
}

@Composable
fun StopwatchExpanded(s: StopwatchInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(!s.paused && screenOn)
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Badge(Icons.Rounded.Timer, IOS.StopwatchOrange, 40.dp, 22.dp)
        Spacer(Modifier.width(12.dp))
        T(if (s.paused) "Paused" else "Stopwatch", 14.sp, IOS.StopwatchOrange.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
        T(formatDuration(s.elapsed(now)), 30.sp, IOS.StopwatchOrange, FontWeight.Light, mono = true)
        Spacer(Modifier.width(10.dp))
        RoundButton(Icons.Rounded.OpenInNew, IOS.StopwatchOrange.copy(alpha = 0.25f), 34.dp, 17.dp, tint = IOS.StopwatchOrange) {
            if (s.intent != null) actions.open(s.intent) else actions.openApp(s.pkg)
        }
    }
}

// ================================================================= recording

@Composable
fun RecordingCompact(r: RecordingInfo, screenOn: Boolean) {
    val now = rememberNow(screenOn)
    Compact(
        left = {
            RecDot()
            Spacer(Modifier.width(6.dp))
            Ic(if (r.type == RecKind.SCREEN) Icons.Rounded.Videocam else Icons.Rounded.Mic, IOS.Red, 18.dp)
        },
        right = { T(formatDuration(now - r.since), 14.sp, IOS.Red, FontWeight.SemiBold, mono = true) },
    )
}

@Composable
fun RecordingExpanded(r: RecordingInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(screenOn)
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        PulseBehind(IOS.Red, 40.dp) { Badge(if (r.type == RecKind.SCREEN) Icons.Rounded.Videocam else Icons.Rounded.Mic, IOS.Red, 40.dp, 22.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(if (r.type == RecKind.SCREEN) "Screen Recording" else "Recording", 15.sp, weight = FontWeight.SemiBold)
            T(formatDuration(now - r.since), 22.sp, IOS.Red, FontWeight.Light, mono = true)
        }
        if (r.intent != null || r.pkg != null) {
            RoundButton(Icons.Rounded.OpenInNew, IOS.Red.copy(alpha = 0.25f), 38.dp, 18.dp, tint = IOS.Red) {
                if (r.intent != null) actions.open(r.intent) else actions.openApp(r.pkg)
            }
        }
    }
}

// ================================================================= hotspot / VPN / ADB

@Composable
fun HotspotCompact() = Compact(
    left = { Badge(Icons.Rounded.WifiTethering, IOS.Green, 22.dp) },
    right = { T("Hotspot", 12.sp, IOS.Green, FontWeight.SemiBold) },
)

@Composable
fun HotspotExpanded(h: HotspotInfo, screenOn: Boolean) {
    val now = rememberNow(screenOn, 60_000)
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        PulseBehind(IOS.Green, 44.dp) { Badge(Icons.Rounded.WifiTethering, IOS.Green, 44.dp, 24.dp) }
        Spacer(Modifier.width(14.dp))
        Column {
            T("Personal Hotspot", 16.sp, weight = FontWeight.SemiBold)
            T("On for ${((now - h.since) / 60_000).coerceAtLeast(0)} min", 13.sp, IOS.Green)
        }
    }
}

@Composable
fun VpnCompact() = Compact(
    left = { Badge(Icons.Rounded.VpnLock, IOS.Blue, 22.dp) },
    right = { T("VPN", 13.sp, IOS.Blue, FontWeight.Bold) },
)

/** Speeds formatted like the original (m5/im): B/s, KB/s, MB/s, GB/s. */
private fun speed(bps: Long): String = when {
    bps < 1024 -> "$bps B/s"
    bps < 1024 * 1024 -> "%.0f KB/s".format(bps / 1024f)
    bps < 1024L * 1024 * 1024 -> "%.1f MB/s".format(bps / 1048576f)
    else -> "%.1f GB/s".format(bps / 1073741824f)
}

@Composable
fun VpnExpanded(v: VpnInfo, screenOn: Boolean, actions: IslandActions) {
    val now = rememberNow(screenOn)
    var rx by remember { mutableStateOf(0L) }
    var tx by remember { mutableStateOf(0L) }
    LaunchedEffect(screenOn) {
        var lastRx = TrafficStats.getTotalRxBytes(); var lastTx = TrafficStats.getTotalTxBytes()
        while (screenOn) {
            delay(1_000)
            val r = TrafficStats.getTotalRxBytes(); val t = TrafficStats.getTotalTxBytes()
            rx = (r - lastRx).coerceAtLeast(0); tx = (t - lastTx).coerceAtLeast(0)
            lastRx = r; lastTx = t
        }
    }
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Badge(Icons.Rounded.VpnLock, IOS.Blue, 44.dp, 24.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T("VPN", 16.sp, weight = FontWeight.SemiBold)
            T("Connected · ${formatDuration(now - v.since)}", 13.sp, IOS.Blue, mono = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ic(Icons.Rounded.ArrowDownward, IOS.Green, 12.dp); T(speed(rx), 11.sp, IOS.Secondary, mono = true)
                Spacer(Modifier.width(8.dp))
                Ic(Icons.Rounded.ArrowUpward, IOS.Orange, 12.dp); T(speed(tx), 11.sp, IOS.Secondary, mono = true)
            }
        }
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(IOS.Red.copy(alpha = 0.22f))
                .pointerInput(Unit) { detectTapGestures { actions.openSettings(android.provider.Settings.ACTION_VPN_SETTINGS) } }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) { T("Disconnect", 13.sp, IOS.Red, FontWeight.SemiBold) }
    }
}

@Composable
fun AdbCompact() = Compact(
    left = { Badge(Icons.Rounded.Code, IOS.Mint, 22.dp) },
    right = { T("ADB", 12.sp, IOS.Mint, FontWeight.Bold) },
)

@Composable
fun AdbExpanded(a: AdbInfo, actions: IslandActions) {
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Badge(Icons.Rounded.Code, IOS.Mint, 40.dp, 22.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T("Wireless debugging", 15.sp, weight = FontWeight.SemiBold)
            T(a.address ?: "On", 13.sp, IOS.Mint, mono = true)
        }
        RoundButton(Icons.Rounded.OpenInNew, IOS.Mint.copy(alpha = 0.22f), 36.dp, 18.dp, tint = IOS.Mint) { actions.openSettings(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) }
    }
}

// ================================================================= maps / live / downloads

@Composable
private fun ArrowTile(bitmap: android.graphics.Bitmap?, size: androidx.compose.ui.unit.Dp) {
    val img = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Brush.linearGradient(listOf(IOS.Blue, IOS.Indigo))), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, Modifier.size(size * 0.7f), contentScale = ContentScale.Fit, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White))
        else Ic(Icons.Rounded.Navigation, Color.White, size * 0.6f)
    }
}

@Composable
fun MapsCompact(m: MapsInfo) = Compact(
    left = { ArrowTile(m.arrow, 22.dp) },
    right = { T(m.distance.take(10), 12.sp, IOS.Blue, FontWeight.Bold) },
)

@Composable
fun MapsExpanded(m: MapsInfo, actions: IslandActions) {
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        ArrowTile(m.arrow, 56.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(m.distance, 22.sp, IOS.Blue, FontWeight.Bold)
            T(m.instruction, 14.sp, lines = 2)
            if (m.eta.isNotBlank()) T(m.eta, 12.sp, IOS.Secondary)
        }
    }
}

@Composable
private fun AppIcon(bitmap: android.graphics.Bitmap?, size: androidx.compose.ui.unit.Dp, fallback: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    val img = remember(bitmap) { bitmap?.asImageBitmap() }
    if (img != null) Image(img, null, Modifier.size(size).clip(RoundedCornerShape(size / 4.5f)), contentScale = ContentScale.Crop)
    else Badge(fallback, color, size)
}

@Composable
fun LiveCompact(l: LiveInfo) {
    val accent = remember(l.icon) { accentOf(l.icon, IOS.Green) }
    Compact(
        left = { AppIcon(l.icon, 22.dp, Icons.Rounded.DirectionsCar, accent) },
        right = {
            if (l.progress != null) ProgressRing(l.progress, accent, Modifier.size(20.dp), 3.dp)
            else T(l.title.take(8), 12.sp, accent, FontWeight.SemiBold)
        },
    )
}

@Composable
fun LiveExpanded(l: LiveInfo, actions: IslandActions) {
    val accent = remember(l.icon) { accentOf(l.icon, IOS.Green) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(l.icon, 40.dp, Icons.Rounded.DirectionsCar, accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(l.app, 12.sp, accent)
                T(l.title, 15.sp, weight = FontWeight.SemiBold)
                T(l.text, 13.sp, IOS.Secondary)
            }
        }
        Spacer(Modifier.weight(1f))
        if (l.progress != null) {
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(l.progress).clip(CircleShape).background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent))))
            }
        }
    }
}

@Composable
fun DownloadCompact(d: DownloadInfo) {
    val color = if (d.completed) IOS.Green else IOS.Blue
    Compact(
        left = { AppIcon(d.icon, 22.dp, Icons.Rounded.Download, IOS.Blue) },
        right = {
            if (d.completed) Ic(Icons.Rounded.CheckCircle, IOS.Green, 20.dp)
            else Box(contentAlignment = Alignment.Center) {
                ProgressRing(d.progress ?: 0f, color, Modifier.size(20.dp), 2.5.dp)
                Ic(Icons.Rounded.ArrowDownward, color, 11.dp)
            }
        },
    )
}

@Composable
fun DownloadExpanded(d: DownloadInfo, actions: IslandActions) {
    val color = if (d.completed) IOS.Green else IOS.Blue
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(d.icon, 40.dp, Icons.Rounded.Download, IOS.Blue)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(d.name, 14.sp, weight = FontWeight.SemiBold)
            T(if (d.completed) "Completed" else d.detail.ifBlank { d.progress?.let { "${(it * 100).toInt()}%" } ?: "Downloading…" }, 12.sp, color)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(color.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(d.progress ?: 0f).clip(CircleShape).background(color))
            }
        }
        if (!d.completed && d.cancel != null) {
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Rounded.Close, IOS.Fill, 32.dp, 16.dp) { actions.open(d.cancel) }
        }
    }
}

// ================================================================= Siri / Gemini / AirDrop

private val thinkingSteps = listOf("Listening…", "Thinking…", "Searching…", "Reading screen…")

@Composable
fun AssistantCompact(a: AssistantInfo) {
    if (a.type == AssistantKind.GEMINI) Compact(
        left = { GeminiSpark(20.dp) },
        right = { T("Gemini", 13.sp, Color(0xFFB9A3F0), FontWeight.SemiBold) },
    ) else Compact(
        left = { SiriOrb(22.dp) },
        right = { SiriOrb(14.dp, speedMs = 3200) },
    )
}

@Composable
fun AssistantExpanded(a: AssistantInfo) {
    // SiriThinkingTextAlpha: label breathes with the 950 ms thinking pulse
    val t = rememberInfiniteTransition(label = "think")
    val alpha by t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(Spec.SIRI_THINK_MS), RepeatMode.Reverse), label = "SiriThinkingTextAlpha")
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(a.since) { while (true) { delay(2_400); step = (step + 1) % 2 } }
    if (a.type == AssistantKind.GEMINI) {
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 34.dp, bottom = 12.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            GeminiSpark(38.dp)
            Spacer(Modifier.height(12.dp))
            T("Gemini", 18.sp, weight = FontWeight.SemiBold)
            T(thinkingSteps[step], 13.sp, Color(0xFFB9A3F0).copy(alpha = alpha))
        }
    } else {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 30.dp, bottom = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            SiriOrb(48.dp)
            Spacer(Modifier.height(10.dp))
            T(thinkingSteps[step], 13.sp, Color.White.copy(alpha = alpha))
        }
    }
}

/** AirDrop icon: concentric arcs, spinning while connecting (airdrop_connecting_spin). */
@Composable
private fun AirDropGlyph(size: androidx.compose.ui.unit.Dp, spinning: Boolean, incoming: Boolean) {
    val t = rememberInfiniteTransition(label = "airdrop")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "airdrop_spin_angle")
    val pulse by t.animateFloat(0.85f, 1.08f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "airdrop_incoming_pulse")
    Canvas(Modifier.size(size).graphicsLayer { val s = if (incoming) pulse else 1f; scaleX = s; scaleY = s }) {
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val brush = Brush.linearGradient(listOf(IOS.Cyan, IOS.Blue))
        rotate(if (spinning) angle else 0f) {
            for (i in 1..3) {
                val r = this.size.minDimension / 2 * i / 3f
                drawArc(brush, 200f, 140f, false, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(this.size.minDimension * 0.08f))
            }
        }
        drawCircle(IOS.Cyan, this.size.minDimension * 0.08f, c)
    }
}

@Composable
fun AirDropCompact(a: AirDropInfo) = Compact(
    left = { AirDropGlyph(22.dp, spinning = a.progress == null, incoming = a.incoming) },
    right = { if (a.progress != null) ProgressRing(a.progress, IOS.Cyan, Modifier.size(20.dp), 2.5.dp) else T("Share", 12.sp, IOS.Cyan, FontWeight.SemiBold) },
)

@Composable
fun AirDropExpanded(a: AirDropInfo) {
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        AirDropGlyph(40.dp, spinning = a.progress == null, incoming = a.incoming)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(a.title, 15.sp, weight = FontWeight.SemiBold)
            T(a.text.ifBlank { if (a.incoming) "Receiving…" else "Sending…" }, 12.sp, IOS.Cyan)
        }
        if (a.progress != null) Box(contentAlignment = Alignment.Center) {
            ProgressRing(a.progress, IOS.Cyan, Modifier.size(36.dp), 3.5.dp)
            T("${(a.progress * 100).toInt()}", 10.sp, IOS.Cyan, FontWeight.Bold)
        }
    }
}

// ================================================================= HyperOS Super Island

/** The right-hand value of a Super Island activity: live timer, digit, right text or progress. */
@Composable
private fun FocusValue(f: FocusInfo, screenOn: Boolean, size: androidx.compose.ui.unit.TextUnit, ring: androidx.compose.ui.unit.Dp) {
    val accent = remember(f) { accentFor(f) }
    val now = rememberNow(f.timer?.running == true && screenOn)
    when {
        f.timer != null -> T(formatDuration(f.timer.valueAt(now)), size, accent, FontWeight.SemiBold, mono = true)
        f.digit != null -> T(f.digit, size, accent, FontWeight.SemiBold, mono = true)
        f.rightText != null -> T(f.rightText, size * 0.9f, accent, FontWeight.SemiBold)
        f.rightPic != null -> AppIcon(f.rightPic, ring, Icons.Rounded.Widgets, accent)
        f.progress != null -> ProgressRing(f.progress, accent, Modifier.size(ring), 3.dp)
        else -> T(f.title.take(10), size * 0.9f, accent, FontWeight.SemiBold)
    }
}

@Composable
fun FocusCompact(f: FocusInfo, screenOn: Boolean) {
    val accent = remember(f) { accentFor(f) }
    Compact(
        left = { AppIcon(f.smallPic ?: f.leftPic, 22.dp, Icons.Rounded.Widgets, accent) },
        right = { FocusValue(f, screenOn, 13.sp, 20.dp) },
    )
}

@Composable
fun FocusExpanded(f: FocusInfo, screenOn: Boolean) {
    val accent = remember(f) { accentFor(f) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            AppIcon(f.leftPic ?: f.smallPic, 44.dp, Icons.Rounded.Widgets, accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(f.frontTitle.ifBlank { f.app }, 12.sp, accent, FontWeight.SemiBold)
                T(f.title, 15.sp, weight = FontWeight.SemiBold)
                if (f.content.isNotBlank()) T(f.content, 13.sp, IOS.Secondary, lines = 2)
            }
            Spacer(Modifier.width(10.dp))
            FocusValue(f, screenOn, 22.sp, 38.dp)
        }
        if (f.progress != null && (f.timer != null || f.digit != null || f.rightText != null || f.rightPic != null)) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(f.progress).clip(CircleShape).background(accent))
            }
        }
    }
}

// ================================================================= notifications

@Composable
fun NoteExpanded(n: NoteEvent) {
    val img = remember(n.icon) { n.icon?.asImageBitmap() }
    val accent = remember(n.icon) { accentOf(n.icon, IOS.Blue) }
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (img != null) Image(img, null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        else Badge(Icons.Rounded.NotificationsActive, accent, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(n.app, 12.sp, accent, FontWeight.SemiBold, modifier = Modifier.weight(1f))
                T("now", 12.sp, IOS.Secondary)
            }
            T(n.title, 15.sp, weight = FontWeight.SemiBold)
            T(n.text, 14.sp, Color(0xDDFFFFFF), FontWeight.Normal, lines = 2)
        }
    }
}

// ================================================================= battery

@Composable
fun ChargingCompact(e: ChargingEvent) = Compact(
    left = { Ic(Icons.Rounded.Bolt, IOS.CallGreen, 18.dp); Spacer(Modifier.width(3.dp)); T("Charging", 13.sp, weight = FontWeight.SemiBold) },
    right = { T("${e.level}%", 13.sp, IOS.CallGreen, FontWeight.SemiBold); Spacer(Modifier.width(6.dp)); BatteryGlyph(e.level, IOS.CallGreen, Modifier.size(26.dp, 13.dp), bolt = true) },
)

@Composable
fun ChargingExpanded(e: ChargingEvent) = Row(
    Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        T("Charging", 16.sp, weight = FontWeight.SemiBold)
        T("${e.level}%", 22.sp, IOS.CallGreen, FontWeight.Bold)
    }
    BatteryGlyph(e.level, IOS.CallGreen, Modifier.size(62.dp, 30.dp), bolt = true)
}

/** Low battery (m5/t): shockwave ring around the battery, Low Power Mode toggle. */
@Composable
fun LowBatteryExpanded(e: LowBatteryEvent, actions: IslandActions) {
    val t = rememberInfiniteTransition(label = "batteryPulse")
    val wave by t.animateFloat(0f, 1f, infiniteRepeatable(tween(Spec.BATTERY_SHOCKWAVE_MS, easing = LinearEasing)), label = "shockwave")
    var lowPower by remember { mutableStateOf(actions.isLowPower()) }
    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp, 48.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(IOS.BatteryRed.copy(alpha = 0.5f * (1 - wave)), radius = this.size.minDimension / 2 * (0.5f + wave * 0.9f), style = Stroke(3f))
            }
            BatteryGlyph(e.level, if (lowPower) IOS.LowPowerYellow else IOS.BatteryRed, Modifier.size(50.dp, 24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            T("Low Battery", 16.sp, weight = FontWeight.SemiBold)
            T("${e.level}% remaining", 13.sp, IOS.BatteryPink)
        }
        if (actions.canToggleLowPower()) {
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (lowPower) IOS.LowPowerYellow else IOS.LowPowerYellow.copy(alpha = 0.2f))
                    .pointerInput(Unit) { detectTapGestures { lowPower = !lowPower; actions.lowPower(lowPower) } }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) { T("Low Power", 12.sp, if (lowPower) Color.Black else IOS.LowPowerYellow, FontWeight.SemiBold) }
        }
    }
}

// ================================================================= ringer / DND / Wi-Fi / Bluetooth

private fun RingerMode.label() = when (this) { RingerMode.RING -> "Ring"; RingerMode.VIBRATE -> "Vibrate"; RingerMode.SILENT -> "Silent" }
private fun RingerMode.icon() = when (this) { RingerMode.RING -> Icons.Rounded.NotificationsActive; RingerMode.VIBRATE -> Icons.Rounded.Vibration; RingerMode.SILENT -> Icons.Rounded.NotificationsOff }
private fun RingerMode.color() = if (this == RingerMode.SILENT) IOS.Red else IOS.Orange

/** RingerIconAnim: the bell swings when the mode changes. */
@Composable
private fun SwingingBell(e: RingerEvent, size: androidx.compose.ui.unit.Dp) {
    val rot = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(e.id) {
        rot.animateTo(0f, keyframes {
            durationMillis = 600
            -18f at 80; 16f at 180; -12f at 280; 8f at 380; -4f at 480; 0f at 600
        })
    }
    Box(Modifier.graphicsLayer { rotationZ = rot.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f) }) {
        Badge(e.mode.icon(), e.mode.color(), size)
    }
}

@Composable
fun RingerCompact(e: RingerEvent) = Compact(
    left = { SwingingBell(e, 22.dp) },
    right = {
        // RingerTextAnim: label slides in
        AnimatedContent(e.mode, transitionSpec = { slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut() }, label = "RingerTextAnim") { m ->
            T(m.label(), 13.sp, m.color(), FontWeight.SemiBold)
        }
    },
)

@Composable
fun RingerExpanded(e: RingerEvent) = Row(
    Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
) {
    SwingingBell(e, 40.dp)
    Spacer(Modifier.width(12.dp))
    T(e.mode.label() + " mode", 16.sp, e.mode.color(), FontWeight.SemiBold)
}

@Composable
fun DndCompact(e: DndEvent) = Compact(
    left = { if (e.on) PulseBehind(IOS.DndPurple, 22.dp) { Badge(Icons.Rounded.DarkMode, IOS.DndPurple, 22.dp) } else Badge(Icons.Rounded.DarkMode, IOS.Gray, 22.dp) },
    right = { T(if (e.on) "Focus On" else "Focus Off", 12.sp, if (e.on) IOS.DndPurple else IOS.Gray, FontWeight.SemiBold) },
)

@Composable
fun WifiCompact(e: WifiEvent) = Compact(
    left = {
        if (e.connected) PulseBehind(IOS.WifiBlue, 22.dp) { Badge(Icons.Rounded.Wifi, IOS.WifiBlue, 22.dp) }
        else Badge(Icons.Rounded.WifiOff, IOS.Gray, 22.dp)
    },
    right = { T(if (e.connected) "Connected" else "Wi-Fi Off", 12.sp, if (e.connected) IOS.WifiBlue else IOS.Gray, FontWeight.SemiBold) },
)

@Composable
fun BluetoothCompact(e: BluetoothEvent) = Compact(
    left = {
        if (e.on) PulseBehind(IOS.BtBlue, 22.dp) { Badge(Icons.Rounded.Bluetooth, IOS.BtBlue, 22.dp) }
        else Badge(Icons.Rounded.BluetoothDisabled, IOS.Gray, 22.dp)
    },
    right = { T(if (e.on) "On" else "Off", 13.sp, if (e.on) IOS.BtBlue else IOS.Gray, FontWeight.SemiBold) },
)

// ================================================================= headphones

/** airPods3DSpin: the headphones turn around their vertical axis every 4 s. */
@Composable
private fun SpinningHeadphones(size: androidx.compose.ui.unit.Dp) {
    val t = rememberInfiniteTransition(label = "airPods3DFrame")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(Spec.AIRPODS_SPIN_MS, easing = LinearEasing)), label = "airPods3DSpin")
    Box(Modifier.graphicsLayer { rotationY = rot; cameraDistance = 12f * density }) { Ic(Icons.Rounded.Headphones, Color.White, size) }
}

@Composable
private fun BudsBattery(level: Int?, size: androidx.compose.ui.unit.Dp) {
    if (level == null) { Box(Modifier.size(8.dp).clip(CircleShape).background(IOS.CallGreen)); return }
    val color = if (level <= 20) IOS.Red else IOS.CallGreen
    Box(contentAlignment = Alignment.Center) {
        ProgressRing(level / 100f, color, Modifier.size(size), 2.5.dp) // headphonesBatterySweep
        T("$level", 8.sp, color, FontWeight.Bold)
    }
}

@Composable
fun HeadphonesCompact(e: HeadphonesEvent) = Compact(
    left = { SpinningHeadphones(20.dp) },
    right = { BudsBattery(e.battery, 22.dp) },
)

@Composable
fun HeadphonesExpanded(e: HeadphonesEvent) = Row(
    Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically,
) {
    SpinningHeadphones(28.dp)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        T(e.name, 15.sp, weight = FontWeight.SemiBold)
        T("Connected", 12.sp, IOS.Cyan)
    }
    BudsBattery(e.battery, 32.dp)
}

// ================================================================= lock / Face ID

@Composable
fun LockCompact(e: LockEvent) = Compact(
    left = {
        AnimatedContent(e.unlocked, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) }, label = "lock") { u ->
            Ic(if (u) Icons.Rounded.LockOpen else Icons.Rounded.Lock, if (u) IOS.Green else Color.White, 18.dp)
        }
    },
    right = {},
)

/** Face ID scan (m5/qc): bracket glyph, laser sweeping 0.1→0.9 (1.8 s, reverse), ring spinning (2 s). */
@Composable
private fun FaceGlyph(size: androidx.compose.ui.unit.Dp, status: FaceIdStatus) {
    val t = rememberInfiniteTransition(label = "faceIdScan")
    val laser by t.animateFloat(0.1f, 0.9f, infiniteRepeatable(tween(Spec.FACEID_LASER_MS), RepeatMode.Reverse), label = "laserY")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(Spec.FACEID_SPIN_MS, easing = LinearEasing)), label = "spinRotation")
    val color = when (status) { FaceIdStatus.FAILED -> IOS.Red; else -> IOS.FaceGreen }
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val sw = w * 0.06f; val b = w * 0.26f
        // corner brackets
        listOf(0f to 0f, w to 0f, 0f to w, w to w).forEach { (x, y) ->
            val dx = if (x == 0f) 1 else -1; val dy = if (y == 0f) 1 else -1
            drawLine(color, Offset(x, y + dy * sw / 2), Offset(x + dx * b, y + dy * sw / 2), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(x + dx * sw / 2, y), Offset(x + dx * sw / 2, y + dy * b), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        if (status == FaceIdStatus.UNLOCKED) {
            // check mark
            drawLine(color, Offset(w * 0.3f, w * 0.52f), Offset(w * 0.45f, w * 0.67f), sw * 1.2f, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(w * 0.45f, w * 0.67f), Offset(w * 0.72f, w * 0.36f), sw * 1.2f, androidx.compose.ui.graphics.StrokeCap.Round)
        } else {
            // face: eyes, nose, smile
            drawLine(color, Offset(w * 0.36f, w * 0.36f), Offset(w * 0.36f, w * 0.44f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(w * 0.64f, w * 0.36f), Offset(w * 0.64f, w * 0.44f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, w * 0.38f), Offset(w * 0.47f, w * 0.56f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(color, 20f, 140f, false, Offset(w * 0.32f, w * 0.48f), androidx.compose.ui.geometry.Size(w * 0.36f, w * 0.22f), style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            if (status == FaceIdStatus.SCANNING) {
                val y = w * laser
                drawLine(Brush.horizontalGradient(listOf(Color.Transparent, IOS.FaceLaser, Color.Transparent)), Offset(w * 0.08f, y), Offset(w * 0.92f, y), sw * 0.8f)
                rotate(spin) {
                    drawArc(IOS.FaceLaser.copy(alpha = 0.6f), 0f, 70f, false, Offset(-sw, -sw), androidx.compose.ui.geometry.Size(w + 2 * sw, w + 2 * sw), style = Stroke(sw * 0.5f))
                }
            }
        }
    }
}

@Composable
fun FaceIdExpanded(e: FaceIdEvent) {
    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 30.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        FaceGlyph(40.dp, e.status)
        Spacer(Modifier.height(6.dp))
        T("Face ID", 14.sp, weight = FontWeight.SemiBold)
        T(
            when (e.status) { FaceIdStatus.SCANNING -> "Scanning..."; FaceIdStatus.UNLOCKED -> "Unlocked"; FaceIdStatus.FAILED -> "Locked" },
            11.sp, if (e.status == FaceIdStatus.UNLOCKED) IOS.FaceGreen else Color.White.copy(alpha = 0.6f),
        )
    }
}

@Composable
fun FaceIdCompact(e: FaceIdEvent) = Compact(
    left = {
        if (e.status == FaceIdStatus.UNLOCKED) Ic(Icons.Rounded.LockOpen, IOS.FaceGreen, 20.dp)
        else Ic(Icons.Rounded.Lock, if (e.status == FaceIdStatus.FAILED) IOS.Red else Color.White, 20.dp)
    },
    right = { FaceGlyph(22.dp, e.status) },
)

// ================================================================= bubble

@Composable
fun BubbleContent(e: IslandEvent, animate: Boolean) {
    when (e) {
        is CallInfo -> Badge(Icons.Rounded.Call, IOS.CallGreen, 22.dp)
        is MusicInfo -> if (e.art != null) Art(e.art, 24.dp, CircleShape) else Equalizer(e.playing, animate, Color.White, Modifier.size(18.dp, 12.dp))
        is TorchInfo -> Ic(Icons.Rounded.FlashlightOn, IOS.Yellow)
        is TimerInfo -> Ic(Icons.Rounded.HourglassTop, IOS.Orange)
        is StopwatchInfo -> Ic(Icons.Rounded.Timer, IOS.StopwatchOrange)
        is RecordingInfo -> RecDot(size = 10.dp)
        is HotspotInfo -> Ic(Icons.Rounded.WifiTethering, IOS.Green)
        is VpnInfo -> Ic(Icons.Rounded.VpnLock, IOS.Blue)
        is MapsInfo -> Ic(Icons.Rounded.Navigation, IOS.Blue)
        is LiveInfo -> AppIcon(e.icon, 22.dp, Icons.Rounded.DirectionsCar, IOS.Green)
        is DownloadInfo -> ProgressRing(e.progress ?: 0f, IOS.Blue, Modifier.size(18.dp), 2.5.dp)
        is AssistantInfo -> if (e.type == AssistantKind.GEMINI) GeminiSpark(18.dp) else SiriOrb(18.dp)
        is AirDropInfo -> Ic(Icons.Rounded.Share, IOS.Cyan)
        is AdbInfo -> Ic(Icons.Rounded.Code, IOS.Mint)
        is FocusInfo -> AppIcon(e.smallPic ?: e.leftPic, 22.dp, Icons.Rounded.Widgets, accentFor(e))
        else -> Unit
    }
}
