package com.lichsu.budget_tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.ExportRange
import com.lichsu.budget_tracker.ui.components.ShibaSticker
import java.time.YearMonth

/** F07: hỏi xuất một tháng (mặc định [currentMonth]) hay tất cả, rồi mới mở hộp chọn nơi lưu. */
@Composable
internal fun ExportCsvDialog(
    currentMonth: YearMonth,
    onConfirm: (ExportRange) -> Unit,
    onDismiss: () -> Unit,
) {
    var allTime by rememberSaveable { mutableStateOf(false) }
    // YearMonth là Serializable nên rememberSaveable cất được thẳng vào Bundle.
    var month by rememberSaveable { mutableStateOf(currentMonth) }

    fun select(newMonth: YearMonth) {
        month = newMonth
        allTime = false // bấm mũi tên tháng nghĩa là muốn xuất theo tháng
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { ShibaSticker(R.drawable.shiba_settings_csv, Modifier.size(60.dp)) },
        title = { Text(stringResource(R.string.tv1_settings_export_csv)) },
        text = {
            // selectableGroup: TalkBack đọc hai lựa chọn như một nhóm nút radio.
            // verticalScroll: màn hình nằm ngang hoặc chữ to thì cuộn, không bị cắt mất lựa chọn.
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.tv1_export_message), style = MaterialTheme.typography.bodyMedium)
                RadioOption(
                    label = stringResource(R.string.tv1_export_one_month),
                    selected = !allTime,
                    onClick = { allTime = false },
                )
                MonthStepper(month = month, onChange = ::select)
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

@Composable
private fun MonthStepper(month: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.tv1_export_previous_month))
        }
        Text(
            stringResource(R.string.tv1_export_month, month.monthValue, month.year),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(onClick = { onChange(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.tv1_export_next_month))
        }
    }
}
