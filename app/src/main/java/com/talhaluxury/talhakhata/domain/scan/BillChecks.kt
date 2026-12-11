package com.talhaluxury.talhakhata.domain.scan

import com.talhaluxury.talhakhata.core.Money
import kotlin.math.abs

/** Cross-checks of the numbers on a bill. They only produce warnings; the user decides. */
object BillChecks {
    /** One rupee, for bills that round their total. */
    private const val TOLERANCE_PAISA = 100L

    fun near(a: Long, b: Long): Boolean = abs(a - b) <= TOLERANCE_PAISA

    /** A warning when subtotal, discount, tax and total do not agree; null when fine or unknown. */
    fun totalsWarning(total: Long?, subtotal: Long?, tax: Long?, discount: Long?): String? {
        if (total == null || subtotal == null) return null
        val expected = subtotal - (discount ?: 0) + (tax ?: 0)
        if (near(total, expected)) return null
        if (tax == null && total > expected) return null // tax or charges may simply not be listed
        return "Subtotal${if (discount != null) " - discount" else ""}${if (tax != null) " + tax" else ""} " +
            "is ${Money.format(expected)}, but the total is ${Money.format(total)}. Compare with the bill."
    }

    /** A warning when the listed items do not add up to the subtotal. */
    fun itemsWarning(items: List<ScannedItem>, subtotal: Long?): String? {
        if (items.size < 2 || subtotal == null) return null
        val sum = items.sumOf { it.amountPaisa }
        if (near(sum, subtotal)) return null
        return "The items add up to ${Money.format(sum)} but the subtotal is ${Money.format(subtotal)}. " +
            "An item may be missing or misread."
    }
}
