package com.gr4nt.island.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.service.IslandAccessibilityService

/**
 * Talks to the LSPosed module in System UI ([com.gr4nt.island.xposed.SuperIslandHook]).
 * The HyperOS media island is held back only while Island runs and shows music itself.
 */
object SuperIslandBridge {
    const val AUTHORITY = "com.gr4nt.island.bridge"
    const val ACTION_STATE = "com.gr4nt.island.action.SUPER_ISLAND_STATE"
    const val EXTRA_REPLACE = "replace"
    const val PERMISSION = "com.gr4nt.island.permission.BRIDGE"

    /** Last time System UI asked (elapsedRealtime), so settings can show the module is active. */
    @Volatile var lastSeenBySystemUi = 0L

    fun shouldReplace(): Boolean {
        val cfg = Prefs.config.value
        return cfg.hideSuperIslandMedia && cfg.music && cfg.enabled && IslandAccessibilityService.isRunning()
    }

    /** Tell System UI right away (it also re-checks on its own every 15 s). */
    fun notify(ctx: Context) {
        runCatching {
            ctx.sendBroadcast(
                Intent(ACTION_STATE).setPackage("com.android.systemui").putExtra(EXTRA_REPLACE, shouldReplace()),
                PERMISSION,
            )
        }
    }

    fun moduleSeenRecently(): Boolean =
        lastSeenBySystemUi != 0L && SystemClock.elapsedRealtime() - lastSeenBySystemUi < 60_000
}

/** Answers System UI's "should the Super Island media island be held back?" question. */
class SuperIslandBridgeProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        context?.let { Prefs.init(it) }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "state") return null
        // Only System UI (or Island itself) may ask.
        val caller = callingPackage
        if (caller != null && caller != "com.android.systemui" && caller != context?.packageName) return null
        SuperIslandBridge.lastSeenBySystemUi = SystemClock.elapsedRealtime()
        return Bundle().apply { putBoolean(SuperIslandBridge.EXTRA_REPLACE, SuperIslandBridge.shouldReplace()) }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
