package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Nội dung tệp sao lưu JSON (F08). Dùng lớp riêng thay vì serialize thẳng entity của Room: entity đổi theo
 * phiên bản DB, còn định dạng tệp phải giữ nguyên để tệp cũ vẫn đọc được.
 *
 * Trường không có giá trị mặc định là trường bắt buộc: tệp thiếu nó thì kotlinx.serialization báo lỗi.
 */
@Serializable
data class BackupFile(
    val version: Int,
    val categories: List<CategoryBackup>,
    val transactions: List<TransactionBackup>,
    val budgets: List<BudgetBackup>,
    // SPEC F08 chỉ kể ba phần trên, nên tệp không có phần này vẫn hợp lệ. App luôn ghi nó ra: khôi phục phải xóa
    // hết danh mục, khóa ngoại CASCADE xóa luôn quy tắc lặp, không sao lưu thì người dùng mất các quy tắc đó.
    val recurringRules: List<RecurringRuleBackup> = emptyList(),
)

@Serializable
data class CategoryBackup(
    val id: Long,
    val name: String,
    val type: TransactionType, // ghi bằng tên enum: "EXPENSE" / "INCOME"
    val colorHex: String,
    val iconKey: String,
    val isDefault: Boolean,
)

@Serializable
data class TransactionBackup(
    val id: Long,
    val type: TransactionType,
    val amount: Long,
    val categoryId: Long,
    val date: String, // yyyy-MM-dd, để người mở tệp đọc được (DB lưu số ngày epochDay)
    val note: String,
    val createdAt: Long,
)

@Serializable
data class BudgetBackup(
    val categoryId: Long, // 0 = hạn mức tổng
    val limitAmount: Long,
)

@Serializable
@OptIn(ExperimentalSerializationApi::class)
data class RecurringRuleBackup(
    val id: Long,
    val type: TransactionType,
    val amount: Long,
    val categoryId: Long,
    val note: String,
    val dayOfMonth: Int,
    val lastGeneratedMonth: String?, // yyyy-MM, null = chưa tạo giao dịch lần nào
    @EncodeDefault(EncodeDefault.Mode.NEVER) val enabled: Boolean = true,
)
