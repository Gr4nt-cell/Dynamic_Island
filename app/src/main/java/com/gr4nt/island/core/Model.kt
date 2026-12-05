package com.gr4nt.island.core

import android.app.PendingIntent
import android.graphics.Bitmap
import android.media.session.MediaSession

/** Anything the island can show. */
sealed interface IslandEvent

/**
 * Ongoing activities, in priority order (first = most important), matching the original's
 * routing: a call beats everything, the toggle-style states (VPN, hotspot, flashlight) come last.
 */
enum class Kind { CALL, ASSISTANT, MAPS, DOWNLOAD, MUSIC, VPN, HOTSPOT, ADB }

sealed interface OngoingEvent : IslandEvent { val kind: Kind }

// ---------------------------------------------------------------- ongoing

data class CallInfo(
    val incoming: Boolean,
    val ringing: Boolean,
    val number: String?,
    val name: String?,
    /** When the call was answered. Null while ringing or while an outgoing call is still dialling. */
    val answeredAt: Long?,
    val muted: Boolean = false,
    val speaker: Boolean = false,
) : OngoingEvent {
    override val kind get() = Kind.CALL
    val dialling get() = !incoming && answeredAt == null
    val label get() = name ?: number ?: if (incoming) "Unknown" else "Call"
}

data class MusicInfo(
    val pkg: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionAt: Long,
    val speed: Float,
    val token: MediaSession.Token,
) : OngoingEvent {
    override val kind get() = Kind.MUSIC
    fun livePosition(now: Long): Long {
        val p = if (playing) positionMs + ((now - positionAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

data class HotspotInfo(val since: Long) : OngoingEvent {
    override val kind get() = Kind.HOTSPOT
}

data class VpnInfo(val since: Long) : OngoingEvent {
    override val kind get() = Kind.VPN
}

data class MapsInfo(
    val distance: String,
    val instruction: String,
    val eta: String,
    val arrow: Bitmap?,
    val intent: PendingIntent?,
) : OngoingEvent {
    override val kind get() = Kind.MAPS
}

data class DownloadInfo(
    val key: String,
    val name: String,
    val progress: Float?,
    val detail: String,
    val icon: Bitmap?,
    val cancel: PendingIntent?,
    val intent: PendingIntent?,
    val completed: Boolean,
) : OngoingEvent {
    override val kind get() = Kind.DOWNLOAD
}

enum class AssistantKind { SIRI, GEMINI }

data class AssistantInfo(val type: AssistantKind, val pkg: String, val since: Long) : OngoingEvent {
    override val kind get() = Kind.ASSISTANT
}

/** Wireless debugging is on. */
data class AdbInfo(val address: String?) : OngoingEvent {
    override val kind get() = Kind.ADB
}

// ---------------------------------------------------------------- transient

sealed interface TransientEvent : IslandEvent {
    val id: Long
    val durationMs: Long
    /** Shown expanded straight away (notifications, low battery, Face ID). */
    val autoExpand: Boolean
}

/** A notification's inline-reply action (an action with a free-form RemoteInput). */
data class NoteReply(
    val intent: PendingIntent,
    val input: android.app.RemoteInput,
)

data class NoteEvent(
    override val id: Long,
    val key: String,
    val app: String,
    val title: String,
    val text: String,
    /** The app icon, or the sender's picture when [badge] is set (original m5/ej.c: Avatar + App Badge). */
    val icon: Bitmap?,
    val intent: PendingIntent?,
    val badge: Bitmap? = null,
    val reply: NoteReply? = null,
    /** The reply field is open (keyboard up, timeout paused). */
    val replying: Boolean = false,
) : TransientEvent {
    override val durationMs get() = Spec.NOTE_TIMEOUT_MS
    override val autoExpand get() = true
}

data class LowBatteryEvent(override val id: Long, val level: Int) : TransientEvent {
    override val durationMs get() = Spec.LOW_BATTERY_MS
    override val autoExpand get() = true
}

enum class RingerMode { RING, VIBRATE, SILENT }

data class RingerEvent(override val id: Long, val mode: RingerMode) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
}

data class DndEvent(override val id: Long, val on: Boolean) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
}

data class HeadphonesEvent(override val id: Long, val name: String, val bluetooth: Boolean, val battery: Int?) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
}

data class WifiEvent(override val id: Long, val connected: Boolean) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
}

data class BluetoothEvent(override val id: Long, val on: Boolean) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
}

data class LockEvent(override val id: Long, val unlocked: Boolean) : TransientEvent {
    override val durationMs get() = 1_600L
    override val autoExpand get() = false
}

enum class FaceIdStatus { SCANNING, UNLOCKED, FAILED }

data class FaceIdEvent(override val id: Long, val status: FaceIdStatus) : TransientEvent {
    override val durationMs get() = when (status) {
        FaceIdStatus.SCANNING -> 8_000L
        FaceIdStatus.UNLOCKED -> 1_500L
        FaceIdStatus.FAILED -> 1_800L
    }
    override val autoExpand get() = status == FaceIdStatus.SCANNING
}
