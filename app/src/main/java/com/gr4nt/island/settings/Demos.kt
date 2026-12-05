package com.gr4nt.island.settings

import android.os.Handler
import android.os.Looper
import com.gr4nt.island.core.AdbInfo
import com.gr4nt.island.core.AirDropInfo
import com.gr4nt.island.core.AssistantInfo
import com.gr4nt.island.core.AssistantKind
import com.gr4nt.island.core.BluetoothEvent
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.ChargingEvent
import com.gr4nt.island.core.DndEvent
import com.gr4nt.island.core.DownloadInfo
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LiveInfo
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.OngoingEvent
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo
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
        "Stack (4 activities)" to {
            ongoing(TimerInfo(now() + 4 * 60_000 + 59_000, 0, 5 * 60_000, null, null))
            ongoing(RecordingInfo(RecKind.VOICE, now() - 12_000, null, null))
            ongoing(MapsInfo("250 m", "Turn left onto Oxford St", "12 min · 4.2 km", null, null))
            ongoing(DownloadInfo("demo", "Island-1.3.0.apk", 0.42f, "7.8 MB of 18.6 MB", null, null, null, false))
        },
        "Two activities" to {
            ongoing(TimerInfo(now() + 2 * 60_000, 0, 3 * 60_000, null, null))
            ongoing(VpnInfo(now() - 300_000))
        },
        "Super Island activity (taxi)" to {
            ongoing(
                com.gr4nt.island.core.FocusInfo(
                    key = "demo", pkg = "demo", app = "Bolt", frontTitle = "Driver arriving",
                    title = "Toyota Corolla · GR 1234-24", content = "Pickup at Oxford Street",
                    leftPic = null, rightPic = null, smallPic = null, digit = null,
                    timer = com.gr4nt.island.core.FocusTimer(-1, now() + 180_000, 180_000, 0),
                    rightText = null, progress = 0.6f, progressColor = null,
                    highlightColor = 0xFF34C759.toInt(), intent = null,
                )
            )
        },
        "Notification" to { Island.show(NoteEvent(id(), "demo", "Messages", "Ama", "Are we still on for tonight? 🎉", null, null)) },
        "Incoming Call" to { ongoing(CallInfo(incoming = true, ringing = true, number = "+233 20 000 0000", name = "Kwame", answeredAt = null)) },
        "Outgoing Call (dialling)" to { ongoing(CallInfo(incoming = false, ringing = false, number = null, name = "Kwame", answeredAt = null)) },
        "Timer" to { ongoing(TimerInfo(now() + 4 * 60_000 + 59_000, 0, 5 * 60_000, null, null)) },
        "Stopwatch" to { ongoing(StopwatchInfo(now() - 83_000, 0, null, null)) },
        "Voice Recording" to { ongoing(RecordingInfo(RecKind.VOICE, now() - 12_000, null, null)) },
        "Screen Recording" to { ongoing(RecordingInfo(RecKind.SCREEN, now(), null, null)) },
        "Maps Navigation" to { ongoing(MapsInfo("250 m", "Turn left onto Oxford St", "12 min · 4.2 km · 22:14", null, null)) },
        "Ride / Delivery" to { ongoing(LiveInfo("demo", "Bolt", "Driver is 3 min away", "Toyota Corolla · GR 1234-24", 0.65f, null, null)) },
        "Download" to { ongoing(DownloadInfo("demo", "Island-1.1.0.apk", 0.42f, "7.8 MB of 18.6 MB", null, null, null, false)) },
        "Quick Share (AirDrop)" to { ongoing(AirDropInfo("demo", "Pixel 9", "Receiving 3 photos", 0.3f, true, null)) },
        "Siri" to { ongoing(AssistantInfo(AssistantKind.SIRI, "demo", now())) },
        "Gemini" to { ongoing(AssistantInfo(AssistantKind.GEMINI, "demo", now())) },
        "VPN" to { ongoing(VpnInfo(now() - 754_000)) },
        "Personal Hotspot" to { ongoing(HotspotInfo(now() - 600_000)) },
        "Wireless Debugging" to { ongoing(AdbInfo("192.168.1.24")) },
        "Charging" to { Island.show(ChargingEvent(id(), 86)) },
        "Low Battery" to { Island.show(LowBatteryEvent(id(), 15)) },
        "Silent Mode" to { Island.show(RingerEvent(id(), RingerMode.SILENT)) },
        "Ring Mode" to { Island.show(RingerEvent(id(), RingerMode.RING)) },
        "Do Not Disturb" to { Island.show(DndEvent(id(), true)) },
        "Headphones" to { Island.show(HeadphonesEvent(id(), "AirPods Pro", true, 82)) },
        "Wi-Fi" to { Island.show(WifiEvent(id(), true)) },
        "Bluetooth" to { Island.show(BluetoothEvent(id(), true)) },
        "Unlock" to { Island.show(LockEvent(id(), unlocked = true)) },
        "Face ID (success)" to {
            val e = FaceIdEvent(id(), FaceIdStatus.SCANNING)
            Island.show(e)
            main.postDelayed({ Island.replace(e.copy(status = FaceIdStatus.UNLOCKED)) }, 2_200)
        },
        "Face ID (not recognised)" to {
            val e = FaceIdEvent(id(), FaceIdStatus.SCANNING)
            Island.show(e)
            main.postDelayed({ Island.replace(e.copy(status = FaceIdStatus.FAILED)) }, 2_200)
        },
    )
}
