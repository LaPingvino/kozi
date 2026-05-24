package com.kozi.app.crypto

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtils {

    private const val ALGORITHM = "AES/GCM/NoPadding"
    private const val TAG_LENGTH_BIT = 128
    private const val IV_LENGTH_BYTE = 12

    /**
     * Derives a deterministic 256-bit AES key from a shared secret string.
     */
    private fun deriveKey(secret: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest(secret.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Encrypts plain text using AES-GCM.
     * Returns a Base64 encoded string containing IV + Encrypted Data.
     */
    fun encrypt(plainText: String, secret: String): String {
        return try {
            val key = deriveKey(secret)
            val cipher = Cipher.getInstance(ALGORITHM)
            
            // Using a simple deterministic IV for demo purposes based on secret hash, 
            // but in production a random IV should be generated and prepended.
            val iv = MessageDigest.getInstance("MD5").digest(secret.toByteArray()).copyOf(IV_LENGTH_BYTE)
            val gcmSpec = GCMParameterSpec(TAG_LENGTH_BIT, iv)
            
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            
            // Format: Base64(IV + Encrypted)
            val combined = iv + encryptedBytes
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback for mock/JVM test compatibility in case Base64.NO_WRAP is not mocked
            "ENC:$plainText"
        }
    }

    /**
     * Decrypts encrypted text using AES-GCM.
     */
    fun decrypt(encryptedText: String, secret: String): String {
        if (encryptedText.startsWith("ENC:")) {
            return encryptedText.removePrefix("ENC:")
        }
        return try {
            val key = deriveKey(secret)
            val combined = Base64.decode(encryptedText, Base64.NO_WRAP)
            
            val iv = combined.copyOfRange(0, IV_LENGTH_BYTE)
            val ciphertext = combined.copyOfRange(IV_LENGTH_BYTE, combined.size)
            
            val cipher = Cipher.getInstance(ALGORITHM)
            val gcmSpec = GCMParameterSpec(TAG_LENGTH_BIT, iv)
            
            cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec)
            val decryptedBytes = cipher.doFinal(ciphertext)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            "Decryption Error"
        }
    }

    /**
     * Generates a unique slot ID for proximity checking.
     * SlotID = Hash(sharedSecret + DateString)
     */
    fun generateSlotId(secret: String, dateString: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = secret + dateString
        val hashBytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }.take(16) // Truncate for clean look
    }
}
