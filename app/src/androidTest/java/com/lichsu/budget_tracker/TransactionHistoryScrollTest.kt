package com.lichsu.budget_tracker

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.transactions.TransactionFilter
import com.lichsu.budget_tracker.ui.transactions.TransactionUi
import com.lichsu.budget_tracker.ui.transactions.TransactionsScreen
import com.lichsu.budget_tracker.ui.transactions.TransactionsUiState
import com.lichsu.budget_tracker.ui.transactions.filterBy
import com.lichsu.budget_tracker.ui.transactions.overview
import com.lichsu.budget_tracker.ui.transactions.toListItems
import com.lichsu.budget_tracker.util.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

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

    @Test fun incomeAndExpenseShortcutsKeepTheirTypeWhenSwitchingMonths() {
        val month = YearMonth.of(2020, 8)
        val previousMonth = month.minusMonths(1)
        val transactions = listOf(month, previousMonth).flatMapIndexed { monthIndex, transactionMonth ->
            TransactionType.entries.mapIndexed { typeIndex, type ->
                val amount = (monthIndex + 1) * (typeIndex + 1) * 1_000_000L
                TransactionUi(
                    id = (monthIndex * 2 + typeIndex + 1).toLong(),
                    type = type,
                    date = transactionMonth.atDay(15),
                    category = CategoryUi(typeIndex.toLong() + 1, "$type $transactionMonth"),
                    amount = amount,
                    signedAmount = if (type == TransactionType.INCOME) amount else -amount,
                    searchNote = "",
                    searchCategory = "",
                )
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var selected by mutableStateOf(month)
        var filter by mutableStateOf(TransactionFilter())
        lateinit var locale: Locale

        compose.setContent {
            locale = LocalLocale.current.platformLocale
            MaterialTheme {
                TransactionsScreen(
                    uiState = TransactionsUiState(
                        selectedMonth = selected,
                        today = LocalDate.now(),
                        items = transactions.filterBy("", filter).toListItems(),
                        isLoading = false,
                        overview = transactions.overview(selected),
                    ),
                    filter = filter,
                    query = "",
                    onFilterApplied = { filter = it },
                    onQueryChange = {},
                    onMonthSelected = { selected = it },
                    onAddTransaction = {},
                    onModifyTransaction = {},
                )
            }
        }

        val shortcuts = listOf(
            Triple(TransactionType.INCOME, R.string.shiba_total_income, R.string.category_group_income),
            Triple(TransactionType.EXPENSE, R.string.shiba_total_expense, R.string.category_group_expense),
        )
        for ((type, shortcut, chip) in shortcuts) {
            compose.runOnIdle { selected = month }
            compose.onNodeWithText(context.getString(shortcut)).performScrollTo().performClick()
            val chipLabel = context.getString(chip)
            compose.onNodeWithText(chipLabel).assertIsDisplayed()
            compose.runOnIdle { assertEquals(TransactionFilter(types = setOf(type)), filter) }

            compose.onNodeWithText(previousMonth.month.getDisplayName(TextStyle.SHORT, locale)).performClick()
            compose.onNodeWithText("$type $previousMonth").assertIsDisplayed()
            val previousTotal = transactions.single { it.type == type && YearMonth.from(it.date) == previousMonth }.signedAmount
            compose.onAllNodesWithText(formatAmount(previousTotal, NumberFormat.getInstance(locale)))
                .onFirst().assertIsDisplayed()

            compose.onNodeWithContentDescription(context.getString(R.string.shiba_remove_filter, chipLabel)).performClick()
            compose.runOnIdle { assertEquals(TransactionFilter(), filter) }
            compose.onNodeWithContentDescription(context.getString(R.string.shiba_back)).performClick()
        }
    }

    @Test fun newestTransactionIsNotCoveredByTheAddButton() {
        val newest = YearMonth.of(2026, 6)
        compose.setContent {
            MaterialTheme { HistoryScreen(monthlyTransactions(newest.minusMonths(11), 12), newest) {} }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithText(context.getString(R.string.shiba_view_transactions)).performClick()

        val row = compose.onNodeWithText("Transaction $newest").assertIsDisplayed().getBoundsInRoot()
        val addButton = compose.onNodeWithContentDescription(context.getString(R.string.form_title_new)).getBoundsInRoot()
        assertTrue("Dòng cuối (đáy ${row.bottom}) nằm dưới nút + (đỉnh ${addButton.top})", row.bottom <= addButton.top)
    }

    @Test fun draggingSelectsTheMonthNearestTheMiddleOfTheScreen() {
        val start = YearMonth.of(2020, 8)
        var selected by mutableStateOf(start)
        val transactions = monthlyTransactions(start.minusMonths(24), 49)
        compose.setContent {
            MaterialTheme { HistoryScreen(transactions, selected) { selected = it } }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithText(context.getString(R.string.shiba_view_transactions)).performClick()

        compose.onNodeWithText("Transaction $start").performTouchInput {
            swipe(center, center.copy(y = center.y + 600f), durationMillis = 1_500)
        }
        compose.waitForIdle()

        val middle = compose.onRoot().getBoundsInRoot().let { (it.top + it.bottom) / 2 }
        val distances = transactions.map { YearMonth.from(it.date) }.mapNotNull { month ->
            val node = compose.onAllNodesWithText("Transaction $month").fetchSemanticsNodes().singleOrNull()
            node?.let { month to compose.onNodeWithText("Transaction $month").getBoundsInRoot() }
        }.associate { (month, bounds) -> month to abs(((bounds.top + bounds.bottom) / 2 - middle).value) }
        // Đo theo dòng chữ, còn app đo theo tâm thẻ ngày: hai điểm lệch nhau chưa tới nửa thẻ.
        assertTrue(
            "Đang chọn $selected, khoảng cách tới giữa màn hình (dp): $distances",
            distances.getValue(selected) <= distances.values.min() + 60,
        )
    }

    @Composable
    private fun HistoryScreen(transactions: List<TransactionUi>, selected: YearMonth, onMonthSelected: (YearMonth) -> Unit) {
        TransactionsScreen(
            uiState = TransactionsUiState(selected, LocalDate.now(), items = remember { transactions.toListItems() }, isLoading = false),
            filter = TransactionFilter(),
            query = "",
            onFilterApplied = {},
            onQueryChange = {},
            onMonthSelected = onMonthSelected,
            onAddTransaction = {},
            onModifyTransaction = {},
        )
    }

    /** Mỗi tháng một giao dịch, bắt đầu từ [first]. */
    private fun monthlyTransactions(first: YearMonth, count: Int): List<TransactionUi> = (0L until count).map { offset ->
        val month = first.plusMonths(offset)
        TransactionUi(
            id = offset + 1,
            type = TransactionType.EXPENSE,
            date = month.atDay(15),
            category = CategoryUi(1L, "Transaction $month"),
            amount = 100_000,
            signedAmount = -100_000,
            searchNote = "",
            searchCategory = "",
        )
    }
}
