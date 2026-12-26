package com.lichsu.budget_tracker.domain

import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategorySuggesterTest {
    private val food = category(1, "Ăn uống", "food")
    private val transport = category(2, "Di chuyển", "transport")
    private val shopping = category(3, "Mua sắm", "shopping")
    private val home = category(4, "Nhà ở", "home")
    private val funCategory = category(5, "Giải trí", "entertainment")
    private val study = category(6, "Học tập", "education")
    private val health = category(7, "Sức khỏe", "health")
    private val otherExpense = category(8, "Khác", "other", isDefault = true)
    private val salary = category(9, "Lương", "salary", INCOME)
    private val otherIncome = category(12, "Khác", "other", INCOME, isDefault = true)
    private val all = listOf(
        food, transport, shopping, home, funCategory, study, health, otherExpense, salary, otherIncome,
    )

    private fun category(id: Long, name: String, icon: String, type: TransactionType = EXPENSE, isDefault: Boolean = false) =
        CategoryEntity(id = id, name = name, type = type, iconKey = icon, isDefault = isDefault)

    private fun suggest(
        note: String,
        history: List<NotedCategory> = emptyList(),
        type: TransactionType? = null,
        categories: List<CategoryEntity> = all,
    ) = CategorySuggester.suggest(note, type, categories, history)

    @Test fun keywordsWorkBeforeThereIsAnyHistory() {
        mapOf(
            "Phở bò" to food, "Đổ xăng" to transport, "Áo khoác" to shopping, "Tiền điện" to home,
            "Vé xem phim" to funCategory, "Mua giáo trình" to study, "Khám răng" to health, "Lương tháng 12" to salary,
        ).forEach { (note, expected) -> assertEquals(note, expected, suggest(note)) }
    }

    @Test fun unknownTextGivesNoSuggestion() {
        assertNull(suggest("Linh tinh"))
        assertNull(suggest(""))
    }

    @Test fun categoryNameInTheSentenceWins() {
        val coffee = category(20, "Cà phê", "coffee")
        assertEquals(coffee, suggest("Cà phê sáng", categories = all + coffee))
    }

    // Người dùng xếp cà phê vào Giải trí thì lần sau gợi ý Giải trí, dù từ khóa có sẵn nói Ăn uống.
    @Test fun ownHistoryBeatsBuiltInKeywords() {
        assertEquals(food, suggest("Cà phê"))
        assertEquals(funCategory, suggest("Cà phê", history = listOf(NotedCategory("Cà phê với nhóm", funCategory.id))))
    }

    @Test fun learnsWordsThatNoKeywordCovers() {
        val history = List(2) { NotedCategory("Quỹ lớp", study.id) }
        assertEquals(study, suggest("Đóng quỹ lớp", history))
    }

    // "Mua" nằm rải ở nhiều danh mục nên phiếu loãng; "thuốc" mới là từ quyết định.
    @Test fun commonWordsAreOutvotedBySpecificOnes() {
        val history = listOf(
            NotedCategory("Mua giáo trình", study.id),
            NotedCategory("Mua ba lô", shopping.id),
            NotedCategory("Mua thuốc", health.id),
        )
        assertEquals(health, suggest("Mua thuốc ho", history))
    }

    @Test fun oneWeakHintIsNotEnough() {
        assertNull(suggest("Mua cam", history = listOf(NotedCategory("Mua giáo trình", study.id))))
    }

    @Test fun equalVotesGiveNoSuggestion() {
        assertNull(suggest("Áo và sách"))
    }

    @Test fun typeLimitsTheCandidates() {
        assertEquals(study, suggest("Bán sách cũ"))
        assertNull(suggest("Bán sách cũ", type = INCOME))
        assertEquals(otherIncome, suggest("Bán sách cũ", type = INCOME, history = listOf(NotedCategory("Bán sách cũ", otherIncome.id))))
    }

    @Test fun textTypedWithoutAccentsStillMatches() {
        assertEquals(food, suggest("Pho bo"))
        assertEquals(salary, suggest("Luong thang 12"))
        assertEquals(study, suggest("Quy lop", history = List(2) { NotedCategory("Quỹ lớp", study.id) }))
    }

    // Có dấu thì so đúng dấu: "số lượng" không phải "lương".
    @Test fun accentsMatterWhenTheUserTypesThem() {
        assertNull(suggest("Đếm số lượng"))
    }

    @Test fun renamedCategoryKeepsItsKeywordsAndDeletedOneIsSkipped() {
        val renamed = food.copy(name = "Đồ ăn")
        assertEquals(renamed, suggest("Phở bò", categories = all - food + renamed))
        assertNull(suggest("Phở bò", categories = all - food))
    }

    @Test fun historyOfADeletedCategoryIsIgnored() {
        assertNull(suggest("Quỹ lớp", history = List(3) { NotedCategory("Quỹ lớp", 99) }))
    }
}
