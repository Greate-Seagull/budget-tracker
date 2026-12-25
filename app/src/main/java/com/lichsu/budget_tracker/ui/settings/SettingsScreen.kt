package com.lichsu.budget_tracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.CsvExportResult
import com.lichsu.budget_tracker.data.backup.ExportRange
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

/** Một dòng trong Cài đặt. */
private data class SettingsEntry(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val detail: Int,
    val onClick: () -> Unit,
)

/**
 * Màn 6 (SPEC §4): danh sách lối vào các chức năng quản lý và dữ liệu.
 * [onMessage] hiện Snackbar của AppNavHost: Snackbar đó nằm trên thanh tab nổi, không bị che.
 */
@Composable
fun SettingsScreen(
    onOpenCategories: () -> Unit,
    onOpenRecurring: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val scope = rememberCoroutineScope()
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    // Khoảng đã chọn, chờ hộp chọn tệp trả về. Dùng rememberSaveable vì khi hộp chọn tệp (một Activity khác)
    // đang mở, hệ thống có thể hủy Activity của app; lúc quay lại vẫn phải biết người dùng chọn tháng nào.
    var pendingExport by rememberSaveable { mutableStateOf<ExportRange?>(null) }

    // Storage Access Framework: hệ thống hiện hộp chọn nơi lưu, app nhận lại một Uri có quyền ghi,
    // không cần xin quyền WRITE_EXTERNAL_STORAGE.
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val range = pendingExport
        pendingExport = null
        // uri == null: người dùng bấm quay lại trong hộp chọn tệp → không làm gì, không báo lỗi (SPEC §7).
        if (uri == null || range == null) return@rememberLauncherForActivityResult
        scope.launch {
            val message = when (val result = viewModel.exportCsv(uri, range)) {
                is CsvExportResult.Success -> resources.getString(R.string.tv1_export_done, result.count)
                CsvExportResult.Failed -> resources.getString(R.string.tv1_export_failed)
            }
            onMessage(message)
        }
    }

    fun startExport(range: ExportRange) {
        showExportDialog = false
        scope.launch {
            if (viewModel.countForExport(range) > 0) {
                pendingExport = range
                createCsv.launch(range.fileName)
            } else {
                val month = range.month
                onMessage(
                    if (month == null) resources.getString(R.string.tv1_export_empty_all)
                    else resources.getString(R.string.tv1_export_empty_month, month.monthValue, month.year),
                )
            }
        }
    }

    if (showExportDialog) {
        // remember trong nhánh if: mỗi lần mở hộp thoại lấy lại tháng hiện tại.
        ExportCsvDialog(
            currentMonth = remember { YearMonth.now() },
            onConfirm = ::startExport,
            onDismiss = { showExportDialog = false },
        )
    }

    // F08. Hai launcher chỉ chuyển Uri cho ViewModel; uri == null (người dùng hủy) thì không làm gì.
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        uri?.let(viewModel::backup)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::openBackup)
    }
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    pendingRestore?.let { file ->
        RestoreBackupDialog(file = file, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
    }

    val showMessage by rememberUpdatedState(onMessage)
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { showMessage(resources.getString(it.text, *it.args)) }
    }

    // F10. Hộp thoại đang mở vẫn còn sau khi xoay màn hình.
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    if (showThemeDialog) {
        ThemeModeDialog(
            current = themeMode,
            onSelect = {
                showThemeDialog = false
                viewModel.setThemeMode(it)
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    // Nạp dữ liệu mẫu và xóa toàn bộ dữ liệu: đều thay hết dữ liệu hiện tại nên phải hỏi trước.
    var showSampleDialog by rememberSaveable { mutableStateOf(false) }
    if (showSampleDialog) {
        LoadSampleDialog(
            onConfirm = {
                showSampleDialog = false
                viewModel.loadSampleData()
            },
            onDismiss = { showSampleDialog = false },
        )
    }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    if (showClearDialog) {
        ClearDataDialog(
            onConfirm = {
                showClearDialog = false
                viewModel.clearAllData()
            },
            onDismiss = { showClearDialog = false },
        )
    }

    val groups = listOf(
        R.string.tv1_settings_group_manage to listOf(
            SettingsEntry(Icons.Default.Category, R.string.tv1_categories, R.string.tv1_settings_categories_detail, onOpenCategories),
            SettingsEntry(Icons.Default.Repeat, R.string.tv1_settings_recurring, R.string.tv1_settings_recurring_detail, onOpenRecurring),
        ),
        R.string.tv1_settings_group_data to listOf(
            SettingsEntry(Icons.Default.TableChart, R.string.tv1_settings_export_csv, R.string.tv1_settings_export_csv_detail) {
                showExportDialog = true
            },
            SettingsEntry(Icons.Default.Backup, R.string.tv1_settings_backup, R.string.tv1_settings_backup_detail) {
                createBackup.launch("budget-backup-${LocalDate.now()}.json")
            },
            SettingsEntry(Icons.Default.Restore, R.string.tv1_settings_restore, R.string.tv1_settings_restore_detail) {
                openBackup.launch(BACKUP_MIMES)
            },
            SettingsEntry(Icons.Default.AutoAwesome, R.string.tv1_settings_sample_data, R.string.tv1_settings_sample_data_detail) {
                showSampleDialog = true
            },
            SettingsEntry(Icons.Default.DeleteForever, R.string.tv1_settings_clear_data, R.string.tv1_settings_clear_data_detail) {
                showClearDialog = true
            },
        ),
        R.string.tv1_settings_group_display to listOf(
            SettingsEntry(Icons.Default.Palette, R.string.tv1_settings_theme, themeMode?.labelRes ?: R.string.tv1_settings_theme_detail) {
                showThemeDialog = true
            },
        ),
    )

    // Thanh tab nổi (PR #6) vẽ đè lên đáy nội dung: chừa thêm chỗ để cuộn được dòng cuối lên trên thanh.
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp + FLOATING_BAR_CLEARANCE + bottomInset),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        groups.forEach { (header, entries) ->
            item(key = header) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(header), style = MaterialTheme.typography.titleMedium)
                    SettingsGroup(entries)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(entries: List<SettingsEntry>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.12f))
            SettingsRow(entry)
        }
    }
}

@Composable
private fun SettingsRow(entry: SettingsEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = entry.onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(entry.icon, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(entry.title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(entry.detail), style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

private const val JSON_MIME = "application/json"

// Nhiều trình quản lý tệp không biết đuôi .json, báo nó là văn bản hoặc octet-stream; chỉ lọc JSON thì tệp bị mờ.
private val BACKUP_MIMES = arrayOf(JSON_MIME, "text/plain", "application/octet-stream")

// Chiều cao thanh tab nổi (68.dp) + lề trên dưới 2 × 6.dp, xem ui/navigation/FloatingBottomBar.kt.
private val FLOATING_BAR_CLEARANCE = 80.dp
