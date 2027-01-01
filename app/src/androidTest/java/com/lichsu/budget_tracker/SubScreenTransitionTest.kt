package com.lichsu.budget_tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.repository.CategoryRepository
import com.lichsu.budget_tracker.ui.categories.CategoriesScreen
import com.lichsu.budget_tracker.ui.categories.CategoriesViewModel
import com.lichsu.budget_tracker.ui.recurring.RecurringScreen
import com.lichsu.budget_tracker.ui.recurring.RecurringViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** Hai màn mở từ Cài đặt, lúc đang trượt vào. */
class SubScreenTransitionTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(DEFAULT_CATEGORIES).build()

    @After fun closeDatabase() = db.close()

    // Lúc chuyển cảnh, Cài đặt nằm ngay dưới màn này. Ở đây thay Cài đặt bằng nền đỏ: còn thấy đỏ là bị nhìn xuyên.
    @Test fun recurringScreenHidesTheScreenBehindIt() {
        val viewModel = RecurringViewModel(db)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Red).testTag("man-hinh")) {
                    RecurringScreen(onBack = {}, viewModel = viewModel)
                }
            }
        }
        compose.onNodeWithText(context.getString(R.string.tv3_recurring)).assertExists()
        val pixels = compose.onNodeWithTag("man-hinh").captureToImage().toPixelMap()
        // Mép trái: không có chữ hay thẻ nào nằm ở đây, chỉ có nền.
        val seenThrough = (0 until pixels.height).any { y -> pixels[2, y] == Color.Red }
        assertFalse("Nhìn xuyên qua được màn Giao dịch lặp", seenThrough)
    }

    // Navigation giữ màn ở STARTED khi đang trượt. Dựng danh sách lúc đó làm hiệu ứng đứng lại khoảng 200 ms.
    @Test fun categoryListAppearsOnlyAfterTheScreenHasSlidIn() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val viewModel = CategoriesViewModel(CategoryRepository(db), SavedStateHandle())
        compose.runOnUiThread { screen.lifecycle.currentState = Lifecycle.State.STARTED }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                MaterialTheme { CategoriesScreen(onBack = {}, viewModel = viewModel) }
            }
        }
        compose.waitUntil("đã đọc xong danh mục", 5_000) { viewModel.uiState.value.loaded }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText(FIRST_CATEGORY).fetchSemanticsNodes().size)

        compose.runOnUiThread { screen.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText(FIRST_CATEGORY).assertExists()
    }

    private companion object {
        const val FIRST_CATEGORY = "Ăn uống"
    }
}
