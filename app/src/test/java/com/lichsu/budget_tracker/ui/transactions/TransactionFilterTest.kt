package com.lichsu.budget_tracker.ui.transactions

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.model.DateRange
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionFilterTest {
    @Test
    fun filterMatchesExactAmountsInVnd() {
        val filter = TransactionFilter(amountRange = 16_777_217L..16_777_217L)
        assertTrue(filter.accepts(transaction(amount = 16_777_217L)))
        assertFalse(filter.accepts(transaction(amount = 16_777_216L)))

        val upperLimit = TransactionFilter(amountRange = 100_000_000_000L..100_000_000_000L)
        assertTrue(upperLimit.accepts(transaction(amount = 100_000_000_000L)))
        assertFalse(upperLimit.accepts(transaction(amount = 99_999_999_999L)))
    }

    @Test
    fun historyIncludesEarlierYearsUnlessDateFilterIsSet() {
        val previousYear = transaction(date = LocalDate.of(2025, 12, 31))
        assertTrue(TransactionFilter().accepts(previousYear))
        val start = LocalDate.of(2026, 1, 1)
        val january = TransactionFilter(dateRange = DateRange(start, start.plusMonths(1).minusDays(1)))
        assertFalse(january.accepts(previousYear))
        assertTrue(january.accepts(transaction(date = start)))
    }

    private fun transaction(
        amount: Long = 1L,
        date: LocalDate = LocalDate.of(2026, 1, 1),
    ) = TransactionUi(
        id = 1,
        type = TransactionType.EXPENSE,
        date = date,
        category = CategoryUi(1, "Ăn uống"),
        amount = amount,
        signedAmount = -amount,
        searchNote = "",
        searchCategory = "An uong",
    )
}
