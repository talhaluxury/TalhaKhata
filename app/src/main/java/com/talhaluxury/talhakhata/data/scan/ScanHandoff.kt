package com.talhaluxury.talhakhata.data.scan

import com.talhaluxury.talhakhata.domain.scan.ScannedBill
import java.io.File

/** A scan waiting to be reviewed: what was read, and the staged (not yet saved) photo. */
data class ScanResult(val bill: ScannedBill, val photo: File)

/** Carries a scan from the camera screen to the review screen, once. */
class ScanHandoff {
    private var pending: ScanResult? = null

    fun put(result: ScanResult?) {
        pending = result
    }

    fun take(): ScanResult? = pending.also { pending = null }
}
