package com.lichsu.budget_tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.ExportRange
import java.time.YearMonth

/** F07: hỏi xuất tháng này hay tất cả, rồi mới mở hộp chọn nơi lưu. */
@Composable
internal fun ExportCsvDialog(
    month: YearMonth,
    onConfirm: (ExportRange) -> Unit,
    onDismiss: () -> Unit,
) {
    var allTime by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tv1_settings_export_csv)) },
        text = {
            // selectableGroup: TalkBack đọc hai lựa chọn như một nhóm nút radio.
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.tv1_export_message), style = MaterialTheme.typography.bodyMedium)
                RadioOption(
                    label = stringResource(R.string.tv1_export_this_month, month.monthValue, month.year),
                    selected = !allTime,
                    onClick = { allTime = false },
                )
                RadioOption(
                    label = stringResource(R.string.tv1_export_all),
                    selected = allTime,
                    onClick = { allTime = true },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(ExportRange(if (allTime) null else month)) }) {
                Text(stringResource(R.string.tv1_export_choose_file))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tv1_cancel)) }
        },
    )
}
