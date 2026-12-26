package com.lichsu.budget_tracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.CsvExportResult
import com.lichsu.budget_tracker.data.backup.ExportRange
import com.lichsu.budget_tracker.data.settings.ThemeMode
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaIllustrationRow
import com.lichsu.budget_tracker.ui.components.ShibaPanelShape
import com.lichsu.budget_tracker.ui.components.ShibaSticker
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

/** Một dòng trong Cài đặt. */
private data class SettingsEntry(
    @param:StringRes val title: Int,
    @param:StringRes val detail: Int,
    @param:DrawableRes val artwork: Int,
    val onClick: () -> Unit,
)

/**
 * Màn 6 (SPEC §4): danh sách lối vào các chức năng quản lý và dữ liệu.
 * [onMessage] hiện Snackbar của AppNavHost: Snackbar đó nằm trên thanh tab nổi, không bị che.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onOpenCategories: () -> Unit,
    onOpenRecurring: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    tabActive: Boolean = true,
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val scope = rememberCoroutineScope()
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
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

    if (tabActive && showExportDialog) {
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
    if (tabActive) {
        pendingRestore?.let { file ->
            RestoreBackupDialog(file = file, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
        }
    }

    val showMessage by rememberUpdatedState(onMessage)
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { showMessage(resources.getString(it.text, *it.args)) }
    }

    if (tabActive && showThemeDialog) {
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
    if (tabActive && showSampleDialog) {
        LoadSampleDialog(
            onConfirm = {
                showSampleDialog = false
                viewModel.loadSampleData()
            },
            onDismiss = { showSampleDialog = false },
        )
    }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    if (tabActive && showClearDialog) {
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
            SettingsEntry(
                R.string.tv1_categories, R.string.tv1_settings_categories_detail,
                artwork = R.drawable.shiba_settings_categories, onClick = onOpenCategories,
            ),
            SettingsEntry(
                R.string.tv1_settings_recurring, R.string.tv1_settings_recurring_detail,
                artwork = R.drawable.shiba_settings_recurring, onClick = onOpenRecurring,
            ),
        ),
        R.string.tv1_settings_group_data to listOf(
            SettingsEntry(
                R.string.tv1_settings_export_csv, R.string.tv1_settings_export_csv_detail,
                artwork = R.drawable.shiba_settings_csv,
            ) {
                showExportDialog = true
            },
            SettingsEntry(
                R.string.tv1_settings_backup, R.string.tv1_settings_backup_detail,
                artwork = R.drawable.shiba_settings_backup,
            ) {
                createBackup.launch("budget-backup-${LocalDate.now()}.json")
            },
            SettingsEntry(
                R.string.tv1_settings_restore, R.string.tv1_settings_restore_detail,
                artwork = R.drawable.shiba_settings_restore,
            ) {
                openBackup.launch(BACKUP_MIMES)
            },
            SettingsEntry(
                R.string.tv1_settings_sample_data, R.string.tv1_settings_sample_data_detail,
                artwork = R.drawable.shiba_settings_sample,
            ) {
                showSampleDialog = true
            },
            SettingsEntry(
                R.string.tv1_settings_clear_data, R.string.tv1_settings_clear_data_detail,
                artwork = R.drawable.shiba_settings_clear,
            ) {
                showClearDialog = true
            },
        ),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "theme") {
            Surface(
                onClick = { showThemeDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = ShibaPanelShape,
                color = shibaCategoryColors().idleTab,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                ShibaIllustrationRow(
                    drawable = R.drawable.shiba_tab_settings,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.tv1_settings_theme), style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(themeMode.labelRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = shibaCategoryColors().accent,
                        )
                    }
                }
            }
        }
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
        shape = ShibaPanelShape,
        colors = CardDefaults.cardColors(
            containerColor = shibaCategoryColors().card,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = shibaCategoryColors().outline)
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShibaSticker(
            entry.artwork,
            Modifier.size(48.dp)
                .background(shibaCategoryColors().idleTab, RoundedCornerShape(13.dp))
                .padding(3.dp),
        )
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
