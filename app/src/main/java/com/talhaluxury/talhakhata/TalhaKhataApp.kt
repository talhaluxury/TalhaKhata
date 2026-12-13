package com.talhaluxury.talhakhata

import android.app.Application
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.talhaluxury.talhakhata.di.AppContainer
import kotlin.concurrent.thread

class TalhaKhataApp : Application() {
    val container by lazy { AppContainer(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Off the main thread: only deletes old working files of unfinished scans.
        thread(name = "scan-cache-cleanup") { container.images.clearOldScanCache() }
        // Once a day, if the owner chose a backup folder in Settings.
        appScope.launch {
            container.backup.watchChanges()
            container.backup.autoBackupIfDue(LocalDate.now())
        }
    }
}
