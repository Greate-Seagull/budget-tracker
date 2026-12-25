package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import com.lichsu.budget_tracker.domain.BudgetChecker
import com.lichsu.budget_tracker.domain.BudgetStatus
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleDataTest {
    // Đủ 366 ngày của một năm nhuận: gồm mùng 1, 29/2, 31 và lúc ba tháng vắt qua hai năm.
    private val everyDay = generateSequence(LocalDate.of(2028, 1, 1)) { it.plusDays(1) }.take(366).toList()

    @Test fun emptyDataPassesTheSameCheckAsABackupFile() {
        val result = BackupManager.decodeAndValidate(BackupManager.encode(SampleData.empty()))
        assertEquals(BackupDecodeResult.Valid(SampleData.empty()), result)
    }

    @Test fun emptyDataKeepsOnlyTheBuiltInCategories() {
        val file = SampleData.empty()
        assertEquals(
            listOf("Ăn uống", "Di chuyển", "Mua sắm", "Nhà ở", "Giải trí", "Học tập", "Sức khỏe", "Khác"),
            file.categories.filter { it.type == EXPENSE }.map { it.name },
        )
        assertEquals(
            listOf("Lương", "Thưởng", "Trợ cấp", "Khác"),
            file.categories.filter { it.type == INCOME }.map { it.name },
        )
        assertTrue(file.transactions.isEmpty() && file.budgets.isEmpty() && file.recurringRules.isEmpty())
    }

    @Test fun sampleIsValidOnAnyDayOfTheYear() = everyDay.forEach { today ->
        val result = BackupManager.decodeAndValidate(BackupManager.encode(SampleData.create(today)))
        assertTrue("$today: $result", result is BackupDecodeResult.Valid)
    }

    @Test fun sampleCoversThisMonthAndTheTwoBeforeWithoutFutureDates() = everyDay.forEach { today ->
        val dates = SampleData.create(today).transactions.map { LocalDate.parse(it.date) }
        val thisMonth = YearMonth.from(today)
        assertEquals(
            "$today",
            setOf(thisMonth.minusMonths(2), thisMonth.minusMonths(1), thisMonth),
            dates.map { YearMonth.from(it) }.toSet(),
        )
        assertTrue("$today có giao dịch ở tương lai", dates.none { it > today })
    }

    @Test fun sampleTransactionsMatchTheTypeOfTheirCategoryAndUseEveryCategory() {
        val file = SampleData.create(LocalDate.of(2026, 12, 31))
        val typeOf = file.categories.associate { it.id to it.type }
        assertTrue(file.transactions.all { it.type == typeOf[it.categoryId] })
        assertTrue(file.recurringRules.all { it.type == typeOf[it.categoryId] })
        assertEquals(typeOf.keys, file.transactions.map { it.categoryId }.toSet())
    }

    // Dữ liệu mẫu để xem thử và quay video: ba màu của F05 phải thấy được dù nạp vào mùng 1.
    @Test fun sampleBudgetsShowAllThreeLevelsOnAnyDay() = everyDay.forEach { today ->
        val file = SampleData.create(today)
        val month = YearMonth.from(today).toString()
        val spent = file.transactions
            .filter { it.type == EXPENSE && it.date.startsWith(month) }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val levels = file.budgets
            .filter { it.categoryId != BudgetEntity.TOTAL_CATEGORY_ID }
            .map { BudgetChecker.check(spent[it.categoryId] ?: 0, it.limitAmount) }
        assertEquals("$today", BudgetStatus.entries.toSet(), levels.toSet())
        assertTrue(file.budgets.any { it.categoryId == BudgetEntity.TOTAL_CATEGORY_ID })
    }

    // RecurringProcessor chạy mỗi lần mở app: quy tắc mẫu phải coi như đã chạy cho tháng này,
    // và giao dịch nó sinh ra phải có sẵn, nếu không lần mở app sau số liệu tự thay đổi.
    @Test fun sampleRecurringRulesHaveAlreadyRunForThisMonth() = everyDay.forEach { today ->
        val file = SampleData.create(today)
        val month = YearMonth.from(today)
        assertTrue(file.recurringRules.isNotEmpty())
        file.recurringRules.forEach { rule ->
            assertEquals("$today", month.toString(), rule.lastGeneratedMonth)
            val date = month.atDay(rule.dayOfMonth).toString()
            assertEquals(
                "$today ${rule.note}",
                1,
                file.transactions.count { it.date == date && it.categoryId == rule.categoryId && it.amount == rule.amount },
            )
        }
    }
}
