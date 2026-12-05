package com.gr4nt.island

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.gr4nt.island.core.*
import com.gr4nt.island.ui.IslandActions
import com.gr4nt.island.ui.IslandContent
import com.gr4nt.island.ui.accentFor
import com.gr4nt.island.ui.islandSurface
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as RConfig
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RConfig(sdk = [34], qualifiers = "w420dp-h2400dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val noop = object : IslandActions {
        override fun answer() {}
        override fun hangUp() {}
        override fun torch(on: Boolean) {}
        override fun torchLevel(level: Int) {}
        override fun media(token: android.media.session.MediaSession.Token, action: String) {}
        override fun open(intent: android.app.PendingIntent?) {}
        override fun openApp(pkg: String?) {}
        override fun openSettings(action: String) {}
        override fun showCall() {}
        override fun lowPower(on: Boolean) {}
        override fun canToggleLowPower() = true
        override fun isLowPower() = false
    }

    @Composable
    private fun Pill(e: IslandEvent, expanded: Boolean) {
        val cfg = Config()
        val k = if (expanded && e is MusicInfo) Spec.MUSIC_CARD_SCALE else 1f
        val (w0, h0) = if (expanded) e.expandedSize()!! else e.compactWidth(cfg) to e.compactHeight(cfg)
        val w = w0 * k; val h = h0 * k
        val r = if (expanded) (if (e is FaceIdEvent) 36f else 44f) else h / 2
        val accent = accentFor(e)
        Column {
            Box(
                Modifier.size(minOf(w, 400f).dp, h.dp).clip(RoundedCornerShape(r.dp))
                    .islandSurface(accent, if (!expanded) 0f else if (e is MusicInfo) 0.6f else 0.42f, expanded, r, 0f, cfg.heightDp, com.gr4nt.island.ui.secondAccentFor(e)),
            ) { IslandContent(e, expanded, animate = false, screenOn = false, actions = noop) }
        }
    }

    @Test fun cards() {
        val now = System.currentTimeMillis()
        val token = android.media.session.MediaSession(androidx.test.core.app.ApplicationProvider.getApplicationContext(), "t").sessionToken
        fun art(a: Int, b: Int): android.graphics.Bitmap {
            val bm = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bm)
            c.drawPaint(android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 64f, 64f, a, b, android.graphics.Shader.TileMode.CLAMP) })
            return bm
        }
        fun music(t: String, a: Int, b: Int) = MusicInfo("p", t, "Artist", art(a, b), true, 200_000, 61_000, now, 1f, token)
        val events: List<Pair<IslandEvent, Boolean>> = listOf(
            music("Sunset Drive", 0xFFFF6A00.toInt(), 0xFF8B0057.toInt()) to true,
            music("Ocean Eyes", 0xFF00C6FF.toInt(), 0xFF0047AB.toInt()) to true,
            music("Forest Rain", 0xFF7CFF4F.toInt(), 0xFF0B5D1E.toInt()) to true,
            music("Ocean Eyes", 0xFF00C6FF.toInt(), 0xFF0047AB.toInt()) to false,
            CallInfo(true, true, "+233 20 000 0000", "Kwame", null) to true,
            CallInfo(false, false, null, "Kwame", null) to false,
            CallInfo(true, false, null, "Kwame", now - 83_000) to false,
            CallInfo(true, false, null, "Kwame", now - 83_000) to true,
            CallInfo(true, false, null, "Kwame", now - 83_000, muted = true) to true,
            TimerInfo(now + 299_000, 0, 300_000, null, null) to false,
            TimerInfo(now + 299_000, 0, 300_000, null, null) to true,
            StopwatchInfo(now - 83_000, 0, null, null) to true,
            RecordingInfo(RecKind.VOICE, now - 12_000, null, null) to false,
            RecordingInfo(RecKind.SCREEN, now - 12_000, "x", null) to true,
            MapsInfo("250 m", "Turn left onto Oxford St", "12 min · 4.2 km", null, null) to true,
            LiveInfo("k", "Bolt", "Driver is 3 min away", "Toyota Corolla", 0.65f, null, null) to true,
            DownloadInfo("k", "Island.apk", 0.42f, "7.8 of 18.6 MB", null, null, null, false) to true,
            AssistantInfo(AssistantKind.GEMINI, "g", now) to true,
            AssistantInfo(AssistantKind.SIRI, "s", now) to true,
            AirDropInfo("k", "Pixel 9", "Receiving 3 photos", 0.3f, true, null) to true,
            VpnInfo(now - 754_000) to true,
            HotspotInfo(now - 600_000) to true,
            AdbInfo("192.168.1.24") to true,
            NoteEvent(1, "k", "Messages", "Ama", "Are we still on for tonight?", null, null) to true,
            noteReply(false) to true,
            noteReply(true) to true,
            ChargingEvent(1, 86) to false,
            LowBatteryEvent(1, 15) to true,
            RingerEvent(1, RingerMode.SILENT) to false,
            DndEvent(1, true) to false,
            HeadphonesEvent(1, "AirPods Pro", true, 82) to false,
            HeadphonesEvent(1, "AirPods Pro", true, 82) to true,
            WifiEvent(1, true) to false,
            FaceIdEvent(1, FaceIdStatus.SCANNING) to true,
            FaceIdEvent(1, FaceIdStatus.UNLOCKED) to false,
            TorchInfo(3, 5) to false,
        )
        rule.setContent {
            Column(Modifier.background(Color(0xFF6E6E73)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                events.forEach { (e, x) -> Pill(e, x) }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/cards.png")
    }

    private fun noteReply(replying: Boolean): NoteEvent {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pi = android.app.PendingIntent.getBroadcast(ctx, 0, android.content.Intent("x"), android.app.PendingIntent.FLAG_MUTABLE)
        val input = android.app.RemoteInput.Builder("reply").setLabel("Reply").build()
        return NoteEvent(
            2, "k2", "WhatsApp", "Kofi", "Did you push the new build? It's looking great so far",
            null, null, reply = com.gr4nt.island.core.NoteReply(pi, input), replying = replying,
        )
    }

    private fun resetIsland() {
        Kind.entries.forEach { Island.set(it, null) }
        Island.dismiss()
    }

    private fun renderRoot(name: String, framesMs: List<Long>, setup: () -> Unit) {
        Prefs.init(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        resetIsland()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.size(420.dp, 96.dp).background(Color(0xFF8E8E93))) {
                com.gr4nt.island.ui.IslandRoot(
                    screenOn = kotlinx.coroutines.flow.MutableStateFlow(false),
                    maxWidthDp = { 392f }, onSettled = {}, actions = noop,
                )
            }
        }
        rule.mainClock.advanceTimeBy(500)
        setup()
        var t = 0L
        framesMs.forEach { f ->
            rule.mainClock.advanceTimeBy(f - t); t = f
            rule.onRoot().captureRoboImage("build/shots/${name}_$f.png")
        }
    }

    @Test fun notes() {
        val events = listOf(
            NoteEvent(1, "k", "Messages", "Ama", "Are we still on for tonight?", null, null),
            noteReply(false),
            noteReply(true),
        )
        rule.setContent {
            Column(Modifier.background(Color(0xFF6E6E73)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                events.forEach { Pill(it, true) }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/notes.png")
    }

    @Test fun activities() {
        val now = System.currentTimeMillis()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pi = android.app.PendingIntent.getBroadcast(ctx, 0, android.content.Intent("x"), android.app.PendingIntent.FLAG_IMMUTABLE)
        val btn = { t: String -> com.gr4nt.island.core.NoteAction(t, pi) }
        val events = listOf(
            TimerInfo(now + 299_000, 0, 300_000, null, null) to false,
            TimerInfo(now + 299_000, 0, 300_000, null, null) to true,
            StopwatchInfo(now - 83_000, 0, null, null) to false,
            StopwatchInfo(null, 83_000, null, null) to true,
            RecordingInfo(RecKind.SCREEN, now - 12_000, "x", null) to false,
            RecordingInfo(RecKind.VOICE, now - 12_000, "x", null, listOf(btn("Pause"))) to true,
            HotspotInfo(now - 600_000) to false,
            HotspotInfo(now - 600_000) to true,
            VpnInfo(now - 754_000) to true,
            AdbInfo("192.168.1.24") to true,
            AirDropInfo("k", "Pixel 9", "wants to share a photo", null, true, null, listOf(btn("Decline"), btn("Accept"))) to true,
            AirDropInfo("k", "Pixel 9", "Receiving 3 photos", 0.3f, true, null) to false,
            ChargingEvent(1, 86) to false,
            ChargingEvent(1, 86) to true,
            LowBatteryEvent(1, 15) to true,
            RingerEvent(1, RingerMode.SILENT) to false,
            RingerEvent(1, RingerMode.RING) to false,
            DndEvent(1, true) to false,
            WifiEvent(1, true) to false,
            BluetoothEvent(1, true) to false,
            HeadphonesEvent(1, "AirPods Pro", true, 82) to false,
            HeadphonesEvent(1, "AirPods Pro", true, 42) to true,
            LockEvent(1, false) to false,
            TorchInfo(3, 5) to false,
        )
        rule.setContent {
            Column(Modifier.background(Color(0xFF6E6E73)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                events.forEach { (e, x) -> Pill(e, x) }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/activities.png")
    }

    @Test fun stack() {
        val now = System.currentTimeMillis()
        renderRoot("stack", listOf(16L, 64L, 120L, 200L, 2000L)) {
            Island.set(Kind.TIMER, TimerInfo(now + 299_000, 0, 300_000, null, null))
            Island.set(Kind.RECORDING, RecordingInfo(RecKind.VOICE, now - 12_000, null, null))
            Island.set(Kind.MAPS, MapsInfo("250 m", "Turn left", "12 min", null, null))
            Island.set(Kind.DOWNLOAD, DownloadInfo("k", "a.apk", 0.4f, "", null, null, null, false))
        }
    }

    @Test fun two() {
        val now = System.currentTimeMillis()
        renderRoot("two", listOf(2000L)) {
            Island.set(Kind.TIMER, TimerInfo(now + 119_000, 0, 180_000, null, null))
            Island.set(Kind.VPN, VpnInfo(now))
        }
    }

    @Test fun swap() {
        val now = System.currentTimeMillis()
        renderRoot("swap", listOf(75L, 200L, 350L, 500L, 700L, 950L, 4000L)) {
            Island.set(Kind.TIMER, TimerInfo(now + 119_000, 0, 180_000, null, null))
            Island.set(Kind.VPN, VpnInfo(now))
            rule.mainClock.advanceTimeBy(2000)
            Island.bringToFront(Kind.VPN)
        }
    }

    @Test fun settingsLight() = settings(false, "settings_light")
    @Test fun settingsDark() = settings(true, "settings_dark")

    private fun settings(dark: Boolean, name: String) {
        Prefs.init(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        rule.setContent {
            com.gr4nt.island.settings.IosTheme(dark) {
                Box(Modifier.background(com.gr4nt.island.settings.LocalIos.current.background)) { SettingsPreview() }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }
}
