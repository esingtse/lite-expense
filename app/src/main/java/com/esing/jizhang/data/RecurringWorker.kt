package com.esing.jizhang.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** 后台每天检查一次到期规则，App 打开时还会再补一次，保证定时记账不遗漏 */
class RecurringWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            val storage = LedgerStorage(applicationContext)
            // 原子读改写，避免与前台同步或用户操作互相覆盖
            storage.update { RecurringEngine.materialize(it, LocalDate.now()).state }
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

object RecurringScheduler {
    private const val WORK_NAME = "jizhang-recurring-daily"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<RecurringWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
