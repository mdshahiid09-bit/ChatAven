package com.chataven.android.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.chataven.android.MainActivity
import com.chataven.android.R
import com.chataven.android.data.remote.BridgeWebSocketClient
import com.chataven.android.runtime.ProotRuntimeManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ChatAvenForegroundService : Service() {

    @Inject lateinit var runtimeManager: ProotRuntimeManager
    @Inject lateinit var bridgeClient: BridgeWebSocketClient

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runtimeManager.stopLocalBridge()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, ChatAvenForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_RUNTIME)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("ChatAven Runtime Active")
            .setContentText("WebSocket bridge and background tasks running")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        runtimeManager.startLocalBridgeIfAvailable()
        bridgeClient.connect()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.chataven.android.ACTION_STOP_BRIDGE"
        private const val NOTIF_ID = 4101
    }
}
