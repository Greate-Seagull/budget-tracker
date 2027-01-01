package com.lichsu.budget_tracker

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.reminders.DailyExpenseReminder
import com.lichsu.budget_tracker.data.settings.SettingsStore
import com.lichsu.budget_tracker.data.settings.createSettingsDataStore
import java.io.File
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
class DailyExpenseReminderTest {
    @Test fun postsOnceAndOpensTheNewTransactionForm() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val notifications = requireNotNull(context.getSystemService(NotificationManager::class.java))
        val file = File(context.cacheDir, "test-reminder-${UUID.randomUUID()}.preferences_pb")
        val storeJob = Job()
        val store = SettingsStore(createSettingsDataStore(CoroutineScope(Dispatchers.IO + storeJob)) { file })
        val reminder = DailyExpenseReminder(context, store)

        fun postedNotification() = notifications.activeNotifications
            .firstOrNull { it.id == DailyExpenseReminder.NOTIFICATION_ID }?.notification

        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val trigger = ZonedDateTime.now().truncatedTo(ChronoUnit.MINUTES)
                runBlocking {
                    reminder.setTime(trigger.toLocalTime())
                    assertTrue(reminder.setEnabled(true))
                    reminder.onAlarm(trigger.toInstant())
                    assertEquals(trigger.toLocalDate(), reminder.settings.first().lastNotifiedDate)
                }
                runBlocking { waitFor { postedNotification() != null } }
                val notification = checkNotNull(postedNotification())
                assertEquals(
                    context.getString(R.string.daily_reminder_title),
                    notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString(),
                )
                notification.contentIntent.send()
                val formTitle = context.getString(R.string.form_title_new)
                runBlocking { waitFor { instrumentation.uiAutomation.rootInActiveWindow?.containsText(formTitle) == true } }

                notifications.cancel(DailyExpenseReminder.NOTIFICATION_ID)
                runBlocking { waitFor { postedNotification() == null } }
                runBlocking { reminder.onAlarm(trigger.toInstant()) }
                assertNull(postedNotification())
            }
        } finally {
            runBlocking {
                try {
                    reminder.setEnabled(false)
                } finally {
                    storeJob.cancelAndJoin()
                }
            }
            file.delete()
        }
    }

    private suspend fun waitFor(condition: () -> Boolean) {
        withTimeout(15_000) {
            while (!condition()) delay(150)
        }
    }

    private fun AccessibilityNodeInfo.containsText(value: String): Boolean =
        text?.toString() == value || (0 until childCount).any { getChild(it)?.containsText(value) == true }
}
