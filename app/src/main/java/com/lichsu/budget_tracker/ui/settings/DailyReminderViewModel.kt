package com.lichsu.budget_tracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.reminders.DailyExpenseReminder
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DailyReminderViewModel @Inject constructor(private val reminder: DailyExpenseReminder) : ViewModel() {
    val settings = reminder.settings
    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()
    private val _error = MutableStateFlow<Int?>(null)
    val error = _error.asStateFlow()

    fun canScheduleExact() = reminder.canScheduleExact()

    fun clearError() {
        _error.value = null
    }

    fun permissionDenied() {
        _error.value = R.string.daily_reminder_permission_denied
    }

    fun setEnabled(enabled: Boolean) = save {
        if (!reminder.setEnabled(enabled) && enabled) permissionDenied()
    }

    fun setTime(time: LocalTime) = save { reminder.setTime(time) }

    private fun save(change: suspend () -> Unit) {
        if (_saving.value) return
        _saving.value = true
        clearError()
        viewModelScope.launch {
            try {
                change()
            } catch (_: IOException) {
                _error.value = R.string.daily_reminder_save_failed
            } catch (_: SecurityException) {
                permissionDenied()
            } finally {
                _saving.value = false
            }
        }
    }
}
