package com.gr4nt.island.events

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo
import com.gr4nt.island.core.StopwatchInfo
import com.gr4nt.island.core.TimerInfo

/**
 * Same broadcast API as the original island (com.liquidisland.api.*), so your Liquid Clock /
 * recorder apps keep driving the timer, stopwatch and recorder cards.
 *
 * Extras: ACTION or state (ACTIVE / RUNNING / PAUSED / IDLE / ENDED), START_TIME_MS, END_TIME_MS,
 * DURATION_MS, ELAPSED_MS, REMAINING_MS, PACKAGE_NAME, RECORDER_TYPE (VOICE / SCREEN), INTENT.
 */
class ApiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Prefs.init(context)
        val cfg = Prefs.config.value
        val state = (intent.getStringExtra("ACTION") ?: intent.getStringExtra("state") ?: "ACTIVE").uppercase()
        val ended = state in setOf("IDLE", "ENDED", "STOPPED", "STOP", "RESET", "DISMISSED")
        val paused = state == "PAUSED" || state == "PAUSE"
        val pkg = intent.getStringExtra("PACKAGE_NAME") ?: intent.getStringExtra("packageName")
        val open = intent.getParcelableExtra("INTENT", PendingIntent::class.java)
            ?: intent.getParcelableExtra("contentIntent", PendingIntent::class.java)
        val now = System.currentTimeMillis()

        when (intent.action) {
            "$P.UPDATE_TIMER" -> {
                if (ended || !cfg.timer) { Island.set(Kind.TIMER, null); return }
                val total = intent.getLongExtra("DURATION_MS", 0L)
                val end = intent.getLongExtra("END_TIME_MS", 0L)
                val remaining = intent.getLongExtra("REMAINING_MS", if (end > 0) end - now else total)
                Island.set(
                    Kind.TIMER,
                    TimerInfo(if (paused) null else (if (end > 0) end else now + remaining), remaining, total.coerceAtLeast(remaining), pkg, open),
                )
            }
            "$P.UPDATE_STOPWATCH" -> {
                if (ended || !cfg.stopwatch) { Island.set(Kind.STOPWATCH, null); return }
                val start = intent.getLongExtra("START_TIME_MS", 0L)
                val elapsed = intent.getLongExtra("ELAPSED_MS", if (start > 0) now - start else 0L)
                Island.set(Kind.STOPWATCH, StopwatchInfo(if (paused) null else (if (start > 0) start else now - elapsed), elapsed, pkg, open))
            }
            "$P.UPDATE_RECORDER", "$P.UPDATE_VOICE_RECORDER", "$P.UPDATE_SCREEN_RECORDER" -> {
                val type = when {
                    intent.action!!.endsWith("SCREEN_RECORDER") -> RecKind.SCREEN
                    intent.getStringExtra("RECORDER_TYPE")?.uppercase()?.contains("SCREEN") == true -> RecKind.SCREEN
                    else -> RecKind.VOICE
                }
                val enabled = if (type == RecKind.SCREEN) cfg.screenRecorder else cfg.voiceRecorder
                if (ended || !enabled) {
                    if ((Island.get(Kind.RECORDING) as? RecordingInfo)?.type == type) Island.set(Kind.RECORDING, null)
                    return
                }
                val start = intent.getLongExtra("START_TIME_MS", 0L).takeIf { it > 0 }
                    ?: (now - intent.getLongExtra("ELAPSED_MS", intent.getLongExtra("DURATION_MS", 0L)))
                Island.set(Kind.RECORDING, RecordingInfo(type, start, pkg, open))
            }
        }
    }

    companion object { private const val P = "com.liquidisland.api" }
}
