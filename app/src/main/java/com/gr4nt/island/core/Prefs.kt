package com.gr4nt.island.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Config(
    val enabled: Boolean = true,
    val widthDp: Float = Spec.ISLAND_W,
    val heightDp: Float = Spec.ISLAND_H,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val music: Boolean = true,
    val notifications: Boolean = true,
    val calls: Boolean = true,
    val lowBattery: Boolean = true,
    val ringer: Boolean = true,
    val dnd: Boolean = true,
    val headphones: Boolean = true,
    val hotspot: Boolean = true,
    val vpn: Boolean = false,
    val wifi: Boolean = false,
    val bluetooth: Boolean = false,
    val lock: Boolean = true,
    val faceId: Boolean = true,
    val maps: Boolean = true,
    val downloads: Boolean = true,
    val assistant: Boolean = true,
    val adb: Boolean = true,
    val colorful: Boolean = true,
    val hideWhenIdle: Boolean = true,
    val autoCollapse: Boolean = true,
    /** With the LSPosed module: hold back HyperOS's own islands for what Island shows (music, calls, Face ID, navigation). */
    val hideSuperIslandMedia: Boolean = true,
    val hideInLandscape: Boolean = true,
    val animatedEqualizer: Boolean = true,
    val blockSystemPopups: Boolean = false,
)

object Prefs {
    private const val FILE = "island"
    private lateinit var sp: SharedPreferences
    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> get() = _config

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _config.value = read() }

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _config.value = read()
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    val raw: SharedPreferences get() = sp

    private fun read(): Config {
        val d = Config()
        return Config(
            enabled = sp.getBoolean("enabled", d.enabled),
            widthDp = sp.getFloat("width", d.widthDp),
            heightDp = sp.getFloat("height", d.heightDp),
            offsetXDp = sp.getFloat("offset_x", d.offsetXDp),
            offsetYDp = sp.getFloat("offset_y", d.offsetYDp),
            music = sp.getBoolean("music", d.music),
            notifications = sp.getBoolean("notifications", d.notifications),
            calls = sp.getBoolean("calls", d.calls),
            lowBattery = sp.getBoolean("low_battery", d.lowBattery),
            ringer = sp.getBoolean("ringer", d.ringer),
            dnd = sp.getBoolean("dnd", d.dnd),
            headphones = sp.getBoolean("headphones", d.headphones),
            hotspot = sp.getBoolean("hotspot", d.hotspot),
            vpn = sp.getBoolean("vpn", d.vpn),
            wifi = sp.getBoolean("wifi", d.wifi),
            bluetooth = sp.getBoolean("bluetooth", d.bluetooth),
            lock = sp.getBoolean("lock", d.lock),
            faceId = sp.getBoolean("face_id", d.faceId),
            maps = sp.getBoolean("maps", d.maps),
            downloads = sp.getBoolean("downloads", d.downloads),
            assistant = sp.getBoolean("assistant", d.assistant),
            adb = sp.getBoolean("adb", d.adb),
            colorful = sp.getBoolean("colorful", d.colorful),
            hideWhenIdle = sp.getBoolean("hide_idle", d.hideWhenIdle),
            autoCollapse = sp.getBoolean("auto_collapse", d.autoCollapse),
            hideSuperIslandMedia = sp.getBoolean("hide_super_island_media", d.hideSuperIslandMedia),
            hideInLandscape = sp.getBoolean("hide_landscape", d.hideInLandscape),
            animatedEqualizer = sp.getBoolean("animated_eq", d.animatedEqualizer),
            blockSystemPopups = sp.getBoolean("block_popups", d.blockSystemPopups),
        )
    }

    fun putBoolean(key: String, value: Boolean) = sp.edit().putBoolean(key, value).apply()
    fun putFloat(key: String, value: Float) = sp.edit().putFloat(key, value).apply()
}
