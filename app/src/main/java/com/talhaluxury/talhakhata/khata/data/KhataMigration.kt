package com.talhaluxury.talhakhata.khata.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 4 adds the suppliers / purchase bills / customers / sales / stock tables.
 * It only ADDS tables, so every record from version 3 is kept.
 * The SQL must match the entities exactly (Room checks it when the database opens).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `suppliers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`phone` TEXT NOT NULL, `address` TEXT NOT NULL, `openingPaisa` INTEGER NOT NULL, " +
                "`notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_bills` (`id` TEXT NOT NULL, `supplierId` TEXT NOT NULL, " +
                "`date` INTEGER NOT NULL, `billNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, " +
                "`imagePath` TEXT NOT NULL, `totalPaisa` INTEGER NOT NULL, `paidPaisa` INTEGER NOT NULL, " +
                "`payMethod` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_bills_supplierId` ON `purchase_bills` (`supplierId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_bills_date` ON `purchase_bills` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_items` (`id` TEXT NOT NULL, `billId` TEXT NOT NULL, " +
                "`position` INTEGER NOT NULL, `name` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                "`ratePaisa` INTEGER NOT NULL, `totalPaisa` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`billId`) REFERENCES `purchase_bills`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_billId` ON `purchase_items` (`billId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `supplier_payments` (`id` TEXT NOT NULL, `supplierId` TEXT NOT NULL, " +
                "`date` INTEGER NOT NULL, `amountPaisa` INTEGER NOT NULL, `method` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_supplierId` ON `supplier_payments` (`supplierId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_date` ON `supplier_payments` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`phone` TEXT NOT NULL, `openingPaisa` INTEGER NOT NULL, `notes` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `khata_sales` (`id` TEXT NOT NULL, `customerId` TEXT, " +
                "`customerName` TEXT NOT NULL, `date` INTEGER NOT NULL, `saleType` TEXT NOT NULL, " +
                "`notes` TEXT NOT NULL, `totalPaisa` INTEGER NOT NULL, `receivedPaisa` INTEGER NOT NULL, " +
                "`receivedMethod` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_khata_sales_customerId` ON `khata_sales` (`customerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_khata_sales_date` ON `khata_sales` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `khata_sale_items` (`id` TEXT NOT NULL, `saleId` TEXT NOT NULL, " +
                "`position` INTEGER NOT NULL, `name` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                "`ratePaisa` INTEGER NOT NULL, `totalPaisa` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`saleId`) REFERENCES `khata_sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_khata_sale_items_saleId` ON `khata_sale_items` (`saleId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `customer_payments` (`id` TEXT NOT NULL, `customerId` TEXT NOT NULL, " +
                "`date` INTEGER NOT NULL, `amountPaisa` INTEGER NOT NULL, `method` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_customerId` ON `customer_payments` (`customerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_date` ON `customer_payments` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stock_adjustments` (`id` TEXT NOT NULL, `itemName` TEXT NOT NULL, " +
                "`date` INTEGER NOT NULL, `quantityDelta` INTEGER NOT NULL, `reason` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_adjustments_date` ON `stock_adjustments` (`date`)")
    }
}

/**
 * Version 5: the owner can type the profit per suit on each sale item.
 * It only ADDS one column with a default, so every record from version 4 is kept.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `khata_sale_items` ADD COLUMN `profitPaisa` INTEGER NOT NULL DEFAULT 0")
    }
}
