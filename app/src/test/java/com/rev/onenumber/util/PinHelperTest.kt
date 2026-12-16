package com.rev.onenumber.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHelperTest {
    @Test
    fun hashesAndVerifiesFourDigitPin() {
        val salt = PinHelper.generateSalt()
        val hash = PinHelper.hashPin("1234", salt)

        assertNotEquals("1234", hash)
        assertTrue(PinHelper.verifyPin("1234", salt, hash))
        assertFalse(PinHelper.verifyPin("1235", salt, hash))
        assertFalse(PinHelper.verifyPin("123", salt, hash))
        assertFalse(PinHelper.verifyPin("1234", "", hash))
    }
}
