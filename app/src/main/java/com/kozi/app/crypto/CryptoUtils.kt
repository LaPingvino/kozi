package com.kozi.app.crypto

import java.security.MessageDigest

object CryptoUtils {
    fun generateSlotId(sharedSecret: String, dateString: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest((sharedSecret + dateString).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.take(32)
    }
}
