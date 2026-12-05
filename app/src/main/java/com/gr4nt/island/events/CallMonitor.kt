package com.gr4nt.island.events

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import com.gr4nt.island.core.CallInfo
import com.gr4nt.island.core.Island
import com.gr4nt.island.core.Prefs
import com.gr4nt.island.root.RootShell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Incoming: RINGING -> OFFHOOK means answered, timer starts then.
 * Outgoing: IDLE -> OFFHOOK means dialling. The timer does NOT start here; [onDialling] tells the
 * service to look for the moment the other side answers (root probe and/or the dialer's timer).
 */
@Suppress("DEPRECATION")
class CallMonitor(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val onDialling: (Boolean) -> Unit,
) {
    private val tm = ctx.getSystemService(TelephonyManager::class.java)
    private var lastState = TelephonyManager.CALL_STATE_IDLE
    private var outgoingNumber: String? = null
    private var started = false

    private val listener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, phoneNumber: String?) = handle(state, phoneNumber)
    }

    private val outgoingReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            outgoingNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
            Island.state.value.call?.takeIf { it.dialling && it.number == null }?.let { call ->
                val number = outgoingNumber ?: return
                Island.updateCall { it.copy(number = number) }
                lookupName(number, call)
            }
        }
    }

    fun start() {
        if (started || !granted(Manifest.permission.READ_PHONE_STATE)) return
        started = true
        tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        @SuppressLint("UnspecifiedRegisterReceiverFlag")
        val ok = runCatching {
            ctx.registerReceiver(outgoingReceiver, IntentFilter(Intent.ACTION_NEW_OUTGOING_CALL), Context.RECEIVER_EXPORTED)
        }
        if (ok.isFailure) outgoingNumber = null
    }

    fun stop() {
        if (!started) return
        started = false
        tm.listen(listener, PhoneStateListener.LISTEN_NONE)
        runCatching { ctx.unregisterReceiver(outgoingReceiver) }
        onDialling(false)
        Island.setCall(null)
    }

    private fun handle(state: Int, phoneNumber: String?) {
        if (!Prefs.config.value.calls) { lastState = state; return }
        val number = phoneNumber?.takeIf { it.isNotBlank() }
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                val call = CallInfo(incoming = true, ringing = true, number = number, name = null, answeredAt = null)
                Island.setCall(call)
                number?.let { lookupName(it, call) }
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (lastState == TelephonyManager.CALL_STATE_RINGING) {
                    Island.updateCall { it.copy(ringing = false, answeredAt = System.currentTimeMillis()) }
                } else if (lastState == TelephonyManager.CALL_STATE_IDLE) {
                    val num = number ?: outgoingNumber
                    val call = CallInfo(incoming = false, ringing = false, number = num, name = null, answeredAt = null)
                    Island.setCall(call)
                    num?.let { lookupName(it, call) }
                    onDialling(true)
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                onDialling(false)
                outgoingNumber = null
                Island.setCall(null)
            }
        }
        lastState = state
    }

    /** Called by the service when the outgoing call was answered. */
    fun markAnswered(at: Long) {
        Island.updateCall { if (it.dialling) it.copy(answeredAt = at) else it }
        onDialling(false)
    }

    @SuppressLint("MissingPermission")
    /**
     * Answer / hang up. TelecomManager needs ANSWER_PHONE_CALLS, which is easy to lose (an app
     * update that drops the permission revokes it). Without it the buttons used to do nothing, so:
     *  1. TelecomManager, if the permission is there;
     *  2. with root, grant the permission and try again, or press the headset/end-call key;
     *  3. otherwise open the phone app's call screen so the call can be handled there.
     */
    fun answer() = callKey(answer = true)

    fun hangUp() = callKey(answer = false)

    @SuppressLint("MissingPermission")
    private fun telecom(answer: Boolean): Boolean {
        if (!granted(Manifest.permission.ANSWER_PHONE_CALLS)) return false
        return runCatching {
            val t = ctx.getSystemService(TelecomManager::class.java)
            if (answer) { t.acceptRingingCall(); true } else t.endCall()
        }.getOrDefault(false)
    }

    private fun callKey(answer: Boolean) {
        if (telecom(answer)) return
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                if (RootShell.available == false) return@withContext false
                RootShell.run("pm grant ${ctx.packageName} ${Manifest.permission.ANSWER_PHONE_CALLS}")
                if (telecom(answer)) return@withContext true
                // KEYCODE_HEADSETHOOK answers a ringing call; KEYCODE_ENDCALL ends the active one.
                RootShell.run("input keyevent ${if (answer) 79 else 6}") != null
            }
            if (!done) com.gr4nt.island.service.CallScreen.open(ctx)
        }
    }

    private fun lookupName(number: String, call: CallInfo) {
        if (!granted(Manifest.permission.READ_CONTACTS)) return
        scope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                    ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()
            } ?: return@launch
            Island.updateCall { if (it.incoming == call.incoming && (it.number == number)) it.copy(name = name) else it }
        }
    }

    private fun granted(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
}
