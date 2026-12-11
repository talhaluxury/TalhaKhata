package com.talhaluxury.talhakhata

import android.app.Application
import com.talhaluxury.talhakhata.di.AppContainer
import kotlin.concurrent.thread

class TalhaKhataApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Off the main thread: only deletes old working files of unfinished scans.
        thread(name = "scan-cache-cleanup") { container.images.clearOldScanCache() }
    }
}
