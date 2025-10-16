package com.example.rafiq.presentation.contacts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log

class CallStateReceiver : BroadcastReceiver() {
    var onCallAnswered: (() -> Unit)? = null

    override fun onReceive(context: Context, intent: Intent) {
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        Log.d("CallStateReceiver", "Call state changed to: $state")

        if (state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            Log.d("CallStateReceiver", "Call answered detected")
            onCallAnswered?.invoke()
        }
    }
}