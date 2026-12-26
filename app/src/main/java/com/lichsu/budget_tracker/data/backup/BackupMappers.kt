package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.recurring.RecurringRuleEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import java.time.LocalDate

// Đổi qua lại giữa entity của Room và lớp trong tệp sao lưu (F08).
// toEntity() chỉ gọi sau khi BackupManager đã kiểm, nên LocalDate.parse ở đây không còn lỗi.

internal fun CategoryEntity.toBackup() = CategoryBackup(id, name, type, colorHex, iconKey, isDefault)

internal fun CategoryBackup.toEntity() = CategoryEntity(id, name, type, colorHex, iconKey, isDefault)

internal fun TransactionEntity.toBackup() =
    TransactionBackup(id, type, amount, categoryId, date.toString(), note, createdAt)

internal fun TransactionBackup.toEntity() =
    TransactionEntity(id, type, amount, categoryId, LocalDate.parse(date), note, createdAt)

internal fun BudgetEntity.toBackup() = BudgetBackup(categoryId, limitAmount)

internal fun BudgetBackup.toEntity() = BudgetEntity(categoryId, limitAmount)

internal fun RecurringRuleEntity.toBackup() =
    RecurringRuleBackup(id, type, amount, categoryId, note, dayOfMonth, lastGeneratedMonth, enabled)

internal fun RecurringRuleBackup.toEntity() =
    RecurringRuleEntity(id, type, amount, categoryId, note, dayOfMonth, lastGeneratedMonth, enabled)
