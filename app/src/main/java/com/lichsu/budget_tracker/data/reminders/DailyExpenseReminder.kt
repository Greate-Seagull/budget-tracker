package com.lichsu.budget_tracker.data.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.lichsu.budget_tracker.MainActivity
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.settings.SettingsStore
import com.lichsu.budget_tracker.domain.DailyReminderSettings
import com.lichsu.budget_tracker.domain.isDue
import com.lichsu.budget_tracker.domain.nextReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DailyExpenseReminder @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: SettingsStore,
) {
    private val alarms = requireNotNull(context.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(context.getSystemService(NotificationManager::class.java))
    private val lock = Mutex()
    val settings = store.dailyReminder

    suspend fun setEnabled(enabled: Boolean): Boolean = lock.withLock {
        val updated = settings.first().copy(enabled = enabled && canNotify())
        store.saveDailyReminder(updated)
        applySchedule(updated)
        updated.enabled
    }

    suspend fun setTime(time: LocalTime) = lock.withLock {
        val updated = settings.first().let { it.copy(time = time, enabled = it.enabled && canNotify()) }
        store.saveDailyReminder(updated)
        applySchedule(updated)
    }

    suspend fun restoreSchedule(replaceExisting: Boolean = false) = lock.withLock {
        val current = settingsWithPermission()
        if (!current.enabled || replaceExisting || pendingAlarm(canScheduleExact()) == null) {
            applySchedule(current)
        }
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    internal suspend fun onAlarm(triggerAt: Instant) = lock.withLock {
        var current = settingsWithPermission()
        val now = ZonedDateTime.now()
        if (current.isDue(now, triggerAt)) {
            current = current.copy(lastNotifiedDate = now.toLocalDate())
            store.saveDailyReminder(current)
            showNotification()
        }
        applySchedule(current)
    }

    private suspend fun settingsWithPermission(): DailyReminderSettings {
        val current = settings.first()
        if (!current.enabled || canNotify()) return current
        return current.copy(enabled = false).also { store.saveDailyReminder(it) }
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun applySchedule(settings: DailyReminderSettings) {
        if (!settings.enabled) {
            cancelAlarm(exact = true)
            cancelAlarm(exact = false)
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        // Tính lại theo giờ địa phương mỗi ngày, kể cả khi ngày dài hoặc ngắn hơn 24 giờ.
        val trigger = settings.nextReminder(ZonedDateTime.now()).toEpochMilli()
        if (canScheduleExact()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, alarmAt(trigger, exact = true))
                cancelAlarm(exact = false)
                return
            } catch (_: SecurityException) {
                // Quyền có thể bị thu hồi giữa lúc kiểm tra và lúc đặt lịch.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, alarmAt(trigger, exact = false))
        cancelAlarm(exact = true)
    }

    private fun reminderIntent() =
        Intent(context, DailyExpenseReminderReceiver::class.java).setAction(ACTION_NOTIFY)

    private fun alarmRequest(exact: Boolean) = if (exact) EXACT_ALARM_REQUEST else ALARM_REQUEST

    private fun alarmAt(trigger: Long, exact: Boolean): PendingIntent = requireNotNull(
        PendingIntent.getBroadcast(
            context, alarmRequest(exact), reminderIntent().putExtra(EXTRA_TRIGGER_AT, trigger), UPDATE_IMMUTABLE,
        ),
    )

    private fun pendingAlarm(exact: Boolean): PendingIntent? = PendingIntent.getBroadcast(
        context, alarmRequest(exact), reminderIntent(), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun cancelAlarm(exact: Boolean) {
        pendingAlarm(exact)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    @SuppressLint("MissingPermission") // canNotify kiểm tra cả quyền API 33+ và cài đặt thông báo của Android.
    private fun showNotification() {
        if (!canNotify()) return
        notifications.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.daily_reminder_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.daily_reminder_description) },
        )
        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_FORM)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reminder_notification)
            .setContentTitle(context.getString(R.string.daily_reminder_title))
            .setContentText(context.getString(R.string.daily_reminder_notification))
            .setContentIntent(PendingIntent.getActivity(context, OPEN_REQUEST, open, UPDATE_IMMUTABLE))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        notifications.notify(NOTIFICATION_ID, notification)
    }

    internal companion object {
        const val ACTION_NOTIFY = "com.lichsu.budget_tracker.action.DAILY_EXPENSE_REMINDER"
        const val ACTION_OPEN_FORM = "com.lichsu.budget_tracker.action.OPEN_EXPENSE_FORM"
        const val EXTRA_TRIGGER_AT = "trigger_at"
        const val CHANNEL_ID = "daily_expense_reminder"
        const val NOTIFICATION_ID = 12
        private const val ALARM_REQUEST = 120
        private const val OPEN_REQUEST = 121
        private const val EXACT_ALARM_REQUEST = 122
        private const val UPDATE_IMMUTABLE = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}
