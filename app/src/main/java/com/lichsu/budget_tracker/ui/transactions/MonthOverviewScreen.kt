package com.lichsu.budget_tracker.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.categories.CategoryBadge
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaIllustrationRow
import com.lichsu.budget_tracker.ui.components.ShibaMonthSwitcher
import com.lichsu.budget_tracker.ui.components.ShibaPanel
import com.lichsu.budget_tracker.ui.components.ShibaPanelShape
import com.lichsu.budget_tracker.ui.components.ShibaPrimaryButton
import com.lichsu.budget_tracker.ui.components.ShibaScreenTitle
import com.lichsu.budget_tracker.ui.components.ShibaSectionTitle
import com.lichsu.budget_tracker.ui.components.shibaMonthLabel
import com.lichsu.budget_tracker.util.MoneyFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal val ShibaDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")

@Composable
internal fun MonthOverviewScreen(
    state: TransactionsUiState,
    onSelectMonth: (YearMonth) -> Unit,
    onOpenHistory: (TransactionType?) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
) {
    val colors = shibaCategoryColors()
    val overview = state.overview
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShibaScreenTitle(
                stringResource(R.string.shiba_month_summary),
                stringResource(R.string.shiba_path, stringResource(R.string.transactions_screen_title), shibaMonthLabel(state.selectedMonth)),
            ) {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, stringResource(R.string.form_title_new), tint = colors.accent)
                }
            }
            ShibaMonthSwitcher(state.selectedMonth) { onSelectMonth(state.selectedMonth.plusMonths(it)) }
            if (state.isLoading) {
                CircularProgressIndicator()
            } else {
                ShibaPanel(Modifier.fillMaxWidth(), color = colors.tint) {
                    ShibaIllustrationRow(R.drawable.shiba_tab_transactions) {
                        Text(stringResource(R.string.shiba_month_balance), style = MaterialTheme.typography.titleMedium, color = colors.accent)
                        Text(MoneyFormat.vnd(overview.income - overview.expense), style = MaterialTheme.typography.headlineMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MonthlyTotal(
                        stringResource(R.string.shiba_total_income), overview.income, colors.accent,
                        { onOpenHistory(TransactionType.INCOME) }, Modifier.weight(1f),
                    )
                    MonthlyTotal(
                        stringResource(R.string.shiba_total_expense), overview.expense, MaterialTheme.colorScheme.error,
                        { onOpenHistory(TransactionType.EXPENSE) }, Modifier.weight(1f),
                    )
                }
                ShibaSectionTitle(stringResource(R.string.shiba_recent_transactions))
                val recent = overview.latest
                if (recent == null) {
                    ShibaPanel { Text(stringResource(R.string.shiba_no_month_transactions)) }
                } else {
                    Surface(
                        onClick = { onEdit(recent.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShibaPanelShape,
                        color = colors.card,
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CategoryBadge(recent.category, size = 34.dp)
                            Column(Modifier.weight(1f)) {
                                Text(recent.category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(recent.date.format(ShibaDateFormat), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(MoneyFormat.vnd(recent.signedAmount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        ShibaPrimaryButton(stringResource(R.string.shiba_view_transactions), { onOpenHistory(null) }, Modifier.padding(bottom = 6.dp))
    }
}

@Composable
private fun MonthlyTotal(label: String, amount: Long, accent: Color, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = ShibaPanelShape, color = shibaCategoryColors().card) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f, fill = false), fontWeight = FontWeight.Bold, color = accent)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = accent)
            }
            Text(MoneyFormat.vnd(amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
