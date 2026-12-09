package com.esing.jizhang.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.esing.jizhang.MainActivity
import com.esing.jizhang.R

/**
 * 自动记账常驻前台服务。ColorOS 等 ROM 会把后台进程当缓存进程清理，
 * 连带解绑通知监听；前台服务让进程保持较高优先级，监听不再被回收。
 * 仅在自动记账开启时运行，关闭自动记账即停止。
 */
class AutoBookkeepKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        if (AutoBookkeepPrefs.isEnabled(this)) {
            startForeground(NOTIFICATION_ID, buildNotification())
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!AutoBookkeepPrefs.isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("自动记账运行中")
            .setContentText("保持通知监听，支付后自动记账")
            .setContentIntent(pending)
            .setOngoing(true)
            .setShowWhen(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "自动记账常驻",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "自动记账开启时保持后台监听，关闭自动记账后自动消失"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "auto_bookkeep_keepalive"
        private const val NOTIFICATION_ID = 2002

        /** 自动记账开启时启动常驻服务；未开启则忽略。 */
        fun start(context: Context) {
            if (!AutoBookkeepPrefs.isEnabled(context)) return
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AutoBookkeepKeepAliveService::class.java)
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, AutoBookkeepKeepAliveService::class.java))
            }
        }
    }
}
