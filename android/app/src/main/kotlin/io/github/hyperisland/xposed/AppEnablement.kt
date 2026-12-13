package io.github.hyperisland.xposed

import android.app.Notification
import io.github.hyperisland.data.AppEnablementPreferences

/**
 * Hook-side view of [AppEnablementPreferences]: decides whether a package's notification goes
 * through the island and which channels are allowed. Cached until the next config change.
 */
object AppEnablement {

    sealed interface Decision {
        /** Explicitly enabled by the user. Empty [channels] means every channel. */
        data class Explicit(val channels: Set<String>) : Decision
        /** Enabled only because "all apps" is on: banner-style notifications only. */
        data class Automatic(val channels: Set<String>) : Decision
        data object Off : Decision
    }

    private data class Snapshot(
        val whitelist: Map<String, Set<String>>,
        val disabled: Set<String>,
        val allApps: Boolean,
    )

    @Volatile private var cached: Snapshot? = null
    private val automaticChannels = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    fun invalidate() {
        cached = null
        automaticChannels.clear()
    }

    private fun channelsFor(pkg: String): Set<String> {
        automaticChannels[pkg]?.let { return it }
        if (automaticChannels.size >= 512) automaticChannels.clear()
        return AppEnablementPreferences.parseCsv(ConfigManager.getString("pref_channels_$pkg"))
            .also { automaticChannels[pkg] = it }
    }

    private fun snapshot(): Snapshot {
        cached?.let { return it }
        val whitelist = AppEnablementPreferences.parseCsv(
            ConfigManager.getString(AppEnablementPreferences.WHITELIST),
        ).associateWith { pkg ->
            AppEnablementPreferences.parseCsv(ConfigManager.getString("pref_channels_$pkg"))
        }
        val disabled = AppEnablementPreferences.parseCsv(
            ConfigManager.getString(AppEnablementPreferences.DISABLED),
        )
        val allApps = ConfigManager.getBoolean(
            AppEnablementPreferences.ALL_APPS,
            AppEnablementPreferences.DEFAULT_ALL_APPS,
        )
        return Snapshot(whitelist, disabled, allApps).also { cached = it }
    }

    fun decide(pkg: String): Decision {
        if (pkg in AppEnablementPreferences.ALWAYS_EXCLUDED) return Decision.Off
        val s = snapshot()
        if (pkg in s.disabled) return Decision.Off
        s.whitelist[pkg]?.let { return Decision.Explicit(it) }
        return if (s.allApps) Decision.Automatic(channelsFor(pkg)) else Decision.Off
    }

    /** Null when the package is off; empty set when every channel is allowed. */
    fun allowedChannels(pkg: String): Set<String>? = when (val d = decide(pkg)) {
        is Decision.Explicit -> d.channels
        is Decision.Automatic -> d.channels
        Decision.Off -> null
    }

    /**
     * For automatically enabled apps, skip notifications that would never pop up as a banner:
     * group summaries and ongoing/foreground-service notifications without a progress bar.
     */
    fun skipForAutomatic(notif: Notification): Boolean {
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return true
        val ongoing = (notif.flags and
            (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
        if (!ongoing) return false
        val extras = notif.extras ?: return true
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = max > 0 && !indeterminate
        val isCall = notif.category == Notification.CATEGORY_CALL
        return !hasProgress && !isCall
    }
}
