package com.gr4nt.island.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import com.gr4nt.island.core.NoteAction
import com.gr4nt.island.core.AirDropInfo
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.FocusInfo
import com.gr4nt.island.core.FocusTimer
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
        val buttons = n.actions.orEmpty().mapNotNull { a ->
            val t = a.title?.toString()?.trim().orEmpty()
            if (t.isEmpty() || a.actionIntent == null || !a.remoteInputs.isNullOrEmpty()) null else NoteAction(t, a.actionIntent)
        }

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
                    val ev = if (chrono) StopwatchInfo(n.`when`, now - n.`when`, pkg, n.contentIntent, buttons)
                    else StopwatchInfo(null, shown ?: 0L, pkg, n.contentIntent, buttons)
                    Parsed(Kind.STOPWATCH, ev)
                }
            } else {
                if (!cfg.timer) null else {
                    val ev = if (chrono) TimerInfo(n.`when`, n.`when` - now, (n.`when` - now).coerceAtLeast(1), pkg, n.contentIntent, buttons)
                    else TimerInfo(null, shown ?: 0L, shown ?: 1L, pkg, n.contentIntent, buttons)
                    Parsed(Kind.TIMER, ev)
                }
            }
        }

        // ---- Recorders ----
        val sysScreenRec = pkg == "com.android.systemui" && "screen" in channel && "record" in channel
        if ((pkg in SCREEN_REC || sysScreenRec) && ongoing && cfg.screenRecorder) {
            val since = if (chrono || n.`when` in (now - 86_400_000)..now) n.`when` else now
            return Parsed(Kind.RECORDING, RecordingInfo(RecKind.SCREEN, since, pkg, n.contentIntent, buttons))
        }
        if (pkg in VOICE_REC && ongoing && cfg.voiceRecorder) {
            val since = if (chrono) n.`when` else now - (parseClock(text) ?: parseClock(title) ?: 0L)
            return Parsed(Kind.RECORDING, RecordingInfo(RecKind.VOICE, since, pkg, n.contentIntent, buttons))
        }

        // ---- Navigation ----
        if (pkg in MAPS && ongoing && cfg.maps && (n.category == Notification.CATEGORY_NAVIGATION || "navigation" in channel)) {
            val arrow = runCatching { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull()
            return Parsed(Kind.MAPS, MapsInfo(distance = title, instruction = text, eta = sub, arrow = arrow, intent = n.contentIntent))
        }

        // ---- HyperOS Super Island (focus notification) ----
        if (cfg.superIslandActivities) {
            ex.getString(FOCUS_PARAM)?.let { json -> parseFocus(ctx, sbn, json)?.let { return Parsed(Kind.FOCUS, it) } }
        }

        // ---- Quick Share / Nearby → AirDrop card ----
        val shareChannel = pkg != "com.google.android.gms" || "nearby" in channel || "sharing" in channel || "share" in channel
        if (pkg in SHARE && shareChannel && cfg.airdrop && (ongoing || progress != null)) {
            val incoming = listOf(title, text).any { it.contains("receiv", true) || it.contains("incoming", true) }
            return Parsed(Kind.AIRDROP, AirDropInfo(sbn.key, title.ifBlank { "Quick Share" }, text, progress, incoming || buttons.any { it.matches("accept") }, n.contentIntent, buttons))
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

    private const val FOCUS_PARAM = "miui.focus.param"
    private const val FOCUS_PICS = "miui.focus.pics"

    /**
     * Reads a Super Island payload the way the HyperOS System UI plugin does
     * (miui.systemui.dynamicisland.model.*): param_v2 → param_island → bigIslandArea / smallIslandArea.
     */
    private fun parseFocus(ctx: Context, sbn: StatusBarNotification, json: String): FocusInfo? = runCatching {
        val n = sbn.notification
        val ex = n.extras
        val root = org.json.JSONObject(json)
        val v = root.optJSONObject("param_v2") ?: root
        val island = v.optJSONObject("param_island")
        val big = island?.optJSONObject("bigIslandArea")
        val small = island?.optJSONObject("smallIslandArea")
        val pics = ex.getBundle(FOCUS_PICS)

        fun org.json.JSONObject?.str(key: String) = this?.optString(key)?.takeIf { it.isNotBlank() && it != "null" }
        fun pic(key: String?): Bitmap? {
            if (key.isNullOrBlank() || pics == null) return null
            @Suppress("DEPRECATION")
            return when (val o = pics.get(key)) {
                is android.graphics.drawable.Icon -> runCatching { o.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull()
                is Bitmap -> o
                else -> null
            }
        }
        fun picOf(o: org.json.JSONObject?) = pic(o?.optJSONObject("picInfo").str("pic"))
        fun color(s: String?): Int? = s?.let { runCatching { android.graphics.Color.parseColor(it) }.getOrNull() }

        val left = big?.optJSONObject("imageTextInfoLeft")
        val right = big?.optJSONObject("imageTextInfoRight")
        val leftText = left?.optJSONObject("textInfo") ?: big?.optJSONObject("textInfo")
            ?: big?.optJSONObject("progressTextInfo")?.optJSONObject("textInfo")
        val base = v.optJSONObject("baseInfo")
        val same = big?.optJSONObject("sameWidthDigitInfo")
        val fixed = big?.optJSONObject("fixedWidthDigitInfo")
        val progressInfo = big?.optJSONObject("progressTextInfo")?.optJSONObject("progressInfo")
            ?: left?.optJSONObject("progressInfo")
            ?: small?.optJSONObject("combinePicInfo")?.optJSONObject("progressInfo")
        val timer = (same?.optJSONObject("timerInfo") ?: v.optJSONObject("timerInfo"))?.let {
            FocusTimer(it.optInt("timerType"), it.optLong("timerWhen"), it.optLong("timerTotal"), it.optLong("timerSystemCurrent"))
        }?.takeIf { it.type != 0 && it.whenMs > 0 }

        val title = leftText.str("title") ?: base.str("title") ?: ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val content = leftText.str("content") ?: base.str("content") ?: ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val leftPic = picOf(left) ?: picOf(big) ?: pic(v.optJSONObject("picInfo").str("pic"))
        val smallPic = picOf(small) ?: picOf(small?.optJSONObject("combinePicInfo"))
        val digit = same.str("digit") ?: fixed.str("digit")
        val rightText = right?.optJSONObject("textInfo").str("title")
        if (title.isBlank() && digit == null && timer == null && leftPic == null && smallPic == null) return null

        FocusInfo(
            key = sbn.key,
            pkg = sbn.packageName,
            app = appLabel(ctx, sbn.packageName),
            frontTitle = leftText.str("frontTitle") ?: "",
            title = title,
            content = content,
            leftPic = leftPic ?: appIcon(ctx, sbn.packageName),
            rightPic = picOf(right),
            smallPic = smallPic,
            digit = digit,
            timer = timer,
            rightText = rightText,
            progress = progressInfo?.optInt("progress", -1)?.takeIf { it >= 0 }?.let { it / 100f },
            progressColor = color(progressInfo.str("colorReach")),
            highlightColor = color(v.str("highlightColor") ?: island.str("highlightColor")),
            intent = n.contentIntent,
        )
    }.getOrNull()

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
