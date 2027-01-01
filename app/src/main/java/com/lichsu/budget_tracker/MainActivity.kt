package com.lichsu.budget_tracker

import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lichsu.budget_tracker.data.reminders.DailyExpenseReminder
import com.lichsu.budget_tracker.data.repository.BudgetAlertPreferences
import com.lichsu.budget_tracker.data.repository.BudgetAlertSettings
import com.lichsu.budget_tracker.domain.RecurringProcessor
import com.lichsu.budget_tracker.ui.navigation.AppNavHost
import com.lichsu.budget_tracker.ui.settings.ThemeViewModel
import com.lichsu.budget_tracker.ui.theme.BudgetTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var recurringProcessor: RecurringProcessor
    @Inject lateinit var alerts: BudgetAlertPreferences
    @Inject lateinit var dailyReminder: DailyExpenseReminder
    private val themeViewModel: ThemeViewModel by viewModels()
    private val reminderClicks = Channel<Unit>(Channel.CONFLATED)
    private val openReminderForm = reminderClicks.receiveAsFlow()
    private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) acceptReminderIntent(intent)
        enableEdgeToEdge()
        setContent {
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val budgetAlerts by alerts.settings.collectAsStateWithLifecycle(initialValue = BudgetAlertSettings())
            // null: chưa đọc xong tệp cài đặt (rất nhanh). Chưa vẽ gì để màn hình khỏi nháy từ sáng sang tối.
            themeMode?.let { mode ->
                val darkTheme = mode.isDark(isSystemInDarkTheme())
                // DisposableEffect chạy trước khi khung hình được vẽ; LaunchedEffect chạy sau nên biểu tượng đổi màu trễ một nhịp.
                DisposableEffect(darkTheme) {
                    applySystemBarStyle(darkTheme)
                    contentReady = true
                    onDispose { }
                }
                BudgetTrackerTheme(darkTheme = darkTheme) {
                    AppNavHost(
                        themeMode = mode,
                        budgetAlerts = budgetAlerts,
                        onToggleBudgetAlert = alerts::toggle,
                        openReminderForm = openReminderForm,
                    )
                }
            }
        }
        keepSplashUntilContentReady()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        acceptReminderIntent(intent)
    }

    private fun acceptReminderIntent(intent: Intent) {
        if (intent.action == DailyExpenseReminder.ACTION_OPEN_FORM) reminderClicks.trySend(Unit)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            try {
                dailyReminder.restoreSchedule()
            } catch (exception: IOException) {
                Timber.w(exception, "Could not restore the daily reminder")
            }
        }
    }

    /**
     * Hệ thống gỡ màn chờ ngay khi app vẽ khung hình đầu tiên. Lúc đó có thể chưa biết giao diện nên khung hình còn trống:
     * hoãn việc vẽ (onPreDraw trả false) để màn chờ ở lại tới khi nội dung thật sẵn sàng.
     */
    private fun keepSplashUntilContentReady() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (contentReady) content.viewTreeObserver.removeOnPreDrawListener(this)
                    return contentReady
                }
            },
        )
    }

    /**
     * Đổi màu chữ và biểu tượng trên thanh trạng thái, thanh điều hướng theo giao diện của app.
     * enableEdgeToEdge() không tham số chỉ nhìn hệ thống: máy để sáng, app để tối thì biểu tượng đen nằm trên nền đen.
     */
    private fun applySystemBarStyle(darkTheme: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
    )

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            try {
                recurringProcessor.process()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Recurring transaction generation failed")
            }
        }
    }

    private companion object {
        // Lớp nền mờ dưới thanh điều hướng 3 nút, bằng giá trị mặc định của enableEdgeToEdge().
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
