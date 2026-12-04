package com.gr4nt.island.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import com.gr4nt.island.core.AirDropInfo
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.LiveInfo
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.OngoingEvent
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo

/**
 * Turns ongoing notifications into the original's activity cards:
 * clock timers/stopwatches, screen and voice recorders, Google Maps navigation,
 * ride/delivery tracking, browser downloads and Quick Share (AirDrop card).
 */
object NotificationParsers {
    private val CLOCK = setOf(
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.coloros.alarmclock", "com.huawei.deskclock", "com.example.liquidclock", "com.liquidclock",
    )
    private val SCREEN_REC = setOf(
        "com.miui.screenrecorder", "com.samsung.android.app.smartcapture", "com.oplus.screenrecorder",
        "com.coloros.screenrecorder", "com.huawei.screenrecorder",
    )
    private val VOICE_REC = setOf(
        "com.google.android.apps.recorder", "com.android.soundrecorder", "com.miui.soundrecorder",
        "com.sec.android.app.voicenote", "com.coloros.soundrecorder",
    )
    private val MAPS = setOf("com.google.android.apps.maps", "com.waze", "com.here.app.maps")
    private val LIVE = setOf(
        "com.ubercab", "com.ubercab.eats", "ee.mtakso.client", "com.bolt.deliveryclient", "com.glovo",
        "com.yandex.yango", "ru.yandex.taxi", "com.jumia.android", "com.dd.doordash", "com.grubhub.android",
        "com.deliveroo.orderapp", "com.lyft.android", "com.grabtaxi.passenger", "com.chowdeck.app",
    )
    private val BROWSERS = setOf(
        "com.android.providers.downloads", "com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
        "com.opera.browser", "com.opera.mini.native", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser", "com.android.browser", "com.vivaldi.browser", "com.kiwibrowser.browser",
    )
    private val SHARE = setOf("com.google.android.gms", "com.samsung.android.app.sharelive", "com.miui.mishare.connectivity")

    data class Parsed(val kind: Kind, val event: OngoingEvent)

    fun parse(ctx: Context, sbn: StatusBarNotification, cfg: Config): Parsed? {
        val pkg = sbn.packageName
        val n = sbn.notification
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val channel = n.channelId.orEmpty().lowercase()
        val chrono = ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val countDown = ex.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        val progress = if (max > 0 && !indeterminate) ex.getInt(Notification.EXTRA_PROGRESS) / max.toFloat() else null
        val now = System.currentTimeMillis()
        val ongoing = sbn.isOngoing

        // ---- Clock: timers and stopwatches ----
        if (pkg in CLOCK && ongoing) {
            val hint = "$channel ${n.category} $title".lowercase()
            // Alarms ("7:00 AM") and other clock notifications are not timers.
            if (!chrono && "timer" !in hint && "stopwatch" !in hint) return null
            if (n.category == Notification.CATEGORY_ALARM && "timer" !in hint) return null
            val isStopwatch = n.category == Notification.CATEGORY_STOPWATCH || "stopwatch" in hint || (chrono && !countDown && "timer" !in hint)
            val shown = parseClock(title) ?: parseClock(text)
            return if (isStopwatch) {
                if (!cfg.stopwatch) null else {
                    val ev = if (chrono) StopwatchInfo(n.`when`, now - n.`when`, pkg, n.contentIntent)
                    else StopwatchInfo(null, shown ?: 0L, pkg, n.contentIntent)
                    Parsed(Kind.STOPWATCH, ev)
                }
            } else {
                if (!cfg.timer) null else {
                    val ev = if (chrono) TimerInfo(n.`when`, n.`when` - now, (n.`when` - now).coerceAtLeast(1), pkg, n.contentIntent)
                    else TimerInfo(null, shown ?: 0L, shown ?: 1L, pkg, n.contentIntent)
                    Parsed(Kind.TIMER, ev)
                }
            }
        }

        // ---- Recorders ----
        val sysScreenRec = pkg == "com.android.systemui" && "screen" in channel && "record" in channel
        if ((pkg in SCREEN_REC || sysScreenRec) && ongoing && cfg.screenRecorder) {
            val since = if (chrono || n.`when` in (now - 86_400_000)..now) n.`when` else now
            return Parsed(Kind.RECORDING, RecordingInfo(RecKind.SCREEN, since, pkg, n.contentIntent))
        }
        if (pkg in VOICE_REC && ongoing && cfg.voiceRecorder) {
            val since = if (chrono) n.`when` else now - (parseClock(text) ?: parseClock(title) ?: 0L)
            return Parsed(Kind.RECORDING, RecordingInfo(RecKind.VOICE, since, pkg, n.contentIntent))
        }

        // ---- Navigation ----
        if (pkg in MAPS && ongoing && cfg.maps && (n.category == Notification.CATEGORY_NAVIGATION || "navigation" in channel)) {
            val arrow = runCatching { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull()
            return Parsed(Kind.MAPS, MapsInfo(distance = title, instruction = text, eta = sub, arrow = arrow, intent = n.contentIntent))
        }

        // ---- Quick Share / Nearby → AirDrop card ----
        val shareChannel = pkg != "com.google.android.gms" || "nearby" in channel || "sharing" in channel || "share" in channel
        if (pkg in SHARE && shareChannel && cfg.airdrop && (ongoing || progress != null)) {
            val incoming = listOf(title, text).any { it.contains("receiv", true) || it.contains("incoming", true) }
            return Parsed(Kind.AIRDROP, AirDropInfo(sbn.key, title.ifBlank { "Quick Share" }, text, progress, incoming, n.contentIntent))
        }

        // ---- Downloads ----
        if (pkg in BROWSERS && cfg.downloads && (progress != null || (indeterminate && ongoing))) {
            val cancel = n.actions?.firstOrNull { a ->
                val t = a.title?.toString()?.lowercase().orEmpty()
                "cancel" in t || "stop" in t
            }?.actionIntent
            return Parsed(
                Kind.DOWNLOAD,
                DownloadInfo(sbn.key, title.ifBlank { "Download" }, progress, text.ifBlank { sub }, appIcon(ctx, pkg), cancel, n.contentIntent, completed = false),
            )
        }

        // ---- Ride / delivery tracking ----
        val promoted = ex.getBoolean("android.requestPromotedOngoing")
        if ((pkg in LIVE || promoted) && ongoing && cfg.rideDelivery && (title.isNotBlank() || text.isNotBlank())) {
            val icon = runCatching { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull() ?: appIcon(ctx, pkg)
            return Parsed(Kind.LIVE, LiveInfo(sbn.key, appLabel(ctx, pkg), title, text.ifBlank { sub }, progress, icon, n.contentIntent))
        }
        return null
    }

    /** "12:34", "1:02:03" in a notification line → milliseconds. */
    fun parseClock(s: String?): Long? {
        val m = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?""").find(s ?: return null) ?: return null
        val a = m.groupValues[1].toLong(); val b = m.groupValues[2].toLong(); val c = m.groupValues[3]
        val secs = if (c.isNotEmpty()) a * 3600 + b * 60 + c.toLong() else a * 60 + b
        return secs * 1000
    }

    fun appIcon(ctx: Context, pkg: String): Bitmap? =
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()

    fun appLabel(ctx: Context, pkg: String): String = runCatching {
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}
