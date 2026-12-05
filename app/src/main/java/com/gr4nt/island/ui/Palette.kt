package com.gr4nt.island.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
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
import com.gr4nt.island.core.FocusInfo
import com.gr4nt.island.core.HeadphonesEvent
import com.gr4nt.island.core.HotspotInfo
import com.gr4nt.island.core.IslandEvent
import com.gr4nt.island.core.LiveInfo
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.LowBatteryEvent
import com.gr4nt.island.core.MapsInfo
import com.gr4nt.island.core.MusicInfo
import com.gr4nt.island.core.NoteEvent
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.RingerEvent
import com.gr4nt.island.core.RingerMode
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo
import com.gr4nt.island.core.TorchInfo
import com.gr4nt.island.core.VpnInfo
import com.gr4nt.island.core.WifiEvent

/** iOS dark-mode system colours, plus the exact colours the original cards use. */
object IOS {
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
    val Green = Color(0xFF30D158)
    val Mint = Color(0xFF63E6E2)
    val Teal = Color(0xFF40CBE0)
    val Cyan = Color(0xFF64D2FF)
    val Blue = Color(0xFF0A84FF)
    val Indigo = Color(0xFF5E5CE6)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF375F)
    val Gray = Color(0xFF8E8E93)
    val Fill = Color(0xFF2C2C2E)
    val Secondary = Color(0x99EBEBF5)

    // From the original app
    val CallGreen = Color(0xFF34C759)       // m5/l1, m5/be
    val FaceGreen = Color(0xFF32D74B)       // m5/qc
    val FaceLaser = Color(0xFF86F597)       // m5/qc
    val StopwatchOrange = Color(0xFFFFAC38) // m5/l1
    val DndPurple = Color(0xFF8A5AE9)       // m5/be
    val WifiBlue = Color(0xFF2E82E3)        // m5/be
    val BtBlue = Color(0xFF0091EA)          // m5/be
    val BatteryRed = Color(0xFFFC5B62)      // m5/t batteryFill
    val BatteryPink = Color(0xFFFF7992)     // m5/t
    val BatteryDark = Color(0xFF2F0F12)     // m5/t batteryDarkBg
    val LowPowerYellow = Color(0xFFFFD60A)  // m5/t

    /** Siri orb / Gemini gradient. */
    val SiriColors = listOf(Color(0xFFFF2D9A), Color(0xFFB04CFF), Color(0xFF2E7BFF), Color(0xFF2CE4FF), Color(0xFFFF2D9A))
    val GeminiColors = listOf(Color(0xFF4285F4), Color(0xFF9B72CB), Color(0xFFD96570), Color(0xFF4285F4))
}

/** Two colours picked from album art / an app icon: a vivid accent and a deeper companion. */
data class ArtColors(val accent: Color, val deep: Color)

private val artCache = object : android.util.LruCache<Bitmap, ArtColors>(24) {}

/** Push a swatch towards something that glows nicely on black: saturated, mid-bright. */
private fun tune(rgb: Int, minSat: Float, light: ClosedFloatingPointRange<Float>): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    hsl[1] = hsl[1].coerceAtLeast(minSat)
    hsl[2] = hsl[2].coerceIn(light)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Palette-based colours (like Apple Music's live activity): vibrant swatch for the accent,
 * dark-vibrant / muted swatch for the second glow. Grey covers stay neutral. Cached per bitmap.
 */
fun artColors(bitmap: Bitmap?, fallback: Color = Color.White): ArtColors {
    if (bitmap == null) return ArtColors(fallback, fallback)
    artCache.get(bitmap)?.let { return it }
    val result = runCatching {
        val p = androidx.palette.graphics.Palette.from(bitmap).maximumColorCount(16).generate()
        val vivid = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch
        val deep = p.darkVibrantSwatch ?: p.mutedSwatch ?: p.darkMutedSwatch ?: vivid
        val hsl = vivid?.hsl
        if (vivid == null || hsl == null || hsl[1] < 0.12f) {
            ArtColors(fallback, fallback)
        } else {
            ArtColors(
                accent = tune(vivid.rgb, 0.55f, 0.55f..0.70f),
                deep = tune(deep!!.rgb, 0.45f, 0.35f..0.55f),
            )
        }
    }.getOrDefault(ArtColors(fallback, fallback))
    artCache.put(bitmap, result)
    return result
}

/** Vivid tint taken from album art or an app icon. */
fun accentOf(bitmap: Bitmap?, fallback: Color = Color.White): Color = artColors(bitmap, fallback).accent

/** Second glow colour: art's deep swatch for music, otherwise the accent itself. */
fun secondAccentFor(e: IslandEvent): Color = when (e) {
    is MusicInfo -> artColors(e.art, IOS.Pink).deep
    is LiveInfo -> artColors(e.icon, IOS.Green).deep
    is NoteEvent -> artColors(e.icon, IOS.Blue).deep
    is FocusInfo -> artColors(e.leftPic ?: e.smallPic, accentFor(e)).deep
    else -> accentFor(e)
}

/** Each activity's colour, like iOS Live Activities. */
fun accentFor(e: IslandEvent): Color = when (e) {
    is CallInfo -> IOS.CallGreen
    is MusicInfo -> accentOf(e.art, IOS.Pink)
    is TorchInfo -> IOS.Yellow
    is TimerInfo -> IOS.Orange
    is StopwatchInfo -> IOS.StopwatchOrange
    is RecordingInfo -> IOS.Red
    is HotspotInfo -> IOS.Green
    is VpnInfo -> IOS.Blue
    is MapsInfo -> IOS.Blue
    is LiveInfo -> accentOf(e.icon, IOS.Green)
    is DownloadInfo -> if (e.completed) IOS.Green else IOS.Blue
    is AssistantInfo -> if (e.type == AssistantKind.GEMINI) Color(0xFF9B72CB) else IOS.Purple
    is AirDropInfo -> IOS.Cyan
    is AdbInfo -> IOS.Mint
    is FocusInfo -> e.highlightColor?.let { Color(it) } ?: e.progressColor?.let { Color(it) } ?: accentOf(e.leftPic ?: e.smallPic, IOS.Orange)
    is NoteEvent -> accentOf(e.icon, IOS.Blue)
    is ChargingEvent -> IOS.CallGreen
    is LowBatteryEvent -> IOS.BatteryRed
    is RingerEvent -> if (e.mode == RingerMode.SILENT) IOS.Red else IOS.Orange
    is DndEvent -> IOS.DndPurple
    is HeadphonesEvent -> IOS.Cyan
    is WifiEvent -> IOS.WifiBlue
    is BluetoothEvent -> IOS.BtBlue
    is LockEvent -> if (e.unlocked) IOS.Green else Color.White
    is FaceIdEvent -> if (e.status == FaceIdStatus.FAILED) IOS.Red else IOS.FaceGreen
}
