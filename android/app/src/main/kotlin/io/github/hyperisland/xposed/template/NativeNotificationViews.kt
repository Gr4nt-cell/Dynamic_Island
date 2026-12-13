package io.github.hyperisland.xposed.templates

import android.app.Notification
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.widget.RemoteViews
import io.github.hyperisland.data.NativeNotificationPreferences
import io.github.hyperisland.xposed.ConfigManager
import org.json.JSONObject

/**
 * Draws the app's own notification (the same layout HyperOS uses for its heads-up banner) inside
 * the expanded island, instead of the generic focus template.
 *
 * The view is built by the framework from the original notification, in dark mode so its text
 * reads on the black island. Custom views supplied by the app are used as they are.
 */
object NativeNotificationViews {

    fun enabled(): Boolean = ConfigManager.getBoolean(
        NativeNotificationPreferences.ENABLED,
        NativeNotificationPreferences.DEFAULT_ENABLED,
    )

    fun build(context: Context, notification: Notification?): RemoteViews? {
        notification ?: return null
        return runCatching {
            notification.headsUpContentView?.let { return@runCatching it }
            val dark = darkContext(context)
            val builder = Notification.Builder.recoverBuilder(dark, notification)
            // Inline reply needs the shade's RemoteInput field, which the island doesn't have, so
            // reply buttons open the conversation instead of doing nothing.
            notification.actions?.takeIf { actions -> actions.any { !it.remoteInputs.isNullOrEmpty() } }
                ?.let { actions -> builder.setActions(*actions.map { replyOpensApp(it, notification) }.toTypedArray()) }
            builder.createHeadsUpContentView()
                ?: builder.createBigContentView()
                ?: builder.createContentView()
        }.getOrNull()
    }

    private fun replyOpensApp(action: Notification.Action, notification: Notification): Notification.Action {
        if (action.remoteInputs.isNullOrEmpty()) return action
        val target = notification.contentIntent ?: return action
        return Notification.Action.Builder(action.getIcon(), action.title, target).build()
    }

    private fun darkContext(context: Context): Context {
        val config = Configuration(context.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            Configuration.UI_MODE_NIGHT_YES
        return context.createConfigurationContext(config)
    }

    /**
     * Turns the focus extras a renderer wrote (`miui.focus.param`, template JSON) into custom-view
     * mode (`miui.focus.param.custom` + RemoteViews), keeping the small/big island content
     * (`param_island`) and pictures, so only the expanded card and the shade card change.
     */
    fun convertToCustom(extras: Bundle, views: RemoteViews): Boolean = runCatching {
        val raw = extras.getString("miui.focus.param") ?: return@runCatching false
        val root = JSONObject(raw)
        val v2 = root.optJSONObject("param_v2") ?: return@runCatching false
        val custom = JSONObject()
        for (key in CUSTOM_KEYS) {
            if (v2.has(key)) custom.put(key, v2.get(key))
        }
        if (!custom.has("ticker")) {
            custom.put("ticker", extras.getString("miui.focus.ticker") ?: v2.optString("ticker", ""))
        }
        extras.remove("miui.focus.param")
        extras.putString("miui.focus.param.custom", custom.toString())
        extras.putParcelable("miui.focus.rv", views)
        extras.putParcelable("miui.focus.rvNight", views)
        extras.putParcelable("miui.focus.rv.island.expand", views)
        true
    }.getOrDefault(false)

    private val CUSTOM_KEYS = listOf(
        "ticker", "tickerPic", "tickerPicDark", "enableFloat", "updatable", "isShowNotification",
        "islandFirstFloat", "timeout", "reopen", "outEffectSrc", "aodTitle", "aodPic",
        "param_island", "filterWhenNoPermission", "protocol", "scene",
    )
}
