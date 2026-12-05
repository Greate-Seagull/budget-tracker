package com.lichsu.budget_tracker.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.lichsu.budget_tracker.data.backup.CsvExportRepository
import com.lichsu.budget_tracker.data.backup.CsvExportResult
import com.lichsu.budget_tracker.data.backup.ExportRange
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject

/** Màn Cài đặt. Hiện chỉ có F07; F08 (sao lưu, khôi phục) và F10 (giao diện) thêm vào đây ở các buổi sau. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val csvExport: CsvExportRepository,
) : ViewModel() {
    /** Đếm trước khi mở hộp chọn tệp: không có gì để xuất thì báo luôn, khỏi tạo một tệp rỗng. */
    suspend fun countForExport(range: ExportRange): Int = csvExport.count(range)

    suspend fun exportCsv(uri: Uri, range: ExportRange): CsvExportResult = csvExport.export(uri, range)
}
