package com.talhaluxury.talhakhata.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.talhaluxury.talhakhata.data.local.dao.BusinessExpenseDao
import com.talhaluxury.talhakhata.data.local.dao.BusinessSettingsDao
import com.talhaluxury.talhakhata.data.local.dao.CashMovementDao
import com.talhaluxury.talhakhata.data.local.dao.CategoryDao
import com.talhaluxury.talhakhata.data.local.dao.DailySaleDao
import com.talhaluxury.talhakhata.data.local.dao.MarketBillDao
import com.talhaluxury.talhakhata.data.local.entity.BusinessExpenseEntity
import com.talhaluxury.talhakhata.data.local.entity.BusinessSettingsEntity
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.data.local.entity.CategoryEntity
import com.talhaluxury.talhakhata.data.local.entity.DailySaleEntity
import com.talhaluxury.talhakhata.data.local.entity.MarketBillEntity
import com.talhaluxury.talhakhata.khata.data.CustomerEntity
import com.talhaluxury.talhakhata.khata.data.CustomerPaymentEntity
import com.talhaluxury.talhakhata.khata.data.KhataDao
import com.talhaluxury.talhakhata.khata.data.MIGRATION_3_4
import com.talhaluxury.talhakhata.khata.data.MIGRATION_4_5
import com.talhaluxury.talhakhata.khata.data.PurchaseBillEntity
import com.talhaluxury.talhakhata.khata.data.PurchaseItemEntity
import com.talhaluxury.talhakhata.khata.data.SaleEntity
import com.talhaluxury.talhakhata.khata.data.SaleItemEntity
import com.talhaluxury.talhakhata.khata.data.StockAdjustmentEntity
import com.talhaluxury.talhakhata.khata.data.SupplierEntity
import com.talhaluxury.talhakhata.khata.data.SupplierPaymentEntity

/**
 * When you change any entity: raise [version] and add a Migration. Never use destructive
 * migration here, because it would delete the user's books.
 */
@Database(
    entities = [
        DailySaleEntity::class,
        MarketBillEntity::class,
        BusinessExpenseEntity::class,
        CashMovementEntity::class,
        CategoryEntity::class,
        BusinessSettingsEntity::class,
        SupplierEntity::class,
        PurchaseBillEntity::class,
        PurchaseItemEntity::class,
        SupplierPaymentEntity::class,
        CustomerEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        CustomerPaymentEntity::class,
        StockAdjustmentEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TalhaKhataDatabase : RoomDatabase() {
    abstract fun dailySaleDao(): DailySaleDao
    abstract fun marketBillDao(): MarketBillDao
    abstract fun businessExpenseDao(): BusinessExpenseDao
    abstract fun cashMovementDao(): CashMovementDao
    abstract fun categoryDao(): CategoryDao
    abstract fun businessSettingsDao(): BusinessSettingsDao
    abstract fun khataDao(): KhataDao

    companion object {
        fun create(context: Context): TalhaKhataDatabase =
            Room.databaseBuilder(context, TalhaKhataDatabase::class.java, "talha_khata.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .addCallback(SeedCallback)
                .build()

        private object SeedCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                DefaultCategories.all.forEach { category ->
                    db.execSQL(
                        "INSERT INTO categories (id, name, type, isDefault, isArchived) VALUES (?, ?, ?, 1, 0)",
                        arrayOf<Any>(category.id, category.name, category.type.name),
                    )
                }
            }
        }
    }
}
