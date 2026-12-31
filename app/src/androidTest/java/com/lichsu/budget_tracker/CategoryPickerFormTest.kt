package com.lichsu.budget_tracker

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.data.repository.BudgetRepository
import com.lichsu.budget_tracker.data.repository.RoomCategoryRepository
import com.lichsu.budget_tracker.data.repository.RoomTransactionRepository
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormScreen
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Bộ chọn danh mục gắn với form thật: xem thử loại khác không được làm đổi form, chỉ chọn danh mục mới đổi. */
class CategoryPickerFormTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(DEFAULT_CATEGORIES).build()

    @After fun closeDatabase() = db.close()

    @Test fun lookingAtTheOtherTypeThenClosingKeepsTheChosenCategory() {
        val form = showFormWithFoodSelected()
        val before = form.uiState.value

        openPicker()
        tab(R.string.category_group_income).performClick()
        categoryTile("Lương").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.category_picker_close)).performClick()
        compose.waitForIdle()
        assertEquals(before, form.uiState.value)

        // Mở lại thì về đúng loại của form, không nằm lại ở tab vừa xem thử.
        openPicker()
        tab(R.string.category_group_expense).assertIsSelected()
        categoryTile("Ăn uống").assertIsSelected()
    }

    @Test fun choosingACategoryOfTheOtherTypeSwitchesTypeAndCategoryTogether() {
        val form = showFormWithFoodSelected()

        openPicker()
        tab(R.string.category_group_income).performClick()
        categoryTile("Lương").performClick()
        compose.waitForIdle()

        assertEquals(TransactionType.INCOME, form.uiState.value.type)
        assertEquals("Lương", form.uiState.value.selectedCategory?.name)
    }

    private fun openPicker() {
        compose.onNodeWithText(context.getString(R.string.form_category_label)).performClick()
        compose.onNodeWithText(context.getString(R.string.category_picker_title)).assertIsDisplayed()
    }

    private fun tab(label: Int) = compose.onNodeWithText(context.getString(label))

    /** Tên danh mục còn hiện ở form và ở phần "Danh mục đang chọn"; ô bấm được trong bộ chọn thì có trạng thái chọn. */
    private fun categoryTile(name: String) = compose.onNode(hasText(name) and isSelectable())

    private fun showFormWithFoodSelected(): TransactionFormViewModel {
        val form = TransactionFormViewModel(
            RoomTransactionRepository(db),
            RoomCategoryRepository(db.categoryDao()),
            BudgetRepository(db),
            SavedStateHandle(),
        )
        compose.setContent {
            MaterialTheme {
                val state by form.uiState.collectAsState()
                TransactionFormScreen(
                    uiState = state,
                    onTypeChanged = form::onTypeChanged,
                    onCategoryChanged = form::onCategoryChanged,
                )
            }
        }
        compose.waitUntil(10_000) { form.uiState.value.categories.isNotEmpty() }
        form.onCategoryChanged(form.uiState.value.categories.first { it.name == "Ăn uống" }.id)
        compose.waitForIdle()
        return form
    }
}
