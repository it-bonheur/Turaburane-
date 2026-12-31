package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.notifications.TuraburaneNotifier

/**
 * Handles actions tapped on external Android CallStyle notifications (Accept, Decline, Hang up, Mute)
 * even when the user is inside another app or on the lock screen.
 */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(CallForegroundService.EXTRA_CALL_ID).orEmpty()
        when (intent.action) {
            ACTION_ACCEPT -> {
                CallStateBridge.emitAction(CallActionType.ACCEPT, callId)
                CallForegroundService.stopRingtoneOnly(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(TuraburaneNotifier.EXTRA_OPEN_ROUTE, TuraburaneNotifier.ROUTE_CALL)
                    putExtra(TuraburaneNotifier.EXTRA_CALL_ID, callId)
                    putExtra(EXTRA_AUTO_ACCEPT_CALL, true)
                }
                context.startActivity(openIntent)
            }
            ACTION_DECLINE -> {
                CallStateBridge.emitAction(CallActionType.DECLINE, callId)
                CallForegroundService.stop(context)
            }
            ACTION_HANGUP -> {
                CallStateBridge.emitAction(CallActionType.HANGUP, callId)
                CallForegroundService.stop(context)
            }
            ACTION_TOGGLE_MUTE -> {
                CallStateBridge.emitAction(CallActionType.TOGGLE_MUTE, callId)
            }
        }
    }

    companion object {
        const val ACTION_ACCEPT = "com.aistudio.turaburane.call.ACTION_ACCEPT"
        const val ACTION_DECLINE = "com.aistudio.turaburane.call.ACTION_DECLINE"
        const val ACTION_HANGUP = "com.aistudio.turaburane.call.ACTION_HANGUP"
        const val ACTION_TOGGLE_MUTE = "com.aistudio.turaburane.call.ACTION_TOGGLE_MUTE"
        const val EXTRA_AUTO_ACCEPT_CALL = "extra_auto_accept_call"
    }
}
