package com.talhaluxury.talhakhata.khata

import com.talhaluxury.talhakhata.khata.domain.ItemRowInput
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleProfitTest {
    @Test fun profitTypedPerSuitIsKept() {
        val items = ItemRules.parseRows(listOf(ItemRowInput("Suit", "22", "1,500", "200"))).getOrThrow()
        assertEquals(1, items.size)
        assertEquals(20_000L, items[0].profitPaisa)
    }

    @Test fun anEmptyProfitMeansZero() {
        val items = ItemRules.parseRows(listOf(ItemRowInput("Suit", "2", "100"))).getOrThrow()
        assertEquals(0L, items[0].profitPaisa)
    }

    @Test fun anInvalidProfitIsRefused() {
        assertTrue(ItemRules.parseRows(listOf(ItemRowInput("Suit", "2", "100", "abc"))).isFailure)
    }

    @Test fun rowProfitIsSuitsTimesProfitPerSuit() {
        assertEquals(440_000L, ItemRules.rowProfit(ItemRowInput("Suit", "22", "1500", "200")))
        assertEquals(0L, ItemRules.rowProfit(ItemRowInput("Suit", "22", "1500")))
        assertNull(ItemRules.rowProfit(ItemRowInput("Suit", "", "1500", "200")))
    }
}
