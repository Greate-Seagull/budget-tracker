package com.lichsu.budget_tracker

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.backup.BackupRepository
import com.lichsu.budget_tracker.data.backup.CsvExportRepository
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import com.lichsu.budget_tracker.data.settings.SettingsStore
import com.lichsu.budget_tracker.data.settings.ThemeMode
import com.lichsu.budget_tracker.data.settings.createSettingsDataStore
import com.lichsu.budget_tracker.ui.settings.SettingsScreen
import com.lichsu.budget_tracker.ui.settings.SettingsViewModel
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** F07 từ nút bấm trong Cài đặt tới tệp và câu báo. Hộp chọn tệp của hệ thống được thay bằng kết quả giả. */
class Tv1CsvExportScreenTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "tv1-export-screen.csv")
    private val messages = mutableListOf<String>()

    // Mọi câu truy vấn đi qua đây, nên test giữ được một câu lại để xoay màn hình đúng lúc đang xuất.
    private val queryThreads = Executors.newCachedThreadPool()
    @Volatile private var beforeQuery: () -> Unit = {}
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(DEFAULT_CATEGORIES)
        .setQueryExecutor { query -> queryThreads.execute { beforeQuery(); query.run() } }
        .build()

    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings = SettingsStore(
        createSettingsDataStore(settingsScope) { File(context.cacheDir, "tv1-export-screen.preferences_pb") },
    )

    @Before fun addTwoTransactions() = runBlocking {
        file.writeText("") // CreateDocument luôn tạo sẵn một tệp rỗng trước khi trả Uri về
        val category = db.categoryDao().observeAll().first().first { it.name == "Ăn uống" }
        listOf(45_000L, 30_000L).forEach { amount ->
            db.transactionDao().insert(
                TransactionEntity(
                    type = category.type, amount = amount, categoryId = category.id,
                    date = LocalDate.of(2026, 11, 30), note = "Phở", createdAt = 0,
                ),
            )
        }
    }

    @After fun cleanUp() {
        db.close()
        queryThreads.shutdown()
        settingsScope.cancel()
        file.delete()
    }

    @Test fun rotatingDuringExportStillWritesTheFileAndReportsOnce() {
        val exporting = CountDownLatch(1)
        val rotated = CountDownLatch(1)
        val screen = showSettings(Uri.fromFile(file)) {
            beforeQuery = {
                exporting.countDown()
                rotated.await()
            }
        }

        exportEverything()
        compose.waitUntil("đang đọc giao dịch để xuất", 5_000) { exporting.count == 0L }
        screen.emulateSavedInstanceStateRestore()
        rotated.countDown()

        compose.waitUntil("tệp CSV có nội dung", 5_000) { file.length() > 0 }
        compose.waitUntil("có câu báo kết quả", 5_000) { messages.isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf(context.getString(R.string.tv1_export_done, 2)), messages)
        assertEquals(3, file.readLines().size) // dòng tiêu đề + 2 giao dịch
    }

    @Test fun failedExportIsReported() {
        showSettings(Uri.parse("content://com.lichsu.budget_tracker.khong-co/x.csv"))

        exportEverything()

        compose.waitUntil("có câu báo kết quả", 5_000) { messages.isNotEmpty() }
        assertEquals(listOf(context.getString(R.string.tv1_export_failed)), messages)
    }

    private fun exportEverything() {
        compose.onNodeWithText(context.getString(R.string.tv1_settings_export_csv)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_export_all)).performClick()
        compose.onNodeWithText(context.getString(R.string.tv1_export_choose_file)).performClick()
    }

    /** [onFileChosen] chạy ngay trước khi hộp chọn tệp trả [chosen] về. ViewModel nằm ngoài màn hình như trong app thật. */
    private fun showSettings(chosen: Uri, onFileChosen: () -> Unit = {}): StateRestorationTester {
        val viewModel = SettingsViewModel(CsvExportRepository(db, context), BackupRepository(db, context), settings)
        val results = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    onFileChosen()
                    dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(chosen))
                }
            }
        }
        return StateRestorationTester(compose).apply {
            setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides results) {
                    MaterialTheme {
                        SettingsScreen(
                            themeMode = ThemeMode.SYSTEM,
                            onOpenCategories = {},
                            onOpenRecurring = {},
                            onMessage = { messages += it },
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }
}
