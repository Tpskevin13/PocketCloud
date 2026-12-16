package com.pocketcloud.client.domain.usecase

import android.content.Context
import android.net.Uri
import com.pocketcloud.client.data.models.FileInfo
import com.pocketcloud.client.data.models.StorageInfo
import com.pocketcloud.client.data.repository.FileRepository

class GetFilesUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(path: String): List<FileInfo> = repository.getFiles(path)
}

class DeleteFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(path: String) = repository.deleteFile(path)
}

class RenameFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(from: String, to: String) = repository.renameFile(from, to)
}

class MoveFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(from: String, to: String) = repository.moveFile(from, to)
}

class CreateDirectoryUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(path: String) = repository.createDirectory(path)
}

class GetStorageInfoUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(): StorageInfo = repository.getStorageInfo()
}

class UploadFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(
        path: String,
        fileName: String,
        uri: Uri,
        context: Context,
        onProgress: ((Float) -> Unit)? = null
    ) = repository.uploadFile(
        remotePath = if (path.isEmpty()) fileName else "$path/$fileName",
        uri = uri,
        context = context,
        onProgress = onProgress
    )
}

class ReadFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(path: String): String = repository.readTextFile(path)
}

class WriteFileUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(path: String, content: String) = repository.writeTextFile(path, content)
}

class LoginUseCase(private val repository: FileRepository) {
    suspend operator fun invoke(password: String) = repository.login(password)
}
