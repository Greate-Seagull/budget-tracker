package com.lichsu.budget_tracker.data.backup

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.recurring.RecurringRuleEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import java.time.LocalDate

/**
 * Truy vấn cho xuất CSV (F07), sao lưu và khôi phục (F08). Ngày lưu dạng epochDay nhờ Converters,
 * nên so sánh `date >= :start` là so sánh số, đúng thứ tự thời gian.
 * `:start IS NULL OR …`: truyền null là bỏ điều kiện, một câu dùng được cho cả "một tháng" lẫn "tất cả".
 */
@Dao
interface BackupDao {
    // ---- F07 ----

    // LEFT JOIN để giao dịch mất danh mục vẫn được xuất (ô Danh mục để trống) thay vì bị bỏ sót.
    @Query(
        """
        SELECT t.date AS date, t.type AS type, c.name AS categoryName, t.amount AS amount, t.note AS note
        FROM transactions AS t
        LEFT JOIN categories AS c ON c.id = t.categoryId
        WHERE (:start IS NULL OR t.date >= :start) AND (:end IS NULL OR t.date <= :end)
        ORDER BY t.date, t.id
        """,
    )
    suspend fun exportRows(start: LocalDate?, end: LocalDate?): List<CsvRow>

    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE (:start IS NULL OR date >= :start) AND (:end IS NULL OR date <= :end)
        """,
    )
    suspend fun countTransactions(start: LocalDate?, end: LocalDate?): Int

    // ---- F08: đọc, xóa, chèn cả bảng. Các hàm xóa chỉ gọi trong transaction của BackupRepository.restore. ----

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun allCategories(): List<CategoryEntity>

    @Query("SELECT * FROM transactions ORDER BY id")
    suspend fun allTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM budgets ORDER BY categoryId")
    suspend fun allBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM recurring_rules ORDER BY id")
    suspend fun allRecurringRules(): List<RecurringRuleEntity>

    @Query("DELETE FROM categories")
    suspend fun deleteCategories()

    @Query("DELETE FROM transactions")
    suspend fun deleteTransactions()

    @Query("DELETE FROM budgets")
    suspend fun deleteBudgets()

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteRecurringRules()

    @Insert
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert
    suspend fun insertBudgets(budgets: List<BudgetEntity>)

    @Insert
    suspend fun insertRecurringRules(rules: List<RecurringRuleEntity>)
}
