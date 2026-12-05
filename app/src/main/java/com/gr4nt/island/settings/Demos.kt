package com.gr4nt.island.settings

import android.os.Handler
import android.os.Looper
import com.gr4nt.island.core.AdbInfo
import com.gr4nt.island.core.AssistantInfo
import com.gr4nt.island.core.AssistantKind
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.OngoingEvent
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.VpnInfo
import com.gr4nt.island.core.WifiEvent

/** Sample events for the "Try It" page. Ongoing demos clear themselves after 12 s. */
object Demos {
    private val main = Handler(Looper.getMainLooper())
    private fun id() = System.nanoTime()
    private fun now() = System.currentTimeMillis()

    private fun ongoing(e: OngoingEvent) {
        Island.set(e.kind, e)
        main.postDelayed({ if (Island.get(e.kind) == e) Island.set(e.kind, null) }, 12_000)
    }

    val all: List<Pair<String, () -> Unit>> = listOf(
        "Stack (3 activities)" to {
            ongoing(DownloadInfo("demo", "Island-1.7.0.apk", 0.42f, "7.8 MB of 18.6 MB", null, null, null, false))
            ongoing(VpnInfo(now() - 300_000))
            ongoing(HotspotInfo(now() - 600_000))
        },
        "Two activities" to {
            ongoing(DownloadInfo("demo", "Island-1.7.0.apk", 0.42f, "7.8 MB of 18.6 MB", null, null, null, false))
            ongoing(VpnInfo(now() - 300_000))
        },
        "Notification" to { Island.show(NoteEvent(id(), "demo", "Messages", "Ama", "Are we still on for tonight? 🎉", null, null)) },
        "Download" to { ongoing(DownloadInfo("demo", "Island-1.1.0.apk", 0.42f, "7.8 MB of 18.6 MB", null, null, null, false)) },
        "Siri" to { ongoing(AssistantInfo(AssistantKind.SIRI, "demo", now())) },
        "Gemini" to { ongoing(AssistantInfo(AssistantKind.GEMINI, "demo", now())) },
        "VPN" to { ongoing(VpnInfo(now() - 754_000)) },
        "Personal Hotspot" to { ongoing(HotspotInfo(now() - 600_000)) },
        "Wireless Debugging" to { ongoing(AdbInfo("192.168.1.24")) },
        "Low Battery" to { Island.show(LowBatteryEvent(id(), 15)) },
        "Silent Mode" to { Island.show(RingerEvent(id(), RingerMode.SILENT)) },
        "Ring Mode" to { Island.show(RingerEvent(id(), RingerMode.RING)) },
        "Do Not Disturb" to { Island.show(DndEvent(id(), true)) },
        "Headphones" to { Island.show(HeadphonesEvent(id(), "AirPods Pro", true, 82)) },
        "Wi-Fi" to { Island.show(WifiEvent(id(), true)) },
        "Bluetooth" to { Island.show(BluetoothEvent(id(), true)) },
    )
}
