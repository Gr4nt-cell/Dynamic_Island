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
enum class Kind { CALL, ASSISTANT, TIMER, STOPWATCH, RECORDING, MAPS, FOCUS, AIRDROP, DOWNLOAD, LIVE, MUSIC, VPN, HOTSPOT, ADB, TORCH }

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

data class TorchInfo(val level: Int, val maxLevel: Int) : OngoingEvent {
    override val kind get() = Kind.TORCH
}

/** A button copied from the app's own notification (Pause, Resume, Lap, Accept…). */
data class NoteAction(val title: String, val intent: PendingIntent) {
    fun matches(vararg words: String) = words.any { title.contains(it, ignoreCase = true) }
}

fun List<NoteAction>.find(vararg words: String) = firstOrNull { it.matches(*words) }

/** Countdown timer. Running: [endAt] set. Paused: [remainingMs] frozen. */
data class TimerInfo(
    val endAt: Long?,
    val remainingMs: Long,
    val totalMs: Long,
    val pkg: String?,
    val intent: PendingIntent?,
    val buttons: List<NoteAction> = emptyList(),
) : OngoingEvent {
    override val kind get() = Kind.TIMER
    val paused get() = endAt == null
    fun remaining(now: Long) = endAt?.let { (it - now).coerceAtLeast(0) } ?: remainingMs
}

/** Stopwatch. Running: [startAt] set. Paused: [elapsedMs] frozen. */
data class StopwatchInfo(
    val startAt: Long?,
    val elapsedMs: Long,
    val pkg: String?,
    val intent: PendingIntent?,
    val buttons: List<NoteAction> = emptyList(),
) : OngoingEvent {
    override val kind get() = Kind.STOPWATCH
    val paused get() = startAt == null
    fun elapsed(now: Long) = startAt?.let { now - it } ?: elapsedMs
}

enum class RecKind { VOICE, SCREEN }

data class RecordingInfo(
    val type: RecKind, val since: Long, val pkg: String?, val intent: PendingIntent?,
    val buttons: List<NoteAction> = emptyList(),
) : OngoingEvent {
    override val kind get() = Kind.RECORDING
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

/** Ride / delivery tracking ("live activity") from apps like Uber, Bolt or Glovo. */
data class LiveInfo(
    val key: String,
    val app: String,
    val title: String,
    val text: String,
    val progress: Float?,
    val icon: Bitmap?,
    val intent: PendingIntent?,
) : OngoingEvent {
    override val kind get() = Kind.LIVE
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

/** Nearby/Quick Share transfers shown with the original's AirDrop card. */
data class AirDropInfo(
    val key: String,
    val title: String,
    val text: String,
    val progress: Float?,
    val incoming: Boolean,
    val intent: PendingIntent?,
    val buttons: List<NoteAction> = emptyList(),
) : OngoingEvent {
    override val kind get() = Kind.AIRDROP
}

/**
 * A HyperOS Super Island activity, read from the notification's `miui.focus.param` JSON
 * (param_v2 → param_island → bigIslandArea / smallIslandArea) and `miui.focus.pics`.
 */
data class FocusInfo(
    val key: String,
    val pkg: String,
    val app: String,
    val frontTitle: String,
    val title: String,
    val content: String,
    val leftPic: Bitmap?,
    val rightPic: Bitmap?,
    val smallPic: Bitmap?,
    /** Static digit/number text (sameWidthDigitInfo / fixedWidthDigitInfo). */
    val digit: String?,
    val timer: FocusTimer?,
    /** Text on the right side of the big island (imageTextInfoRight). */
    val rightText: String?,
    val progress: Float?,
    val progressColor: Int?,
    val highlightColor: Int?,
    val intent: PendingIntent?,
) : OngoingEvent {
    override val kind get() = Kind.FOCUS
}

/**
 * Super Island timer (timerInfo). Negative type counts down to [whenMs], positive counts up from it.
 * Types 1, -1 and 3 are running; others are paused at [systemCurrentMs].
 */
data class FocusTimer(val type: Int, val whenMs: Long, val totalMs: Long, val systemCurrentMs: Long) {
    val running get() = type == 1 || type == -1 || type == 3
    val countDown get() = type < 0
    fun valueAt(now: Long): Long {
        val t = if (running || systemCurrentMs <= 0) now else systemCurrentMs
        return (if (countDown) whenMs - t else t - whenMs).coerceAtLeast(0)
    }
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

data class ChargingEvent(override val id: Long, val level: Int) : TransientEvent {
    override val durationMs get() = Spec.SHORT_EVENT_MS
    override val autoExpand get() = false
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
