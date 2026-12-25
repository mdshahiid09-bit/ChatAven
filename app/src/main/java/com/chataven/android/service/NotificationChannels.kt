package com.chataven.android.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    const val CHANNEL_TASK_COMPLETE = "chataven_task_complete"
    const val CHANNEL_APPROVAL = "chataven_approval_needed"
    const val CHANNEL_CI_BUILD = "chataven_ci_build_status"
    const val CHANNEL_RUNTIME = "chataven_runtime_bridge"

    fun registerAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_TASK_COMPLETE, "Task Complete", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_APPROVAL, "Approval Needed", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_CI_BUILD, "CI Build Status", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_RUNTIME, "Runtime Bridge", NotificationManager.IMPORTANCE_LOW)
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }
}
