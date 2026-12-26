package com.lichsu.budget_tracker.ui.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.ui.components.layout.MonthSwitcher
import com.lichsu.budget_tracker.ui.transactions.components.EmptyTransactions
import com.lichsu.budget_tracker.ui.transactions.components.FilterConditions
import com.lichsu.budget_tracker.ui.transactions.components.MonthSummary
import com.lichsu.budget_tracker.ui.transactions.components.TransactionList
import com.lichsu.budget_tracker.ui.transactions.components.TransactionsTopBar
import java.time.YearMonth

@Composable
fun TransactionsRoute(
    viewModel: TransactionsViewModel = hiltViewModel(),
    onAddTransaction: () -> Unit = {},
    onModifyTransaction: (id: Long) -> Unit = {},
    tabActive: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    TransactionsScreen(
        uiState = uiState,
        filter = filter,
        query = query,
        onFilterApplied = viewModel::onFilterApplied,
        onQueryChange = viewModel::onQueryChange,
        onMonthSelected = viewModel::onMonthSelected,
        onAddTransaction = onAddTransaction,
        onModifyTransaction = onModifyTransaction,
        tabActive = tabActive,
    )
}

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    filter: TransactionFilter,
    query: String,
    onFilterApplied: (TransactionFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onMonthSelected: (YearMonth) -> Unit,
    onAddTransaction: () -> Unit,
    onModifyTransaction: (Long) -> Unit,
    tabActive: Boolean = true,
) {
    var showHistory by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = tabActive && showHistory) { showHistory = false }

    if (!showHistory) {
        MonthOverviewScreen(
            state = uiState,
            onSelectMonth = onMonthSelected,
            onAdd = onAddTransaction,
            onEdit = onModifyTransaction,
            onOpenHistory = { type ->
                onQueryChange("")
                onFilterApplied(TransactionFilter(types = setOfNotNull(type)))
                showHistory = true
            },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) {
                Icon(Icons.Default.Add, stringResource(R.string.form_title_new))
            }
        },
        topBar = {
            TransactionsTopBar(
                query = query,
                onQueryChange = onQueryChange,
                categories = uiState.categories,
                amounts = uiState.amounts,
                filter = filter,
                onFilterApplied = onFilterApplied,
                onBack = { showHistory = false },
            )
        },
    ) { inner ->
        TransactionsContent(
            uiState = uiState,
            filter = filter,
            onFilterApplied = onFilterApplied,
            onMonthSelected = onMonthSelected,
            onAddTransaction = onAddTransaction,
            onModifyTransaction = onModifyTransaction,
            modifier = Modifier.padding(inner),
        )
    }
}

@Composable
private fun TransactionsContent(
    uiState: TransactionsUiState,
    filter: TransactionFilter,
    onFilterApplied: (TransactionFilter) -> Unit,
    onMonthSelected: (YearMonth) -> Unit,
    onAddTransaction: () -> Unit,
    onModifyTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = 10.dp, horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        MonthSummary(uiState.monthTotal)
        MonthSwitcher(selected = uiState.selectedMonth, onSelected = onMonthSelected)
        FilterConditions(filter, uiState.categories, singleLine = true, onChange = onFilterApplied)
        when {
            uiState.isLoading -> { /* Tải khá nhanh */ }
            uiState.isEmpty -> EmptyTransactions(onAdd = onAddTransaction)
            else -> TransactionList(
                items = uiState.items,
                selectedMonth = uiState.selectedMonth,
                today = uiState.today,
                onMonthChanged = onMonthSelected,
                onRowClicked = onModifyTransaction,
            )
        }
    }
}
