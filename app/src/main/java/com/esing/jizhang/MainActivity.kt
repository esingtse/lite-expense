package com.esing.jizhang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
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
    }
}
