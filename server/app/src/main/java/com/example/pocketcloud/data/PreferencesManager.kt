package com.example.pocketcloud.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

class PreferencesManager(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secret_shared_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val regularPreferences: SharedPreferences = context.getSharedPreferences(
        "regular_prefs",
        Context.MODE_PRIVATE
    )

    fun getPasswordHash(): String? = sharedPreferences.getString(KEY_PASSWORD_HASH, null)
    fun setPasswordHash(hash: String) = sharedPreferences.edit().putString(KEY_PASSWORD_HASH, hash).apply()

    fun getPassword(): String? = sharedPreferences.getString(KEY_PASSWORD, null)
    fun setPassword(password: String) = sharedPreferences.edit().putString(KEY_PASSWORD, password).apply()

    fun getJwtSecret(): String {
        var secret = sharedPreferences.getString(KEY_JWT_SECRET, null)
        if (secret == null) {
            secret = UUID.randomUUID().toString()
            sharedPreferences.edit().putString(KEY_JWT_SECRET, secret).apply()
        }
        return secret
    }

    fun getPort(): Int = sharedPreferences.getInt(KEY_PORT, 8080)
    fun setPort(port: Int) = sharedPreferences.edit().putInt(KEY_PORT, port).apply()

    fun isStartOnBootEnabled(): Boolean = sharedPreferences.getBoolean(KEY_START_ON_BOOT, false)
    fun setStartOnBootEnabled(enabled: Boolean) = sharedPreferences.edit().putBoolean(KEY_START_ON_BOOT, enabled).apply()

    fun isShowNotificationsEnabled(): Boolean = sharedPreferences.getBoolean(KEY_SHOW_NOTIFICATIONS, true)
    fun setShowNotificationsEnabled(enabled: Boolean) = sharedPreferences.edit().putBoolean(KEY_SHOW_NOTIFICATIONS, enabled).apply()

    fun getThemeMode(): String = regularPreferences.getString(KEY_THEME_MODE, "system") ?: "system"
    fun setThemeMode(mode: String) = regularPreferences.edit().putString(KEY_THEME_MODE, mode).apply()

    fun getBlockedIps(): Set<String> =
        regularPreferences.getStringSet(KEY_BLOCKED_IPS, emptySet()) ?: emptySet()

    fun addBlockedIp(ip: String) {
        val current = getBlockedIps().toMutableSet()
        current.add(ip)
        regularPreferences.edit().putStringSet(KEY_BLOCKED_IPS, current).apply()
    }

    fun removeBlockedIp(ip: String) {
        val current = getBlockedIps().toMutableSet()
        current.remove(ip)
        regularPreferences.edit().putStringSet(KEY_BLOCKED_IPS, current).apply()
    }

    fun isIpBlocked(ip: String): Boolean = ip in getBlockedIps()

    fun getDeviceName(ip: String): String =
        regularPreferences.getString("device_name_$ip", ip) ?: ip

    fun setDeviceName(ip: String, name: String) =
        regularPreferences.edit().putString("device_name_$ip", name).apply()

    fun getDevicePermission(ip: String): String =
        regularPreferences.getString("device_perm_$ip", "FULL_ACCESS") ?: "FULL_ACCESS"

    fun setDevicePermission(ip: String, permission: String) =
        regularPreferences.edit().putString("device_perm_$ip", permission).apply()

    fun getFailedAttempts(): Int = regularPreferences.getInt(KEY_FAILED_ATTEMPTS, 0)
    fun setFailedAttempts(count: Int) = regularPreferences.edit().putInt(KEY_FAILED_ATTEMPTS, count).apply()

    fun getLockoutUntil(): Long = regularPreferences.getLong(KEY_LOCKOUT_UNTIL, 0L)
    fun setLockoutUntil(timestamp: Long) = regularPreferences.edit().putLong(KEY_LOCKOUT_UNTIL, timestamp).apply()

    fun getStorageLimitGb(): Float = regularPreferences.getFloat("storage_limit_gb", 0f)
    fun setStorageLimitGb(gb: Float) = regularPreferences.edit().putFloat("storage_limit_gb", gb).apply()

    companion object {
        private const val KEY_PASSWORD_HASH = "password_hash"
        private const val KEY_PASSWORD = "password_plain"
        private const val KEY_JWT_SECRET = "jwt_secret"
        private const val KEY_PORT = "port"
        private const val KEY_START_ON_BOOT = "start_on_boot"
        private const val KEY_SHOW_NOTIFICATIONS = "show_notifications"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BLOCKED_IPS = "blocked_ips"
    }
}
