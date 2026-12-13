package com.talhaluxury.talhakhata.core

/** Writes an amount in English words the Pakistani way: Thousand, Lakh, Crore. */
object NumberWords {
    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven",
        "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
    )
    private val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

    private fun below100(n: Int): String =
        if (n < 20) ones[n] else tens[n / 10] + (if (n % 10 != 0) "-" + ones[n % 10] else "")

    private fun below1000(n: Int): String {
        val hundreds = n / 100
        val rest = n % 100
        val parts = ArrayList<String>()
        if (hundreds > 0) parts.add(ones[hundreds] + " Hundred")
        if (rest > 0) parts.add(below100(rest))
        return parts.joinToString(" ")
    }

    /** Words for a count of up to 99,999 (used for the number of crores). */
    private fun below100000(n: Int): String {
        val thousands = n / 1000
        val rest = n % 1000
        val parts = ArrayList<String>()
        if (thousands > 0) parts.add(below100(thousands) + " Thousand")
        if (rest > 0) parts.add(below1000(rest))
        return parts.joinToString(" ")
    }

    fun rupees(value: Long): String {
        if (value <= 0L) return "Zero"
        var rest = value
        val crore = rest / 10_000_000L
        rest %= 10_000_000L
        val lakh = rest / 100_000L
        rest %= 100_000L
        val thousand = rest / 1_000L
        rest %= 1_000L
        val parts = ArrayList<String>()
        if (crore > 0) parts.add(below100000(crore.toInt()) + " Crore")
        if (lakh > 0) parts.add(below100(lakh.toInt()) + " Lakh")
        if (thousand > 0) parts.add(below100(thousand.toInt()) + " Thousand")
        if (rest > 0) parts.add(below1000(rest.toInt()))
        return parts.joinToString(" ")
    }

    /** "One Lakh Eighty-Five Thousand Three Hundred", plus " and 50 Paisa" when there are paisa. */
    fun ofPaisa(paisa: Long): String {
        val rupees = rupees(paisa / 100)
        val change = (paisa % 100).toInt()
        return if (change == 0) rupees else "$rupees and $change Paisa"
    }
}
