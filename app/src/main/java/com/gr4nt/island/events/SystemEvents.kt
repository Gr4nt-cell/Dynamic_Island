package com.gr4nt.island.events

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import kotlinx.coroutines.flow.MutableStateFlow

/** Low battery, ringer, Do Not Disturb, headphones and screen on/off. All event-driven.
 * (Charging and the flashlight are left to HyperOS Super Island.) */
class SystemEvents(private val ctx: Context) {
    val screenOn = MutableStateFlow(true)
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val nm = ctx.getSystemService(NotificationManager::class.java)
    private var registeredAt = 0L

    private fun id() = System.nanoTime()
    private val cfg get() = Prefs.config.value

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> screenOn.value = true
                Intent.ACTION_SCREEN_OFF -> { screenOn.value = false; Island.hiddenReset() }
                Intent.ACTION_BATTERY_LOW -> if (cfg.lowBattery) Island.show(LowBatteryEvent(id(), batteryLevel()))
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    if (isInitialStickyBroadcast || !cfg.ringer) return
                    val mode = when (audio.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
                        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
                        else -> RingerMode.RING
                    }
                    Island.show(RingerEvent(id(), mode))
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> if (cfg.dnd) {
                    val on = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
                    Island.show(DndEvent(id(), on))
                }
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            // Existing devices are reported right after registering: ignore those.
            if (SystemClock.elapsedRealtime() - registeredAt < 1_500 || !cfg.headphones) return
            val dev = added.firstOrNull { it.isSink && it.type in HEADPHONE_TYPES } ?: return
            val bt = dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            val name = dev.productName?.toString()?.takeIf { it.isNotBlank() && it != Build.MODEL } ?: "Headphones"
            Island.show(HeadphonesEvent(id(), name, bt, ConnectivityEvents.batteryFor(name)))
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        registeredAt = SystemClock.elapsedRealtime()
        audio.registerAudioDeviceCallback(deviceCallback, main)
    }

    fun stop() {
        runCatching { ctx.unregisterReceiver(receiver) }
        runCatching { audio.unregisterAudioDeviceCallback(deviceCallback) }
    }

    private fun batteryLevel(): Int =
        ctx.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    companion object {
        private val HEADPHONE_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
    }
}
