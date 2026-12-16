package com.example.pocketcloud.security

import at.favre.lib.crypto.bcrypt.BCrypt
import com.example.pocketcloud.data.PreferencesManager

class AuthManager(private val preferencesManager: PreferencesManager) {

    fun hashPassword(password: String): String {
        return BCrypt.withDefaults().hashToString(12, password.toCharArray())
    }

    fun verifyPassword(password: String): Boolean {
        if (isLocked()) return false

        val storedHash = preferencesManager.getPasswordHash() ?: return false
        val result = BCrypt.verifyer().verify(password.toCharArray(), storedHash)

        if (result.verified) {
            preferencesManager.setFailedAttempts(0)
            preferencesManager.setLockoutUntil(0L)
            return true
        } else {
            val failedAttempts = preferencesManager.getFailedAttempts() + 1
            preferencesManager.setFailedAttempts(failedAttempts)
            
            if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                preferencesManager.setLockoutUntil(System.currentTimeMillis() + LOCKOUT_DURATION_MS)
            }
            return false
        }
    }

    fun isLocked(): Boolean {
        return System.currentTimeMillis() < preferencesManager.getLockoutUntil()
    }

    fun getLockoutTimeRemainingMinutes(): Long {
        if (!isLocked()) return 0
        return (preferencesManager.getLockoutUntil() - System.currentTimeMillis()) / (60 * 1000)
    }

    companion object {
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 15 * 60 * 1000L // 15 minutes
    }
}
