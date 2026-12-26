package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    private val food = CategoryBackup(1, "Ăn uống", EXPENSE, "#008B8B", "food", isDefault = false)
    private val otherExpense = CategoryBackup(8, "Khác", EXPENSE, "#67718A", "other", isDefault = true)
    private val salary = CategoryBackup(9, "Lương", INCOME, "#008B8B", "salary", isDefault = false)
    private val otherIncome = CategoryBackup(12, "Khác", INCOME, "#67718A", "other", isDefault = true)
    private val lunch = TransactionBackup(5, EXPENSE, 45_000, food.id, "2026-11-05", "Phở \"bò\", trà\nđá", 1_700_000_000_000)
    private val pay = TransactionBackup(6, INCOME, 15_000_000, salary.id, "2026-11-01", "", 1_700_000_000_001)
    private val rent = RecurringRuleBackup(2, EXPENSE, 3_000_000, otherExpense.id, "Tiền nhà", 31, "2026-11")

    /** Tệp đúng. Mỗi test hỏng chỉ đổi một chỗ của tệp này, nên biết chắc chỗ đó làm tệp bị từ chối. */
    private val valid = BackupFile(
        version = 1,
        categories = listOf(food, otherExpense, salary, otherIncome),
        transactions = listOf(lunch, pay),
        budgets = listOf(BudgetBackup(0, 10_000_000), BudgetBackup(food.id, 2_000_000)),
        recurringRules = listOf(rent),
    )

    // ---- Sao lưu rồi đọc lại ----

    @Test fun encodedFileDecodesToSameData() {
        assertValid(valid, BackupManager.encode(valid))
    }

    @Test fun emptyTablesAreStillWrittenAndValid() {
        val file = valid.copy(transactions = emptyList(), budgets = emptyList(), recurringRules = emptyList())
        val json = BackupManager.encode(file)
        assertTrue(json, json.contains("\"recurringRules\""))
        assertValid(file, json)
    }

    @Test fun fileUsesReadableVersionDateAndType() {
        val json = BackupManager.encode(valid)
        listOf("\"version\": 1", "\"date\": \"2026-11-05\"", "\"type\": \"EXPENSE\"", "Ăn uống").forEach {
            assertTrue("Thiếu $it trong $json", json.contains(it))
        }
    }

    @Test fun fileWithoutRecurringRulesIsValid() {
        // Đúng ba phần SPEC F08 nêu: danh mục, giao dịch, hạn mức.
        val json = """
            {"version":1,
             "categories":[
               {"id":8,"name":"Khác","type":"EXPENSE","colorHex":"#67718A","iconKey":"other","isDefault":true},
               {"id":12,"name":"Khác","type":"INCOME","colorHex":"#67718A","iconKey":"other","isDefault":true}],
             "transactions":[],"budgets":[]}
        """
        assertValid(BackupFile(1, listOf(otherExpense, otherIncome), emptyList(), emptyList(), emptyList()), json)
    }

    @Test fun byteOrderMarkAddedByTextEditorIsIgnored() {
        assertValid(valid, "\uFEFF" + BackupManager.encode(valid))
    }

    // Form giao dịch hiện cho lưu giao dịch Chi với danh mục Thu; tệp app tự tạo ra phải khôi phục được.
    @Test fun transactionTypeMayDifferFromCategoryType() {
        val file = valid.copy(transactions = listOf(lunch.copy(categoryId = salary.id)))
        assertValid(file, BackupManager.encode(file))
    }

    @Test fun largestAllowedAmountIsValid() {
        val file = valid.copy(transactions = listOf(lunch.copy(amount = 100_000_000_000)))
        assertValid(file, BackupManager.encode(file))
    }

    // ---- Không đọc được thành BackupFile ----

    @Test fun textThatIsNotJsonIsInvalid() {
        listOf("", "xin chào", "Ngày,Loại,Danh mục\r\n", "[]", "null", "{}", "{\"version\":1").forEach {
            assertTrue("Phải từ chối: $it", BackupManager.decodeAndValidate(it) is BackupDecodeResult.Invalid)
        }
    }

    @Test fun missingTopLevelFieldIsInvalid() {
        val root = Json.parseToJsonElement(BackupManager.encode(valid)).jsonObject
        listOf("version", "categories", "transactions", "budgets").forEach { key ->
            assertInvalid(JsonObject(root - key).toString(), key)
        }
    }

    @Test fun pausedRecurringRuleSurvivesBackup() {
        val paused = valid.copy(recurringRules = valid.recurringRules.map { it.copy(enabled = false) })
        assertValid(paused, BackupManager.encode(paused))
    }

    @Test fun missingFieldInsideARowIsInvalid() {
        val root = Json.parseToJsonElement(BackupManager.encode(valid)).jsonObject
        listOf("categories", "transactions", "budgets", "recurringRules").forEach { table ->
            val row = root.getValue(table).jsonArray.first().jsonObject
            row.keys.forEach { key ->
                val broken = root + (table to JsonArray(listOf(JsonObject(row - key))))
                assertInvalid(JsonObject(broken).toString(), key)
            }
        }
    }

    @Test fun wrongValueTypeIsInvalid() {
        val json = BackupManager.encode(valid)
        assertInvalid(json.replaceOnce("\"amount\": 45000", "\"amount\": 45000.5"))
        assertInvalid(json.replaceOnce("\"amount\": 45000", "\"amount\": null"))
        assertInvalid(json.replaceOnce("\"type\": \"EXPENSE\"", "\"type\": \"CHI\""), "CHI")
    }

    // ---- Đọc được nhưng nội dung sai ----

    @Test fun otherVersionIsInvalid() {
        assertInvalid(valid.copy(version = 2), "version")
        assertInvalid(valid.copy(version = 0), "version")
    }

    @Test fun amountOutOfRangeIsInvalid() {
        listOf(-45_000L, 0L, 100_000_000_001L).forEach { amount ->
            assertInvalid(valid.copy(transactions = listOf(lunch.copy(amount = amount))), "Số tiền")
            assertInvalid(valid.copy(recurringRules = listOf(rent.copy(amount = amount))), "Số tiền")
        }
    }

    @Test fun badDateIsInvalid() {
        listOf("05/11/2026", "2026-02-30", "2026-11-5", "").forEach {
            assertInvalid(valid.copy(transactions = listOf(lunch.copy(date = it))))
        }
    }

    @Test fun duplicateOrNonPositiveIdIsInvalid() {
        assertInvalid(valid.copy(categories = valid.categories + salary.copy(id = food.id)), "danh mục")
        assertInvalid(valid.copy(transactions = listOf(lunch, pay.copy(id = lunch.id))), "giao dịch")
        assertInvalid(valid.copy(budgets = listOf(BudgetBackup(1, 5), BudgetBackup(1, 6))), "hạn mức")
        assertInvalid(valid.copy(recurringRules = listOf(rent, rent)), "lặp")
        // Room coi id 0 là "chưa có id" và tự sinh id khác, làm lệch liên kết.
        assertInvalid(valid.copy(categories = valid.categories + salary.copy(id = 0)), "danh mục")
        assertInvalid(valid.copy(transactions = listOf(lunch.copy(id = 0))), "giao dịch")
        assertInvalid(valid.copy(recurringRules = listOf(rent.copy(id = -1))), "lặp")
    }

    @Test fun unknownCategoryIsInvalid() {
        assertInvalid(valid.copy(transactions = listOf(lunch.copy(categoryId = 99))), "99")
        assertInvalid(valid.copy(budgets = listOf(BudgetBackup(99, 1_000))), "99")
        assertInvalid(valid.copy(recurringRules = listOf(rent.copy(categoryId = 99))), "99")
    }

    @Test fun budgetMustBePositiveAndBelongToExpenseCategory() {
        assertInvalid(valid.copy(budgets = listOf(BudgetBackup(0, 0))), "Hạn mức")
        assertInvalid(valid.copy(budgets = listOf(BudgetBackup(food.id, -1))), "Hạn mức")
        assertInvalid(valid.copy(budgets = listOf(BudgetBackup(salary.id, 1_000))), "danh mục chi")
    }

    @Test fun blankCategoryNameIsInvalid() {
        assertInvalid(valid.copy(categories = valid.categories + food.copy(id = 20, name = "  ")), "Tên")
    }

    @Test fun eachTypeNeedsExactlyOneDefaultCategory() {
        assertInvalid(valid.copy(categories = listOf(food, otherExpense, salary), transactions = listOf(lunch)), "INCOME")
        assertInvalid(valid.copy(categories = valid.categories + otherExpense.copy(id = 20)), "EXPENSE")
    }

    @Test fun badRecurringDayOrMonthIsInvalid() {
        listOf(0, 32).forEach { assertInvalid(valid.copy(recurringRules = listOf(rent.copy(dayOfMonth = it))), "Ngày") }
        listOf("2026-13", "11/2026", "").forEach {
            assertInvalid(valid.copy(recurringRules = listOf(rent.copy(lastGeneratedMonth = it))))
        }
        val neverRun = valid.copy(recurringRules = listOf(rent.copy(lastGeneratedMonth = null)))
        assertValid(neverRun, BackupManager.encode(neverRun))
    }

    // ---- Đọc từ luồng ----

    @Test fun streamIsDecodedAsUtf8() {
        val bytes = BackupManager.encode(valid).toByteArray(Charsets.UTF_8)
        assertEquals(BackupDecodeResult.Valid(valid), BackupManager.decode(bytes.inputStream()))
        assertEquals(BackupDecodeResult.Valid(valid), BackupManager.decode(bytes.inputStream(), maxBytes = bytes.size))
    }

    @Test fun tooLargeFileIsInvalid() {
        val bytes = BackupManager.encode(valid).toByteArray(Charsets.UTF_8)
        val result = BackupManager.decode(bytes.inputStream(), maxBytes = bytes.size - 1)
        assertTrue("$result", result is BackupDecodeResult.Invalid && result.reason.contains("lớn"))
    }

    // ---- Bù danh mục "Khác" khi sao lưu ----

    @Test fun completeCategoriesAreKeptAsIs() {
        assertEquals(valid.categories, BackupManager.withDefaultCategories(valid.categories))
    }

    @Test fun missingDefaultCategoriesAreAddedWithNewIds() {
        val result = BackupManager.withDefaultCategories(listOf(food, salary))
        assertEquals(listOf(food, salary), result.take(2))
        assertEquals(listOf(EXPENSE, INCOME), result.drop(2).map { it.type })
        assertTrue(result.drop(2).all { it.isDefault && it.name == "Khác" })
        assertEquals(4, result.map { it.id }.toSet().size)
        assertEquals(2, BackupManager.withDefaultCategories(emptyList()).size)
    }

    @Test fun existingCategoryNamedOtherBecomesDefaultInsteadOfDuplicate() {
        val handMade = otherExpense.copy(isDefault = false)
        assertEquals(
            listOf(food, otherExpense, otherIncome),
            BackupManager.withDefaultCategories(listOf(food, handMade, otherIncome)),
        )
    }

    // ---- Tiện ích ----

    private fun assertValid(expected: BackupFile, json: String) =
        assertEquals(BackupDecodeResult.Valid(expected), BackupManager.decodeAndValidate(json))

    private fun assertInvalid(file: BackupFile, reason: String = "") = assertInvalid(BackupManager.encode(file), reason)

    /** Kiểm cả lý do, để chắc tệp bị từ chối vì đúng chỗ đang thử chứ không vì lỗi khác. */
    private fun assertInvalid(json: String, reason: String = "") {
        val result = BackupManager.decodeAndValidate(json)
        assertTrue("Phải từ chối vì “$reason”, thực tế: $result", result is BackupDecodeResult.Invalid && result.reason.contains(reason))
    }

    private fun String.replaceOnce(old: String, new: String): String =
        replaceFirst(old, new).also { assertNotEquals("Không thấy $old để thay", this, it) }
}
