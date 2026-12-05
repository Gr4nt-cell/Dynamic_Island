package com.gr4nt.island.service

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import com.gr4nt.island.root.RootShell

/**
 * Opens the default phone app's in-call screen when the call island is tapped.
 *
 * Tried in order:
 *  1. the dialer's own ongoing-call notification (its content intent is exactly "open the call screen");
 *  2. TelecomManager.showInCallScreen();
 *  3. with root, `am start` on the dialer's InCallActivity (it is not exported, so only root can start it);
 *  4. the phone app's launcher screen.
 */
object CallScreen {
    @Volatile var key: String? = null
        private set
    @Volatile private var intent: PendingIntent? = null

    /** Remember the call notification posted by the phone app (MIUI/Google/Samsung dialer, incallui, Telecom). */
    fun capture(sbn: StatusBarNotification) {
        val n = sbn.notification
        if (n.category != Notification.CATEGORY_CALL) return
        if (!sbn.isOngoing && n.fullScreenIntent == null) return
        val pi = n.contentIntent ?: n.fullScreenIntent ?: return
        key = sbn.key
        intent = pi
    }

    fun clear() { key = null; intent = null }

    fun open(context: Context) {
        if (send(context, intent)) return
        if (telecom(context)) return
        Thread {
            if (!rootStart(context)) launcher(context)
        }.start()
    }

    private fun send(context: Context, pi: PendingIntent?): Boolean {
        pi ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                val opts = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                pi.send(context, 0, null, null, null, null, opts.toBundle())
            } else pi.send()
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun telecom(context: Context): Boolean = runCatching {
        val t = context.getSystemService(TelecomManager::class.java)
        if (!t.isInCall) return false
        t.showInCallScreen(false)
        true
    }.getOrDefault(false)

    private fun dialer(context: Context): String? =
        runCatching { context.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()

    /** The in-call activity lives in the dialer (Google, Samsung) or in a separate incallui package (MIUI/HyperOS). */
    private fun rootStart(context: Context): Boolean {
        if (RootShell.available == false) return false
        val pm = context.packageManager
        val candidates = listOfNotNull(dialer(context), "com.android.incallui", "com.google.android.dialer", "com.samsung.android.incallui")
            .distinct()
        for (pkg in candidates) {
            val acts = runCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES).activities
            }.getOrNull() ?: continue
            val act = acts.firstOrNull { it.name.endsWith(".InCallActivity") }
                ?: acts.firstOrNull { it.name.contains("InCall", ignoreCase = true) && !it.name.contains("Settings", ignoreCase = true) }
                ?: continue
            val out = RootShell.run("am start -n $pkg/${act.name} -f 0x10000000 2>&1") ?: return false
            if (!out.contains("Error", ignoreCase = true)) return true
        }
        return false
    }

    private fun launcher(context: Context) {
        val pkg = dialer(context)
        val i = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) } ?: Intent(Intent.ACTION_DIAL)
        runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
