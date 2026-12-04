package com.gr4nt.island.root

import android.content.Context
import android.os.PowerManager
import android.provider.Settings

/** Battery saver toggle for the low-battery card (the original's "Low Power Mode" button). */
object PowerActions {
    fun isLowPower(ctx: Context) = ctx.getSystemService(PowerManager::class.java).isPowerSaveMode

    fun canToggle(ctx: Context) = PopupBlocker.canWriteDirectly(ctx) || RootShell.available == true

    /** Blocking; call off the main thread. */
    fun setLowPower(ctx: Context, on: Boolean): Boolean {
        val v = if (on) 1 else 0
        if (PopupBlocker.canWriteDirectly(ctx)) {
            if (runCatching { Settings.Global.putInt(ctx.contentResolver, "low_power", v) }.getOrDefault(false)) return true
        }
        return RootShell.run("settings put global low_power $v") != null
    }
}
