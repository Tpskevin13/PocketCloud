package com.example.pocketcloud.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketcloud.data.PreferencesManager
import com.example.pocketcloud.data.FileRepository
import com.example.pocketcloud.data.SessionHistoryManager
import com.example.pocketcloud.data.SessionRecord
import com.example.pocketcloud.data.UsersManager
import com.example.pocketcloud.data.UserPermission
import com.example.pocketcloud.data.ServerUser
import com.example.pocketcloud.domain.model.DeviceInfo
import com.example.pocketcloud.domain.model.DevicePermission
import com.example.pocketcloud.domain.model.StorageInfo
import com.example.pocketcloud.domain.model.FileStats
import com.example.pocketcloud.security.AuthManager
import com.example.pocketcloud.service.ServerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesManager = PreferencesManager(application)
    private val fileRepository = FileRepository()
    private val authManager = AuthManager(preferencesManager)
    private val usersManager = UsersManager(application)
    private val sessionHistoryManager = SessionHistoryManager(application)

    val isServerRunning = ServerService.isRunning
    val serverIp = ServerService.serverIp
    val serverPort = ServerService.serverPort
    val connectionLogs = ServerService.connectionLogs
    val serverStartTime = ServerService.serverStartTime
    val activeConnections = ServerService.activeConnections

    private val _storageInfo = MutableStateFlow<StorageInfo?>(null)
    val storageInfo = _storageInfo.asStateFlow()

    private val _fileStats = MutableStateFlow<FileStats?>(null)
    val fileStats = _fileStats.asStateFlow()

    init {
        updateStorageInfo()
        viewModelScope.launch {
            while (true) {
                delay(10000)
                updateStorageInfo()
            }
        }
    }

    private fun updateStorageInfo() {
        viewModelScope.launch {
            _storageInfo.value = fileRepository.getStorageInfo()
            _fileStats.value = fileRepository.getFileStats()
        }
    }

    fun toggleServer() {
        if (isServerRunning.value) {
            ServerService.stop(getApplication())
        } else {
            ServerService.start(getApplication())
        }
    }

    fun getUptimeString(startTime: Long): String {
        if (startTime == 0L) return "—"
        val diff = System.currentTimeMillis() - startTime
        val hours = diff / 3600000
        val minutes = (diff % 3600000) / 60000
        val seconds = (diff % 60000) / 1000
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }

    fun setPassword(password: String) {
        val hash = authManager.hashPassword(password)
        preferencesManager.setPasswordHash(hash)
        preferencesManager.setPassword(password)
    }

    fun getPassword(): String? = preferencesManager.getPassword()

    fun setPort(port: Int) {
        preferencesManager.setPort(port)
    }

    fun setStartOnBoot(enabled: Boolean) {
        preferencesManager.setStartOnBootEnabled(enabled)
    }

    fun isStartOnBootEnabled(): Boolean = preferencesManager.isStartOnBootEnabled()

    fun setShowNotifications(enabled: Boolean) {
        preferencesManager.setShowNotificationsEnabled(enabled)
    }

    fun isShowNotificationsEnabled(): Boolean = preferencesManager.isShowNotificationsEnabled()

    var themeMode by mutableStateOf(preferencesManager.getThemeMode())
        private set

    fun updateThemeMode(mode: String) {
        preferencesManager.setThemeMode(mode)
        themeMode = mode
    }

    fun getPort(): Int = preferencesManager.getPort()

    fun hasPassword(): Boolean = preferencesManager.getPasswordHash() != null

    // ── IP Blocker ────────────────────────────────────────────────────────
    var blockedIps by mutableStateOf(preferencesManager.getBlockedIps().toList().sorted())
        private set

    fun blockIp(ip: String) {
        if (ip.isNotBlank()) {
            preferencesManager.addBlockedIp(ip.trim())
            blockedIps = preferencesManager.getBlockedIps().toList().sorted()
        }
    }

    fun unblockIp(ip: String) {
        preferencesManager.removeBlockedIp(ip)
        blockedIps = preferencesManager.getBlockedIps().toList().sorted()
    }

    fun blockIpFromLog(ip: String) = blockIp(ip)

    // ── Devices ───────────────────────────────────────────────────────────
    var devices by mutableStateOf(listOf<DeviceInfo>())
        private set

    init {
        viewModelScope.launch {
            connectionLogs.collect { buildDevices() }
        }
    }

    private fun buildDevices() {
        val logs = ServerService.connectionLogs.value
        val grouped = logs.groupBy { it.clientIp }
        devices = grouped.map { (ip, ipLogs) ->
            // Check if IP matches a trusted device
            val trusted = usersManager.getUsers().firstOrNull { it.passwordHash == ip }
            DeviceInfo(
                ip = ip,
                name = trusted?.name ?: preferencesManager.getDeviceName(ip),
                permission = when {
                    trusted != null -> when (trusted.permission) {
                        UserPermission.READ_ONLY -> DevicePermission.READ_ONLY
                        else -> DevicePermission.FULL_ACCESS
                    }
                    else -> try {
                        DevicePermission.valueOf(preferencesManager.getDevicePermission(ip))
                    } catch (e: Exception) { DevicePermission.FULL_ACCESS }
                },
                logs = ipLogs.sortedByDescending { it.timestamp },
                lastSeen = ipLogs.maxOf { it.timestamp },
                isTrusted = trusted != null
            )
        }.sortedByDescending { it.lastSeen }
    }

    fun renameDevice(ip: String, name: String) {
        preferencesManager.setDeviceName(ip, name)
        val existing = usersManager.getUsers().firstOrNull { it.passwordHash == ip }
        if (existing != null) {
            // Update existing trusted device
            usersManager.removeUser(existing.id)
            usersManager.addUser(name, ip, existing.permission)
        } else {
            // Create new trusted device automatically
            usersManager.addUser(name, ip, UserPermission.FULL_ACCESS)
        }
        users = usersManager.getUsers()
        buildDevices()
    }

    fun setDevicePermission(ip: String, permission: DevicePermission) {
        preferencesManager.setDevicePermission(ip, permission.name)
        // Sync with trusted device if exists
        val userPerm = if (permission == DevicePermission.READ_ONLY)
            UserPermission.READ_ONLY else UserPermission.FULL_ACCESS
        usersManager.getUsers().firstOrNull { it.passwordHash == ip }?.let {
            usersManager.removeUser(it.id)
            usersManager.addUser(it.name, ip, userPerm)
        }
        users = usersManager.getUsers()
        buildDevices()
    }

    // ── Users ───────────────────────────────────────────────────────────────
    var users by mutableStateOf(usersManager.getUsers())
        private set

    fun addUser(name: String, ip: String, permission: UserPermission) {
        usersManager.addUser(name, ip, permission) // ip stored as passwordHash field
        users = usersManager.getUsers()
    }

    fun removeUser(id: String) {
        usersManager.removeUser(id)
        users = usersManager.getUsers()
    }

    // ── Session History ─────────────────────────────────────────────────────
    var sessionHistory by mutableStateOf(sessionHistoryManager.getSessions())
        private set

    fun recordConnection(ip: String, name: String) {
        sessionHistoryManager.recordConnection(ip, name)
        sessionHistory = sessionHistoryManager.getSessions()
    }

    fun recordDisconnection(ip: String) {
        sessionHistoryManager.recordDisconnection(ip)
        sessionHistory = sessionHistoryManager.getSessions()
    }

    fun clearSessionHistory() {
        sessionHistoryManager.clearHistory()
        sessionHistory = emptyList()
    }

    fun exportSessionsCsv(): String = sessionHistoryManager.exportToCsv()

    // ── Storage limit ─────────────────────────────────────────────────────
    // BUG FIX: the previous pattern used a private `var _storageLimitGb by mutableStateOf(...)`
    // with a separate public `val storageLimitGb: Float get() = _storageLimitGb`.
    // That compiles but the public getter is NOT a Compose State read — Compose won't
    // know to recompose when _storageLimitGb changes. Just expose the state directly.
    var storageLimitGb by mutableStateOf(preferencesManager.getStorageLimitGb())
        private set

    fun updateStorageLimitGb(gb: Float) {
        preferencesManager.setStorageLimitGb(gb)
        storageLimitGb = gb
    }

    fun isStorageLimitExceeded(): Boolean {
        if (storageLimitGb <= 0f) return false
        val usedGb = (storageInfo.value?.used ?: 0L) / (1024f * 1024f * 1024f)
        return usedGb >= storageLimitGb
    }
}
