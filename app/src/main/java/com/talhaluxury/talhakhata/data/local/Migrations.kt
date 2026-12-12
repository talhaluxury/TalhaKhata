package com.talhaluxury.talhakhata.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the bill photo reference and the "Delivery" expense category. Keeps all existing rows. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE market_bills ADD COLUMN imagePath TEXT NOT NULL DEFAULT ''")
        db.execSQL(INSERT_DELIVERY_CATEGORY)
    }
}

/** OR IGNORE: the user may already have made a "Delivery" category of their own. */
const val INSERT_DELIVERY_CATEGORY =
    "INSERT OR IGNORE INTO categories (id, name, type, isDefault, isArchived) " +
        "VALUES ('exp-delivery', 'Delivery', 'EXPENSE', 1, 0)"

/** Remembers which photo a scanned bill came from, so the same photo cannot be saved twice. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE market_bills ADD COLUMN scanFingerprint TEXT NOT NULL DEFAULT ''")
    }
}
