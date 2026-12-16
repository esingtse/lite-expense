package com.esing.jizhang.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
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

    private val handler = Handler(Looper.getMainLooper())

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
        ensureListenerBound()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /** 进程被系统杀死后由 START_STICKY 拉起时，监听不会自动重连，这里主动补上并补扫通知栏。 */
    private fun ensureListenerBound() {
        handler.removeCallbacksAndMessages(null)
        if (AutoBookkeepService.isConnected()) {
            dismissRepairNotice(this)
            AutoBookkeepService.scanActiveNotifications()
            return
        }
        longArrayOf(1_000L, 3_000L, 6_000L, 15_000L, 30_000L, 60_000L).forEach { delay ->
            handler.postDelayed({
                if (AutoBookkeepService.isConnected()) {
                    dismissRepairNotice(this)
                    AutoBookkeepService.scanActiveNotifications()
                } else {
                    AutoBookkeepService.requestRebind(this)
                }
            }, delay)
        }
        // 多次重绑仍失败时提示用户手动修复；ColorOS 可能留下 app=null 的僵尸绑定，
        // 应用自身无法清除，只能由用户在系统设置里关闭再开启通知使用权
        handler.postDelayed({
            if (!AutoBookkeepService.isConnected()) showRepairNotice()
        }, 75_000L)
    }

    private fun showRepairNotice() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        createRepairChannel(manager)
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pending = PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, REPAIR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("自动记账监听已断开")
            .setContentText("点此打开通知使用权，把「轻记账」关闭再开启即可恢复")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("点此打开通知使用权，把「轻记账」关闭再开启即可恢复自动记账。")
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { manager.notify(REPAIR_NOTIFICATION_ID, notification) }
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

    private fun createRepairChannel(manager: NotificationManager) {
        val channel = NotificationChannel(
            REPAIR_CHANNEL_ID,
            "自动记账修复提醒",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "通知监听断开且自动重连失败时提醒重新连接"
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "auto_bookkeep_keepalive"
        private const val NOTIFICATION_ID = 2002
        private const val REPAIR_CHANNEL_ID = "auto_bookkeep_repair"
        private const val REPAIR_NOTIFICATION_ID = 2003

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

        /** 监听恢复后移除修复提醒。 */
        fun dismissRepairNotice(context: Context) {
            runCatching {
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(REPAIR_NOTIFICATION_ID)
            }
        }
    }
}
