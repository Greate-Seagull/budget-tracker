package com.lichsu.budget_tracker.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.lichsu.budget_tracker.domain.DailyReminderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Cài đặt của người dùng, lưu bằng DataStore Preferences (tệp khóa–giá trị nhỏ, đọc ghi bất đồng bộ).
 * Không để trong Room vì đây không phải dữ liệu thu chi: sao lưu, khôi phục hay xóa dữ liệu không đụng tới.
 *
 * @Singleton là bắt buộc: mở hai DataStore trên cùng một tệp thì thư viện ném IllegalStateException.
 */
@Singleton
class SettingsStore internal constructor(private val dataStore: DataStore<Preferences>) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        createSettingsDataStore(CoroutineScope(Dispatchers.IO + SupervisorJob())) {
            context.preferencesDataStoreFile("settings")
        },
    )

    private val preferences = dataStore.data
        // Không đọc được tệp thì dùng giao diện mặc định; lỗi khác là lỗi lập trình, để nó lộ ra.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val themeMode: Flow<ThemeMode> = preferences
        .map { ThemeMode.fromStored(it[THEME_MODE]) }

    val dailyReminder: Flow<DailyReminderSettings> = preferences.map {
        val defaults = DailyReminderSettings()
        val minutes = it[REMINDER_MINUTE]?.takeIf { minute -> minute in 0 until 24 * 60 }
        val lastDay = it[REMINDER_LAST_DAY]?.takeIf { day ->
            day in LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay()
        }
        DailyReminderSettings(
            enabled = it[REMINDER_ENABLED] ?: defaults.enabled,
            time = minutes?.let { minute -> LocalTime.of(minute / 60, minute % 60) } ?: defaults.time,
            lastNotifiedDate = lastDay?.let(LocalDate::ofEpochDay),
        )
    }

    internal suspend fun saveDailyReminder(settings: DailyReminderSettings) {
        dataStore.edit {
            it[REMINDER_ENABLED] = settings.enabled
            it[REMINDER_MINUTE] = settings.time.hour * 60 + settings.time.minute
            val lastDay = settings.lastNotifiedDate
            if (lastDay == null) it.remove(REMINDER_LAST_DAY)
            else it[REMINDER_LAST_DAY] = lastDay.toEpochDay()
        }
    }

    /** Ném [IOException] khi không ghi được tệp. */
    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val REMINDER_LAST_DAY = longPreferencesKey("daily_reminder_last_day")
    }
}

/** Tệp hỏng thì thay bằng cài đặt trống: mất lựa chọn giao diện còn hơn app không mở được. */
internal fun createSettingsDataStore(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = file,
    )
