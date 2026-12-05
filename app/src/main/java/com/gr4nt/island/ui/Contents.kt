package com.gr4nt.island.ui

import android.net.TrafficStats
import com.gr4nt.island.R
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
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
import com.gr4nt.island.core.AssistantInfo
import com.gr4nt.island.core.AssistantKind
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.IslandEvent
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.MusicInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.Spec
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
        is HotspotInfo -> if (expanded) HotspotExpanded(ev, screenOn) else HotspotCompact()
        is VpnInfo -> if (expanded) VpnExpanded(ev, screenOn, actions) else VpnCompact()
        is MapsInfo -> if (expanded) MapsExpanded(ev, actions) else MapsCompact(ev)
        is DownloadInfo -> if (expanded) DownloadExpanded(ev, actions) else DownloadCompact(ev)
        is AssistantInfo -> if (expanded) AssistantExpanded(ev) else AssistantCompact(ev)
        is AdbInfo -> if (expanded) AdbExpanded(ev, actions) else AdbCompact()
        is NoteEvent -> NoteExpanded(ev, actions)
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
        is MapsInfo -> actions.open(e.intent)
        is DownloadInfo -> actions.open(e.intent)
        is AssistantInfo -> actions.openApp(e.pkg)
        is NoteEvent -> actions.open(e.intent)
        is VpnInfo -> actions.openSettings(android.provider.Settings.ACTION_VPN_SETTINGS)
        is HotspotInfo -> actions.openSettings(android.provider.Settings.ACTION_WIRELESS_SETTINGS)
        is AdbInfo -> actions.openSettings(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        is LowBatteryEvent -> actions.openSettings(android.content.Intent.ACTION_POWER_USAGE_SUMMARY)
        is RingerEvent -> actions.openSettings(android.provider.Settings.ACTION_SOUND_SETTINGS)
        is DndEvent -> actions.openSettings("android.settings.ZEN_MODE_SETTINGS")
        is HeadphonesEvent, is BluetoothEvent -> actions.openSettings(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
        is WifiEvent -> actions.openSettings(android.provider.Settings.ACTION_WIFI_SETTINGS)
        is LockEvent, is FaceIdEvent -> Unit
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
            // One fixed button; only the glyph morphs (320 ms), so a tap mid-morph always lands.
            // The glyph flips straight away; the player's own state takes over once it reports back.
            var flipped by remember(m.playing) { mutableStateOf<Boolean?>(null) }
            Box(
                Modifier.size(52.dp).pressable { flipped = !(flipped ?: m.playing); actions.media(m.token, "toggle") },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(flipped ?: m.playing, transitionSpec = { fadeIn(tween(Spec.PLAY_MORPH_MS)) togetherWith fadeOut(tween(Spec.PLAY_MORPH_MS)) }, label = "morph_progress") { playing ->
                    Ic(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Color.White, 40.dp)
                }
            }
            RoundButton(Icons.Rounded.FastForward, Color.Transparent, 44.dp, 30.dp, nudge = 6f) { actions.media(m.token, "next") }
        }
    }
}

// ================================================================= flashlight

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

// ================================================================= HyperOS Super Island

// ================================================================= notifications

// ================================================================= lock / Face ID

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
        is CallInfo -> Icon(painterResource(R.drawable.ic_call_apple_compact), null, Modifier.size(14.dp), tint = IOS.CallGreen)
        is MusicInfo -> if (e.art != null) Art(e.art, 24.dp, CircleShape) else Equalizer(e.playing, animate, Color.White, Modifier.size(18.dp, 12.dp))
        is HotspotInfo -> Icon(painterResource(R.drawable.ic_activity_hotspot), null, Modifier.size(16.dp), tint = IOS.Green)
        is VpnInfo -> Icon(painterResource(R.drawable.ic_activity_vpn), null, Modifier.size(16.dp), tint = IOS.CallGreen)
        is MapsInfo -> Icon(painterResource(R.drawable.ic_activity_maps), null, Modifier.size(16.dp), tint = IOS.Green)
        is DownloadInfo -> ProgressRing(e.progress ?: 0f, IOS.Blue, Modifier.size(18.dp), 2.5.dp)
        is AssistantInfo -> if (e.type == AssistantKind.GEMINI) GeminiSpark(18.dp) else SiriOrb(18.dp)
        is AdbInfo -> Icon(painterResource(R.drawable.ic_activity_adb_pairing), null, Modifier.size(16.dp), tint = IOS.Cyan)
        else -> Unit
    }
}
