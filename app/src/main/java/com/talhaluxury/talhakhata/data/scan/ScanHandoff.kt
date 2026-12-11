package com.talhaluxury.talhakhata.data.scan

import android.net.Uri
import com.talhaluxury.talhakhata.domain.scan.ScannedBill

data class ScanResult(val bill: ScannedBill, val photo: Uri?)

/** Carries a scan result from the Bills screen to the new-bill form, once. */
class ScanHandoff {
    private var pending: ScanResult? = null

    fun put(result: ScanResult?) {
        pending = result
    }

    fun take(): ScanResult? = pending.also { pending = null }
}
