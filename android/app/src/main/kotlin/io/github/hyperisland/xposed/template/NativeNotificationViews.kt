package io.github.hyperisland.xposed.templates

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
            // Inline reply needs the shade's RemoteInput field, which the island window can't
            // focus, so reply buttons open HyperIsland's reply box with the keyboard up.
            notification.actions?.takeIf { actions -> actions.any { !it.remoteInputs.isNullOrEmpty() } }
                ?.let { actions ->
                    builder.setActions(*actions.mapIndexed { i, a -> replyOpensApp(context, a, notification, i) }.toTypedArray())
                }
            (builder.createHeadsUpContentView()
                ?: builder.createBigContentView()
                ?: builder.createContentView())
                ?.also(::whiteText)
        }.getOrNull()
    }

    /** Reply buttons open HyperIsland's reply box (keyboard up) instead of the shade's field. */
    private fun replyOpensApp(
        context: Context,
        action: Notification.Action,
        notification: Notification,
        index: Int,
    ): Notification.Action {
        val inputs = action.remoteInputs?.takeIf { list -> list.any { it.allowFreeFormInput } }
            ?: return action
        val target = action.actionIntent ?: return action
        val open = Intent().apply {
            component = ComponentName("io.github.hyperisland", QUICK_REPLY_ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(EXTRA_REPLY_INTENT, target)
            putExtra(EXTRA_REMOTE_INPUTS, inputs)
            putExtra(EXTRA_TITLE, notification.extras?.getCharSequence(Notification.EXTRA_TITLE))
        }
        val request = (System.identityHashCode(target) * 31) + index
        val pending = PendingIntent.getActivity(
            context, request, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(action.getIcon(), action.title, pending).build()
    }

    /** The island is black, so the template's text is drawn white. */
    private fun whiteText(views: RemoteViews) {
        val res = android.content.res.Resources.getSystem()
        for (name in WHITE_TEXT_IDS) {
            val id = res.getIdentifier(name, "id", "android")
            if (id != 0) runCatching { views.setTextColor(id, android.graphics.Color.WHITE) }
        }
    }

    private val WHITE_TEXT_IDS = listOf("title", "text", "big_text", "text_line_1", "app_name_text", "header_text")

    private const val QUICK_REPLY_ACTIVITY = "io.github.hyperisland.reply.QuickReplyActivity"
    private const val EXTRA_REPLY_INTENT = "io.github.hyperisland.reply.INTENT"
    private const val EXTRA_REMOTE_INPUTS = "io.github.hyperisland.reply.INPUTS"
    private const val EXTRA_TITLE = "io.github.hyperisland.reply.TITLE"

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
