package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Manages the local database encryption passphrase using Android Keystore (AES-256-GCM)
 * and provides salted PBKDF2-HMAC-SHA256 PIN hashing and NIK masking helpers.
 */
object KeystoreManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "nik_checker_db_master_key_v1"
    private const val PREFS_NAME = "nik_checker_keystore_vault"
    private const val PREF_ENCRYPTED_DB_KEY = "encrypted_db_key_hex"
    private const val PREF_DB_KEY_IV = "encrypted_db_key_iv_hex"
    private const val GCM_TAG_BITS = 128
    private const val DB_KEY_BYTES = 32
    private const val PIN_ITERATIONS = 50_000
    private const val PIN_KEY_BITS = 256

    private val secureRandom = SecureRandom()

    /**
     * Returns the 32-byte SQLCipher passphrase wrapped by Android Keystore.
     * Generates and wraps a fresh cryptographic key on first run.
     */
    @Synchronized
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingCipher = prefs.getString(PREF_ENCRYPTED_DB_KEY, null)
        val existingIv = prefs.getString(PREF_DB_KEY_IV, null)

        if (!existingCipher.isNullOrBlank() && !existingIv.isNullOrBlank()) {
            return decryptWithKeystore(
                ciphertext = hexToBytes(existingCipher),
                iv = hexToBytes(existingIv)
            )
        }

        val rawPassphrase = ByteArray(DB_KEY_BYTES).also { secureRandom.nextBytes(it) }
        val (iv, encrypted) = encryptWithKeystore(rawPassphrase)
        prefs.edit()
            .putString(PREF_ENCRYPTED_DB_KEY, bytesToHex(encrypted))
            .putString(PREF_DB_KEY_IV, bytesToHex(iv))
            .apply()
        return rawPassphrase
    }

    fun isKeystoreKeyProvisioned(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(PREF_ENCRYPTED_DB_KEY, null).isNullOrBlank()
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encryptWithKeystore(plaintext: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val encrypted = cipher.doFinal(plaintext)
        return cipher.iv to encrypted
    }

    private fun decryptWithKeystore(ciphertext: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
        return cipher.doFinal(ciphertext)
    }

    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return bytesToHex(salt)
    }

    fun hashPin(pin: String, saltHex: String): String {
        val salt = hexToBytes(saltHex)
        val spec = PBEKeySpec(pin.toCharArray(), salt, PIN_ITERATIONS, PIN_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        return bytesToHex(derived)
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = hexToBytes(hashPin(pin, saltHex))
        val expected = hexToBytes(expectedHashHex)
        return MessageDigest.isEqual(actual, expected)
    }

    /**
     * Masks a 16-digit NIK for safe list/log display: e.g., 5201••••••••0001.
     */
    fun maskNik(nik: String): String {
        val clean = nik.trim()
        return if (clean.length == 16) {
            "${clean.take(4)}••••••••${clean.takeLast(4)}"
        } else if (clean.length > 6) {
            "${clean.take(2)}••••${clean.takeLast(2)}"
        } else {
            "••••"
        }
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            val idx = i * 2
            out[i] = clean.substring(idx, idx + 2).toInt(16).toByte()
        }
        return out
    }
}
