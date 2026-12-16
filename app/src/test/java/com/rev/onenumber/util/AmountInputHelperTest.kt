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
}
