package com.talhaluxury.talhakhata.domain.scan

import com.talhaluxury.talhakhata.core.Money

/** Turns the checked subtotal, tax and items of a scanned bill into the bill's notes text. */
object ScanNotes {
    const val MARKER = "Scanned bill"

    fun build(
        userNotes: String,
        subtotalPaisa: Long?,
        taxPaisa: Long?,
        discountPaisa: Long?,
        items: List<ScannedItem>,
        maxLength: Int,
    ): String {
        val lines = mutableListOf(MARKER)
        subtotalPaisa?.let { lines += "Subtotal: ${Money.format(it)}" }
        discountPaisa?.let { lines += "Discount: ${Money.format(it)}" }
        taxPaisa?.let { lines += "Tax: ${Money.format(it)}" }
        if (items.isNotEmpty()) {
            lines += "Items:"
            items.forEach { lines += "- ${it.name}: ${Money.format(it.amountPaisa)}" }
        }
        val head = userNotes.trim()
        val prefix = if (head.isEmpty()) "" else head + "\n"
        val out = StringBuilder(prefix)
        for ((index, line) in lines.withIndex()) {
            val addition = (if (index == 0) "" else "\n") + line
            if (out.length + addition.length > maxLength - MORE.length) {
                out.append(MORE)
                break
            }
            out.append(addition)
        }
        return out.toString().take(maxLength)
    }

    fun isScanned(notes: String): Boolean = notes.lineSequence().any { it == MARKER }

    /** Notes without the long item list, for list cards. The full text stays on the details screen. */
    fun preview(notes: String): String {
        if (!isScanned(notes)) return notes
        val own = notes.lineSequence().takeWhile { it != MARKER }.joinToString("\n").trim()
        return if (own.isEmpty()) MARKER else "$own\n$MARKER"
    }

    private const val MORE = "\n…"
}
