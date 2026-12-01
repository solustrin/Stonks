package com.trin.stonks.utils

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.trin.stonks.data.FirebaseConfig
import com.trin.stonks.data.ReceiptStorageMode
import com.trin.stonks.data.StorageMode

object ConfigManager {
    private const val PREF_NAME = "secure_config"
    private const val KEY_FIREBASE_CONFIG = "firebase_config"
    private const val KEY_IMGBB_KEY = "imgbb_key"
    private const val KEY_CONFIG_EXISTS = "config_exists"
    private const val KEY_STORAGE_MODE = "storage_mode"
    private const val KEY_RECEIPT_STORAGE_MODE = "receipt_storage_mode"

    private fun getPrefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREF_NAME,
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveConfig(
        context: Context,
        config: FirebaseConfig,
        imgbbKey: String,
        receiptMode: ReceiptStorageMode = if (imgbbKey.isNotBlank()) ReceiptStorageMode.IMGBB else ReceiptStorageMode.LOCAL
    ) {
        val prefs = getPrefs(context)
        val json = Gson().toJson(config)
        prefs.edit().apply {
            putString(KEY_FIREBASE_CONFIG, json)
            putString(KEY_IMGBB_KEY, imgbbKey.trim())
            putString(KEY_STORAGE_MODE, StorageMode.CLOUD.name)
            putString(KEY_RECEIPT_STORAGE_MODE, receiptMode.name)
            putBoolean(KEY_CONFIG_EXISTS, true)
            apply()
        }
    }

    fun saveLocalMode(context: Context) {
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putString(KEY_STORAGE_MODE, StorageMode.LOCAL.name)
            putString(KEY_RECEIPT_STORAGE_MODE, ReceiptStorageMode.LOCAL.name)
            putBoolean(KEY_CONFIG_EXISTS, true)
            apply()
        }
    }

    fun getStorageMode(context: Context): StorageMode {
        val raw = getPrefs(context).getString(KEY_STORAGE_MODE, StorageMode.CLOUD.name)
        return try {
            StorageMode.valueOf(raw ?: StorageMode.CLOUD.name)
        } catch (_: Exception) {
            StorageMode.CLOUD
        }
    }

    fun getReceiptStorageMode(context: Context): ReceiptStorageMode {
        val prefs = getPrefs(context)
        if (getStorageMode(context) == StorageMode.LOCAL) return ReceiptStorageMode.LOCAL
        val raw = prefs.getString(KEY_RECEIPT_STORAGE_MODE, null)
        if (raw != null) {
            return try {
                ReceiptStorageMode.valueOf(raw)
            } catch (_: Exception) {
                ReceiptStorageMode.LOCAL
            }
        }
        return if (!prefs.getString(KEY_IMGBB_KEY, null).isNullOrBlank()) {
            ReceiptStorageMode.IMGBB
        } else {
            ReceiptStorageMode.LOCAL
        }
    }

    fun setReceiptStorageMode(context: Context, mode: ReceiptStorageMode) {
        getPrefs(context).edit().putString(KEY_RECEIPT_STORAGE_MODE, mode.name).apply()
    }

    fun getConfig(context: Context): FirebaseConfig? {
        val prefs = getPrefs(context)
        val json = prefs.getString(KEY_FIREBASE_CONFIG, null) ?: return null
        return try {
            Gson().fromJson(json, FirebaseConfig::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun getImgbbKey(context: Context): String? {
        return getPrefs(context).getString(KEY_IMGBB_KEY, null)
    }

    fun updateImgbbKey(context: Context, imgbbKey: String) {
        getPrefs(context).edit().putString(KEY_IMGBB_KEY, imgbbKey.trim()).apply()
    }

    fun hasConfig(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_CONFIG_EXISTS, false)) return false
        return when (getStorageMode(context)) {
            StorageMode.LOCAL -> true
            StorageMode.CLOUD -> getConfig(context) != null
        }
    }

    fun clearConfig(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}
