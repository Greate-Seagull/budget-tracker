package com.lichsu.budget_tracker.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.backup.BackupFile
import com.lichsu.budget_tracker.ui.components.ShibaSticker

/** F08: cho xem trong tệp có gì và hỏi trước khi thay toàn bộ dữ liệu hiện tại. [file] đã được kiểm xong. */
@Composable
internal fun RestoreBackupDialog(
    file: BackupFile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = ReplaceDataDialog(
    artwork = R.drawable.shiba_settings_restore,
    title = stringResource(R.string.tv1_restore_title),
    message = stringResource(
        R.string.tv1_restore_summary,
        file.categories.size,
        file.transactions.size,
        file.budgets.size,
        file.recurringRules.size,
    ),
    confirmLabel = stringResource(R.string.tv1_settings_restore),
    onConfirm = onConfirm,
    onDismiss = onDismiss,
)

/** Nạp dữ liệu mẫu cũng thay hết dữ liệu hiện tại, nên phải hỏi như khôi phục. */
@Composable
internal fun LoadSampleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = ReplaceDataDialog(
    artwork = R.drawable.shiba_settings_sample,
    title = stringResource(R.string.tv1_sample_title),
    message = stringResource(R.string.tv1_sample_message),
    confirmLabel = stringResource(R.string.tv1_sample_confirm),
    onConfirm = onConfirm,
    onDismiss = onDismiss,
)

@Composable
private fun ReplaceDataDialog(
    @DrawableRes artwork: Int,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { ShibaSticker(artwork, Modifier.size(56.dp)) },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message)
                Text(stringResource(R.string.tv1_restore_warning))
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tv1_cancel)) }
        },
    )
}
