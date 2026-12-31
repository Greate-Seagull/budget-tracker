package com.lichsu.budget_tracker.ui.transactionform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.dao.BudgetUsage
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.AmountError
import com.lichsu.budget_tracker.ui.categories.CategoryBadge
import com.lichsu.budget_tracker.ui.components.buttons.ChoosingButton
import com.lichsu.budget_tracker.ui.components.buttons.IconButton
import com.lichsu.budget_tracker.ui.components.buttons.PrimaryButton
import com.lichsu.budget_tracker.ui.components.buttons.SecondaryButton
import com.lichsu.budget_tracker.ui.components.dialogs.ConfirmDialog
import com.lichsu.budget_tracker.ui.components.dialogs.DatePickAction
import com.lichsu.budget_tracker.ui.components.inputs.AmountField
import com.lichsu.budget_tracker.ui.components.inputs.SegmentedSwitch
import com.lichsu.budget_tracker.ui.components.text.NormalText
import com.lichsu.budget_tracker.ui.quickentry.QuickEntrySection
import com.lichsu.budget_tracker.ui.quickentry.fillFrom
import com.lichsu.budget_tracker.ui.transactionform.components.CategoryPickerSheet
import com.lichsu.budget_tracker.ui.transactionform.components.NoteInput
import com.lichsu.budget_tracker.ui.util.toDisplayString
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Composable
fun TransactionFormRoute(
    viewModel: TransactionFormViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNotFound: (message: String) -> Unit = {},
    onDuplicate: (() -> Unit)? = null,
    onSaved: (List<BudgetUsage>) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    CollectFormEvents(
        events = viewModel.events,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onNotFound = onNotFound,
        onSaved = onSaved
    )

    TransactionFormScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onTypeChanged = viewModel::onTypeChanged,
        onAmountChanged = viewModel::onAmountChanged,
        onDateChanged = viewModel::onDateChanged,
        onNoteChanged = viewModel::onNoteChanged,
        onCategoryChanged = viewModel::onCategoryChanged,
        onNavigateBack = onNavigateBack,
        onSaved = viewModel::save,
        onDeleteConfirmed = viewModel::delete,
        quickEntry = { if (!uiState.isEditing) QuickEntrySection(onFill = viewModel::fillFrom) },
        onDuplicate = onDuplicate,
    )
}

@Composable
private fun CollectFormEvents(
    events: Flow<TransactionFormEvent>,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onNotFound: (String) -> Unit,
    onSaved: (List<BudgetUsage>) -> Unit,
) {
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)
    val currentOnNotFound by rememberUpdatedState(onNotFound)
    val currentOnSaved by rememberUpdatedState(onSaved)
    val notFoundMessage = stringResource(R.string.form_not_found)
    val resources by rememberUpdatedState(LocalResources.current)

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                TransactionFormEvent.NotFound -> currentOnNotFound(notFoundMessage)

                TransactionFormEvent.Deleted -> currentOnNavigateBack()

                is TransactionFormEvent.Saved -> currentOnSaved(event.budgetWarnings)

                is TransactionFormEvent.Error ->
                    snackbarHostState.showSnackbar(resources.getString(event.messageRes))
            }
        }
    }
}

@Composable
fun TransactionFormScreen(
    uiState: TransactionFormUiState = TransactionFormUiState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onTypeChanged: (TransactionType) -> Unit = {},
    onAmountChanged: (String) -> Unit = {},
    onDateChanged: (LocalDate) -> Unit = {},
    onNoteChanged: (String) -> Unit = {},
    onCategoryChanged: (Long) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onSaved: () -> Unit = {},
    onDeleteConfirmed: () -> Unit = {},
    quickEntry: @Composable () -> Unit = {},
    onDuplicate: (() -> Unit)? = null,
) {
    BackHandler(onBack = onNavigateBack)

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TransactionFormTopBar(
                uiState = uiState,
                onNavigateBack = onNavigateBack,
                onDeleteConfirmed = onDeleteConfirmed,
            )
        },
        bottomBar = {
            TransactionFormBottomBar(
                isSaving = uiState.isSaving,
                canSave = !uiState.isLoading,
                onCancel = onNavigateBack,
                onSave = onSaved,
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        } else {
            TransactionFormContent(
                uiState = uiState,
                onTypeChanged = onTypeChanged,
                onAmountChanged = onAmountChanged,
                onCategoryChanged = onCategoryChanged,
                onDateChanged = onDateChanged,
                onNoteChanged = onNoteChanged,
                quickEntry = quickEntry,
                onDuplicate = onDuplicate.takeIf { uiState.isEditing && !uiState.isSaving },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun TransactionFormTopBar(
    uiState: TransactionFormUiState,
    onNavigateBack: () -> Unit,
    onDeleteConfirmed: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, start = 20.dp, end = 20.dp, bottom = 8.dp),
    ) {
        IconButton(R.drawable.ic_back, onNavigateBack)

        NormalText(
            stringResource(
                when {
                    uiState.isDuplicate -> R.string.form_title_duplicate
                    uiState.isEditing -> R.string.form_title_edit
                    else -> R.string.form_title_new
                },
            ),
        )

        if (uiState.isEditing && !uiState.isLoading && !uiState.isSaving) {
            ConfirmDialog(title = stringResource(R.string.form_delete_title), onConfirmed = onDeleteConfirmed) { open ->
                IconButton(R.drawable.ic_delete, onClick = open)
            }
        } else {
            Spacer(Modifier.size(40.dp)) // giữ tiêu đề ở giữa
        }
    }
}

@Composable
private fun TransactionFormBottomBar(
    isSaving: Boolean,
    canSave: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(top = 12.dp, bottom = 12.dp, start = 20.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SecondaryButton(
            stringResource(R.string.action_cancel),
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            enabled = !isSaving,
        )
        PrimaryButton(
            if (isSaving) stringResource(R.string.action_saving) else stringResource(R.string.action_save),
            onClick = onSave,
            modifier = Modifier.weight(1f),
            enabled = canSave && !isSaving,
        )
    }
}

@Composable
private fun TransactionFormContent(
    uiState: TransactionFormUiState,
    onTypeChanged: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onCategoryChanged: (Long) -> Unit,
    onDateChanged: (LocalDate) -> Unit,
    onNoteChanged: (String) -> Unit,
    quickEntry: @Composable () -> Unit,
    onDuplicate: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp, horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        quickEntry()

        SegmentedSwitch(
            options = TransactionType.entries,
            selected = uiState.type,
            onValueChanged = onTypeChanged,
            labelRes = { it.labelRes },
        )

        AmountField(
            value = uiState.amountText,
            onValueChange = onAmountChanged,
            errorText = uiState.amountError?.let {
                stringResource(
                    when (it) {
                        AmountError.EMPTY -> R.string.form_amount_required
                        AmountError.INVALID -> R.string.form_amount_invalid
                        AmountError.TOO_LARGE -> R.string.form_amount_too_large
                        AmountError.NOT_POSITIVE -> R.string.form_amount_not_positive
                    },
                )
            },
        )

        CategoryField(uiState, onTypeChanged, onCategoryChanged)
        DateField(uiState.date, onDateChanged)

        NoteInput(note = uiState.note, onNoteChange = onNoteChanged)
        if (onDuplicate != null) {
            TextButton(onClick = onDuplicate) { Text(stringResource(R.string.form_duplicate_saved)) }
        }
    }
}

@Composable
private fun CategoryField(
    uiState: TransactionFormUiState,
    onTypeChanged: (TransactionType) -> Unit,
    onSelected: (Long) -> Unit,
) {
    val selected = uiState.selectedCategory
    CategoryPickerSheet(
        categoriesByType = uiState.categoriesByType,
        type = uiState.type,
        selectedId = uiState.selectedCategoryId,
        onTypeChanged = onTypeChanged,
        onSelected = onSelected,
    ) { open ->
        ChoosingButton(
            icon = R.drawable.ic_category,
            label = stringResource(R.string.form_category_label),
            value = selected?.name ?: stringResource(R.string.form_category_placeholder),
            errorText = if (uiState.categoryError) stringResource(R.string.form_category_error) else null,
            leadingContent = if (selected != null) ({ CategoryBadge(selected, size = 36.dp) }) else null,
            onClick = open,
        )
    }
}

@Composable
private fun DateField(date: LocalDate, onDateSelected: (LocalDate) -> Unit) {
    DatePickAction(initialDate = date, onDateSelected = onDateSelected) { open ->
        ChoosingButton(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.form_date_label),
            value = date.toDisplayString(),
            onClick = open,
        )
    }
}
