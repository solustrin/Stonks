package com.trin.stonks.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.trin.stonks.ui.theme.StonksAccentTheme

data class StonksAppSettings(
    val isDarkTheme: Boolean = false,
    val accentTheme: StonksAccentTheme = StonksAccentTheme.EMERALD,
    val rememberWorkspace: Boolean = true,
    val currencySymbol: String = "RM",
    val lowStockThreshold: Int = 5,
    val stockWarningsEnabled: Boolean = true,
    val persistUpdateInventory: Boolean = false,
    val defaultUpdateInventory: Boolean = false
)

object AppPreferences {
    const val PREFS_NAME = "stonks_settings"
    private const val ENCRYPTED_PREFS_NAME = "stonks_settings_secure"
    private const val KEY_MIGRATED_FROM_LEGACY = "_migrated_legacy_v1"

    @Volatile
    private var cachedEncryptedPrefs: SharedPreferences? = null

    /**
     * Returns AES-256-GCM / AES-256-SIV encrypted app preferences and transparently migrates
     * any legacy plaintext preferences on first run.
     */
    fun getEncryptedPrefs(context: Context): SharedPreferences {
        cachedEncryptedPrefs?.let { return it }
        return synchronized(this) {
            cachedEncryptedPrefs?.let { return it }
            val appCtx = context.applicationContext
            val prefs = try {
                val masterKey = MasterKey.Builder(appCtx)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                val secure = EncryptedSharedPreferences.create(
                    appCtx,
                    ENCRYPTED_PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
                if (!secure.getBoolean(KEY_MIGRATED_FROM_LEGACY, false)) {
                    val legacy = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val editor = secure.edit()
                    legacy.all.forEach { (k, v) ->
                        when (v) {
                            is Boolean -> editor.putBoolean(k, v)
                            is Int -> editor.putInt(k, v)
                            is Long -> editor.putLong(k, v)
                            is Float -> editor.putFloat(k, v)
                            is String -> editor.putString(k, v)
                        }
                    }
                    editor.putBoolean(KEY_MIGRATED_FROM_LEGACY, true).apply()
                    if (legacy.all.isNotEmpty()) {
                        legacy.edit().clear().apply()
                    }
                }
                secure
            } catch (_: Exception) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
            cachedEncryptedPrefs = prefs
            prefs
        }
    }

    const val KEY_DARK_THEME = "dark_theme"
    const val KEY_ACCENT_THEME = "accent_theme"
    const val KEY_REMEMBER_WORKSPACE = "remember_workspace"
    const val KEY_WORKSPACE_ID = "workspace_id"
    const val KEY_CURRENCY_SYMBOL = "currency_symbol"
    const val KEY_LOW_STOCK_THRESHOLD = "low_stock_threshold"
    const val KEY_STOCK_WARNINGS_ENABLED = "stock_warnings_enabled"
    const val KEY_PERSIST_UPDATE_INVENTORY = "persist_update_inventory"
    const val KEY_DEFAULT_UPDATE_INVENTORY = "default_update_inventory"
    const val KEY_LAST_PROFILE = "last_profile"
    const val KEY_LAST_PAYMENT_TYPE = "last_payment_type"

    val CURRENCY_PRESETS = listOf("RM", "$", "S$", "€", "£", "Rp", "₱", "฿", "¥", "₹")

    fun loadSettings(prefs: SharedPreferences): StonksAppSettings {
        return StonksAppSettings(
            isDarkTheme = prefs.getBoolean(KEY_DARK_THEME, false),
            accentTheme = StonksAccentTheme.fromId(prefs.getString(KEY_ACCENT_THEME, StonksAccentTheme.EMERALD.id)),
            rememberWorkspace = prefs.getBoolean(KEY_REMEMBER_WORKSPACE, true),
            currencySymbol = sanitizeCurrencySymbol(prefs.getString(KEY_CURRENCY_SYMBOL, "RM")),
            lowStockThreshold = sanitizeLowStockThreshold(prefs.getInt(KEY_LOW_STOCK_THRESHOLD, 5)),
            stockWarningsEnabled = prefs.getBoolean(KEY_STOCK_WARNINGS_ENABLED, true),
            persistUpdateInventory = prefs.getBoolean(KEY_PERSIST_UPDATE_INVENTORY, false),
            defaultUpdateInventory = prefs.getBoolean(KEY_DEFAULT_UPDATE_INVENTORY, false)
        )
    }

    fun sanitizeCurrencySymbol(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isEmpty()) "RM" else trimmed.take(5)
    }

    fun sanitizeLowStockThreshold(raw: Int): Int = raw.coerceIn(1, 9999)

    fun resolveInitialUpdateInventory(
        persistEnabled: Boolean,
        savedValue: Boolean,
        explicitOverride: Boolean? = null
    ): Boolean {
        if (explicitOverride != null) return explicitOverride
        return if (persistEnabled) savedValue else false
    }

    fun setDarkTheme(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun setAccentTheme(prefs: SharedPreferences, accent: StonksAccentTheme): StonksAccentTheme {
        prefs.edit().putString(KEY_ACCENT_THEME, accent.id).apply()
        return accent
    }

    fun setRememberWorkspace(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBER_WORKSPACE, enabled).apply()
    }

    fun setCurrencySymbol(prefs: SharedPreferences, symbol: String): String {
        val clean = sanitizeCurrencySymbol(symbol)
        prefs.edit().putString(KEY_CURRENCY_SYMBOL, clean).apply()
        return clean
    }

    fun setLowStockThreshold(prefs: SharedPreferences, threshold: Int): Int {
        val clean = sanitizeLowStockThreshold(threshold)
        prefs.edit().putInt(KEY_LOW_STOCK_THRESHOLD, clean).apply()
        return clean
    }

    fun setStockWarningsEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STOCK_WARNINGS_ENABLED, enabled).apply()
    }

    fun setPersistUpdateInventory(prefs: SharedPreferences, persist: Boolean, currentValue: Boolean? = null) {
        prefs.edit().apply {
            putBoolean(KEY_PERSIST_UPDATE_INVENTORY, persist)
            if (currentValue != null) {
                putBoolean(KEY_DEFAULT_UPDATE_INVENTORY, currentValue)
            }
            apply()
        }
    }

    fun setDefaultUpdateInventory(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_UPDATE_INVENTORY, enabled).apply()
    }

    fun getLastProfile(prefs: SharedPreferences): String? = prefs.getString(KEY_LAST_PROFILE, null)

    fun setLastProfile(prefs: SharedPreferences, profile: String) {
        if (profile.isNotBlank()) {
            prefs.edit().putString(KEY_LAST_PROFILE, profile).apply()
        }
    }

    fun getLastPaymentType(prefs: SharedPreferences): String? = prefs.getString(KEY_LAST_PAYMENT_TYPE, null)

    fun setLastPaymentType(prefs: SharedPreferences, paymentType: String) {
        if (paymentType.isNotBlank()) {
            prefs.edit().putString(KEY_LAST_PAYMENT_TYPE, paymentType).apply()
        }
    }
}
