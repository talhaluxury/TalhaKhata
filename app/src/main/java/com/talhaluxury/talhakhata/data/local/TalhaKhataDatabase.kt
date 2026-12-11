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
    ],
    version = 3,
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

    companion object {
        fun create(context: Context): TalhaKhataDatabase =
            Room.databaseBuilder(context, TalhaKhataDatabase::class.java, "talha_khata.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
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
