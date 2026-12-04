package com.gr4nt.island.events

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.gr4nt.island.core.ChargingEvent
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.TorchInfo
import kotlinx.coroutines.flow.MutableStateFlow

/** Charging, low battery, ringer, Do Not Disturb, flashlight, headphones and screen on/off. All event-driven. */
class SystemEvents(private val ctx: Context) {
    val screenOn = MutableStateFlow(true)
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val camera = ctx.getSystemService(CameraManager::class.java)
    private val nm = ctx.getSystemService(NotificationManager::class.java)
    private var torchCameraId: String? = null
    private var registeredAt = 0L

    private fun id() = System.nanoTime()
    private val cfg get() = Prefs.config.value

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> screenOn.value = true
                Intent.ACTION_SCREEN_OFF -> { screenOn.value = false; Island.hiddenReset() }
                Intent.ACTION_POWER_CONNECTED -> if (cfg.charging) Island.show(ChargingEvent(id(), batteryLevel()))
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

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCameraId) return
            if (enabled && cfg.flashlight) Island.setTorch(TorchInfo(torchLevel(), maxTorchLevel()))
            else Island.setTorch(null)
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (cameraId != torchCameraId) return
            Island.state.value.torch?.let { Island.setTorch(it.copy(level = newStrengthLevel)) }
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
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        torchCameraId = runCatching {
            camera.cameraIdList.firstOrNull {
                camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        camera.registerTorchCallback(torchCallback, main)
        registeredAt = SystemClock.elapsedRealtime()
        audio.registerAudioDeviceCallback(deviceCallback, main)
    }

    fun stop() {
        runCatching { ctx.unregisterReceiver(receiver) }
        runCatching { camera.unregisterTorchCallback(torchCallback) }
        runCatching { audio.unregisterAudioDeviceCallback(deviceCallback) }
        Island.setTorch(null)
    }

    fun setTorch(on: Boolean) {
        val id = torchCameraId ?: return
        runCatching { camera.setTorchMode(id, on) }
    }

    fun setTorchLevel(level: Int) {
        val id = torchCameraId ?: return
        if (Build.VERSION.SDK_INT >= 33 && maxTorchLevel() > 1) {
            runCatching { camera.turnOnTorchWithStrengthLevel(id, level.coerceIn(1, maxTorchLevel())) }
        }
    }

    private fun maxTorchLevel(): Int {
        val id = torchCameraId ?: return 1
        if (Build.VERSION.SDK_INT < 33) return 1
        return runCatching {
            camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
        }.getOrDefault(1)
    }

    private fun torchLevel(): Int {
        val id = torchCameraId ?: return 1
        if (Build.VERSION.SDK_INT < 33) return 1
        return runCatching { camera.getTorchStrengthLevel(id) }.getOrDefault(1)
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
