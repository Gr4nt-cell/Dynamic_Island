package com.gr4nt.island.xposed

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.lang.ref.WeakReference

/**
 * LSPosed module (scope: System UI) that keeps HyperOS Super Island and Island from overlapping.
 *
 * Super Island keeps everything it already shows (calls, timers, recorders, charging, flashlight,
 * Face ID, navigation, Xiaomi Share…). Island has no cards for those any more. The one exception
 * is music: Island's media card is used, so Super Island's own player island
 * (com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaControllerImpl) is
 * stopped from adding itself while Island is running with its music card on.
 *
 * Fail-safe: the media island is only blocked while Island says so (its bridge provider is asked
 * on start and every 15 s, and Island broadcasts changes). If Island is stopped, crashes or is
 * uninstalled, the HyperOS media island comes back by itself. Any error inside a hook leaves the
 * call untouched.
 */
class SuperIslandHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == SELF) {
            // Lets Island's settings show "Module active".
            runCatching {
                Class.forName("com.gr4nt.island.xposed.XposedStatus", true, lpparam.classLoader)
                    .getField("active").setBoolean(null, true)
            }
            return
        }
        if (lpparam.packageName != SYSTEMUI || lpparam.processName != SYSTEMUI) return
        try {
            val media = Class.forName(MEDIA_CONTROLLER, false, lpparam.classLoader)
            XposedBridge.hookAllMethods(media, "addDynamicIslandView", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        Bridge.attach(param.thisObject)
                        if (Bridge.replacing()) param.result = null  // Island shows the music instead
                    } catch (t: Throwable) {
                        log(t)
                    }
                }
            })
            log("hooked Super Island media")
        } catch (t: Throwable) {
            log(t)
        }
    }

    /** Keeps Island's on/off state and re-applies the window when it changes. */
    private object Bridge {
        private val thread = HandlerThread("IslandBridge").apply { start() }
        private val worker = Handler(thread.looper)
        private val main = Handler(Looper.getMainLooper())

        @Volatile private var replace = false
        @Volatile private var lastAsked = 0L
        @Volatile private var receiverRegistered = false
        private var controller: WeakReference<Any>? = null

        fun replacing(): Boolean {
            if (SystemClock.elapsedRealtime() - lastAsked > REFRESH_MS) refreshAsync()
            return replace
        }

        fun attach(media: Any) {
            if (controller?.get() !== media) controller = WeakReference(media)
            if (!receiverRegistered) currentApp()?.let { register(it) }
        }

        private fun register(ctx: Context) {
            receiverRegistered = true
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    set(intent.getBooleanExtra(EXTRA_REPLACE, false))
                }
            }
            try {
                val app = currentApp() ?: ctx.applicationContext
                // Only Island (holding its signature permission) can switch Super Island off.
                app.registerReceiver(receiver, IntentFilter(ACTION_STATE), PERMISSION, main, Context.RECEIVER_EXPORTED)
            } catch (t: Throwable) {
                log(t)
            }
            refreshAsync()
        }

        private fun refreshAsync() {
            lastAsked = SystemClock.elapsedRealtime()
            worker.post {
                val now = ask()
                if (now != replace) main.post { set(now) }
            }
        }

        /** Asks Island's bridge provider. Any failure (not installed, not running) means "show Super Island". */
        private fun ask(): Boolean = try {
            val ctx = currentApp() ?: return false
            ctx.contentResolver.call(Uri.parse("content://$AUTHORITY"), "state", null, null)
                ?.getBoolean(EXTRA_REPLACE, false) ?: false
        } catch (t: Throwable) {
            false
        }

        private fun set(value: Boolean) {
            if (value == replace) return
            replace = value
            val media = controller?.get() ?: return
            try {
                if (value) {
                    // Take down the player island that is already showing.
                    val key = media.javaClass.getField("currentKey").get(media) as? String ?: return
                    media.javaClass.declaredMethods.firstOrNull { it.name.startsWith("removeDynamicIslandView") && it.parameterTypes.size == 2 }
                        ?.apply { isAccessible = true }?.invoke(media, key, true)
                } else {
                    // Bring it back for the song that is playing.
                    media.javaClass.declaredMethods.firstOrNull { it.name.startsWith("reInflateView") && it.parameterTypes.isEmpty() }
                        ?.apply { isAccessible = true }?.invoke(media)
                }
            } catch (t: Throwable) {
                log(t)
            }
        }
    }

    private companion object {
        const val SYSTEMUI = "com.android.systemui"
        const val SELF = "com.gr4nt.island"
        const val MEDIA_CONTROLLER = "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaControllerImpl"
        const val AUTHORITY = "com.gr4nt.island.bridge"
        const val ACTION_STATE = "com.gr4nt.island.action.SUPER_ISLAND_STATE"
        const val EXTRA_REPLACE = "replace"
        const val PERMISSION = "com.gr4nt.island.permission.BRIDGE"
        const val REFRESH_MS = 15_000L

        /** System UI's Application, via the framework (no Xposed helper needed). */
        fun currentApp(): Application? = try {
            Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as? Application
        } catch (t: Throwable) {
            null
        }

        fun log(msg: String) = runCatching { XposedBridge.log("Island: $msg") }
        fun log(t: Throwable) = runCatching { XposedBridge.log("Island: ${t.javaClass.simpleName}: ${t.message}") }
    }
}
