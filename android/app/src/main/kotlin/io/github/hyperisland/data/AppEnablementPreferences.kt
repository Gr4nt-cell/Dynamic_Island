package io.github.hyperisland.data

/**
 * Which apps send their notifications to the island.
 *
 * With [ALL_APPS] on (the default) every app is enabled except the ones listed in [DISABLED].
 * [WHITELIST] still holds apps the user switched on or configured by hand; those keep every
 * notification, including ongoing ones. Apps that are only on because of [ALL_APPS] skip
 * notifications that never pop up as a banner anyway (ongoing/foreground-service notifications
 * without a progress bar, and group summaries), so status notifications don't pin an island.
 */
object AppEnablementPreferences {
    const val ALL_APPS = "pref_all_apps_enabled"
    const val DEFAULT_ALL_APPS = true
    const val WHITELIST = "pref_generic_whitelist"
    const val DISABLED = "pref_generic_disabled"

    fun parseCsv(csv: String?): Set<String> = csv.orEmpty()
        .split(',')
        .asSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toSet()

    /** Never routed through the island, even with [ALL_APPS] on. */
    val ALWAYS_EXCLUDED = setOf(
        "io.github.hyperisland",
    )
}
