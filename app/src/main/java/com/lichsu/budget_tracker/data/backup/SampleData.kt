package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Hai bộ dữ liệu có sẵn cho màn Cài đặt: [empty] cho "Xóa toàn bộ dữ liệu", [create] cho "Nạp dữ liệu mẫu".
 * Cả hai có dạng [BackupFile] để ghi bằng đúng đường [BackupRepository.restore] của F08: một transaction,
 * lỗi giữa chừng thì dữ liệu cũ còn nguyên. Không import android.* để test bằng JUnit trên JVM.
 */
object SampleData {
    private const val FOOD = 1L
    private const val TRANSPORT = 2L
    private const val SHOPPING = 3L
    private const val HOME = 4L
    private const val FUN = 5L
    private const val STUDY = 6L
    private const val HEALTH = 7L
    private const val OTHER_EXPENSE = 8L
    private const val SALARY = 9L
    private const val BONUS = 10L
    private const val ALLOWANCE = 11L
    private const val OTHER_INCOME = 12L

    // Giống hệt danh mục lúc cài app lần đầu (seedCategories + backfillCategoryDefaults);
    // Tv1BackupTest so với DB mới tạo nên hai bên lệch nhau là test đỏ.
    private val categories = listOf(
        CategoryBackup(FOOD, "Ăn uống", EXPENSE, "#008B8B", "food", false),
        CategoryBackup(TRANSPORT, "Di chuyển", EXPENSE, "#5076C8", "transport", false),
        CategoryBackup(SHOPPING, "Mua sắm", EXPENSE, "#A95691", "shopping", false),
        CategoryBackup(HOME, "Nhà ở", EXPENSE, "#CA7139", "home", false),
        CategoryBackup(FUN, "Giải trí", EXPENSE, "#7662B6", "entertainment", false),
        CategoryBackup(STUDY, "Học tập", EXPENSE, "#448364", "education", false),
        CategoryBackup(HEALTH, "Sức khỏe", EXPENSE, "#C85863", "health", false),
        CategoryBackup(OTHER_EXPENSE, "Khác", EXPENSE, "#67718A", "other", true),
        CategoryBackup(SALARY, "Lương", INCOME, "#008B8B", "salary", false),
        CategoryBackup(BONUS, "Thưởng", INCOME, "#7662B6", "bonus", false),
        CategoryBackup(ALLOWANCE, "Trợ cấp", INCOME, "#5076C8", "allowance", false),
        CategoryBackup(OTHER_INCOME, "Khác", INCOME, "#67718A", "other", true),
    )
    private val typeOf: Map<Long, TransactionType> = categories.associate { it.id to it.type }

    /** Một khoản trong tháng. [day] không quá 28 để tháng nào cũng có ngày đó. */
    private class Entry(val day: Int, val categoryId: Long, val amount: Long, val note: String)

    // Khoản cố định, đồng thời là quy tắc lặp (F09). Đều vào mùng 1: quy tắc chạy ngay đầu tháng,
    // nên hôm nay là ngày nào thì khoản của tháng này cũng đã có, không phải ngày ở tương lai.
    private val monthly = listOf(
        Entry(1, SALARY, 8_500_000, "Lương tháng"),
        Entry(1, HOME, 3_000_000, "Tiền nhà"),
        Entry(1, HOME, 220_000, "Internet"),
    )

    private val twoMonthsAgo = listOf(
        Entry(2, FOOD, 45_000, "Phở bò"),
        Entry(3, TRANSPORT, 80_000, "Đổ xăng"),
        Entry(5, FOOD, 410_000, "Đi chợ đầu tuần"),
        Entry(6, HOME, 285_000, "Tiền điện"),
        Entry(8, SHOPPING, 350_000, "Áo khoác"),
        Entry(10, ALLOWANCE, 1_000_000, "Bố mẹ gửi"),
        Entry(11, FUN, 95_000, "Xem phim"),
        Entry(13, FOOD, 65_000, "Cơm gà, trà đá"),
        Entry(15, STUDY, 240_000, "Mua giáo trình"),
        Entry(17, TRANSPORT, 80_000, "Đổ xăng"),
        Entry(19, FOOD, 390_000, "Đi chợ"),
        Entry(21, HEALTH, 150_000, "Mua thuốc"),
        Entry(23, OTHER_EXPENSE, 200_000, "Mừng cưới bạn"),
        Entry(25, OTHER_INCOME, 300_000, "Bán sách cũ"),
        Entry(27, FOOD, 180_000, "Lẩu cuối tháng"),
    )

    private val lastMonth = listOf(
        Entry(2, FOOD, 50_000, "Bún chả"),
        Entry(4, FOOD, 430_000, "Đi chợ đầu tuần"),
        Entry(5, TRANSPORT, 80_000, "Đổ xăng"),
        Entry(6, HOME, 310_000, "Tiền điện"),
        Entry(8, FUN, 120_000, "Cà phê với nhóm"),
        Entry(10, ALLOWANCE, 1_000_000, "Bố mẹ gửi"),
        Entry(12, SHOPPING, 520_000, "Giày thể thao"),
        Entry(14, HEALTH, 300_000, "Khám răng"),
        Entry(15, BONUS, 1_500_000, "Thưởng dự án"),
        Entry(16, FOOD, 70_000, "Bánh mì, cà phê"),
        Entry(18, TRANSPORT, 150_000, "Thay nhớt xe"),
        Entry(20, FOOD, 420_000, "Đi chợ"),
        Entry(22, STUDY, 180_000, "In báo cáo"),
        Entry(25, OTHER_EXPENSE, 100_000, "Ủng hộ quỹ lớp"),
        Entry(27, FOOD, 210_000, "Ăn tối gia đình"),
    )

    private val thisMonth = listOf(
        Entry(1, STUDY, 650_000, "Khóa học tiếng Anh"),
        Entry(1, FOOD, 55_000, "Bún bò"),
        Entry(1, SHOPPING, 120_000, "Đồ dùng nhà bếp"),
        Entry(3, FOOD, 400_000, "Đi chợ đầu tuần"),
        Entry(4, TRANSPORT, 80_000, "Đổ xăng"),
        Entry(6, HOME, 295_000, "Tiền điện"),
        Entry(7, FOOD, 68_000, "Cơm tấm, nước mía"),
        Entry(9, FUN, 150_000, "Vé hòa nhạc"),
        Entry(10, ALLOWANCE, 1_000_000, "Bố mẹ gửi"),
        Entry(12, SHOPPING, 390_000, "Ba lô"),
        Entry(14, FOOD, 415_000, "Đi chợ"),
        Entry(16, TRANSPORT, 80_000, "Đổ xăng"),
        Entry(18, HEALTH, 120_000, "Vitamin"),
        Entry(20, FOOD, 175_000, "Sinh nhật bạn"),
        Entry(22, OTHER_EXPENSE, 90_000, "Cắt tóc"),
        Entry(24, FOOD, 385_000, "Đi chợ"),
    )

    // Chọn theo các khoản mùng 1 ở trên để ngày nào cũng thấy đủ ba mức của F05:
    // Học tập vượt, Nhà ở cảnh báo (từ 80%), Ăn uống và Mua sắm bình thường.
    private val budgets = listOf(
        BudgetBackup(BudgetEntity.TOTAL_CATEGORY_ID, 9_000_000),
        BudgetBackup(FOOD, 2_500_000),
        BudgetBackup(SHOPPING, 1_000_000),
        BudgetBackup(HOME, 3_800_000),
        BudgetBackup(STUDY, 500_000),
    )

    /** App như lúc mới cài: 12 danh mục có sẵn, không có gì khác. */
    fun empty() = BackupFile(
        version = BackupManager.VERSION,
        categories = categories,
        transactions = emptyList(),
        budgets = emptyList(),
    )

    /**
     * Ba tháng tính đến [today] (không có ngày ở tương lai), vài hạn mức và ba giao dịch lặp.
     * Nhận [today] thay vì tự gọi LocalDate.now() để test được mọi ngày trong năm.
     */
    fun create(today: LocalDate): BackupFile {
        val month = YearMonth.from(today)
        val entries = listOf(month.minusMonths(2) to twoMonthsAgo, month.minusMonths(1) to lastMonth, month to thisMonth)
            .flatMap { (m, list) -> (monthly + list).map { m.atDay(it.day) to it } }
            .filter { (date, _) -> date <= today }

        return empty().copy(
            transactions = entries.mapIndexed { index, (date, entry) ->
                TransactionBackup(
                    id = index + 1L,
                    type = typeOf.getValue(entry.categoryId),
                    amount = entry.amount,
                    categoryId = entry.categoryId,
                    date = date.toString(),
                    note = entry.note,
                    // Trong cùng một ngày, khoản đứng sau trong danh sách được coi là ghi sau.
                    createdAt = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + index,
                )
            },
            budgets = budgets,
            recurringRules = monthly.mapIndexed { index, entry ->
                RecurringRuleBackup(
                    id = index + 1L,
                    type = typeOf.getValue(entry.categoryId),
                    amount = entry.amount,
                    categoryId = entry.categoryId,
                    note = entry.note,
                    dayOfMonth = entry.day,
                    // Khoản của tháng này đã có ở trên: đánh dấu để RecurringProcessor không tạo thêm lần nữa.
                    lastGeneratedMonth = month.toString(),
                )
            },
        )
    }
}
