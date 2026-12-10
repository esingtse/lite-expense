package com.esing.jizhang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import com.esing.jizhang.data.AutoBookkeepKeeper
import com.esing.jizhang.data.AutoBookkeepKeepAliveService
import com.esing.jizhang.data.AutoBookkeepPrefs
import com.esing.jizhang.data.AutoBookkeepService
import com.esing.jizhang.data.LedgerViewModel
import com.esing.jizhang.data.RecurringScheduler
import com.esing.jizhang.data.SyncPreferences
import com.esing.jizhang.data.SyncScheduler
import com.esing.jizhang.ui.JizhangApp

class MainActivity : ComponentActivity() {

    private val viewModel: LedgerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        RecurringScheduler.schedule(this)
        if (SyncPreferences(this).load().enabled) {
            SyncScheduler.schedule(this)
        }
        if (AutoBookkeepPrefs.isEnabled(this)) {
            AutoBookkeepKeeper.schedule(this)
            AutoBookkeepKeepAliveService.start(this)
        }
        setContent {
            JizhangApp(viewModel)
        }
    }

    override fun onStart() {
        super.onStart()
        // 前台每 3 秒无感同步，进后台自动暂停
        viewModel.startForegroundSync()
    }

    override fun onStop() {
        viewModel.stopForegroundSync()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        if (AutoBookkeepPrefs.isEnabled(this)) {
            AutoBookkeepKeeper.schedule(this)
            AutoBookkeepKeepAliveService.start(this)
            rebindAutoBookkeep()
            scanActiveNotifications()
        }
    }

    /** ROM 可能在后台解绑通知监听，回到 App 时主动请求重新绑定，避免漏记。 */
    private fun rebindAutoBookkeep() {
        AutoBookkeepService.requestRebind(this)
    }

    /** 在重绑后的多个时间点补扫通知栏，覆盖系统绑定有延迟的情况。 */
    private fun scanActiveNotifications() {
        if (!AutoBookkeepService.hasNotificationAccess(this)) return
        listOf(1_000L, 3_500L, 8_000L, 15_000L, 30_000L).forEach { delay ->
            window.decorView.postDelayed(
                { AutoBookkeepService.scanActiveNotifications() },
                delay
            )
        }
        listOf(500L, 2_000L, 6_000L, 15_000L, 30_000L).forEach { delay ->
            window.decorView.postDelayed(
                { AutoBookkeepService.requestRebind(this) },
                delay
            )
        }
    }
}
