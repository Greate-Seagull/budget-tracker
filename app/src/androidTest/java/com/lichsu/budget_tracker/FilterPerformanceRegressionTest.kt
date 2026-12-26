package com.lichsu.budget_tracker

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.model.AmountStats
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.transactions.TransactionFilter
import com.lichsu.budget_tracker.ui.transactions.components.TransactionFilterBottomSheet
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FilterPerformanceRegressionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lazyFilterKeepsSelectionAfterScrollingAndCanApplyAndReset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val initialFilter = TransactionFilter()
        val applied = mutableStateOf(initialFilter)
        val expense = context.getString(R.string.category_group_expense)
        val apply = context.getString(R.string.action_apply)
        val reset = context.getString(R.string.shiba_filter_clear)
        compose.setContent {
            MaterialTheme {
                TransactionFilterBottomSheet(
                    categories = List(30) { CategoryUi(it.toLong() + 1, "Category $it") },
                    amounts = AmountStats(0, 1_000_000, List(20) { 1 }),
                    applied = applied.value,
                    onApply = { applied.value = it },
                    trigger = { open -> Button(onClick = open) { Text("Open filter") } },
                )
            }
        }
        compose.onNodeWithText("Open filter").performClick()
        compose.onNodeWithText(context.getString(R.string.shiba_filter_type)).performClick()
        compose.onNodeWithText(expense).performClick()
        val categoryTitle = context.getString(R.string.filter_category)
        compose.onNodeWithText(categoryTitle).performScrollTo().performClick()
        compose.onNodeWithText("Category 25").performScrollTo().performClick()
        compose.onNodeWithText(categoryTitle).performScrollTo().performClick()
        val dateTitle = context.getString(R.string.filter_date)
        compose.onNodeWithTag("app-sheet-list").performScrollToNode(hasText(dateTitle))
        compose.onNodeWithText(dateTitle).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.date_from)).assertExists()
        compose.onNodeWithText(dateTitle).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.date_from)).assertDoesNotExist()
        val amountTitle = context.getString(R.string.shiba_filter_amount)
        compose.onNodeWithTag("app-sheet-list").performScrollToNode(hasText(amountTitle))
        compose.onNodeWithText(amountTitle).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.price_min)).assertExists()
        compose.onNodeWithText(amountTitle).performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.price_min)).assertDoesNotExist()
        compose.onNodeWithText(apply).performClick()
        compose.runOnIdle {
            assertEquals(setOf(TransactionType.EXPENSE), applied.value.types)
            assertEquals(setOf(26L), applied.value.categoryIds)
            assertEquals(initialFilter.dateRange, applied.value.dateRange)
            assertEquals(initialFilter.amountRange, applied.value.amountRange)
        }
        compose.waitForIdle()
        compose.onNodeWithText("Open filter").performClick()
        compose.onNodeWithText(reset).performClick()
        compose.onNodeWithText(apply).performClick()
        compose.runOnIdle { assertEquals(TransactionFilter(), applied.value) }
    }
}
