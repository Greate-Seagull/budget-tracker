package com.lichsu.budget_tracker.data.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class DailyExpenseReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminder: DailyExpenseReminder

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    DailyExpenseReminder.ACTION_NOTIFY -> {
                        val trigger = intent.getLongExtra(DailyExpenseReminder.EXTRA_TRIGGER_AT, -1L)
                        if (trigger >= 0) reminder.onAlarm(Instant.ofEpochMilli(trigger))
                    }
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                        reminder.restoreSchedule(replaceExisting = true)
                    }
                }
            } catch (exception: IOException) {
                Timber.e(exception, "Could not read daily reminder settings")
            } catch (exception: SecurityException) {
                Timber.w(exception, "Notification permission changed while handling the daily reminder")
            } finally {
                result.finish()
            }
        }
    }
}
