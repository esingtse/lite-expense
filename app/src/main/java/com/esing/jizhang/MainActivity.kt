package com.esing.jizhang

import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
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
        setContent {
            JizhangApp(viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        rebindAutoBookkeep()
        scanActiveNotifications()
    }

    /** ColorOS 等在后台会解绑通知监听，回到 App 时主动请求重新绑定，避免漏记。 */
    private fun rebindAutoBookkeep() {
        val hasAccess = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        if (!hasAccess) return
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(this, AutoBookkeepService::class.java)
            )
        }
    }

    /** 等监听服务连上后，扫一遍通知栏里还存在的支付通知，补记刚发生的交易。 */
    private fun scanActiveNotifications() {
        if (!AutoBookkeepPrefs.isEnabled(this)) return
        val hasAccess = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        if (!hasAccess) return
        window.decorView.postDelayed(
            { AutoBookkeepService.scanActiveNotifications() },
            1_000L
        )
        window.decorView.postDelayed(
            { AutoBookkeepService.scanActiveNotifications() },
            3_500L
        )
        window.decorView.postDelayed(
            { AutoBookkeepService.scanActiveNotifications() },
            8_000L
        )
        listOf(2_000L, 6_000L, 15_000L, 30_000L).forEach { delay ->
            window.decorView.postDelayed({ rebindAutoBookkeep() }, delay)
        }
    }
}
