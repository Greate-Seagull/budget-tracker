package com.lichsu.budget_tracker.ui.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.BackupFile
import com.lichsu.budget_tracker.data.backup.BackupReadResult
import com.lichsu.budget_tracker.data.backup.BackupRepository
import com.lichsu.budget_tracker.data.backup.CsvExportRepository
import com.lichsu.budget_tracker.data.backup.CsvExportResult
import com.lichsu.budget_tracker.data.backup.ExportRange
import com.lichsu.budget_tracker.data.settings.SettingsStore
import com.lichsu.budget_tracker.data.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Một câu báo cho Snackbar. ViewModel không giữ Context nên chỉ gửi mã chuỗi, màn hình tự đổi ra chữ. */
class SettingsMessage(@param:StringRes val text: Int, vararg val args: Any)

/** Màn Cài đặt: xuất CSV (F07), sao lưu và khôi phục (F08), giao diện (F10). */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val csvExport: CsvExportRepository,
    private val backups: BackupRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    // Channel chứ không phải StateFlow: mỗi câu báo chỉ hiện một lần, xoay màn hình không hiện lại.
    private val _messages = Channel<SettingsMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    // Tệp đã kiểm xong, chờ người dùng đồng ý (null = không hiện hộp thoại). Giữ ở ViewModel để xoay màn hình
    // không mất; không dùng rememberSaveable vì tệp có thể lớn hơn mức 1 MB mà Bundle chứa được.
    private val _pendingRestore = MutableStateFlow<BackupFile?>(null)
    val pendingRestore = _pendingRestore.asStateFlow()

    // null = chưa đọc xong tệp cài đặt.
    val themeMode = settings.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Đếm trước khi mở hộp chọn tệp: không có gì để xuất thì báo luôn, khỏi tạo một tệp rỗng. */
    suspend fun countForExport(range: ExportRange): Int = csvExport.count(range)

    suspend fun exportCsv(uri: Uri, range: ExportRange): CsvExportResult = csvExport.export(uri, range)

    // Ba hàm dưới chạy trong viewModelScope: xoay màn hình giữa chừng không hủy việc đang ghi.

    fun backup(uri: Uri) {
        viewModelScope.launch {
            val file = backups.backup(uri)
            _messages.send(
                if (file == null) SettingsMessage(R.string.tv1_export_failed)
                else SettingsMessage(R.string.tv1_backup_done, file.transactions.size, file.categories.size, file.budgets.size),
            )
        }
    }

    /** Đọc và kiểm tệp người dùng chọn. Tệp đúng thì mở hộp thoại xác nhận, chưa thay dữ liệu nào. */
    fun openBackup(uri: Uri) {
        viewModelScope.launch {
            when (val result = backups.read(uri)) {
                is BackupReadResult.Valid -> _pendingRestore.value = result.file
                BackupReadResult.Invalid -> _messages.send(SettingsMessage(R.string.tv1_restore_invalid))
                BackupReadResult.Unreadable -> _messages.send(SettingsMessage(R.string.tv1_restore_unreadable))
            }
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore() {
        // Lấy ra rồi đặt null ngay: bấm nút hai lần liền cũng chỉ khôi phục một lần.
        val file = _pendingRestore.value ?: return
        _pendingRestore.value = null
        viewModelScope.launch {
            val restored = backups.restore(file)
            _messages.send(
                if (restored) SettingsMessage(R.string.tv1_restore_done, file.transactions.size)
                else SettingsMessage(R.string.tv1_restore_failed),
            )
        }
    }

    /** Chỉ ghi vào tệp cài đặt: MainActivity đang theo dõi tệp đó nên tự đổi màu cả app. */
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            try {
                settings.setThemeMode(mode)
            } catch (_: IOException) {
                _messages.send(SettingsMessage(R.string.tv1_theme_save_failed))
            }
        }
    }
}
