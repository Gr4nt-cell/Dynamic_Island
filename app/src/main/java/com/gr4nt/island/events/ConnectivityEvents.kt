package com.gr4nt.island.events

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.gr4nt.island.core.AdbInfo
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.VpnInfo
import com.gr4nt.island.core.WifiEvent
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap

/** Wi-Fi, VPN, hotspot, Bluetooth and wireless debugging. All callbacks, no polling. */
class ConnectivityEvents(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)
    private var registeredAt = 0L
    private val cfg get() = Prefs.config.value
    private fun settled() = SystemClock.elapsedRealtime() - registeredAt > 1_500
    private fun id() = System.nanoTime()

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        private val nets = mutableSetOf<Network>()
        override fun onAvailable(network: Network) {
            val first = nets.isEmpty()
            nets += network
            if (first && settled() && cfg.wifi) main.post { Island.show(WifiEvent(id(), true)) }
        }
        override fun onLost(network: Network) {
            nets -= network
            if (nets.isEmpty() && settled() && cfg.wifi) main.post { Island.show(WifiEvent(id(), false)) }
        }
        override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
            wifiIp = lp.linkAddresses.firstOrNull { it.address is Inet4Address }?.address?.hostAddress
            main.post { refreshAdb() }
        }
    }

    private val vpnCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            main.post { if (cfg.vpn && Island.get(Kind.VPN) == null) Island.set(Kind.VPN, VpnInfo(System.currentTimeMillis())) }
        }
        override fun onLost(network: Network) { main.post { Island.set(Kind.VPN, null) } }
    }

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_AP_STATE -> {
                    val enabled = intent.getIntExtra("wifi_state", 0) == 13
                    if (enabled && cfg.hotspot) {
                        if (Island.get(Kind.HOTSPOT) == null) Island.set(Kind.HOTSPOT, HotspotInfo(System.currentTimeMillis()))
                    } else Island.set(Kind.HOTSPOT, null)
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    if (isInitialStickyBroadcast || !cfg.bluetooth) return
                    when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                        BluetoothAdapter.STATE_ON -> Island.show(BluetoothEvent(id(), true))
                        BluetoothAdapter.STATE_OFF -> Island.show(BluetoothEvent(id(), false))
                    }
                }
                ACTION_BT_BATTERY -> {
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY, -1)
                    if (level < 0) return
                    val dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    val name = if (canBt()) runCatching { dev?.name }.getOrNull() else null
                    if (name != null) battery[name] = level
                    // Fill in the battery of a headphones pill that is already showing.
                    (Island.state.value.transient as? HeadphonesEvent)?.let { h ->
                        if (h.battery == null && (name == null || name == h.name)) Island.replace(h.copy(battery = level), restartTimeout = false)
                    }
                }
            }
        }
    }

    private val adbObserver = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = refreshAdb()
    }

    @Volatile private var wifiIp: String? = null

    fun start() {
        registeredAt = SystemClock.elapsedRealtime()
        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifiCallback)
        }
        runCatching {
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),
                vpnCallback,
            )
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_AP_STATE)
            if (canBt()) {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(ACTION_BT_BATTERY)
            }
        }
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        ctx.contentResolver.registerContentObserver(Settings.Global.getUriFor(ADB_WIFI), false, adbObserver)
        refreshAdb()
    }

    fun stop() {
        runCatching { cm.unregisterNetworkCallback(wifiCallback) }
        runCatching { cm.unregisterNetworkCallback(vpnCallback) }
        runCatching { ctx.unregisterReceiver(receiver) }
        runCatching { ctx.contentResolver.unregisterContentObserver(adbObserver) }
        listOf(Kind.VPN, Kind.HOTSPOT, Kind.ADB).forEach { Island.set(it, null) }
    }

    private fun refreshAdb() {
        val on = Settings.Global.getInt(ctx.contentResolver, ADB_WIFI, 0) == 1
        if (on && cfg.adb) Island.set(Kind.ADB, AdbInfo(wifiIp)) else Island.set(Kind.ADB, null)
    }

    private fun canBt() = ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val ACTION_AP_STATE = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val ACTION_BT_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val ADB_WIFI = "adb_wifi_enabled"
        private val battery = ConcurrentHashMap<String, Int>()
        fun batteryFor(name: String): Int? = battery[name]
    }
}
