package com.lichsu.budget_tracker.ui.recurring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.recurring.RecurringRuleEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.AmountResult
import com.lichsu.budget_tracker.domain.AmountValidator
import com.lichsu.budget_tracker.domain.RecurringProcessor
import com.lichsu.budget_tracker.ui.categories.CategoryBadge
import com.lichsu.budget_tracker.ui.categories.toUi
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaPanel
import com.lichsu.budget_tracker.ui.components.ShibaPrimaryButton
import com.lichsu.budget_tracker.ui.components.ShibaScreenTitle
import com.lichsu.budget_tracker.ui.components.ShibaSectionTitle
import com.lichsu.budget_tracker.ui.components.ShibaStatus
import com.lichsu.budget_tracker.ui.components.ShibaSticker
import com.lichsu.budget_tracker.ui.components.buttons.ChoosingButton
import com.lichsu.budget_tracker.ui.components.inputs.SegmentedSwitch
import com.lichsu.budget_tracker.ui.transactionform.components.CategoryPickerSheet
import com.lichsu.budget_tracker.ui.transactions.ShibaDateFormat
import com.lichsu.budget_tracker.util.MoneyFormat
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringScreen(onBack: () -> Unit, viewModel: RecurringViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteFailed by rememberSaveable { mutableStateOf(false) }
    var statusFailed by rememberSaveable { mutableStateOf(false) }
    var updatingStatus by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }

    val today = LocalDate.now()
    val upcoming = remember(state.rules, today) {
        state.rules.asSequence().filter { it.enabled }.map { it to nextOccurrence(it, today) }.minByOrNull { it.second }
    }
    Column(
        // Lúc chuyển cảnh, màn này trượt đè lên Cài đặt; không có nền riêng thì chữ hai màn lộ xuyên qua nhau.
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().padding(horizontal = 20.dp),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ShibaScreenTitle(
                    stringResource(R.string.tv3_recurring),
                    stringResource(R.string.shiba_recurring_path),
                    onBack = onBack,
                )
            }
            if (!state.loaded) {
                item { CircularProgressIndicator() }
            } else {
                item {
                    val palette = shibaCategoryColors()
                    ShibaPanel(color = palette.tint) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(stringResource(R.string.shiba_up_next), color = palette.accent, fontWeight = FontWeight.Bold)
                                if (upcoming == null) Text(stringResource(R.string.shiba_no_active_rule))
                                else {
                                    val (rule, date) = upcoming
                                    Text(ruleName(rule, categoriesById[rule.categoryId]), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("${date.format(ShibaDateFormat)}, ${MoneyFormat.vnd(rule.amount)}")
                                }
                            }
                            ShibaSticker(R.drawable.shiba_bell, Modifier.size(76.dp))
                        }
                    }
                }
                item { ShibaSectionTitle(stringResource(R.string.shiba_rules)) }
                if (statusFailed) item { Text(stringResource(R.string.tv3_save_failed), color = MaterialTheme.colorScheme.error) }
                if (state.rules.isEmpty()) {
                    item { ShibaPanel { Text(stringResource(R.string.tv3_recurring_empty_detail)) } }
                }
                items(state.rules, key = { it.id }, contentType = { "rule" }) { rule ->
                    val category = categoriesById[rule.categoryId]
                    ShibaPanel {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(ruleName(rule, category), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.shiba_rule_day, rule.dayOfMonth), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${stringResource(rule.type.labelRes)} · ${MoneyFormat.vnd(rule.amount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ShibaStatus(
                                stringResource(if (rule.enabled) R.string.shiba_rule_active else R.string.shiba_rule_paused),
                                rule.enabled,
                            ) {
                                if (!updatingStatus) {
                                    updatingStatus = true
                                    statusFailed = false
                                    scope.launch {
                                        try {
                                            viewModel.setEnabled(rule.id, !rule.enabled)
                                        } catch (exception: CancellationException) {
                                            throw exception
                                        } catch (_: Exception) {
                                            statusFailed = true
                                        } finally {
                                            updatingStatus = false
                                        }
                                    }
                                }
                            }
                        }
                        FlowRow(verticalArrangement = Arrangement.Center) {
                            TextButton(onClick = { editingId = rule.id }) { Text(stringResource(R.string.tv3_edit)) }
                            TextButton(onClick = {
                                deleteFailed = false
                                deletingId = rule.id
                            }) { Text(stringResource(R.string.tv3_delete)) }
                        }
                    }
                }
            }
        }
        if (state.loaded) {
            ShibaPrimaryButton(stringResource(R.string.shiba_add_rule), { editingId = 0L }, Modifier.padding(bottom = 6.dp))
        }
    }

    val editId = editingId
    val existing = state.rules.find { it.id == editId }
    if (state.loaded && (editId == 0L || existing != null)) {
        key(editId) {
            RecurringDialog(
                existing = existing,
                categories = state.categories,
                onDismiss = { editingId = null },
                onSave = viewModel::save,
            )
        }
    }

    val toDelete = state.rules.find { it.id == deletingId }
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!deleting) deletingId = null },
            title = { Text(stringResource(R.string.tv3_delete_recurring)) },
            text = {
                Text(stringResource(if (deleteFailed) R.string.tv3_delete_failed else R.string.tv3_delete_recurring_detail))
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        scope.launch {
                            try {
                                viewModel.delete(toDelete)
                                deletingId = null
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (_: Exception) {
                                deleteFailed = true
                            } finally {
                                deleting = false
                            }
                        }
                    },
                ) { Text(stringResource(R.string.tv3_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }, enabled = !deleting) {
                    Text(stringResource(R.string.tv3_cancel))
                }
            },
        )
    }
}

@Composable
private fun ruleName(rule: RecurringRuleEntity, category: CategoryEntity?): String =
    rule.note.ifBlank { category?.name ?: stringResource(R.string.tv3_uncategorized) }

private fun nextOccurrence(rule: RecurringRuleEntity, today: LocalDate): LocalDate {
    val month = YearMonth.from(today)
    val upcoming = RecurringProcessor.occurrence(month, rule.dayOfMonth)
    return if (upcoming >= today) upcoming else RecurringProcessor.occurrence(month.plusMonths(1), rule.dayOfMonth)
}

@Composable
private fun RecurringDialog(
    existing: RecurringRuleEntity?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: suspend (RecurringRuleEntity) -> Unit,
) {
    var typeName by rememberSaveable { mutableStateOf((existing?.type ?: TransactionType.EXPENSE).name) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId) }
    var amountText by rememberSaveable { mutableStateOf(existing?.amount?.toString().orEmpty()) }
    var dayText by rememberSaveable { mutableStateOf(existing?.dayOfMonth?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val type = TransactionType.valueOf(typeName)
    val categoriesByType = remember(categories) {
        categories.sortedBy { it.isDefault }.groupBy({ it.type }, CategoryEntity::toUi)
    }
    fun changeType(value: TransactionType) {
        if (!saving && value.name != typeName) {
            typeName = value.name
            categoryId = null
        }
    }
    val selected = categoriesByType[type].orEmpty().find { it.id == categoryId }
    val amount = (AmountValidator.validate(amountText) as? AmountResult.Valid)?.value
    val day = dayText.toIntOrNull()?.takeIf { it in 1..31 }
    val invalidAmount = amountText.isNotEmpty() && amount == null
    val invalidDay = dayText.isNotEmpty() && day == null

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(stringResource(if (existing == null) R.string.tv3_add_recurring else R.string.tv3_edit_recurring))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SegmentedSwitch(TransactionType.entries, type, ::changeType, labelRes = { it.labelRes })
                CategoryPickerSheet(
                    categoriesByType = categoriesByType,
                    type = type,
                    selectedId = categoryId,
                    onTypeChanged = ::changeType,
                    onSelected = { categoryId = it },
                ) { open ->
                    ChoosingButton(
                        icon = R.drawable.ic_category,
                        label = stringResource(R.string.tv3_category),
                        value = selected?.name ?: stringResource(R.string.tv3_select),
                        leadingContent = if (selected != null) ({ CategoryBadge(selected, size = 36.dp) }) else null,
                        onClick = { if (!saving) open() },
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { value ->
                        if (value.all { it in '0'..'9' }) amountText = value
                    },
                    label = { Text(stringResource(R.string.tv3_amount_input)) },
                    supportingText = if (invalidAmount) {
                        { Text(stringResource(R.string.tv3_invalid_amount)) }
                    } else null,
                    singleLine = true,
                    isError = invalidAmount,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { value ->
                        if (value.length <= 2 && value.all { it in '0'..'9' }) dayText = value
                    },
                    label = { Text(stringResource(R.string.tv3_day_input)) },
                    supportingText = {
                        Text(stringResource(if (invalidDay) R.string.tv3_invalid_day else R.string.tv3_short_month))
                    },
                    singleLine = true,
                    isError = invalidDay,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.tv3_note)) },
                    enabled = !saving,
                    maxLines = 3,
                )
                if (saveFailed) {
                    Text(stringResource(R.string.tv3_save_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && selected != null && amount != null && day != null,
                onClick = {
                    if (selected != null && amount != null && day != null && !saving) {
                        saving = true
                        saveFailed = false
                        scope.launch {
                            try {
                                onSave(
                                    RecurringRuleEntity(
                                        id = existing?.id ?: 0,
                                        type = type,
                                        amount = amount,
                                        categoryId = selected.id,
                                        note = note.trim(),
                                        dayOfMonth = day,
                                    ),
                                )
                                onDismiss()
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (_: Exception) {
                                saveFailed = true
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
            ) { Text(stringResource(R.string.tv3_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.tv3_cancel)) }
        },
    )
}
