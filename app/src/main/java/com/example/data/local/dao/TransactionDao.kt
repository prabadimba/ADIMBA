package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    fun observeTransactionsWithItems(): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    suspend fun getTransactionWithItems(transactionId: Long): TransactionWithItems?

    @Query("SELECT COUNT(*) FROM transactions WHERE createdAt >= :startOfDayMillis")
    suspend fun countTransactionsSince(startOfDayMillis: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE createdAt >= :startMillis AND createdAt < :endMillis")
    suspend fun countTransactionsBetween(startMillis: Long, endMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionItems(items: List<TransactionItemEntity>)

    @Query("DELETE FROM transaction_items WHERE transactionId = :transactionId")
    suspend fun deleteTransactionItems(transactionId: Long)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: Long)

    @Query("UPDATE transactions SET status = :status WHERE id = :transactionId")
    suspend fun updateTransactionStatus(transactionId: Long, status: String)

    @Query(
        "UPDATE transactions SET status = :completedStatus, cashReceived = totalAmount WHERE customerId = :customerId AND status = :unpaidStatus"
    )
    suspend fun markAllUnpaidPaidForCustomer(
        customerId: Long,
        completedStatus: String = TransactionStatus.COMPLETED,
        unpaidStatus: String = TransactionStatus.UNPAID
    )
}
