package com.lichsu.budget_tracker.ui.transactions

import com.lichsu.budget_tracker.domain.model.AmountStats
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import java.time.LocalDate
import java.time.YearMonth

data class TransactionsUiState(
    val selectedMonth: YearMonth,
    val today: LocalDate,
    val items: List<TransactionListItem> = emptyList(),
    val categories: List<CategoryUi> = emptyList(),
    val amounts: AmountStats = AmountStats.Empty,
    val isLoading: Boolean = true,
    val overview: MonthOverview = MonthOverview(),
) {
    val isEmpty: Boolean get() = !isLoading && items.isEmpty()

    /** Tính một lần khi tạo state, lấy từ MonthItem nên không phải duyệt lại giao dịch. */
    val monthTotal: Long = items
        .filterIsInstance<TransactionListItem.MonthItem>()
        .firstOrNull { it.month == selectedMonth }
        ?.total ?: 0L
}

data class MonthOverview(
    val income: Long = 0,
    val expense: Long = 0,
    val latest: TransactionUi? = null,
)

internal fun List<TransactionUi>.overview(month: YearMonth): MonthOverview {
    var income = 0L
    var expense = 0L
    var latest: TransactionUi? = null
    for (transaction in this) {
        if (YearMonth.from(transaction.date) != month) continue
        if (transaction.signedAmount >= 0) income += transaction.amount else expense += transaction.amount
        val previous = latest
        if (previous == null || transaction.date > previous.date ||
            (transaction.date == previous.date && transaction.id > previous.id)
        ) latest = transaction
    }
    return MonthOverview(income, expense, latest)
}
