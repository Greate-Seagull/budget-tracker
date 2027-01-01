package com.lichsu.budget_tracker

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.ui.recurring.RecurringScreen
import com.lichsu.budget_tracker.ui.recurring.RecurringViewModel
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test

class RecurringRuleFormTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(DEFAULT_CATEGORIES)
        .build()
    private val viewModel = RecurringViewModel(db)

    @After
    fun closeDatabase() {
        viewModel.viewModelScope.cancel()
        db.close()
    }

    @Test
    fun switchesBackToExpenseInNewRuleFormAndCategoryPicker() {
        val addRule = context.getString(R.string.shiba_add_rule)
        val category = context.getString(R.string.tv3_category)
        compose.setContent {
            MaterialTheme {
                RecurringScreen(onBack = {}, viewModel = viewModel)
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(addRule).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(addRule).performClick()

        compose.onNodeWithText(context.getString(R.string.transaction_income)).performClick()
        compose.onNodeWithText(category).performClick()
        compose.onNodeWithText("Lương").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.category_picker_close)).performClick()

        compose.onNodeWithText(context.getString(R.string.transaction_expense)).performClick()
        compose.onNodeWithText(category).performClick()
        compose.onNodeWithText("Ăn uống").assertIsDisplayed()

        compose.onNodeWithText(context.getString(R.string.category_group_income)).performClick()
        compose.onNodeWithText("Lương").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.category_group_expense)).performClick()
        compose.onNodeWithText("Ăn uống").assertIsDisplayed()
    }
}
