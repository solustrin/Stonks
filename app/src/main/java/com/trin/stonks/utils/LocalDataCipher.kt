package com.trin.stonks.utils

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.gson.Gson
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

interface DataCipher {
    fun encrypt(plainBytes: ByteArray): ByteArray
    fun decrypt(data: ByteArray): ByteArray
    fun isEncrypted(data: ByteArray): Boolean

    fun decryptIfEncrypted(data: ByteArray): ByteArray {
        return if (isEncrypted(data)) decrypt(data) else data
    }
}

/**
 * AES-256-GCM authenticated cipher with versioned header:
 * [MAGIC (5 bytes: "STNK\u0001")] [IV_LEN (1 byte)] [IV (12 bytes)] [CIPHERTEXT + 16-byte GCM TAG]
 */
class AesGcmDataCipher(
    private val keyProvider: () -> SecretKey
) : DataCipher {

    companion object {
        private val MAGIC = byteArrayOf('S'.code.toByte(), 'T'.code.toByte(), 'N'.code.toByte(), 'K'.code.toByte(), 1)
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        fun hasEncryptedHeader(data: ByteArray): Boolean {
            if (data.size <= MAGIC.size + 1) return false
            for (i in MAGIC.indices) {
                if (data[i] != MAGIC[i]) return false
            }
            return true
        }
    }

    override fun isEncrypted(data: ByteArray): Boolean = hasEncryptedHeader(data)

    override fun encrypt(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Let the provider (Android Keystore or JVM) generate a fresh random GCM IV
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        require(iv != null && iv.size in 12..32) { "Invalid GCM IV length" }
        val ciphertext = cipher.doFinal(plainBytes)

        val out = ByteArray(MAGIC.size + 1 + iv.size + ciphertext.size)
        System.arraycopy(MAGIC, 0, out, 0, MAGIC.size)
        out[MAGIC.size] = iv.size.toByte()
        System.arraycopy(iv, 0, out, MAGIC.size + 1, iv.size)
        System.arraycopy(ciphertext, 0, out, MAGIC.size + 1 + iv.size, ciphertext.size)
        return out
    }

    override fun decrypt(data: ByteArray): ByteArray {
        require(isEncrypted(data)) { "Payload is missing STONKS encryption header" }
        val ivLen = data[MAGIC.size].toInt() and 0xFF
        val headerEnd = MAGIC.size + 1 + ivLen
        require(ivLen in 12..32 && data.size > headerEnd) { "Corrupted encrypted payload header" }

        val iv = data.copyOfRange(MAGIC.size + 1, headerEnd)
        val ciphertext = data.copyOfRange(headerEnd, data.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher for local database & receipt encryption at rest.
 */
object AndroidKeystoreDataCipher {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "stonks_local_data_aes256_gcm_v1"

    private val instanceLock = Any()

    @Volatile
    private var cachedCipher: DataCipher? = null

    fun getInstance(): DataCipher {
        cachedCipher?.let { return it }
        return synchronized(instanceLock) {
            cachedCipher ?: AesGcmDataCipher { getOrCreateSecretKey() }.also { cachedCipher = it }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}

/**
 * Portable passphrase-based AES-256-GCM encryption for exported local backups (PBKDF2WithHmacSHA256).
 */
object BackupEncryptionUtils {
    private const val FORMAT_ID = "STONKS_ENC_BACKUP"
    private const val FORMAT_VERSION = 1
    private const val KDF_ALGO = "PBKDF2WithHmacSHA256"
    private const val KDF_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val gson = Gson()
    private val secureRandom = SecureRandom()

    private data class EncryptedBackupEnvelope(
        val format: String = FORMAT_ID,
        val v: Int = FORMAT_VERSION,
        val kdf: String = KDF_ALGO,
        val iter: Int = KDF_ITERATIONS,
        val salt: String = "",
        val iv: String = "",
        val data: String = ""
    )

    fun isEncryptedBackup(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("{") && trimmed.contains("\"$FORMAT_ID\"")
    }

    fun encryptBackup(plainJson: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase, salt, KDF_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        val envelope = EncryptedBackupEnvelope(
            salt = encoder.encodeToString(salt),
            iv = encoder.encodeToString(iv),
            data = encoder.encodeToString(ciphertext)
        )
        return gson.toJson(envelope)
    }

    fun decryptBackup(encryptedJson: String, passphrase: String): Result<String> {
        if (passphrase.isEmpty()) {
            return Result.failure(IllegalArgumentException("Passphrase is required for encrypted backup"))
        }
        return try {
            val envelope = gson.fromJson(encryptedJson, EncryptedBackupEnvelope::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid encrypted backup envelope"))
            if (envelope.format != FORMAT_ID || envelope.salt.isBlank() || envelope.iv.isBlank() || envelope.data.isBlank()) {
                return Result.failure(IllegalArgumentException("Unrecognized encrypted backup format"))
            }
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(envelope.salt)
            val iv = decoder.decode(envelope.iv)
            val ciphertext = decoder.decode(envelope.data)
            val iterations = envelope.iter.coerceIn(10_000, 600_000)

            val key = deriveKey(passphrase, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            Result.success(String(plainBytes, Charsets.UTF_8))
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Incorrect passphrase or corrupted backup file"))
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKey {
        val factory = SecretKeyFactory.getInstance(KDF_ALGO)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }
}
