package com.lichsu.budget_tracker.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lichsu.budget_tracker.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val reminderTimeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun DailyReminderDialog(
    onDismiss: () -> Unit,
    viewModel: DailyReminderViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle(initialValue = null)
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var exactAlarmAllowed by remember { mutableStateOf(viewModel.canScheduleExact()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        exactAlarmAllowed = viewModel.canScheduleExact()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setEnabled(true) else viewModel.permissionDenied()
    }

    val time = settings?.time
    if (pickingTime && time != null) {
        DisposableEffect(context, time) {
            val picker = TimePickerDialog(
                context,
                { _, hour, minute ->
                    pickingTime = false
                    viewModel.setTime(LocalTime.of(hour, minute))
                },
                time.hour,
                time.minute,
                true,
            )
            picker.setTitle(R.string.daily_reminder_choose_time)
            picker.setOnDismissListener { pickingTime = false }
            picker.show()
            onDispose {
                picker.setOnDismissListener(null)
                picker.dismiss()
            }
        }
    }

    fun close() {
        viewModel.clearError()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = ::close,
        title = { Text(stringResource(R.string.daily_reminder_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val switchLabel = stringResource(R.string.daily_reminder_enable)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(switchLabel, Modifier.weight(1f))
                    Switch(
                        checked = settings?.enabled == true,
                        enabled = settings != null && !saving,
                        modifier = Modifier.semantics { contentDescription = switchLabel },
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setEnabled(enable)
                            }
                        },
                    )
                }
                if (time != null) {
                    TextButton(onClick = { pickingTime = true }, enabled = !saving) {
                        Text(stringResource(R.string.daily_reminder_time, time.format(reminderTimeFormat)))
                    }
                }
                Text(
                    stringResource(
                        if (exactAlarmAllowed) R.string.daily_reminder_exact_hint else R.string.daily_reminder_timing_hint,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmAllowed) {
                    TextButton(onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        } catch (_: ActivityNotFoundException) {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    }) { Text(stringResource(R.string.daily_reminder_allow_exact)) }
                }
                error?.let { message ->
                    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                    if (message == R.string.daily_reminder_permission_denied) {
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                )
                            },
                        ) { Text(stringResource(R.string.daily_reminder_open_settings)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::close) { Text(stringResource(R.string.daily_reminder_close)) } },
    )
}
