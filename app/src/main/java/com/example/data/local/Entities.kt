package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val customerName: String = "",
    val paymentMethod: String = "Tunai",
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double,
    val amountPaid: Double,
    val changeAmount: Double,
    val notes: String = "",
    val printStatus: String = PRINT_STATUS_PENDING,
    val printerName: String? = null,
    val renderedReceiptText: String = "",
    val paperWidthMm: Int = 58
) {
    companion object {
        const val PRINT_STATUS_PRINTED = "DICETAK"
        const val PRINT_STATUS_PENDING = "BELUM CETAK"
        const val PRINT_STATUS_FAILED = "GAGAL"
    }
}

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId")]
)
data class TransactionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val itemName: String,
    val quantity: Int,
    val unitPrice: Double,
    val lineTotal: Double
)

data class TransactionWithItems(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId"
    )
    val items: List<TransactionItemEntity>
)

@Entity(tableName = "quick_items")
data class QuickItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double,
    val category: String = "Umum"
)

@Entity(tableName = "receipt_templates")
data class ReceiptTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateName: String,
    val paperWidthMm: Int = 58,
    val headerTitle: String = "KEDAI MAJU JAYA",
    val headerSubtitle: String = "No. 10, Jalan Merdeka\nTel: 012-345 6789",
    val headerAlignment: String = ALIGN_CENTER,
    val headerDoubleSize: Boolean = true,
    val dividerStyle: String = DIVIDER_DASH,
    val showReceiptNumber: Boolean = true,
    val showDateTime: Boolean = true,
    val showCashierName: Boolean = true,
    val cashierName: String = "Juruwang 01",
    val showItemUnitPrice: Boolean = true,
    val currencySymbol: String = "RM",
    val taxPercent: Double = 0.0,
    val showTaxLine: Boolean = false,
    val totalBoldLarge: Boolean = true,
    val showPaymentDetail: Boolean = true,
    val footerMessage: String = "Terima kasih kerana berbelanja!\nBarang yang telah dibeli tidak boleh ditukar.",
    val footerAlignment: String = ALIGN_CENTER,
    val autoCutPaper: Boolean = false,
    val openCashDrawer: Boolean = false,
    val feedLinesAfterPrint: Int = 3,
    val copies: Int = 1,
    val isActive: Boolean = false
) {
    val charsPerLine: Int
        get() = if (paperWidthMm >= 80) 48 else 32

    companion object {
        const val ALIGN_CENTER = "CENTER"
        const val ALIGN_LEFT = "LEFT"

        const val DIVIDER_DASH = "DASH"
        const val DIVIDER_EQUALS = "EQUALS"
        const val DIVIDER_STAR = "STAR"
        const val DIVIDER_DOT = "DOT"
    }
}
