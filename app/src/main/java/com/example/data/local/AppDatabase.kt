package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TransactionEntity::class,
        TransactionItemEntity::class,
        QuickItemEntity::class,
        ReceiptTemplateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun posDao(): PosDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "resit_termal_offline.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .addCallback(SeedDatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class SeedDatabaseCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                seedDefaults()
            }

            override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                super.onDestructiveMigration(db)
                seedDefaults()
            }

            private fun seedDefaults() {
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        val dao = database.posDao()
                        dao.insertTemplate(
                            ReceiptTemplateEntity(
                                templateName = "Resit Kedai 58mm",
                                paperWidthMm = 58,
                                headerTitle = "KEDAI BERKAT JAYA",
                                headerSubtitle = "No. 18, Jalan Merdeka, KL\nTel: 012-345 6789",
                                headerAlignment = ReceiptTemplateEntity.ALIGN_CENTER,
                                headerDoubleSize = true,
                                dividerStyle = ReceiptTemplateEntity.DIVIDER_DASH,
                                showReceiptNumber = true,
                                showDateTime = true,
                                showCashierName = true,
                                cashierName = "Juruwang Utama",
                                showItemUnitPrice = true,
                                currencySymbol = "RM",
                                taxPercent = 0.0,
                                showTaxLine = false,
                                totalBoldLarge = true,
                                showPaymentDetail = true,
                                footerMessage = "Terima kasih kerana berbelanja!\nSemoga hari anda ceria.",
                                footerAlignment = ReceiptTemplateEntity.ALIGN_CENTER,
                                autoCutPaper = false,
                                openCashDrawer = false,
                                feedLinesAfterPrint = 3,
                                copies = 1,
                                isActive = true
                            )
                        )
                        dao.insertTemplate(
                            ReceiptTemplateEntity(
                                templateName = "Resit Lengkap 80mm",
                                paperWidthMm = 80,
                                headerTitle = "PASAR MINI SERBA ADA",
                                headerSubtitle = "Lot 4, Kompleks Niaga\nTel: 011-2233 4455 | IG: @serbaada.my",
                                headerAlignment = ReceiptTemplateEntity.ALIGN_CENTER,
                                headerDoubleSize = true,
                                dividerStyle = ReceiptTemplateEntity.DIVIDER_EQUALS,
                                showReceiptNumber = true,
                                showDateTime = true,
                                showCashierName = true,
                                cashierName = "Juruwang 01",
                                showItemUnitPrice = true,
                                currencySymbol = "RM",
                                taxPercent = 6.0,
                                showTaxLine = true,
                                totalBoldLarge = true,
                                showPaymentDetail = true,
                                footerMessage = "Terima kasih atas sokongan anda.\nBarang yang telah dibeli tidak boleh dipulangkan.",
                                footerAlignment = ReceiptTemplateEntity.ALIGN_CENTER,
                                autoCutPaper = true,
                                openCashDrawer = false,
                                feedLinesAfterPrint = 4,
                                copies = 1,
                                isActive = false
                            )
                        )
                        val starterItems = listOf(
                            QuickItemEntity(name = "Kopi Ais Kaw", price = 4.50, category = "Minuman"),
                            QuickItemEntity(name = "Teh Tarik Panas", price = 3.00, category = "Minuman"),
                            QuickItemEntity(name = "Air Mineral 600ml", price = 2.00, category = "Minuman"),
                            QuickItemEntity(name = "Nasi Lemak Ayam", price = 9.50, category = "Makanan"),
                            QuickItemEntity(name = "Roti Bakar Kaya", price = 4.00, category = "Makanan"),
                            QuickItemEntity(name = "Mi Goreng Mamak", price = 7.50, category = "Makanan")
                        )
                        starterItems.forEach { dao.insertQuickItem(it) }
                    }
                }
            }
        }
    }
}
