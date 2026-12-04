package com.trin.stonks.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

object LocalReceiptStorage {
    const val LOCAL_RECEIPT_PREFIX = "local_receipt://"
    private const val RECEIPTS_DIR_NAME = "stonks_receipts"
    private const val SHARED_CACHE_DIR = "shared_receipts"

    fun getReceiptDir(context: Context): File {
        return File(context.filesDir, RECEIPTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun isLocalReceiptRef(ref: String?): Boolean {
        if (ref.isNullOrBlank()) return false
        return ref.startsWith(LOCAL_RECEIPT_PREFIX) ||
            ref.startsWith("file://") ||
            (!ref.startsWith("http://") && !ref.startsWith("https://") && File(ref).isAbsolute)
    }

    fun saveReceiptBytes(
        receiptDir: File,
        imageBytes: ByteArray,
        cipher: DataCipher? = null
    ): String? {
        return try {
            if (!receiptDir.exists()) receiptDir.mkdirs()
            val ext = if (cipher != null) "jpg.enc" else "jpg"
            val fileName = "receipt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
            val target = File(receiptDir, fileName)
            val bytesToWrite = cipher?.encrypt(imageBytes) ?: imageBytes
            target.writeBytes(bytesToWrite)
            "$LOCAL_RECEIPT_PREFIX$fileName"
        } catch (_: Exception) {
            null
        }
    }

    fun readReceiptBytes(
        receiptDir: File,
        ref: String,
        cipher: DataCipher? = null
    ): ByteArray? {
        val file = resolveLocalFile(receiptDir, ref) ?: return null
        if (!file.exists() || file.length() == 0L) return null
        return try {
            val raw = file.readBytes()
            cipher?.decryptIfEncrypted(raw) ?: raw
        } catch (_: Exception) {
            null
        }
    }

    fun resolveLocalFile(receiptDir: File, ref: String): File? {
        return when {
            ref.startsWith(LOCAL_RECEIPT_PREFIX) -> {
                val fileName = ref.removePrefix(LOCAL_RECEIPT_PREFIX)
                if (fileName.isBlank() || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
                    null
                } else {
                    File(receiptDir, fileName)
                }
            }
            ref.startsWith("file://") -> File(ref.removePrefix("file://"))
            !ref.startsWith("http://") && !ref.startsWith("https://") -> File(ref)
            else -> null
        }
    }

    /**
     * Returns decrypted in-memory ByteArray for encrypted local receipts so Coil renders them
     * without ever writing decrypted image bytes back to disk.
     */
    fun resolveImageModel(context: Context, ref: String): Any {
        if (!isLocalReceiptRef(ref)) return ref
        val receiptDir = getReceiptDir(context)
        val file = resolveLocalFile(receiptDir, ref) ?: return ref
        if (!file.exists()) return ref
        return try {
            val raw = file.readBytes()
            if (AesGcmDataCipher.hasEncryptedHeader(raw)) {
                AndroidKeystoreDataCipher.getInstance().decrypt(raw)
            } else {
                file
            }
        } catch (_: Exception) {
            file
        }
    }

    fun localReceiptExists(context: Context, ref: String): Boolean {
        if (!isLocalReceiptRef(ref)) return true
        val file = resolveLocalFile(getReceiptDir(context), ref)
        return file != null && file.exists() && file.length() > 0L
    }

    fun deleteReceiptIfLocal(receiptDir: File, ref: String?): Boolean {
        if (ref.isNullOrBlank() || !isLocalReceiptRef(ref)) return false
        val file = resolveLocalFile(receiptDir, ref) ?: return false
        return try {
            if (file.exists()) file.delete() else false
        } catch (_: Exception) {
            false
        }
    }

    fun getStoredReceiptsCount(receiptDir: File): Int {
        if (!receiptDir.exists()) return 0
        return receiptDir.listFiles()?.count { it.isFile } ?: 0
    }

    fun getStoredReceiptsSizeBytes(receiptDir: File): Long {
        if (!receiptDir.exists()) return 0L
        return receiptDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }

    fun shareLocalReceipt(context: Context, ref: String): Boolean {
        val receiptDir = getReceiptDir(context)
        val file = resolveLocalFile(receiptDir, ref) ?: return false
        if (!file.exists()) return false
        return try {
            val raw = file.readBytes()
            val shareFile = if (AesGcmDataCipher.hasEncryptedHeader(raw)) {
                val decrypted = AndroidKeystoreDataCipher.getInstance().decrypt(raw)
                val cacheDir = File(context.cacheDir, SHARED_CACHE_DIR).apply { mkdirs() }
                // Clean old temp share files first
                cacheDir.listFiles()?.forEach { it.delete() }
                File(cacheDir, "receipt_share_${System.currentTimeMillis()}.jpg").apply {
                    writeBytes(decrypted)
                }
            } else {
                file
            }
            val uri = FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", shareFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Receipt"))
            true
        } catch (_: Exception) {
            false
        }
    }
}
