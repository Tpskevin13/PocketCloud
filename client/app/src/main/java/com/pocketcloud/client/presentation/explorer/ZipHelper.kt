package com.pocketcloud.client.presentation.explorer

import android.content.Context
import com.pocketcloud.client.data.models.FileInfo
import com.pocketcloud.client.data.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipHelper {

    /**
     * Downloads each non-directory file in [files], compresses them into a ZIP
     * and returns the resulting [File].
     *
     * Progress is reported in two phases:
     *   0.00 → 0.75  downloading individual files
     *   0.75 → 1.00  building the ZIP archive
     *
     * The returned file lives in a dedicated temp folder under [context.cacheDir].
     * The caller is responsible for deleting the returned file (and its parent dir)
     * after use — or call [cleanUp] with the file.
     */
    suspend fun compressFiles(
        files: List<FileInfo>,
        zipName: String,
        repository: FileRepository,
        context: Context,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "zip_${System.currentTimeMillis()}").also { it.mkdirs() }
        val zipFile = File(tempDir, zipName)
        val downloaded = mutableListOf<File>()

        try {
            val nonDirs = files.filter { !it.isDirectory }
            nonDirs.forEachIndexed { index, fileInfo ->
                val temp = repository.downloadFile(fileInfo.path, fileInfo.name, context)
                downloaded.add(temp)
                // Phase 1: 0 → 75 %
                onProgress((index + 1).toFloat() / nonDirs.size.coerceAtLeast(1) * 0.75f)
            }

            // Phase 2: 75 → 100 %
            ZipOutputStream(FileOutputStream(zipFile).buffered()).use { zos ->
                downloaded.forEachIndexed { index, file ->
                    zos.putNextEntry(ZipEntry(file.name))
                    FileInputStream(file).use { it.copyTo(zos, bufferSize = 65_536) }
                    zos.closeEntry()
                    onProgress(0.75f + (index + 1).toFloat() / downloaded.size.coerceAtLeast(1) * 0.25f)
                }
            }

            zipFile
        } catch (e: Exception) {
            // Clean everything on failure — caller gets the exception
            tempDir.deleteRecursively()
            throw e
        } finally {
            // Always free the per-file downloads; the zip itself is kept for the caller
            downloaded.forEach { it.delete() }
        }
    }

    /**
     * Extracts all entries from [zipFile] into a sibling directory.
     *
     * Returns the list of extracted files (directories excluded).
     * The caller is responsible for deleting the extracted files and their
     * parent directory after use — or call [cleanUp] with each file.
     *
     * Progress is reported 0 → 1 as entries are written.
     */
    suspend fun extractZip(
        zipFile: File,
        onProgress: (Float) -> Unit = {}
    ): List<File> = withContext(Dispatchers.IO) {
        val outDir = File(zipFile.parent, "extracted_${zipFile.nameWithoutExtension}")
            .also { it.mkdirs() }
        val entries = mutableListOf<File>()

        // Count entries first for accurate progress (fast pass)
        val totalEntries = ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var count = 0
            while (zis.nextEntry != null) { count++; zis.closeEntry() }
            count
        }

        var processed = 0
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                // Guard against path-traversal in ZIP entries
                val outFile = safeFile(outDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).buffered().use { zis.copyTo(it, bufferSize = 65_536) }
                    entries.add(outFile)
                }
                zis.closeEntry()
                processed++
                if (totalEntries > 0) onProgress(processed.toFloat() / totalEntries.toFloat())
                entry = zis.nextEntry
            }
        }

        entries
    }

    /**
     * Deletes the file and its parent directory (used to clean temp dirs).
     * Safe to call even if the file no longer exists.
     */
    fun cleanUp(file: File) {
        try { file.delete() } catch (_: Exception) {}
        try { file.parentFile?.let { if (it.list()?.isEmpty() == true) it.delete() } } catch (_: Exception) {}
    }

    // ── Internal helpers ──────────────────────────────────────────────────

    /**
     * Resolves [entryName] relative to [baseDir] and throws if the canonical
     * path escapes the base — prevents ZIP path-traversal attacks.
     */
    private fun safeFile(baseDir: File, entryName: String): File {
        val target = File(baseDir, entryName).canonicalFile
        if (!target.canonicalPath.startsWith(baseDir.canonicalPath + File.separator) &&
            target.canonicalPath != baseDir.canonicalPath) {
            throw SecurityException("ZIP path traversal detected: $entryName")
        }
        return target
    }
}
