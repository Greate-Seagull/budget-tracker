package com.lichsu.budget_tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.ui.components.ShibaSticker

/**
 * Xóa toàn bộ dữ liệu, hai bước xác nhận (SPEC §7): bước 1 nói rõ sẽ mất gì, bước 2 hỏi lại lần cuối.
 * Nút xóa ở bước 2 nằm đúng chỗ nút "Tiếp tục" của bước 1, nên phải đánh dấu ô "đã hiểu" thì nút mới bấm được;
 * không có ô này thì bấm đúp vào "Tiếp tục" là xóa luôn.
 */
@Composable
internal fun ClearDataDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Xoay màn hình vẫn ở nguyên bước đang xem. Đóng hộp thoại rồi mở lại thì về bước 1.
    var lastStep by rememberSaveable { mutableStateOf(false) }
    var understood by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { ShibaSticker(R.drawable.shiba_settings_clear, Modifier.size(56.dp)) },
        title = { Text(stringResource(if (lastStep) R.string.tv1_clear_title_last else R.string.tv1_clear_title)) },
        text = {
            // Cuộn được để ô đánh dấu không bị cắt khi màn hình nằm ngang hoặc chữ to.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lastStep) {
                    Text(stringResource(R.string.tv1_clear_last_message))
                    UnderstoodOption(checked = understood, onCheckedChange = { understood = it })
                } else {
                    Text(stringResource(R.string.tv1_clear_message))
                    Text(stringResource(R.string.tv1_clear_backup_hint))
                }
            }
        },
        confirmButton = {
            if (lastStep) {
                TextButton(
                    onClick = onConfirm,
                    enabled = understood,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.tv1_clear_confirm)) }
            } else {
                TextButton(onClick = { lastStep = true }) { Text(stringResource(R.string.tv1_continue)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tv1_cancel)) }
        },
    )
}

@Composable
private fun UnderstoodOption(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    // Bấm cả dòng chữ cũng được, không cần trúng ô vuông (giống RadioOption).
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(R.string.tv1_clear_understood), style = MaterialTheme.typography.bodyLarge)
    }
}
