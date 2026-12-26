package com.lichsu.budget_tracker.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.lichsu.budget_tracker.domain.BudgetStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class BudgetAlertLevel { WARNING, LIMIT }

data class BudgetAlertSettings(val warnAt80: Boolean = true, val warnAt100: Boolean = true) {
    fun enabled(level: BudgetAlertLevel): Boolean = when (level) {
        BudgetAlertLevel.WARNING -> warnAt80
        BudgetAlertLevel.LIMIT -> warnAt100
    }

    fun allows(status: BudgetStatus) = when (status) {
        BudgetStatus.NORMAL -> false
        BudgetStatus.WARNING -> warnAt80
        BudgetStatus.EXCEEDED -> warnAt100
    }
}

private val Context.budgetAlertStore by preferencesDataStore(name = "budget_alerts")
private val warningKey = booleanPreferencesKey("warn_at_80")
private val limitKey = booleanPreferencesKey("warn_at_100")

class BudgetAlertPreferences @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.budgetAlertStore

    val settings = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { BudgetAlertSettings(it[warningKey] ?: true, it[limitKey] ?: true) }

    suspend fun toggle(level: BudgetAlertLevel) {
        val key = when (level) {
            BudgetAlertLevel.WARNING -> warningKey
            BudgetAlertLevel.LIMIT -> limitKey
        }
        store.edit { it[key] = !(it[key] ?: true) }
    }
}
