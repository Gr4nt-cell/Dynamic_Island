package com.gr4nt.island.events

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.Prefs

/**
 * Lock screen states with the original's Face ID card: screen on while locked → scanning
 * (laser + spinning ring); unlock → green "Unlocked"; still locked after a few seconds →
 * the shake animation and the lock icon, like iOS when Face ID doesn't recognise you.
 */
class LockEvents(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val km = ctx.getSystemService(KeyguardManager::class.java)
    private val cfg get() = Prefs.config.value

    private val giveUp = Runnable {
        val t = Island.state.value.transient as? FaceIdEvent ?: return@Runnable
        if (t.status == FaceIdStatus.SCANNING && km.isKeyguardLocked) Island.replace(t.copy(status = FaceIdStatus.FAILED))
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    if (!km.isKeyguardLocked || !km.isDeviceSecure) return
                    if (cfg.faceId) {
                        Island.show(FaceIdEvent(System.nanoTime(), FaceIdStatus.SCANNING))
                        main.removeCallbacks(giveUp)
                        main.postDelayed(giveUp, 3_500)
                    } else if (cfg.lock) {
                        Island.show(LockEvent(System.nanoTime(), unlocked = false))
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    main.removeCallbacks(giveUp)
                    val t = Island.state.value.transient
                    if (t is FaceIdEvent) Island.replace(t.copy(status = FaceIdStatus.UNLOCKED))
                    else if (cfg.lock) Island.show(LockEvent(System.nanoTime(), unlocked = true))
                }
                Intent.ACTION_SCREEN_OFF -> {
                    main.removeCallbacks(giveUp)
                    (Island.state.value.transient as? FaceIdEvent)?.let { Island.dismiss(it.id) }
                }
            }
        }
    }

    fun start() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ctx.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
    }

    fun stop() {
        main.removeCallbacks(giveUp)
        runCatching { ctx.unregisterReceiver(receiver) }
    }
}
