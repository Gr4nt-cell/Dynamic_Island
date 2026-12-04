package com.gr4nt.island.root

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android only reports OFFHOOK for outgoing calls, both while dialling and once answered.
 * The precise call state (DIALING=3, ALERTING=4, ACTIVE=1) is in `dumpsys telephony.registry`,
 * which needs root. This polls it only while an outgoing call is dialling.
 */
class OutgoingCallProbe(private val scope: CoroutineScope, private val onAnswered: (Long) -> Unit) {
    private var job: Job? = null
    private val regex = Regex("(?i)foreground\\s*call\\s*state\\s*[:=]\\s*(\\d+)")

    fun start() {
        if (RootShell.available != true) return
        stop()
        job = scope.launch {
            val started = System.currentTimeMillis()
            while (isActive) {
                val out = withContext(Dispatchers.IO) {
                    RootShell.run("dumpsys telephony.registry | grep -iE 'foreground ?call ?state'", 3_000)
                }
                if (out == null) return@launch // root gone
                if (regex.findAll(out).any { it.groupValues[1] == "1" }) {
                    onAnswered(System.currentTimeMillis())
                    return@launch
                }
                // Fast while the call is likely to be picked up, slower if it rings for a long time.
                delay(if (System.currentTimeMillis() - started < 120_000) 1_000 else 5_000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
