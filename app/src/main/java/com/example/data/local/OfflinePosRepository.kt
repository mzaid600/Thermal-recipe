package com.example.data.local

import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class OfflinePosRepository(
    private val dao: PosDao,
    private val printerPreferences: PrinterPreferences
) {
    val transactions: Flow<List<TransactionWithItems>> = dao.observeTransactionsWithItems()
    val quickItems: Flow<List<QuickItemEntity>> = dao.observeQuickItems()
    val templates: Flow<List<ReceiptTemplateEntity>> = dao.observeTemplates()
    val activeTemplate: Flow<ReceiptTemplateEntity?> = dao.observeActiveTemplate()
    val lastSavedPrinter: Flow<SavedPrinterInfo?> = printerPreferences.lastSavedPrinter

    fun observeTodayCount(): Flow<Int> = dao.observeTodayCount(startOfTodayMillis())

    fun observeTodayRevenue(): Flow<Double> = dao.observeTodayRevenue(startOfTodayMillis())

    fun observeTransactionsBetween(startMillis: Long, endMillis: Long): Flow<List<TransactionWithItems>> =
        dao.observeTransactionsBetween(startMillis, endMillis)

    suspend fun saveTransaction(
        transaction: TransactionEntity,
        items: List<TransactionItemEntity>
    ): Long {
        return dao.insertTransactionWithItems(transaction, items)
    }

    suspend fun updatePrintStatus(id: Long, status: String, printerName: String?) {
        dao.updatePrintStatus(id, status, printerName)
    }

    suspend fun deleteTransaction(id: Long) {
        dao.deleteTransactionById(id)
    }

    suspend fun getTransaction(id: Long): TransactionWithItems? {
        return dao.getTransactionWithItems(id)
    }

    suspend fun addQuickItem(item: QuickItemEntity): Long = dao.insertQuickItem(item)

    suspend fun updateQuickItem(item: QuickItemEntity) = dao.updateQuickItem(item)

    suspend fun deleteQuickItem(item: QuickItemEntity) = dao.deleteQuickItem(item)

    suspend fun getActiveTemplate(): ReceiptTemplateEntity {
        return dao.getActiveTemplate() ?: ReceiptTemplateEntity(
            templateName = "Resit Kedai 58mm",
            isActive = true
        )
    }

    suspend fun saveTemplate(template: ReceiptTemplateEntity): Long {
        return if (template.id == 0L) {
            val id = dao.insertTemplate(template)
            if (template.isActive) dao.setActiveTemplate(id)
            id
        } else {
            dao.updateTemplate(template)
            if (template.isActive) dao.setActiveTemplate(template.id)
            template.id
        }
    }

    suspend fun activateTemplate(templateId: Long) {
        dao.setActiveTemplate(templateId)
    }

    suspend fun deleteTemplate(templateId: Long) {
        dao.deleteTemplateById(templateId)
    }

    suspend fun saveLastPrinter(name: String, address: String) {
        printerPreferences.saveLastPrinter(name, address)
    }

    suspend fun clearLastPrinter() {
        printerPreferences.clearLastPrinter()
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
