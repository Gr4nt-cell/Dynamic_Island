package com.gr4nt.island.events

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.gr4nt.island.core.FaceIdEvent
import com.gr4nt.island.core.FaceIdStatus
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.LockEvent
import com.gr4nt.island.core.Prefs

/**
 * Lock screen states with the original's Face ID card: screen on while locked → scanning
 * (laser + spinning ring); face or fingerprint accepted → green "Unlocked"; still locked after a
 * few seconds → the shake animation and the lock icon, like iOS when Face ID doesn't recognise you.
 *
 * With face unlock the phone often stays on the lock screen until you swipe up, so "lock screen
 * still showing" (isKeyguardLocked) doesn't mean the scan failed. What matters is isDeviceLocked:
 * it turns false as soon as the biometric is accepted, even before the swipe.
 */
class LockEvents(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val km = ctx.getSystemService(KeyguardManager::class.java)
    private val cfg get() = Prefs.config.value
    private var scanStartedAt = 0L

    /** Checks 4×/s while scanning: unlocked as soon as the device is, failed only after the timeout. */
    private val poll = object : Runnable {
        override fun run() {
            val t = Island.state.value.transient as? FaceIdEvent ?: return
            if (t.status != FaceIdStatus.SCANNING) return
            when {
                !km.isDeviceLocked || !km.isKeyguardLocked -> Island.replace(t.copy(status = FaceIdStatus.UNLOCKED))
                SystemClock.elapsedRealtime() - scanStartedAt >= SCAN_TIMEOUT_MS -> Island.replace(t.copy(status = FaceIdStatus.FAILED))
                else -> main.postDelayed(this, POLL_MS)
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    if (!km.isKeyguardLocked || !km.isDeviceSecure) return
                    if (cfg.faceId) {
                        Island.show(FaceIdEvent(System.nanoTime(), FaceIdStatus.SCANNING))
                        scanStartedAt = SystemClock.elapsedRealtime()
                        main.removeCallbacks(poll)
                        // Let the scan animation show briefly even if the face is matched instantly.
                        main.postDelayed(poll, FIRST_CHECK_MS)
                    } else if (cfg.lock) {
                        Island.show(LockEvent(System.nanoTime(), unlocked = false))
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    main.removeCallbacks(poll)
                    val t = Island.state.value.transient
                    if (t is FaceIdEvent) {
                        if (t.status != FaceIdStatus.UNLOCKED) Island.replace(t.copy(status = FaceIdStatus.UNLOCKED))
                    } else if (cfg.lock) {
                        Island.show(LockEvent(System.nanoTime(), unlocked = true))
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    main.removeCallbacks(poll)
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
        main.removeCallbacks(poll)
        runCatching { ctx.unregisterReceiver(receiver) }
    }

    private companion object {
        const val FIRST_CHECK_MS = 500L
        const val POLL_MS = 250L
        const val SCAN_TIMEOUT_MS = 4_000L
    }
}
