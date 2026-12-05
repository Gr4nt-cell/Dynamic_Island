package com.gr4nt.island.xposed

/**
 * Set to true by [SuperIslandHook] when LSPosed loads the module into Island itself
 * (Island is in the module's scope), so settings can show whether the module is active.
 */
object XposedStatus {
    @JvmField @Volatile var active: Boolean = false
}
