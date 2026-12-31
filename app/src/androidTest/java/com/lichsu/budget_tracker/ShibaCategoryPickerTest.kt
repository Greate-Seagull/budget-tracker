package com.lichsu.budget_tracker

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.data.repository.CategoryResult
import com.lichsu.budget_tracker.ui.categories.CategoryDialog
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.transactionform.components.CategoryPickerSheet
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class ShibaCategoryPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pickerSwitchesCategoryTypeAndShowsTheSavedSelection() {
        val incomeLabel = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.category_group_income)
        val food = CategoryUi(1L, "Ăn uống", TransactionType.EXPENSE, "food")
        val salary = CategoryUi(2L, "Lương", TransactionType.INCOME, "salary")
        compose.setContent {
            var type by remember { mutableStateOf(TransactionType.EXPENSE) }
            var selected by remember { mutableStateOf<Long?>(food.id) }
            MaterialTheme {
                CategoryPickerSheet(
                    categoriesByType = mapOf(TransactionType.EXPENSE to listOf(food), TransactionType.INCOME to listOf(salary)),
                    type = type,
                    selectedId = selected,
                    onTypeChanged = { type = it; selected = null },
                    onSelected = { selected = it },
                ) { open -> Button(onClick = open) { Text("Mở bộ chọn") } }
            }
        }

        compose.onNodeWithText("Mở bộ chọn").performClick()
        compose.onNode(hasText(food.name) and hasClickAction()).assertIsSelected()
        compose.onNodeWithText(incomeLabel).performClick()
        compose.onNode(hasText(food.name) and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText(salary.name).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Mở bộ chọn").performClick()
        compose.onNode(hasText(salary.name) and hasClickAction()).assertIsSelected()
    }

    @Test fun expenseCategoryDialogSavesTheChosenShibaIconKey() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var savedIcon: String? = null
        compose.setContent {
            MaterialTheme {
                CategoryDialog(
                    existing = null,
                    type = TransactionType.EXPENSE,
                    onDismiss = {},
                    onSave = { _, iconKey, _ ->
                        savedIcon = iconKey
                        CategoryResult.Success
                    },
                    onSaved = {},
                )
            }
        }

        compose.onNode(hasSetTextAction()).performTextReplacement("Gửi ngân hàng")
        val bank = compose.onNodeWithContentDescription(context.getString(R.string.category_icon_bank))
        bank.performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText(context.getString(R.string.tv1_save)).performClick()
        compose.runOnIdle { assertEquals("bank", savedIcon) }
    }
}
