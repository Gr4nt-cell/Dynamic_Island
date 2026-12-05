package com.gr4nt.island.xposed

import android.app.Application
import android.app.Notification
import android.service.notification.StatusBarNotification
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
 * Super Island keeps what Island doesn't show (timers, recorders, charging, flashlight, Xiaomi
 * Share…). For the four things Island does show itself, Super Island's island is held back:
 *  - music: its player island (MiuiIslandMediaControllerImpl.addDynamicIslandView in System UI);
 *  - calls, face unlock and navigation: their focus islands, which all go through the plugin's
 *    FocusNotificationController.add/updateDynamicIslandView(content, StatusBarNotification).
 *    The plugin has its own class loader, so that class is hooked once System UI creates it.
 *
 * Fail-safe: an island is only held back while Island says so (its bridge provider is asked on
 * start and every 15 s, and Island broadcasts changes). If Island is stopped, crashes or is
 * uninstalled, HyperOS shows everything again by itself. Any error inside a hook leaves the call
 * untouched.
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
                        if (Bridge.replacing() && Bridge.flag(KEY_MEDIA)) param.result = null  // Island shows the music instead
                    } catch (t: Throwable) {
                        log(t)
                    }
                }
            })
            log("hooked Super Island media")
        } catch (t: Throwable) {
            log(t)
        }
        hookPluginLoader(lpparam.classLoader)
    }

    /** The Super Island plugin is loaded later through PluginInstance's own class loader. */
    private fun hookPluginLoader(sysui: ClassLoader) {
        try {
            val factory = Class.forName(PLUGIN_FACTORY, false, sysui)
            XposedBridge.hookAllMethods(factory, "createClassLoader", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val loader = param.result as? ClassLoader ?: return
                    hookFocus(loader)
                }
            })
        } catch (t: Throwable) {
            log(t)
        }
    }

    @Volatile private var focusHooked = false

    private fun hookFocus(loader: ClassLoader) {
        if (focusHooked) return
        val focus = try {
            Class.forName(FOCUS_CONTROLLER, false, loader)
        } catch (t: Throwable) {
            return  // another plugin's loader
        }
        focusHooked = true
        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    Bridge.ensureRegistered()
                    if (!Bridge.replacing()) return
                    val sbn = param.args.firstOrNull { it is StatusBarNotification } as? StatusBarNotification ?: return
                    if (islandShowsItself(sbn)) param.result = null
                } catch (t: Throwable) {
                    log(t)
                }
            }
        }
        XposedBridge.hookAllMethods(focus, "addDynamicIslandView", hook)
        XposedBridge.hookAllMethods(focus, "updateDynamicIslandView", hook)
        Bridge.ensureRegistered()  // ask Island now, so the first call or unlock is already covered
        log("hooked Super Island focus islands")
    }

    /** Calls, face unlock and navigation: Island draws these, so Super Island doesn't. */
    private fun islandShowsItself(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        val pkg = sbn.packageName
        if (Bridge.flag(KEY_CALL) && (n.category == Notification.CATEGORY_CALL || pkg in CALL_PKGS)) return true
        if (Bridge.flag(KEY_NAV) && (n.category == Notification.CATEGORY_NAVIGATION || pkg in MAPS_PKGS)) return true
        if (Bridge.flag(KEY_FACE)) {
            val param = n.extras?.getString("miui.focus.param").orEmpty()
            if ("face_recognition" in param) return true
        }
        return false
    }

    /** Keeps Island's on/off state and re-applies the window when it changes. */
    private object Bridge {
        private val thread = HandlerThread("IslandBridge").apply { start() }
        private val worker = Handler(thread.looper)
        private val main = Handler(Looper.getMainLooper())

        @Volatile private var replace = false
        @Volatile private var flags: Set<String> = emptySet()

        fun flag(key: String) = key in flags

        fun ensureRegistered() {
            if (!receiverRegistered) currentApp()?.let { register(it) }
        }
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
                    flags = readFlags(intent.extras)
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
            val b = ctx.contentResolver.call(Uri.parse("content://$AUTHORITY"), "state", null, null)
            flags = readFlags(b)
            b?.getBoolean(EXTRA_REPLACE, false) ?: false
        } catch (t: Throwable) {
            false
        }

        private fun readFlags(b: android.os.Bundle?): Set<String> =
            if (b == null) emptySet() else ALL_KEYS.filter { b.getBoolean(it, false) }.toSet()

        private fun set(value: Boolean) {
            if (value == replace) return
            replace = value
            val media = controller?.get() ?: return
            try {
                if (value && flag(KEY_MEDIA)) {
                    // Take down the player island that is already showing.
                    val key = media.javaClass.getField("currentKey").get(media) as? String ?: return
                    media.javaClass.declaredMethods.firstOrNull { it.name.startsWith("removeDynamicIslandView") && it.parameterTypes.size == 2 }
                        ?.apply { isAccessible = true }?.invoke(media, key, true)
                } else if (!value) {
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
        const val PLUGIN_FACTORY = "com.android.systemui.shared.plugins.PluginInstance\$PluginFactory"
        const val FOCUS_CONTROLLER = "miui.systemui.notification.focus.FocusNotificationController"
        const val KEY_MEDIA = "media"
        const val KEY_CALL = "call"
        const val KEY_FACE = "face"
        const val KEY_NAV = "nav"
        val ALL_KEYS = listOf(KEY_MEDIA, KEY_CALL, KEY_FACE, KEY_NAV)
        val CALL_PKGS = setOf("com.android.incallui", "com.google.android.dialer", "com.android.server.telecom", "com.samsung.android.incallui")
        val MAPS_PKGS = setOf("com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.autonavi.minimap", "com.baidu.BaiduMap")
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
