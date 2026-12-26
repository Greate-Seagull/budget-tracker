package com.lichsu.budget_tracker

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.backup.BackupRepository
import com.lichsu.budget_tracker.data.backup.SampleData
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import com.lichsu.budget_tracker.data.repository.BudgetRepository
import com.lichsu.budget_tracker.data.repository.QuickEntryDraft
import com.lichsu.budget_tracker.data.repository.QuickEntryRepository
import com.lichsu.budget_tracker.data.repository.RoomCategoryRepository
import com.lichsu.budget_tracker.data.repository.RoomTransactionRepository
import com.lichsu.budget_tracker.ui.quickentry.QUICK_ENTRY_TAG
import com.lichsu.budget_tracker.ui.quickentry.QuickEntrySection
import com.lichsu.budget_tracker.ui.quickentry.QuickEntryViewModel
import com.lichsu.budget_tracker.ui.quickentry.fillFrom
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormScreen
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** F13 từ câu gõ vào tới dòng lưu trong Room. Luật tách câu và cho điểm đã test riêng trên JVM. */
class Tv1QuickEntryTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(DEFAULT_CATEGORIES).build()
    private val repository = QuickEntryRepository(db)
    private val today = LocalDate.of(2026, 12, 26)

    @After fun closeDatabase() = db.close()

    @Test fun sentenceBecomesACompleteDraft() = runBlocking {
        assertEquals(
            QuickEntryDraft(45_000, EXPENSE, categoryId("Ăn uống"), LocalDate.of(2026, 12, 25), "Phở"),
            repository.interpret("phở 45k hôm qua", today),
        )
    }

    @Test fun learnsFromNotesTheUserAlreadySaved() = runBlocking {
        assertEquals(null, repository.interpret("quỹ lớp 100k", today).categoryId)
        repeat(2) { db.transactionDao().insert(tx(categoryId("Học tập"), "Đóng quỹ lớp")) }
        val draft = repository.interpret("quỹ lớp 100k", today)
        assertEquals(categoryId("Học tập"), draft.categoryId)
        assertEquals(EXPENSE, draft.type)
    }

    // Biết là khoản thu mà không đoán được danh mục: để "Khác" của Thu, tránh Thu đi kèm một danh mục Chi.
    @Test fun knownTypeWithoutAGuessUsesTheDefaultCategoryOfThatType() = runBlocking {
        val draft = repository.interpret("thu 5 triệu tiền hàng", today)
        assertEquals(INCOME, draft.type)
        assertEquals(checkNotNull(db.categoryDao().findDefault(INCOME)).id, draft.categoryId)
    }

    @Test fun longNoteIsCutToWhatTheFormAccepts() = runBlocking {
        assertEquals(60, repository.interpret("45k " + "a".repeat(200), today).note.length)
    }

    // Dữ liệu mẫu là lịch sử hay dùng lúc demo: các câu quen thuộc phải ra đúng danh mục.
    @Test fun sampleDataHistoryGivesTheExpectedCategories() = runBlocking {
        assertTrue(BackupRepository(db, context).restore(SampleData.create(today)))
        mapOf(
            "đổ xăng 80k" to "Di chuyển", "tiền điện 310 nghìn" to "Nhà ở", "đi chợ 400k" to "Ăn uống",
            "lương 8tr5" to "Lương", "khám răng 300k" to "Sức khỏe", "mua áo 1tr2" to "Mua sắm",
        ).forEach { (text, category) -> assertEquals(text, categoryId(category), repository.interpret(text, today).categoryId) }
    }

    @Test fun typingFillsTheFormAndSavingStoresTheTransaction() {
        val form = showForm()
        compose.onNodeWithTag(QUICK_ENTRY_TAG).performTextInput("phở bò 1tr2 hôm qua")
        compose.onNodeWithTag(QUICK_ENTRY_TAG).performImeAction()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_filled)).assertIsDisplayed()

        with(form.uiState.value) {
            assertEquals("1200000", amountText)
            assertEquals("Phở bò", note)
            assertEquals("Ăn uống", selectedCategory?.name)
            assertEquals(LocalDate.now().minusDays(1), date)
        }
        // Chỉ điền hộ, chưa lưu gì cho tới khi người dùng bấm Lưu.
        assertEquals(0, savedTransactions().size)

        compose.onNodeWithText(context.getString(R.string.action_save)).performClick()
        compose.waitUntil(5_000) { savedTransactions().isNotEmpty() }
        with(savedTransactions().single()) {
            assertEquals(1_200_000L, amount)
            assertEquals(EXPENSE, type)
            assertEquals("Phở bò", note)
        }
    }

    @Test fun missingPartsAreReportedAndExistingInputIsKept() {
        val form = showForm()
        form.onAmountChanged("70000")
        compose.onNodeWithTag(QUICK_ENTRY_TAG).performTextInput("bún chả")
        compose.onNodeWithContentDescription(context.getString(R.string.tv1_quick_fill)).performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_no_amount)).assertIsDisplayed()
        assertEquals("70000", form.uiState.value.amountText)
        assertEquals("Bún chả", form.uiState.value.note)

        compose.onNodeWithTag(QUICK_ENTRY_TAG).performTextReplacement("linh tinh 20k")
        compose.onNodeWithTag(QUICK_ENTRY_TAG).performImeAction()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_no_category)).assertIsDisplayed()
        assertEquals("20000", form.uiState.value.amountText)
    }

    // Máy ảo không có dịch vụ nhận giọng nói nên thay Activity của Google bằng kết quả giả; phần còn lại là code thật.
    @Test fun spokenSentenceFillsTheForm() {
        val launched = mutableListOf<Intent>()
        val form = showForm { requestCode, intent ->
            launched += intent
            val spoken = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf("cà phê ba mươi nghìn", "cà phê"))
            dispatchResult(requestCode, Activity.RESULT_OK, spoken)
        }
        compose.onNodeWithContentDescription(context.getString(R.string.tv1_quick_speak)).performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_filled)).assertIsDisplayed()
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, launched.single().action)
        assertEquals("vi-VN", launched.single().getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals("30000", form.uiState.value.amountText)
        assertEquals("Cà phê", form.uiState.value.note)
    }

    @Test fun closingTheSpeechDialogChangesNothing() {
        val form = showForm { requestCode, _ -> dispatchResult(requestCode, Activity.RESULT_CANCELED, null) }
        compose.waitUntil(10_000) { form.uiState.value.categories.isNotEmpty() }
        val before = form.uiState.value
        compose.onNodeWithContentDescription(context.getString(R.string.tv1_quick_speak)).performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_hint)).assertIsDisplayed()
        assertEquals(before, form.uiState.value)
    }

    @Test fun deviceWithoutSpeechRecognitionShowsAMessage() {
        showForm { _, _ -> throw ActivityNotFoundException() }
        compose.onNodeWithContentDescription(context.getString(R.string.tv1_quick_speak)).performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_quick_no_speech)).assertIsDisplayed()
    }

    private fun showForm(
        onSpeech: ActivityResultRegistry.(Int, Intent) -> Unit = { _, _ -> error("không mong mở hộp thoại giọng nói") },
    ): TransactionFormViewModel {
        val form = TransactionFormViewModel(
            RoomTransactionRepository(db),
            RoomCategoryRepository(db.categoryDao()),
            BudgetRepository(db),
            SavedStateHandle(),
        )
        val quickEntry = QuickEntryViewModel(repository)
        val results = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) =
                    onSpeech(requestCode, input as Intent)
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides results) {
                MaterialTheme {
                    val state by form.uiState.collectAsState()
                    TransactionFormScreen(
                        uiState = state,
                        onSaved = form::save,
                        quickEntry = { QuickEntrySection(onFill = form::fillFrom, viewModel = quickEntry) },
                    )
                }
            }
        }
        return form
    }

    private fun savedTransactions() = runBlocking { db.transactionDao().observeAll().first() }.map { it.transaction }

    private suspend fun categoryId(name: String) = db.categoryDao().observeAll().first().first { it.name == name }.id

    private fun tx(categoryId: Long, note: String) =
        TransactionEntity(type = EXPENSE, amount = 100_000, categoryId = categoryId, date = today, note = note, createdAt = 0)
}
