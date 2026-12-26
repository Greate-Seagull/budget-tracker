package com.lichsu.budget_tracker.ui.transactions

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthOverviewTest {
    @Test fun totalsAndLatestUseOnlySelectedMonth() {
        val income = transaction(1, TransactionType.INCOME, LocalDate.of(2026, 11, 1), 500)
        val expense = transaction(2, TransactionType.EXPENSE, LocalDate.of(2026, 11, 30), 120)
        val latest = transaction(3, TransactionType.EXPENSE, expense.date, 50)
        val nextMonth = transaction(4, TransactionType.INCOME, LocalDate.of(2026, 12, 1), 700)

        assertEquals(
            MonthOverview(income = 500, expense = 170, latest = latest),
            listOf(nextMonth, latest, expense, income).overview(YearMonth.of(2026, 11)),
        )
        assertEquals(MonthOverview(), listOf(expense).overview(YearMonth.of(2026, 10)))
    }

    private fun transaction(id: Long, type: TransactionType, date: LocalDate, amount: Long) =
        TransactionUi(
            id = id,
            type = type,
            date = date,
            category = CategoryUi(1, "Test"),
            amount = amount,
            signedAmount = if (type == TransactionType.INCOME) amount else -amount,
            searchNote = "",
            searchCategory = "",
        )
}
