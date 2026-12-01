package com.trin.stonks.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

object LocalReceiptStorage {
    const val LOCAL_RECEIPT_PREFIX = "local_receipt://"
    private const val RECEIPTS_DIR_NAME = "stonks_receipts"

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

    fun saveReceiptBytes(receiptDir: File, imageBytes: ByteArray): String? {
        return try {
            if (!receiptDir.exists()) receiptDir.mkdirs()
            val fileName = "receipt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            val target = File(receiptDir, fileName)
            target.writeBytes(imageBytes)
            "$LOCAL_RECEIPT_PREFIX$fileName"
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

    fun resolveImageModel(context: Context, ref: String): Any {
        return if (isLocalReceiptRef(ref)) {
            val file = resolveLocalFile(getReceiptDir(context), ref)
            file ?: ref
        } else {
            ref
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
        val file = resolveLocalFile(getReceiptDir(context), ref) ?: return false
        if (!file.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", file)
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
