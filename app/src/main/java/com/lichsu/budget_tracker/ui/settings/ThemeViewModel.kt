package com.lichsu.budget_tracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lichsu.budget_tracker.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * Giao diện cho cả app, MainActivity dùng. null = chưa đọc xong tệp cài đặt.
 * Để trong ViewModel nên xoay màn hình có ngay giá trị cũ, không phải đọc lại tệp và không bị nháy.
 */
@HiltViewModel
class ThemeViewModel @Inject constructor(store: SettingsStore) : ViewModel() {
    val themeMode = store.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
