package com.example.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and decrypts local NIK CHECKER backups (.nikbak) using
 * PBKDF2WithHmacSHA256 + GZIP + AES-256-GCM.
 */
object EncryptedBackupCrypto {

    private val MAGIC_HEADER = "NIKBAK01".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    sealed class DecryptResult {
        data class Success(val jsonPayload: String) : DecryptResult()
        data class Error(val message: String) : DecryptResult()
    }

    fun encryptBackup(jsonPayload: String, password: String): ByteArray {
        require(password.length >= 4) { "Kata sandi backup minimal 4 karakter" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val compressed = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzip ->
                gzip.write(jsonPayload.toByteArray(Charsets.UTF_8))
            }
            baos.toByteArray()
        }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(compressed)

        return ByteBuffer.allocate(MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + ciphertext.size)
            .put(MAGIC_HEADER)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decryptBackup(encryptedBytes: ByteArray, password: String): DecryptResult {
        if (password.isBlank()) {
            return DecryptResult.Error("Kata sandi backup tidak boleh kosong.")
        }
        val minLength = MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + 16
        if (encryptedBytes.size < minLength) {
            return DecryptResult.Error("File backup tidak valid atau rusak.")
        }
        val header = encryptedBytes.copyOfRange(0, MAGIC_HEADER.size)
        if (!header.contentEquals(MAGIC_HEADER)) {
            return DecryptResult.Error("Format file bukan backup NIK CHECKER yang sah.")
        }

        val saltStart = MAGIC_HEADER.size
        val ivStart = saltStart + SALT_BYTES
        val cipherStart = ivStart + IV_BYTES

        val salt = encryptedBytes.copyOfRange(saltStart, ivStart)
        val iv = encryptedBytes.copyOfRange(ivStart, cipherStart)
        val ciphertext = encryptedBytes.copyOfRange(cipherStart, encryptedBytes.size)

        return try {
            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val compressed = cipher.doFinal(ciphertext)

            val json = GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
                gzip.readBytes().toString(Charsets.UTF_8)
            }
            DecryptResult.Success(json)
        } catch (_: Exception) {
            DecryptResult.Error("Kata sandi salah atau file backup telah dimodifikasi/rusak.")
        }
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
