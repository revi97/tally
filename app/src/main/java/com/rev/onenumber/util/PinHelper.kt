package com.rev.onenumber.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PinHelper {
    private val random = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return Base64.getEncoder().encodeToString(digest.digest(input))
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (pin.length != 4 || salt.isEmpty() || expectedHash.isEmpty()) return false
        val actual = hashPin(pin, salt).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }
}
