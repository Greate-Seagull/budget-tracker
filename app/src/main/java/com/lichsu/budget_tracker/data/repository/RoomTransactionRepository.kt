package com.lichsu.budget_tracker.data.repository

import androidx.room.withTransaction
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import com.lichsu.budget_tracker.data.local.relation.TransactionWithCategory
import jakarta.inject.Inject
import kotlinx.coroutines.flow.Flow

class RoomTransactionRepository @Inject constructor(private val db: AppDatabase) {
    private val dao = db.transactionDao()

    suspend fun findById(id: Long): TransactionEntity? {
        return dao.findById(id)
    }

    suspend fun insert(transaction: TransactionEntity) =
        writeWithMatchingCategory(transaction) { dao.insert(transaction) }

    suspend fun update(transaction: TransactionEntity) =
        writeWithMatchingCategory(transaction) { dao.update(transaction) }

    private suspend fun writeWithMatchingCategory(
        transaction: TransactionEntity,
        write: suspend () -> Unit,
    ) = db.withTransaction {
        require(db.categoryDao().findById(transaction.categoryId)?.type == transaction.type)
        write()
    }

    suspend fun delete(transaction: TransactionEntity) {
        return dao.delete(transaction)
    }

    fun observeAll(): Flow<List<TransactionWithCategory>> {
        return dao.observeAll()
    }
}
