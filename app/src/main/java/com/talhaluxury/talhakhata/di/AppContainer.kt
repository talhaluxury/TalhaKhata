package com.talhaluxury.talhakhata.di

import android.content.Context
import com.talhaluxury.talhakhata.data.backup.BackupManager
import com.talhaluxury.talhakhata.data.export.TextFileWriter
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.prefs.ThemePreferences
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.CategoryRepository
import com.talhaluxury.talhakhata.data.repository.DashboardRepository
import com.talhaluxury.talhakhata.data.repository.ExpenseRepository
import com.talhaluxury.talhakhata.data.repository.MarketBillRepository
import com.talhaluxury.talhakhata.data.repository.SalesRepository
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.data.scan.BillScanner
import com.talhaluxury.talhakhata.data.scan.ScanHandoff
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.khata.data.KhataRepository
import com.talhaluxury.talhakhata.khata.export.ExportService

/** Manual dependency injection: one place that builds everything, no extra library. */
class AppContainer(context: Context) {
    private val database by lazy { TalhaKhataDatabase.create(context.applicationContext) }

    val sales by lazy { SalesRepository(database) }
    val marketBills by lazy { MarketBillRepository(database, images) }
    val expenses by lazy { ExpenseRepository(database) }
    val cash by lazy { CashRepository(database) }
    val categories by lazy { CategoryRepository(database) }
    val settings by lazy { SettingsRepository(database.businessSettingsDao()) }
    val dashboard by lazy { DashboardRepository(sales, marketBills, expenses, database.cashMovementDao()) }

    val khata by lazy { KhataRepository(database, images, settings) }
    val exports by lazy { ExportService(context.applicationContext) }

    val images by lazy { ImageStore(context.applicationContext) }
    val fileWriter by lazy { TextFileWriter(context.applicationContext.contentResolver) }
    val theme by lazy { ThemePreferences(context.applicationContext) }
    val backup by lazy { BackupManager(database, context.applicationContext, images) }
    val billScanner by lazy { BillScanner(context.applicationContext) }
    val scanHandoff = ScanHandoff()

    fun trade(type: TradeType): TradeRepository = when (type) {
        TradeType.SALE -> sales
        TradeType.MARKET_BILL -> marketBills
        TradeType.EXPENSE -> expenses
    }
}
