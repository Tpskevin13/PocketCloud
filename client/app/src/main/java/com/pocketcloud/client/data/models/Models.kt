package com.pocketcloud.client.data.models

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
data class LoginResponse(
    val token: String
)

@Serializable
data class LoginRequest(
    val password: String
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
