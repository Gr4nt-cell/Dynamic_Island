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
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.lang.ref.WeakReference

/**
 * LSPosed module (scope: System UI) that lets Island replace HyperOS Super Island.
 *
 * Super Island draws in a single window, "DynamicIslandWindow" (a
 * miui.systemui.dynamicisland.window.DynamicIslandWindowView added by the System UI plugin).
 * Instead of stopping that window from being created, which System UI isn't built to survive,
 * every addView/updateViewLayout for it is given a copy of its layout params with alpha 0 and
 * FLAG_NOT_TOUCHABLE. Super Island keeps running normally, it's just invisible and lets touches
 * through, while Island draws the same activities from their focus notifications.
 *
 * Fail-safe: replacement is only on while Island says so (its bridge provider is asked on start
 * and every 15 s, and Island broadcasts changes). If Island is stopped, crashes or is
 * uninstalled, Super Island comes back by itself. Any error inside a hook leaves the call untouched.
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
            val wmImpl = Class.forName("android.view.WindowManagerImpl", false, lpparam.classLoader)
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        val view = param.args.getOrNull(0) as? View ?: return
                        val lp = param.args.getOrNull(1) as? WindowManager.LayoutParams ?: return
                        if (!isSuperIsland(view, lp)) return
                        Bridge.attach(view, lp)
                        if (Bridge.replacing()) param.args[1] = hiddenCopy(lp)
                    } catch (t: Throwable) {
                        log(t)
                    }
                }
            }
            XposedBridge.hookAllMethods(wmImpl, "addView", hook)
            XposedBridge.hookAllMethods(wmImpl, "updateViewLayout", hook)
            log("hooked Super Island window")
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
        private var window: WeakReference<View>? = null
        private var originalLp: WindowManager.LayoutParams? = null

        fun replacing(): Boolean {
            if (SystemClock.elapsedRealtime() - lastAsked > REFRESH_MS) refreshAsync()
            return replace
        }

        fun attach(view: View, lp: WindowManager.LayoutParams) {
            window = WeakReference(view)
            originalLp = WindowManager.LayoutParams().apply { copyFrom(lp) }
            if (!receiverRegistered) register(view.context)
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
            val view = window?.get() ?: return
            val lp = originalLp ?: return
            // Re-apply now so the change is immediate; the addView/update hook adjusts the params.
            view.post {
                try {
                    val wm = view.context.getSystemService(WindowManager::class.java)
                    if (view.isAttachedToWindow) wm.updateViewLayout(view, WindowManager.LayoutParams().apply { copyFrom(lp) })
                } catch (t: Throwable) {
                    log(t)
                }
            }
        }
    }

    private companion object {
        const val SYSTEMUI = "com.android.systemui"
        const val SELF = "com.gr4nt.island"
        const val WINDOW_TITLE = "DynamicIslandWindow"
        const val WINDOW_VIEW = "miui.systemui.dynamicisland.window.DynamicIslandWindowView"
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

        fun isSuperIsland(view: View, lp: WindowManager.LayoutParams): Boolean =
            view.javaClass.name == WINDOW_VIEW || lp.title?.toString() == WINDOW_TITLE

        fun hiddenCopy(lp: WindowManager.LayoutParams): ViewGroup.LayoutParams =
            WindowManager.LayoutParams().apply {
                copyFrom(lp)
                alpha = 0f
                flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }

        fun log(msg: String) = runCatching { XposedBridge.log("Island: $msg") }
        fun log(t: Throwable) = runCatching { XposedBridge.log("Island: ${t.javaClass.simpleName}: ${t.message}") }
    }
}
