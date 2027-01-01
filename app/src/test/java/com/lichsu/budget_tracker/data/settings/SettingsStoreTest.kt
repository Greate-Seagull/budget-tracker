package com.lichsu.budget_tracker.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.lichsu.budget_tracker.domain.DailyReminderSettings
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** F10 trên DataStore thật, ghi ra tệp tạm. */
class SettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @Test fun firstLaunchFollowsTheSystem() = runBlocking {
        openStore { assertEquals(ThemeMode.SYSTEM, it.themeMode.first()) }
    }

    @Test fun reminderIsOffByDefaultAndSurvivesReopening() = runBlocking {
        val saved = DailyReminderSettings(true, LocalTime.of(19, 35), LocalDate.of(2026, 11, 13))
        openStore {
            assertEquals(DailyReminderSettings(), it.dailyReminder.first())
            it.setThemeMode(ThemeMode.DARK)
            it.saveDailyReminder(saved)
        }
        openStore {
            assertEquals(saved, it.dailyReminder.first())
            assertEquals(ThemeMode.DARK, it.themeMode.first())
        }
    }

    @Test fun choiceSurvivesReopeningTheApp() = runBlocking {
        openStore { it.setThemeMode(ThemeMode.DARK) }
        openStore { assertEquals(ThemeMode.DARK, it.themeMode.first()) }
    }

    @Test fun lastChoiceWins() = runBlocking {
        openStore {
            it.setThemeMode(ThemeMode.DARK)
            it.setThemeMode(ThemeMode.LIGHT)
            assertEquals(ThemeMode.LIGHT, it.themeMode.first())
        }
    }

    @Test fun unknownStoredValueFallsBackToSystem() = runBlocking {
        val job = Job()
        createSettingsDataStore(CoroutineScope(Dispatchers.IO + job)) { file }
            .edit { it[stringPreferencesKey("theme_mode")] = "BLUE" }
        job.cancelAndJoin()

        openStore { assertEquals(ThemeMode.SYSTEM, it.themeMode.first()) }
    }

    @Test fun corruptedFileFallsBackToSystemAndCanBeWrittenAgain() = runBlocking {
        file.writeText("đây không phải tệp cài đặt")
        openStore {
            assertEquals(ThemeMode.SYSTEM, it.themeMode.first())
            it.setThemeMode(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, it.themeMode.first())
        }
    }

    /** Mỗi lần gọi như một lần mở app: DataStore chỉ cho một thể hiện mở một tệp, nên đóng hẳn rồi mới mở lại. */
    private suspend fun openStore(block: suspend (SettingsStore) -> Unit) {
        val job = Job()
        try {
            block(SettingsStore(createSettingsDataStore(CoroutineScope(Dispatchers.IO + job)) { file }))
        } finally {
            job.cancelAndJoin()
        }
    }
}
