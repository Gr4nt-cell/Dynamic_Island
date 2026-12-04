package com.gr4nt.island.root

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import com.gr4nt.island.core.Prefs

/**
 * Turns Android's heads-up notification popups off while the island is running, so the island is
 * the only popup. The previous value is saved and put back when the feature (or the island) is
 * turned off.
 *
 * Prefers WRITE_SECURE_SETTINGS (granted once through root, or with
 * `adb shell pm grant com.gr4nt.island android.permission.WRITE_SECURE_SETTINGS`), falling back to su.
 */
object PopupBlocker {
    private const val KEY = "heads_up_notifications_enabled"
    private const val SAVED = "saved_heads_up_value"

    fun canWriteDirectly(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Uses root once to grant WRITE_SECURE_SETTINGS so later toggles don't need su. */
    fun grantWithRoot(ctx: Context): Boolean {
        if (canWriteDirectly(ctx)) return true
        RootShell.run("pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS")
        return canWriteDirectly(ctx)
    }

    /** Blocking; call off the main thread. Returns true if the setting now matches [block]. */
    fun apply(ctx: Context, block: Boolean): Boolean {
        val sp = Prefs.raw
        return if (block) {
            if (!sp.contains(SAVED)) {
                val current = read(ctx) ?: "1"
                // Don't save our own "0" if a previous run never restored.
                sp.edit().putString(SAVED, if (current == "0") "1" else current).apply()
            }
            write(ctx, "0") && read(ctx) == "0"
        } else {
            val restore = sp.getString(SAVED, null) ?: return true
            val ok = write(ctx, restore)
            if (ok) sp.edit().remove(SAVED).apply()
            ok
        }
    }

    private fun read(ctx: Context): String? =
        if (canWriteDirectly(ctx)) Settings.Global.getString(ctx.contentResolver, KEY) ?: "1"
        else RootShell.run("settings get global $KEY")?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: "1"

    private fun write(ctx: Context, value: String): Boolean =
        if (canWriteDirectly(ctx)) {
            try { Settings.Global.putString(ctx.contentResolver, KEY, value) } catch (e: SecurityException) { false }
        } else {
            RootShell.run("settings put global $KEY $value") != null
        }
}
