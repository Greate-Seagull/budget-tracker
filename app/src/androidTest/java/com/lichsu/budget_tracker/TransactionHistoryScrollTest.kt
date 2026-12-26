package com.lichsu.budget_tracker

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.transactions.TransactionFilter
import com.lichsu.budget_tracker.ui.transactions.TransactionUi
import com.lichsu.budget_tracker.ui.transactions.TransactionsScreen
import com.lichsu.budget_tracker.ui.transactions.TransactionsUiState
import com.lichsu.budget_tracker.ui.transactions.toListItems
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

class TransactionHistoryScrollTest {
    @get:Rule val compose = createComposeRule()

    @Test fun opensAtSelectedMonthImmediatelyWithYearsOfHistory() {
        val month = YearMonth.of(2020, 8)
        val previousMonth = month.minusMonths(1)
        val items = (0L..72L).map { offset ->
            val transactionMonth = previousMonth.plusMonths(offset)
            TransactionUi(
                id = offset + 1,
                type = TransactionType.EXPENSE,
                date = transactionMonth.atDay(15),
                category = CategoryUi(1L, "Transaction $transactionMonth"),
                amount = 100_000,
                signedAmount = -100_000,
                searchNote = "",
                searchCategory = "",
            )
        }.toListItems()
        var selected by mutableStateOf(month)
        lateinit var locale: Locale
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        compose.setContent {
            locale = LocalLocale.current.platformLocale
            MaterialTheme {
                TransactionsScreen(
                    uiState = TransactionsUiState(selected, LocalDate.now(), items = items, isLoading = false),
                    filter = TransactionFilter(),
                    query = "",
                    onFilterApplied = {},
                    onQueryChange = {},
                    onMonthSelected = { selected = it },
                    onAddTransaction = {},
                    onModifyTransaction = {},
                )
            }
        }

        fun assertMonthIsDisplayed(expectedMonth: YearMonth) {
            compose.onNodeWithText(expectedMonth.month.getDisplayName(TextStyle.SHORT, locale))
                .assertIsSelected().assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.month_year, expectedMonth.monthValue, expectedMonth.year))
                .assertIsDisplayed()
            compose.onNodeWithText("Transaction $expectedMonth").assertIsDisplayed()
        }

        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(context.getString(R.string.shiba_view_transactions)).performClick()
            compose.mainClock.advanceTimeByFrame()
            assertMonthIsDisplayed(month)
        } finally {
            compose.mainClock.autoAdvance = true
        }

        compose.onNodeWithText(previousMonth.month.getDisplayName(TextStyle.SHORT, locale)).performClick()
        assertMonthIsDisplayed(previousMonth)
    }
}
