package com.gr4nt.island.core

/**
 * Dimensions (dp) and motion values taken from Dynamic Island 2.6.0 (com.gr4nt.dynamicisland):
 * settings defaults in a5/l + a5/b0, per-event sizes in s5/e.d(), animation defaults in s5/x.
 * A compact height of 0 in the original means "use the island height", which is what we do here.
 */
object Spec {
    // Idle pill
    const val ISLAND_W = 101.3f
    const val ISLAND_H = 36f
    const val EXPANDED_CORNER = 44f        // expanded_corner_radius
    const val NOTE_CORNER = 44f            // notification_corner_radius

    // Per-event sizes
    const val MUSIC_COMPACT_W = 135f
    const val MUSIC_EXP_W = 400f
    const val MUSIC_EXP_H = 200f
    const val MUSIC_ART_CORNER_PCT = 30
    /** Expanded music card: 2 % narrower and shorter. The top edge over the camera and the corner radius stay unchanged. */
    const val MUSIC_CARD_SCALE = 0.98f

    const val CALL_COMPACT_W = 185f
    const val CALL_EXP_W = 400f
    const val CALL_EXP_H = 110f
    /** Answered call: name row plus the in-call controls (m5/l1.Z, 46 dp buttons). */
    const val CALL_ACTIVE_EXP_H = 148f

    const val NOTE_EXP_W = 340f
    const val NOTE_EXP_H = 120f
    /** Notification with a Reply button (p5/z3.d, 28 dp) and with the reply field open (z3.a, 38 dp). */
    const val NOTE_REPLY_EXP_H = 150f
    const val NOTE_REPLYING_EXP_H = 168f

    const val BATTERY_EXP_W = 340f
    const val BATTERY_EXP_H = 100f

    const val CHARGING_COMPACT_W = 230f
    const val CHARGING_EXP_W = 340f
    const val CHARGING_EXP_H = 80f

    const val RINGER_COMPACT_W = 175f
    const val RINGER_EXP_W = 200f
    const val RINGER_EXP_H = 80f

    const val DND_COMPACT_W = 160f

    const val FLASH_COMPACT_W = 145f
    const val FLASH_EXP_W = 205f
    const val FLASH_EXP_H = 285f

    const val HEADPHONES_COMPACT_W = 160f
    const val HEADPHONES_EXP_W = 340f
    const val HEADPHONES_EXP_H = 68f

    const val TIMER_COMPACT_W = 145f
    const val TIMER_EXP_W = 400f
    const val TIMER_EXP_H = 75f
    const val STOPWATCH_COMPACT_W = 145f
    const val STOPWATCH_EXP_W = 400f
    const val STOPWATCH_EXP_H = 75f

    const val REC_COMPACT_W = 180f
    const val REC_EXP_W = 360f
    const val REC_EXP_H = 80f

    const val HOTSPOT_COMPACT_W = 140f
    const val HOTSPOT_EXP_W = 320f
    const val HOTSPOT_EXP_H = 100f

    const val VPN_COMPACT_W = 170f
    const val VPN_EXP_W = 400f
    const val VPN_EXP_H = 96f

    const val MAPS_COMPACT_W = 140f
    const val MAPS_EXP_W = 320f
    const val MAPS_EXP_H = 110f

    const val LIVE_COMPACT_W = 160f
    const val LIVE_EXP_W = 340f
    const val LIVE_EXP_H = 110f

    const val DOWNLOAD_COMPACT_W = 150f
    const val DOWNLOAD_EXP_W = 300f
    const val DOWNLOAD_EXP_H = 80f

    const val SIRI_COMPACT_W = 140f
    const val SIRI_EXP_W = 220f
    const val SIRI_EXP_H = 120f
    const val GEMINI_COMPACT_W = 190f
    const val GEMINI_EXP_W = 340f
    const val GEMINI_EXP_H = 150f

    const val AIRDROP_COMPACT_W = 140f
    const val AIRDROP_EXP_W = 400f
    const val AIRDROP_EXP_H = 74f
    /** AirDrop request with Decline / Accept (p5/r: 44 dp pills). */
    const val AIRDROP_REQUEST_EXP_H = 136f

    const val FOCUS_COMPACT_W = 160f
    const val FOCUS_EXP_W = 360f
    const val FOCUS_EXP_H = 110f

    const val ADB_COMPACT_W = 110f
    const val ADB_EXP_W = 344f
    const val ADB_EXP_H = 80f

    const val WIFI_COMPACT_W = 140f
    const val BLUETOOTH_COMPACT_W = 140f
    const val LOCK_COMPACT_W = 130f

    const val FACEID_COMPACT_W = 145f
    const val FACEID_COMPACT_H = 43f
    const val FACEID_EXP_W = 120f
    const val FACEID_EXP_H = 120f
    const val FACEID_CORNER = 36f

    // Second activity bubble (multitasking)
    const val BUBBLE_W = 46f
    const val BUBBLE_CORNER = 16.5f
    const val BUBBLE_GAP = 8f
    const val CENTERING_SHIFT = 1.0f       // centering_shift_percent = 100

    // Stack / detached circles (Apple "minimal" presentation; up to three visible)
    const val BRIDGE_REACH = 16f           // liquid bridge drawn while the gap is below this
    const val CAMERA_DOT = 12f             // size the island shrinks to when hiding into the camera
    // Swap springs from the original (m5/l1 → p5/q1)
    const val SWAP_ABSORB_DAMPING = 1.0f
    const val SWAP_ABSORB_STIFFNESS = 500f
    const val SWAP_BOOST_DAMPING = 1.0f
    const val SWAP_BOOST_STIFFNESS = 600f
    const val SWAP_EJECT_DAMPING = 0.42f   // "apple_bubble_logic" bouncy eject
    const val SWAP_EJECT_STIFFNESS = 180f
    const val SWAP_BOOST_SCALE = 0.95f
    /** Swiping/tapping between activities runs 2.5× longer and smoother than a new activity appearing. */
    const val SWAP_SLOWDOWN = 2.5f
    /** Spring time scales with 1/√stiffness, so 2.5× longer = stiffness ÷ 6.25. */
    const val SWAP_STIFFNESS_DIV = SWAP_SLOWDOWN * SWAP_SLOWDOWN
    const val SWAP_SMOOTH_EJECT_DAMPING = 0.55f
    const val SWAP_CONTENT_FADE_MS = 625    // 250 ms × 2.5

    // Motion (anim_* defaults)
    const val EXPAND_STIFFNESS = 280f
    const val EXPAND_DAMPING = 0.78f
    const val COLLAPSE_STIFFNESS = 380f
    const val COLLAPSE_DAMPING = 0.82f
    const val SQUASH_EXPAND = 1.04f
    const val SQUASH_COLLAPSE = 0.97f
    const val SQUASH_MS = 450
    const val CORNER_STIFFNESS = 200f
    const val PRESS_SCALE = 0.92f
    const val BUBBLE_STIFFNESS = 500f
    const val CONTENT_FADE_MS = 250

    // Per-card animations (m5/qc, m5/a4, m5/t, m5/be, m5/f, m5/dh, t5/q)
    const val FACEID_LASER_MS = 1800       // laserY 0.1 → 0.9, reverse
    const val FACEID_SPIN_MS = 2000        // spinRotation 0 → 360
    const val FACEID_SHAKE_MS = 1000       // islandShakeX keyframes (of a 2600 ms cycle)
    val FACEID_SHAKE_X = floatArrayOf(0f, -7f, 7f, -6f, 6f, -3f, 0f)
    val FACEID_SHAKE_STRETCH = floatArrayOf(1f, 1.06f, 1.06f, 1.05f, 1.05f, 1.02f, 1f)
    val FACEID_SHAKE_AT = intArrayOf(0, 160, 340, 520, 700, 860, 1000)
    const val BATTERY_SHOCKWAVE_MS = 2000  // batteryPulse/shockwave 0 → 1
    const val BADGE_PULSE_MS = 1200        // StatusBadgePulsing: scale 1 → 2, alpha 0.6 → 0
    const val AIRPODS_SPIN_MS = 4000       // airPods3DSpin
    const val MEDIA_PRESS_DAMPING = 0.5f   // dh pressScaleSpec
    const val MEDIA_PRESS_STIFFNESS = 1500f
    const val MEDIA_NUDGE_STIFFNESS = 200f
    const val PLAY_MORPH_MS = 320
    const val SIRI_THINK_MS = 950          // SiriThinkingPulse

    // Timing
    const val IDLE_HIDE_MS = 7_000L        // hide into the camera after 7 s with nothing to show
    const val AUTO_COLLAPSE_MS = 7_000L    // expanded view collapses after 7 s untouched
    const val NOTE_TIMEOUT_MS = 5_000L     // notification_timeout = 5 s
    const val SHORT_EVENT_MS = 3_000L
    const val LOW_BATTERY_MS = 4_000L
    const val MUSIC_TIMEOUT_MS = 120_000L  // music_timeout_seconds = 120

    /** Window padding around the island so squash overshoot is never clipped. */
    const val WINDOW_PAD = 12f
}
