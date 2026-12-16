package com.example.pocketcloud.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class FileInfo(
    val name: String,
    val size: Long,
    val isDirectory: Boolean,
    val lastModified: Long,
    val mimeType: String?,
    val path: String
)

@Serializable
data class StorageInfo(
    val total: Long,
    val used: Long,
    val free: Long
)

@Serializable
data class LoginRequest(
    val password: String
)

@Serializable
data class LoginResponse(
    val token: String
)

@Serializable
data class RenameRequest(
    val from: String,
    val to: String
)

@Serializable
data class MoveRequest(
    val from: String,
    val to: String
)

data class ConnectionLog(
    val timestamp: Long,
    val clientIp: String,
    val endpoint: String,
    val method: String
)

enum class DevicePermission { FULL_ACCESS, READ_ONLY }

data class DeviceInfo(
    val ip: String,
    val name: String,
    val permission: DevicePermission,
    val logs: List<ConnectionLog>,
    val lastSeen: Long,
    val isTrusted: Boolean = false
)

data class FileStats(
    val totalFiles: Int,
    val totalFolders: Int,
    val imageCount: Int,
    val videoCount: Int,
    val audioCount: Int,
    val documentCount: Int,
    val otherCount: Int
)
