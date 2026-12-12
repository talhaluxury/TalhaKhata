package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.core.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesRupeesAndPaisa() {
        assertEquals(150_000L, Money.parseToPaisa("1,500"))
        assertEquals(9_950L, Money.parseToPaisa(" 99.5 "))
        assertEquals(5L, Money.parseToPaisa(".05"))
    }

    @Test fun rejectsInvalidInput() {
        listOf("", "-5", "abc", "1.234", "1e5", ".", "999999999999999999999").forEach {
            assertNull(it, Money.parseToPaisa(it))
        }
    }

    @Test fun formatsPkr() {
        assertEquals("Rs 0", Money.format(0))
        assertEquals("Rs 1,234,567.05", Money.format(123_456_705))
        assertEquals("-Rs 500", Money.format(-50_000))
    }
}
