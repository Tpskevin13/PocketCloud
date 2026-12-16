package com.example.pocketcloud.data

import android.os.Environment
import android.webkit.MimeTypeMap
import com.example.pocketcloud.domain.model.FileInfo
import com.example.pocketcloud.domain.model.FileStats
import com.example.pocketcloud.domain.model.StorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class FileRepository {
    private val root = Environment.getExternalStorageDirectory()

    private fun sanitizePath(path: String?): File {
        val file = File(root, path ?: "").canonicalFile
        if (!file.path.startsWith(root.canonicalPath)) {
            throw SecurityException("Access denied: path outside external storage")
        }
        return file
    }

    suspend fun listFiles(path: String?): List<FileInfo> = withContext(Dispatchers.IO) {
        val dir = sanitizePath(path)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()

        dir.listFiles()?.map { file ->
            FileInfo(
                name = file.name,
                size = file.length(),
                isDirectory = file.isDirectory,
                lastModified = file.lastModified(),
                mimeType = getMimeType(file),
                path = file.path.removePrefix(root.path).trimStart('/')
            )
        } ?: emptyList()
    }

    private fun getMimeType(file: File): String? {
        if (file.isDirectory) return "inode/directory"
        val extension = file.extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    }

    suspend fun getFile(path: String): File = withContext(Dispatchers.IO) {
        val file = sanitizePath(path)
        if (!file.exists() || !file.isFile) throw NoSuchFileException(file)
        file
    }

    suspend fun saveFile(path: String, inputStream: InputStream) = withContext(Dispatchers.IO) {
        val file = sanitizePath(path)
        file.parentFile?.mkdirs()
        // BUG FIX: copyTo() default buffer es 8 KB — para un archivo de 1 GB
        // son ~131.000 syscalls. Con 256 KB baja a ~4.000 y la velocidad
        // de escritura mejora sustancialmente en redes WiFi rápidas.
        file.outputStream().buffered(256 * 1024).use { output ->
            inputStream.copyTo(output, bufferSize = 256 * 1024)
        }
    }

    suspend fun deleteFile(path: String) = withContext(Dispatchers.IO) {
        val file = sanitizePath(path)
        if (file.exists()) {
            val deleted = if (file.isDirectory) {
                file.deleteRecursively()
            } else {
                file.delete()
            }
            if (!deleted) {
                throw IOException("Failed to delete: ${file.path}")
            }
        }
    }

    suspend fun renameFile(from: String, to: String) = withContext(Dispatchers.IO) {
        val src = sanitizePath(from)
        val dst = sanitizePath(to)
        if (src.exists()) {
            if (!src.renameTo(dst)) {
                throw IOException("Failed to rename file")
            }
        }
    }

    suspend fun moveFile(from: String, to: String) = withContext(Dispatchers.IO) {
        val src = sanitizePath(from)
        val dst = sanitizePath(to)
        if (src.exists()) {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    suspend fun createDirectory(path: String) = withContext(Dispatchers.IO) {
        val dir = sanitizePath(path)
        dir.mkdirs()
    }

    suspend fun readTextFile(path: String): String = withContext(Dispatchers.IO) {
        val file = sanitizePath(path)
        if (!file.exists() || !file.isFile) throw NoSuchFileException(file)
        file.readText()
    }

    suspend fun writeTextFile(path: String, content: String) = withContext(Dispatchers.IO) {
        val file = sanitizePath(path)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    suspend fun getStorageInfo(): StorageInfo = withContext(Dispatchers.IO) {
        val total = root.totalSpace
        val free = root.freeSpace
        val used = total - free
        StorageInfo(total, used, free)
    }

    suspend fun getFileStats(): FileStats = withContext(Dispatchers.IO) {
        var files = 0; var folders = 0
        var images = 0; var videos = 0; var audios = 0; var docs = 0; var others = 0
        // BUG FIX: wrap in runCatching — if root is not accessible (Android 11+ scoped
        // storage without READ_EXTERNAL_STORAGE) this would crash the server coroutine.
        runCatching {
            fun walk(dir: File) {
                // BUG FIX: listFiles() can return null (IO error or empty dir) — was
                // calling forEach directly which would NPE on null.
                dir.listFiles()?.forEach { f ->
                    if (f.isDirectory) { folders++; walk(f) }
                    else {
                        files++
                        val mime = MimeTypeMap.getSingleton()
                            .getMimeTypeFromExtension(f.extension.lowercase()) ?: ""
                        when {
                            mime.startsWith("image/")       -> images++
                            mime.startsWith("video/")       -> videos++
                            mime.startsWith("audio/")       -> audios++
                            mime.startsWith("application/")
                            || mime.startsWith("text/")     -> docs++
                            else                            -> others++
                        }
                    }
                }
            }
            walk(root)
        }
        FileStats(files, folders, images, videos, audios, docs, others)
    }
}
