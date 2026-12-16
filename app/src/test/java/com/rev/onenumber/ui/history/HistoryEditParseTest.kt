package com.rev.onenumber.ui.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryEditParseTest {
    @Test
    fun parsesWholeAndDecimalRupeesToPaise() {
        assertEquals(12_000L, parseRupeesToPaise("120"))
        assertEquals(12_050L, parseRupeesToPaise("120.5"))
        assertEquals(12_055L, parseRupeesToPaise("120.55"))
        assertEquals(50L, parseRupeesToPaise("0.50"))
    }

    @Test
    fun rejectsZeroEmptyAndMalformedInputs() {
        assertNull(parseRupeesToPaise(""))
        assertNull(parseRupeesToPaise("."))
        assertNull(parseRupeesToPaise("0"))
        assertNull(parseRupeesToPaise("0.00"))
        assertNull(parseRupeesToPaise("-10"))
        assertNull(parseRupeesToPaise("abc"))
    }
}
