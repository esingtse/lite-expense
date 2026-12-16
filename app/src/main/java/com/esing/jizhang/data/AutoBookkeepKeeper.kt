package com.esing.jizhang.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * 定期确认通知监听仍然连着。ColorOS 等 ROM 会在应用更新、长时间后台后解绑监听，
 * 仅靠打开 App 触发重绑不够；这里周期性重绑并补扫通知栏里残留的支付通知。
 */
class AutoBookkeepKeeperWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!AutoBookkeepPrefs.isEnabled(context)) return Result.success()
        if (!AutoBookkeepService.hasNotificationAccess(context)) return Result.success()

        AutoBookkeepKeepAliveService.start(context)
        if (!AutoBookkeepService.isConnected()) {
            AutoBookkeepService.requestRebind(context)
            // 重绑是异步的，等系统把服务连上后再补扫
            for (i in 0 until 20) {
                delay(500L)
                if (AutoBookkeepService.isConnected()) break
            }
        }
        AutoBookkeepService.scanActiveNotifications()
        return Result.success()
    }
}

object AutoBookkeepKeeper {
    private const val PERIODIC_WORK = "jizhang-auto-bookkeep-keeper"
    private const val KICK_WORK = "jizhang-auto-bookkeep-kick"

    /** 每小时巡检一次；系统可能延后执行，但能在监听被解绑后尽快自愈。 */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutoBookkeepKeeperWorker>(1, TimeUnit.HOURS)
            .setInitialDelay(10, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    /** 应用更新、开机等时机立即安排一次重绑，延迟几分钟等系统状态稳定。 */
    fun kick(context: Context, delaySeconds: Long = 120L) {
        val request = OneTimeWorkRequestBuilder<AutoBookkeepKeeperWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            KICK_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
        WorkManager.getInstance(context).cancelUniqueWork(KICK_WORK)
    }
}

/**
 * 应用更新或开机后系统不会自动重绑通知监听，这里补上。
 * 开机广播系统本身会绑定监听，但部分 ROM 会延迟或跳过，多一次主动请求更稳。
 */
class AutoBookkeepRebindReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            intent.action != Intent.ACTION_BOOT_COMPLETED
        ) {
            return
        }
        if (!AutoBookkeepPrefs.isEnabled(context)) return
        AutoBookkeepKeepAliveService.start(context)
        AutoBookkeepService.requestRebind(context)
        AutoBookkeepKeeper.schedule(context)
        AutoBookkeepKeeper.kick(context)
    }
}
