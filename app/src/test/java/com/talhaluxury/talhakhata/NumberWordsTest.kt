package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.core.NumberWords
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberWordsTest {
    @Test fun writesTheAmountsTheWayAShopkeeperSaysThem() {
        assertEquals("One Lakh Eighty-Five Thousand Three Hundred", NumberWords.ofPaisa(18_530_000L))
        assertEquals("Fifty Lakh", NumberWords.ofPaisa(500_000_000L))
        assertEquals("One Crore", NumberWords.ofPaisa(1_000_000_000L))
        assertEquals("Twenty Thousand", NumberWords.ofPaisa(2_000_000L))
        assertEquals("One Hundred", NumberWords.ofPaisa(10_000L))
        assertEquals("One", NumberWords.ofPaisa(100L))
        assertEquals("Zero", NumberWords.ofPaisa(0L))
    }

    @Test fun mentionsPaisaWhenThereAreAny() {
        assertEquals("Five Hundred and 50 Paisa", NumberWords.ofPaisa(50_050L))
    }

    @Test fun handlesLargeAmounts() {
        assertEquals("Twelve Crore Thirty-Four Lakh Fifty-Six Thousand Seven Hundred Eighty-Nine", NumberWords.rupees(123_456_789L))
    }
}
