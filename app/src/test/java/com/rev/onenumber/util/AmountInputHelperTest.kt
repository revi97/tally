package com.rev.onenumber.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInputHelperTest {
    @Test
    fun appendsDigitsWithoutLeadingZeros() {
        var input = ""
        input = AmountInputHelper.appendDigit(input, '0')
        assertEquals("", input)

        input = AmountInputHelper.appendDigit(input, '1')
        input = AmountInputHelper.appendDigit(input, '2')
        input = AmountInputHelper.appendDigit(input, '0')
        assertEquals("120", input)
        assertEquals(12_000L, AmountInputHelper.toPaise(input))
    }

    @Test
    fun capsInputLengthAndHandlesBackspace() {
        var input = "1234567"
        input = AmountInputHelper.appendDigit(input, '8')
        assertEquals("1234567", input)

        input = AmountInputHelper.backspace(input)
        assertEquals("123456", input)
        assertEquals("", AmountInputHelper.backspace(""))
    }

    @Test
    fun supportsDecimalInputUpToTwoPlaces() {
        var input = AmountInputHelper.appendDecimal("")
        assertEquals("0.", input)
        assertEquals(0L, AmountInputHelper.toPaise(input))

        input = AmountInputHelper.appendDigit(input, '5')
        assertEquals("0.5", input)
        assertEquals(50L, AmountInputHelper.toPaise(input))

        input = AmountInputHelper.appendDecimal(input)
        assertEquals("0.5", input)

        input = AmountInputHelper.appendDigit(input, '7')
        assertEquals("0.57", input)
        assertEquals(57L, AmountInputHelper.toPaise(input))

        // Caps at 2 decimal places
        input = AmountInputHelper.appendDigit(input, '9')
        assertEquals("0.57", input)

        var full = "12"
        full = AmountInputHelper.appendDecimal(full)
        full = AmountInputHelper.appendDigit(full, '0')
        full = AmountInputHelper.appendDigit(full, '5')
        assertEquals(1205L, AmountInputHelper.toPaise(full))
    }
}
