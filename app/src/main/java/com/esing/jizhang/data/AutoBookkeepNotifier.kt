package com.esing.jizhang.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.esing.jizhang.MainActivity
import com.esing.jizhang.R
import com.esing.jizhang.util.formatAmount

/**
 * 自动记账成功后的提醒。Android 16+ 同时请求 promoted ongoing，
 * ColorOS 可把它显示在流体云/灵动岛；系统不支持时就是普通横幅通知。
 */
object AutoBookkeepNotifier {
    private const val CHANNEL_ID = "auto_bookkeep"
    private const val NOTIFICATION_ID = 2001

    fun show(context: Context, payment: ParsedPayment, categoryName: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        createChannel(manager)

        val amount = "¥${formatAmount(payment.amount)}"
        val text = "${payment.channel.shortLabel} · $amount · $categoryName"
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("已自动记账")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText("$text\n已记入 ${payment.type.label}"))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOngoing(true)
            .setTimeoutAfter(6_000L)
            .setShowWhen(true)

        if (Build.VERSION.SDK_INT >= 36) {
            builder.setShortCriticalText(amount)
            // 36.1 才加入的公开方法，用反射兼容 36 基础版
            runCatching {
                builder.javaClass
                    .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                    .invoke(builder, true)
            }
        }

        runCatching { manager.notify(NOTIFICATION_ID, builder.build()) }
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "自动记账提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "自动记账成功后的提醒"
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }
}
