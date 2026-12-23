package com.brainguard.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.MainActivity
import com.brainguard.app.R

class GuardForegroundService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val message = intent?.getStringExtra(EXTRA_STATUS_TEXT) ?: "Tracking & focus rules active offline"
        startForeground(NOTIF_ID, buildNotification(message))
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, BrainGuardApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.brain_pill_icon)
            .setContentTitle("BrainGuard Active")
            .setContentText(text)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val NOTIF_ID = 1001
        const val EXTRA_STATUS_TEXT = "extra_status_text"

        fun start(context: Context, statusText: String? = null) {
            runCatching {
                val intent = Intent(context, GuardForegroundService::class.java).apply {
                    if (statusText != null) putExtra(EXTRA_STATUS_TEXT, statusText)
                }
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, GuardForegroundService::class.java))
            }
        }
    }
}
