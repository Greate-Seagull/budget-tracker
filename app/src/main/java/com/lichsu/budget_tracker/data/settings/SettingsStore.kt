package com.lichsu.budget_tracker.data.settings

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.legacyAppearance by preferencesDataStore(name = "appearance")
private val LEGACY_THEME = stringPreferencesKey("theme")
private val THEME_MODE = stringPreferencesKey("theme_mode")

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
        createSettingsDataStore(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            migrations = if (context.preferencesDataStoreFile("appearance").isFile) {
                listOf(legacyThemeMigration(context.legacyAppearance))
            } else emptyList(),
        ) {
            context.preferencesDataStoreFile("settings")
        },
    )

    val themeMode: Flow<ThemeMode> = dataStore.data
        // Không đọc được tệp thì dùng giao diện mặc định; lỗi khác là lỗi lập trình, để nó lộ ra.
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { ThemeMode.fromStored(it[THEME_MODE]) }

    /** Ném [IOException] khi không ghi được tệp. */
    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }
}

internal fun legacyThemeMigration(legacy: DataStore<Preferences>): DataMigration<Preferences> =
    object : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences) = currentData[THEME_MODE] == null

        override suspend fun migrate(currentData: Preferences): Preferences {
            val oldMode = try {
                ThemeMode.fromStored(legacy.data.first()[LEGACY_THEME])
            } catch (_: IOException) {
                ThemeMode.SYSTEM
            }
            return currentData.toMutablePreferences().apply { this[THEME_MODE] = oldMode.name }
        }

        override suspend fun cleanUp() = Unit
    }

/** Tệp hỏng thì thay bằng cài đặt trống: mất lựa chọn giao diện còn hơn app không mở được. */
internal fun createSettingsDataStore(
    scope: CoroutineScope,
    migrations: List<DataMigration<Preferences>> = emptyList(),
    file: () -> File,
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        migrations = migrations,
        scope = scope,
        produceFile = file,
    )
