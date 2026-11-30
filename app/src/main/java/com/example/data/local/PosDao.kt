package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PosDao {
    // --- Transactions ---
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeTransactionsWithItems(): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :startMillis AND :endMillis ORDER BY timestamp DESC")
    fun observeTransactionsBetween(startMillis: Long, endMillis: Long): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionWithItems(id: Long): TransactionWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionItems(items: List<TransactionItemEntity>)

    @Transaction
    suspend fun insertTransactionWithItems(
        transaction: TransactionEntity,
        items: List<TransactionItemEntity>
    ): Long {
        val txId = insertTransaction(transaction)
        val linkedItems = items.map { it.copy(transactionId = txId) }
        insertTransactionItems(linkedItems)
        return txId
    }

    @Query("UPDATE transactions SET printStatus = :status, printerName = :printerName WHERE id = :id")
    suspend fun updatePrintStatus(id: Long, status: String, printerName: String?)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE timestamp >= :startOfDayMillis")
    fun observeTodayCount(startOfDayMillis: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(totalAmount), 0.0) FROM transactions WHERE timestamp >= :startOfDayMillis")
    fun observeTodayRevenue(startOfDayMillis: Long): Flow<Double>

    // --- Quick Catalog Items ---
    @Query("SELECT * FROM quick_items ORDER BY category ASC, name ASC")
    fun observeQuickItems(): Flow<List<QuickItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuickItem(item: QuickItemEntity): Long

    @Update
    suspend fun updateQuickItem(item: QuickItemEntity)

    @Delete
    suspend fun deleteQuickItem(item: QuickItemEntity)

    // --- Receipt Layout Templates ---
    @Query("SELECT * FROM receipt_templates ORDER BY id ASC")
    fun observeTemplates(): Flow<List<ReceiptTemplateEntity>>

    @Query("SELECT * FROM receipt_templates WHERE isActive = 1 LIMIT 1")
    fun observeActiveTemplate(): Flow<ReceiptTemplateEntity?>

    @Query("SELECT * FROM receipt_templates WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveTemplate(): ReceiptTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: ReceiptTemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: ReceiptTemplateEntity)

    @Query("UPDATE receipt_templates SET isActive = CASE WHEN id = :templateId THEN 1 ELSE 0 END")
    suspend fun setActiveTemplate(templateId: Long)

    @Query("DELETE FROM receipt_templates WHERE id = :templateId")
    suspend fun deleteTemplateById(templateId: Long)
}
