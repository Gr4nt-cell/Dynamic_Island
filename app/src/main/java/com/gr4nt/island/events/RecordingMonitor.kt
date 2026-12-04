package com.gr4nt.island.events

import android.content.Context
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Kind
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.core.RecKind
import com.gr4nt.island.core.RecordingInfo

/**
 * Voice recording: shown while some app holds the microphone for more than 1.5 s, outside calls
 * and assistant sessions (those have their own cards). Screen recording comes from notifications.
 */
class RecordingMonitor(ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private var activeSince = 0L

    private val confirm = Runnable {
        val s = Island.state.value
        if (s.call != null || s.ongoing[Kind.ASSISTANT] != null) return@Runnable
        if (!Prefs.config.value.voiceRecorder) return@Runnable
        val existing = s.ongoing[Kind.RECORDING] as? RecordingInfo
        if (existing?.type == RecKind.SCREEN) return@Runnable
        Island.set(Kind.RECORDING, existing ?: RecordingInfo(RecKind.VOICE, activeSince, null, null))
    }

    private val callback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) = update(configs)
    }

    private fun update(configs: List<AudioRecordingConfiguration>) {
        val active = configs.any { !it.isClientSilenced }
        if (active) {
            if (activeSince == 0L) {
                activeSince = System.currentTimeMillis()
                main.postDelayed(confirm, 1_500)
            }
        } else {
            activeSince = 0L
            main.removeCallbacks(confirm)
            val r = Island.get(Kind.RECORDING) as? RecordingInfo
            if (r?.type == RecKind.VOICE) Island.set(Kind.RECORDING, null)
        }
    }

    fun start() {
        audio.registerAudioRecordingCallback(callback, main)
        update(audio.activeRecordingConfigurations)
    }

    fun stop() {
        audio.unregisterAudioRecordingCallback(callback)
        main.removeCallbacks(confirm)
    }
}
