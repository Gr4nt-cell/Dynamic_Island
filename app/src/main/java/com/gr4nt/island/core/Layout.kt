package com.gr4nt.island.core

import kotlin.math.abs
import kotlin.math.max

/** Compact width per event (s5/e defaults), never narrower than the idle pill so the camera stays covered. */
fun IslandEvent?.compactWidth(cfg: Config): Float = max(
    cfg.widthDp,
    when (this) {
        null, is NoteEvent, is LowBatteryEvent -> cfg.widthDp
        is CallInfo -> Spec.CALL_COMPACT_W
        is MusicInfo -> Spec.MUSIC_COMPACT_W
        is TorchInfo -> Spec.FLASH_COMPACT_W
        is TimerInfo -> Spec.TIMER_COMPACT_W
        is StopwatchInfo -> Spec.STOPWATCH_COMPACT_W
        is RecordingInfo -> Spec.REC_COMPACT_W
        is HotspotInfo -> Spec.HOTSPOT_COMPACT_W
        is VpnInfo -> Spec.VPN_COMPACT_W
        is MapsInfo -> Spec.MAPS_COMPACT_W
        is LiveInfo -> Spec.LIVE_COMPACT_W
        is DownloadInfo -> Spec.DOWNLOAD_COMPACT_W
        is AssistantInfo -> if (type == AssistantKind.GEMINI) Spec.GEMINI_COMPACT_W else Spec.SIRI_COMPACT_W
        is AirDropInfo -> Spec.AIRDROP_COMPACT_W
        is AdbInfo -> Spec.ADB_COMPACT_W
        is FocusInfo -> Spec.FOCUS_COMPACT_W
        is ChargingEvent -> Spec.CHARGING_COMPACT_W
        is RingerEvent -> Spec.RINGER_COMPACT_W
        is DndEvent -> Spec.DND_COMPACT_W
        is HeadphonesEvent -> Spec.HEADPHONES_COMPACT_W
        is WifiEvent -> Spec.WIFI_COMPACT_W
        is BluetoothEvent -> Spec.BLUETOOTH_COMPACT_W
        is LockEvent -> Spec.LOCK_COMPACT_W
        is FaceIdEvent -> Spec.FACEID_COMPACT_W
    }
)

/** Compact height: the island height, except Face ID's taller compact pill (evt_faceid_compact_h = 43). */
fun IslandEvent?.compactHeight(cfg: Config): Float = if (this is FaceIdEvent) max(cfg.heightDp, Spec.FACEID_COMPACT_H) else cfg.heightDp

/** Expanded size (w, h), or null if the event has no expanded view. */
fun IslandEvent?.expandedSize(): Pair<Float, Float>? = when (this) {
    is CallInfo -> Spec.CALL_EXP_W to (if (answeredAt != null && !ringing) Spec.CALL_ACTIVE_EXP_H else Spec.CALL_EXP_H)
    is MusicInfo -> Spec.MUSIC_EXP_W to Spec.MUSIC_EXP_H
    is TorchInfo -> Spec.FLASH_EXP_W to Spec.FLASH_EXP_H
    is TimerInfo -> Spec.TIMER_EXP_W to Spec.TIMER_EXP_H
    is StopwatchInfo -> Spec.STOPWATCH_EXP_W to Spec.STOPWATCH_EXP_H
    is RecordingInfo -> Spec.REC_EXP_W to Spec.REC_EXP_H
    is HotspotInfo -> Spec.HOTSPOT_EXP_W to Spec.HOTSPOT_EXP_H
    is VpnInfo -> Spec.VPN_EXP_W to Spec.VPN_EXP_H
    is MapsInfo -> Spec.MAPS_EXP_W to Spec.MAPS_EXP_H
    is LiveInfo -> Spec.LIVE_EXP_W to Spec.LIVE_EXP_H
    is DownloadInfo -> Spec.DOWNLOAD_EXP_W to Spec.DOWNLOAD_EXP_H
    is AssistantInfo -> if (type == AssistantKind.GEMINI) Spec.GEMINI_EXP_W to Spec.GEMINI_EXP_H else Spec.SIRI_EXP_W to Spec.SIRI_EXP_H
    is AirDropInfo -> Spec.AIRDROP_EXP_W to (if (buttons.any { it.matches("accept", "decline", "reject") }) Spec.AIRDROP_REQUEST_EXP_H else Spec.AIRDROP_EXP_H)
    is AdbInfo -> Spec.ADB_EXP_W to Spec.ADB_EXP_H
    is FocusInfo -> Spec.FOCUS_EXP_W to Spec.FOCUS_EXP_H
    is NoteEvent -> Spec.NOTE_EXP_W to when { replying -> Spec.NOTE_REPLYING_EXP_H; reply != null -> Spec.NOTE_REPLY_EXP_H; else -> Spec.NOTE_EXP_H }
    is LowBatteryEvent -> Spec.BATTERY_EXP_W to Spec.BATTERY_EXP_H
    is ChargingEvent -> Spec.CHARGING_EXP_W to Spec.CHARGING_EXP_H
    is RingerEvent -> Spec.RINGER_EXP_W to Spec.RINGER_EXP_H
    is HeadphonesEvent -> Spec.HEADPHONES_EXP_W to Spec.HEADPHONES_EXP_H
    is FaceIdEvent -> Spec.FACEID_EXP_W to Spec.FACEID_EXP_H
    is DndEvent, is WifiEvent, is BluetoothEvent, is LockEvent, null -> null
}

data class IslandLayout(
    val w: Float,
    val h: Float,
    val corner: Float,
    val expanded: Boolean,
    /** Horizontal shift of the main island so the island and its circles stay centred. */
    val shift: Float,
    /** Right detached circle (second activity). */
    val bubble: Boolean,
    /** Left detached circle (third activity). */
    val leftBubble: Boolean = false,
    /** Vertical offset of the island's top (used when shrinking into the camera). */
    val dy: Float = 0f,
    /** Shrunk into the camera and faded out. */
    val hidden: Boolean = false,
    /** Idle island height, so the window always covers the camera zone. */
    val baseH: Float = h,
) {
    /** Window size in dp needed to contain this layout, symmetric around the camera. */
    fun windowWidth(): Float {
        val right = shift + w / 2 + if (bubble) Spec.BUBBLE_GAP + Spec.BUBBLE_W else 0f
        val left = abs(shift - w / 2 - if (leftBubble) Spec.BUBBLE_GAP + Spec.BUBBLE_W else 0f)
        // Extra room for the Face ID failure shake (±7 dp, width stretch 1.06) and the eject overshoot.
        return 2 * (max(left, right) + Spec.WINDOW_PAD) + 16f
    }

    fun windowHeight(): Float = max(h + dy, baseH) + 2 * Spec.WINDOW_PAD
}

fun computeLayout(s: Snapshot, cfg: Config, maxWidthDp: Float): IslandLayout {
    if (s.idleHidden && s.primary() == null) {
        val d = Spec.CAMERA_DOT
        return IslandLayout(d, d, d / 2, false, 0f, false, false, dy = (cfg.heightDp - d) / 2, hidden = true, baseH = cfg.heightDp)
    }
    val primary = s.primary()
    val expanded = s.isExpanded()
    val right = !expanded && s.secondary() != null
    val left = !expanded && s.tertiary() != null
    return if (expanded) {
        val (ew, eh) = primary.expandedSize()!!
        val corner = when (primary) {
            is NoteEvent -> Spec.NOTE_CORNER
            is FaceIdEvent -> Spec.FACEID_CORNER
            else -> Spec.EXPANDED_CORNER
        }
        val k = if (primary is MusicInfo) Spec.MUSIC_CARD_SCALE else 1f
        // Top stays anchored at the camera; only the sides and bottom pull in.
        IslandLayout(minOf(ew, maxWidthDp) * k, eh * k, corner, true, 0f, false, baseH = cfg.heightDp)
    } else {
        val sat = Spec.BUBBLE_GAP + Spec.BUBBLE_W
        // Keep the whole group (left circle, island, right circle) centred on the camera.
        val maxW = maxWidthDp - (if (right) sat else 0f) - (if (left) sat else 0f)
        val w = minOf(primary.compactWidth(cfg), maxW)
        val h = primary.compactHeight(cfg)
        val shift = when {
            right && left -> 0f
            right -> -sat / 2f * Spec.CENTERING_SHIFT
            else -> 0f
        }
        IslandLayout(w, h, h / 2f, false, shift, right, left, baseH = cfg.heightDp)
    }
}
