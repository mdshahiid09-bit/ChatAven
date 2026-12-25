package com.chataven.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val approvalId = intent.getStringExtra(EXTRA_APPROVAL_ID) ?: return
        // Broadcast internally so active ViewModel resolves approval decision immediately
        context.sendBroadcast(
            Intent(ACTION_APPROVAL_DECISION)
                .setPackage(context.packageName)
                .putExtra(EXTRA_APPROVAL_ID, approvalId)
                .putExtra(EXTRA_APPROVED, action == ACTION_ALLOW)
        )
    }

    companion object {
        const val ACTION_ALLOW = "com.chataven.android.APPROVAL_ALLOW"
        const val ACTION_DENY = "com.chataven.android.APPROVAL_DENY"
        const val ACTION_APPROVAL_DECISION = "com.chataven.android.APPROVAL_DECISION"
        const val EXTRA_APPROVAL_ID = "approval_id"
        const val EXTRA_APPROVED = "approved"
    }
}
