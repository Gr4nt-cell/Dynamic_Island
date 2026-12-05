package com.gr4nt.island.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import com.gr4nt.island.core.Config
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.OngoingEvent

/**
 * Turns ongoing notifications into the original's activity cards: navigation and browser
 * downloads. Everything else HyperOS Super Island shows is left to it ([isSuperIslandContent]).
 */
object NotificationParsers {
    private val MAPS = setOf("com.google.android.apps.maps", "com.waze", "com.here.app.maps")
    private val BROWSERS = setOf(
        "com.android.providers.downloads", "com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
        "com.opera.browser", "com.opera.mini.native", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser", "com.android.browser", "com.vivaldi.browser", "com.kiwibrowser.browser",
    )

    data class Parsed(val kind: Kind, val event: OngoingEvent)

    fun parse(ctx: Context, sbn: StatusBarNotification, cfg: Config): Parsed? {
        val pkg = sbn.packageName
        val n = sbn.notification
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val channel = n.channelId.orEmpty().lowercase()
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        val progress = if (max > 0 && !indeterminate) ex.getInt(Notification.EXTRA_PROGRESS) / max.toFloat() else null
        val ongoing = sbn.isOngoing

        // ---- Navigation (Island's card; the LSPosed module holds back Super Island's) ----
        if (pkg in MAPS && ongoing && cfg.maps && (n.category == Notification.CATEGORY_NAVIGATION || "navigation" in channel)) {
            val arrow = runCatching { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull()
            return Parsed(Kind.MAPS, MapsInfo(distance = title, instruction = text, eta = sub, arrow = arrow, intent = n.contentIntent))
        }

        // Timers, stopwatches, recorders, ride/delivery, Xiaomi Share and anything else with a
        // Super Island payload are shown by HyperOS itself, so they're not parsed here.
        if (isSuperIslandContent(sbn)) return null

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

        return null
    }

    private const val FOCUS_PARAM = "miui.focus.param"

    /**
     * Notifications HyperOS turns into Super Island activities on its own: a Super Island payload
     * (miui.focus.param), an Android 16 Live Update (requestPromotedOngoing), or a running
     * chronometer (timers, stopwatches, recorders — NotificationChronometerManager in the plugin).
     */
    fun isSuperIslandContent(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        val ex = n.extras
        return ex.containsKey(FOCUS_PARAM) ||
            ex.getBoolean("android.requestPromotedOngoing") ||
            (sbn.isOngoing && ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) ||
            n.category == Notification.CATEGORY_CALL ||
            n.category == Notification.CATEGORY_NAVIGATION ||
            n.category == Notification.CATEGORY_STOPWATCH
    }

    fun appIcon(ctx: Context, pkg: String): Bitmap? =
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()

    fun appLabel(ctx: Context, pkg: String): String = runCatching {
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}
