package com.talhaluxury.talhakhata.core

import java.math.BigDecimal
import kotlin.math.abs

/** All money is PKR held as a whole number of paisa (Long). Floating point is never used. */
object Money {
    private const val PAISA_PER_RUPEE = 100L

    /** Upper limit for one entry: Rs 100 billion. Keeps database sums far from Long overflow. */
    const val MAX_PAISA = 100_000_000_000L * PAISA_PER_RUPEE

    private val INPUT = Regex("""\d+(\.\d{0,2})?|\.\d{1,2}""")

    /** Parses user input such as "1,500" or "99.5". Returns null if it is not a valid amount. */
    fun parseToPaisa(text: String): Long? {
        val clean = text.trim().replace(",", "")
        if (!INPUT.matches(clean)) return null
        val paisa = BigDecimal(clean).movePointRight(2)
        if (paisa > BigDecimal.valueOf(MAX_PAISA)) return null
        return paisa.toLong()
    }

    /** Plain number for putting back into an amount field, e.g. "2800" or "99.50". */
    fun toInput(paisa: Long): String {
        val rest = paisa % PAISA_PER_RUPEE
        val rupees = (paisa / PAISA_PER_RUPEE).toString()
        return if (rest == 0L) rupees else "$rupees.${rest.toString().padStart(2, '0')}"
    }

    fun format(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val value = abs(paisa)
        val rupees = (value / PAISA_PER_RUPEE).toString()
            .reversed().chunked(3).joinToString(",").reversed()
        val rest = value % PAISA_PER_RUPEE
        val fraction = if (rest == 0L) "" else "." + rest.toString().padStart(2, '0')
        return "${sign}Rs $rupees$fraction"
    }
}
