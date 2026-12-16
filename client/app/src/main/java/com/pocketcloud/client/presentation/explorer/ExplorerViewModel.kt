package com.pocketcloud.client.presentation.explorer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.models.FileInfo
import com.pocketcloud.client.data.models.StorageInfo
import com.pocketcloud.client.data.repository.FileRepository
import com.pocketcloud.client.data.repository.UnauthorizedException
import com.pocketcloud.client.domain.usecase.*
import com.pocketcloud.client.presentation.util.NotificationHelper
import com.pocketcloud.client.service.TransferService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import android.content.Intent

enum class SortBy { NAME, DATE, SIZE }
enum class SortOrder { ASC, DESC }

data class TransferRecord(
    val fileName: String,
    val type: String,
    val timestamp: Long,
    val success: Boolean
)

class ExplorerViewModel(
    private val getFilesUseCase: GetFilesUseCase,
    private val getStorageInfoUseCase: GetStorageInfoUseCase,
    private val deleteFileUseCase: DeleteFileUseCase,
    private val renameFileUseCase: RenameFileUseCase,
    private val moveFileUseCase: MoveFileUseCase,
    private val createDirectoryUseCase: CreateDirectoryUseCase,
    private val uploadFileUseCase: UploadFileUseCase,
    private val repository: FileRepository,
    private val authManager: AuthManager,
    private val readFileUseCase: ReadFileUseCase = ReadFileUseCase(repository),
    private val writeFileUseCase: WriteFileUseCase = WriteFileUseCase(repository)
) : ViewModel() {

    // ── Navigation ────────────────────────────────────────────────────────
    private val pathStack = mutableListOf<String>()
    var canGoBack by mutableStateOf(false); private set
    var currentPath by mutableStateOf("")
    var pathSegments by mutableStateOf(listOf<Pair<String, String>>())
        private set

    private fun updateBreadcrumb() {
        pathSegments = buildList {
            add("Root" to "")
            var accumulated = ""
            for (seg in currentPath.split("/").filter { it.isNotEmpty() }) {
                accumulated = if (accumulated.isEmpty()) seg else "$accumulated/$seg"
                add(seg to accumulated)
            }
        }
    }

    // ── File list ─────────────────────────────────────────────────────────
    var files by mutableStateOf<List<FileInfo>>(emptyList())
    var storageInfo by mutableStateOf<StorageInfo?>(null)
    var isLoading by mutableStateOf(false)
    var isRefreshing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var isGridView by mutableStateOf(false)

    // ── Sort ──────────────────────────────────────────────────────────────
    var sortBy by mutableStateOf(SortBy.NAME)
    var sortOrder by mutableStateOf(SortOrder.ASC)

    // derivedStateOf caches the result and only recomputes when files / searchQuery /
    // sortBy / sortOrder actually change — prevents re-sorting on every scroll frame.
    val filteredFiles: List<FileInfo> by derivedStateOf {
        val base = if (searchQuery.isEmpty()) files
                   else files.filter { it.name.contains(searchQuery, ignoreCase = true) }
        val comparator: Comparator<FileInfo> = when (sortBy) {
            SortBy.NAME -> compareBy { it.name.lowercase() }
            SortBy.DATE -> compareBy { it.lastModified }
            SortBy.SIZE -> compareBy { it.size }
        }
        val sorted = if (sortOrder == SortOrder.ASC) base.sortedWith(comparator)
                     else base.sortedWith(comparator).reversed()
        sorted.sortedByDescending { it.isDirectory }
    }

    // ── Multi-select ──────────────────────────────────────────────────────
    var selectedPaths by mutableStateOf(setOf<String>()); private set
    val isSelectMode: Boolean get() = selectedPaths.isNotEmpty()

    fun toggleSelection(path: String) {
        onUserInteraction()
        selectedPaths = if (path in selectedPaths) selectedPaths - path else selectedPaths + path
    }
    fun clearSelection() { selectedPaths = emptySet() }
    fun selectAll() { selectedPaths = filteredFiles.map { it.path }.toSet() }

    fun deleteSelected() {
        val paths = selectedPaths.toList(); clearSelection()
        viewModelScope.launch {
            var errors = 0
            for (path in paths) {
                try { deleteFileUseCase(path) }
                catch (e: UnauthorizedException) { handleUnauthorized(); return@launch }
                catch (e: Exception) { errors++ }
            }
            _snackbarEvent.emit(if (errors == 0) "Deleted ${paths.size} item(s)" else "$errors item(s) could not be deleted")
            refresh()
        }
    }

    fun downloadSelected(context: Context) {
        val items = filteredFiles.filter { it.path in selectedPaths && !it.isDirectory }
        if (items.isEmpty()) { viewModelScope.launch { _snackbarEvent.emit("No files selected to download") }; return }
        clearSelection()
        viewModelScope.launch {
            var success = 0; var errors = 0
            for (file in items) {
                try {
                    transferFileName = file.name; downloadProgress = 0f
                    val temp = repository.downloadFile(file.path, file.name, context) { p -> downloadProgress = p }
                    try { saveToDownloads(context, file.name, temp) } finally { temp.delete() }
                    success++; addTransferRecord(file.name, "Downloaded", true)
                } catch (e: UnauthorizedException) { downloadProgress = null; handleUnauthorized(); return@launch }
                catch (e: Exception) { errors++; addTransferRecord(file.name, "Downloaded", false) }
            }
            downloadProgress = null
            _snackbarEvent.emit(if (errors == 0) "Downloaded $success file(s)" else "Downloaded $success, $errors failed")
        }
    }

    // ── Connectivity ──────────────────────────────────────────────────────
    var isServerReachable by mutableStateOf(true)

    // ── Picker ────────────────────────────────────────────────────────────
    var pickerFolders by mutableStateOf<List<FileInfo>>(emptyList())
    var isPickerLoading by mutableStateOf(false)

    // ── Transfer ─────────────────────────────────────────────────────────
    var uploadProgress by mutableStateOf<Float?>(null)
    var downloadProgress by mutableStateOf<Float?>(null)
    var transferFileName by mutableStateOf("")

    // ── Transfer history ──────────────────────────────────────────────────
    var transferHistory by mutableStateOf(listOf<TransferRecord>()); private set
    private fun addTransferRecord(fileName: String, type: String, success: Boolean) {
        transferHistory = (listOf(TransferRecord(fileName, type, System.currentTimeMillis(), success)) + transferHistory).take(50)
    }
    fun clearHistory() { transferHistory = emptyList() }

    // ── Search ────────────────────────────────────────────────────────────
    var searchQuery by mutableStateOf("")

    // ── PDF viewer ────────────────────────────────────────────────────────
    var pdfViewerFile by mutableStateOf<FileInfo?>(null)
    fun openPdfViewer(file: FileInfo) { onUserInteraction(); pdfViewerFile = file }
    fun closePdfViewer() { pdfViewerFile = null }

    // ── Offline cache ─────────────────────────────────────────────────────
    var isOffline by mutableStateOf(false); private set

    private fun saveOfflineCache(context: Context, fileList: List<FileInfo>) {
        try {
            val prefs = context.getSharedPreferences("pocketcloud_offline", Context.MODE_PRIVATE)
            val json = fileList.joinToString("||") {
                "${it.name}\t${it.path}\t${it.size}\t${it.isDirectory}\t${it.lastModified}\t${it.mimeType ?: ""}"
            }
            prefs.edit().putString("cache_${currentPath.replace("/", "_")}", json).apply()
        } catch (e: Exception) { Log.e("PocketCloud", "Cache save failed", e) }
    }

    private fun loadOfflineCache(context: Context): List<FileInfo> {
        return try {
            val prefs = context.getSharedPreferences("pocketcloud_offline", Context.MODE_PRIVATE)
            val json = prefs.getString("cache_${currentPath.replace("/", "_")}", null) ?: return emptyList()
            json.split("||").mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size >= 5) FileInfo(
                    name = parts[0], path = parts[1],
                    size = parts[2].toLongOrNull() ?: 0,
                    isDirectory = parts[3].toBooleanStrictOrNull() ?: false,
                    lastModified = parts[4].toLongOrNull() ?: 0,
                    mimeType = parts.getOrNull(5)?.ifEmpty { null }
                ) else null
            }
        } catch (e: Exception) { emptyList() }
    }

    // ── ZIP operations ────────────────────────────────────────────────────
    fun compressSelected(context: Context) {
        val items = filteredFiles.filter { it.path in selectedPaths }
        if (items.isEmpty()) return
        val zipName = (if (items.size == 1) items.first().name.substringBeforeLast(".") else "archive") + ".zip"
        clearSelection()
        viewModelScope.launch {
            var zipFile: java.io.File? = null
            try {
                transferFileName = zipName; uploadProgress = 0f
                // Phase 1+2: download+zip (0→75%), then upload (0→100% shown as second pass)
                zipFile = ZipHelper.compressFiles(items, zipName, repository, context) { p ->
                    // Map compress phase to first half of the progress bar
                    uploadProgress = p * 0.5f
                }
                val uri = Uri.fromFile(zipFile)
                uploadFileUseCase(currentPath, zipName, uri, context) { p ->
                    uploadProgress = 0.5f + p * 0.5f
                }
                uploadProgress = null
                _snackbarEvent.emit("Compressed: $zipName"); refresh()
            } catch (e: UnauthorizedException) {
                uploadProgress = null; handleUnauthorized()
            } catch (e: Exception) {
                uploadProgress = null
                _snackbarEvent.emit("Compression failed: ${e.message}")
            } finally {
                // Clean up the zip file and its temp directory
                zipFile?.let { ZipHelper.cleanUp(it) }
            }
        }
    }

    fun extractZip(file: FileInfo, context: Context) {
        onUserInteraction()
        viewModelScope.launch {
            var tempZip: java.io.File? = null
            val uploadedFiles = mutableListOf<java.io.File>()
            try {
                transferFileName = file.name; downloadProgress = 0f
                // Download zip: 0→40 %
                tempZip = repository.downloadFile(file.path, file.name, context) { p ->
                    downloadProgress = p * 0.4f
                }
                // Extract: 40→60 %
                val extracted = ZipHelper.extractZip(tempZip) { p ->
                    downloadProgress = 0.4f + p * 0.2f
                }
                // Upload each file: 60→100 %
                extracted.forEachIndexed { index, f ->
                    uploadedFiles.add(f)
                    uploadFileUseCase(currentPath, f.name, Uri.fromFile(f), context) { p ->
                        val base = 0.6f + index.toFloat() / extracted.size.coerceAtLeast(1) * 0.4f
                        downloadProgress = base + p * (0.4f / extracted.size.coerceAtLeast(1))
                    }
                }
                downloadProgress = null
                _snackbarEvent.emit("Extracted ${extracted.size} file(s)")
                refresh()
            } catch (e: UnauthorizedException) {
                downloadProgress = null; handleUnauthorized()
            } catch (e: Exception) {
                downloadProgress = null
                _snackbarEvent.emit("Extraction failed: ${e.message}")
            } finally {
                // Delete extracted temp files and their parent dir
                uploadedFiles.forEach { ZipHelper.cleanUp(it) }
                // Delete the downloaded zip
                tempZip?.delete()
            }
        }
    }

    // ── Text editor ───────────────────────────────────────────────────────
    var editorFile by mutableStateOf<FileInfo?>(null)
    var editorContent by mutableStateOf("")
    var editorLoading by mutableStateOf(false)
    var editorSaving by mutableStateOf(false)

    // ── Events ────────────────────────────────────────────────────────────
    private val _snackbarEvent = MutableSharedFlow<String>()
    val snackbarEvent = _snackbarEvent.asSharedFlow()

    private val _sessionExpired = MutableSharedFlow<Unit>()
    val sessionExpired = _sessionExpired.asSharedFlow()

    // ── Inactivity (30 min) ───────────────────────────────────────────────
    private var lastInteractionTime = System.currentTimeMillis()
    init { startInactivityWatcher() }

    fun onUserInteraction() { lastInteractionTime = System.currentTimeMillis() }

    private fun startInactivityWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                if (pathStack.isEmpty()) continue
                if (System.currentTimeMillis() - lastInteractionTime > 30 * 60_000L) {
                    _snackbarEvent.emit("Session expired due to inactivity")
                    handleUnauthorized(); break
                }
            }
        }
    }

    fun getToken() = authManager.token
    fun getServerUrl() = authManager.serverUrl
    fun getRepository() = repository

    fun getDownloadUrl(path: String): String {
        val encoded = URLEncoder.encode(path, "UTF-8")
        return "${authManager.serverUrl}/files/download?path=$encoded"
    }

    private suspend fun handleUnauthorized() {
        authManager.clearToken()
        _sessionExpired.emit(Unit)
    }

    // ── Navigation ────────────────────────────────────────────────────────
    fun initRoot() {
        if (pathStack.isEmpty()) {
            repository.reinitialize(); pathStack.add("")
            updateBreadcrumb(); refresh()
        }
    }

    fun navigateTo(path: String) {
        onUserInteraction(); clearSelection()
        pathStack.add(path); canGoBack = pathStack.size > 1
        currentPath = path; files = emptyList()
        updateBreadcrumb(); refresh()
    }

    fun navigateBack(): Boolean {
        onUserInteraction()
        if (pathStack.size <= 1) return false
        clearSelection(); pathStack.removeAt(pathStack.lastIndex)
        canGoBack = pathStack.size > 1; currentPath = pathStack.last()
        files = emptyList(); updateBreadcrumb(); refresh()
        return true
    }

    fun navigateToSegment(path: String) {
        onUserInteraction(); clearSelection()
        if (path.isEmpty()) {
            pathStack.clear(); pathStack.add("")
        } else {
            val idx = pathStack.indexOf(path)
            if (idx >= 0) {
                while (pathStack.size > idx + 1) pathStack.removeAt(pathStack.lastIndex)
            } else {
                pathStack.clear(); pathStack.add("")
                path.split("/").filter { it.isNotEmpty() }.fold("") { acc, seg ->
                    val full = if (acc.isEmpty()) seg else "$acc/$seg"
                    pathStack.add(full); full
                }
            }
        }
        canGoBack = pathStack.size > 1; currentPath = pathStack.last()
        files = emptyList(); updateBreadcrumb(); refresh()
    }

    // ── Data loading ──────────────────────────────────────────────────────
    fun loadFoldersForPicker(path: String) {
        viewModelScope.launch {
            isPickerLoading = true
            try { pickerFolders = getFilesUseCase(path).filter { it.isDirectory } }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { pickerFolders = emptyList() }
            finally { isPickerLoading = false }
        }
    }

    fun refresh(context: Context? = null) {
        viewModelScope.launch {
            if (files.isEmpty()) isLoading = true else isRefreshing = true
            error = null
            try {
                val loaded = getFilesUseCase(currentPath)
                files = loaded
                if (context != null) saveOfflineCache(context, loaded)
                storageInfo = getStorageInfoUseCase()
                isServerReachable = true
                isOffline = false
            } catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) {
                isServerReachable = false
                isOffline = true
                if (context != null) {
                    val cached = loadOfflineCache(context)
                    if (cached.isNotEmpty()) { files = cached; error = "Showing cached files" }
                    else error = "No cached files available"
                } else {
                    error = "Server unreachable"
                }
            }
            finally { isLoading = false; isRefreshing = false }
        }
    }

    @Deprecated("Use refresh(context) instead", ReplaceWith("refresh(context)"))
    fun refreshWithContext(context: Context) = refresh(context)

    // ── Text editor ───────────────────────────────────────────────────────
    fun openTextEditor(file: FileInfo) {
        viewModelScope.launch {
            editorFile = file; editorLoading = true
            try { editorContent = readFileUseCase(file.path) }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { editorContent = ""; _snackbarEvent.emit("Could not read file: ${e.message}") }
            finally { editorLoading = false }
        }
    }

    fun createTextFile(name: String) {
        viewModelScope.launch {
            try {
                val path = if (currentPath.isEmpty()) name else "$currentPath/$name"
                writeFileUseCase(path, ""); refresh()
                editorFile = FileInfo(name = name, path = path, size = 0,
                    isDirectory = false, lastModified = System.currentTimeMillis(), mimeType = "text/plain")
                editorContent = ""
            } catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { _snackbarEvent.emit("Could not create file: ${e.message}") }
        }
    }

    fun saveTextFile(content: String) {
        val file = editorFile ?: return
        viewModelScope.launch {
            editorSaving = true
            try { writeFileUseCase(file.path, content); editorContent = content; _snackbarEvent.emit("Saved"); refresh() }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { _snackbarEvent.emit("Could not save: ${e.message}") }
            finally { editorSaving = false }
        }
    }

    fun closeEditor() { editorFile = null; editorContent = "" }

    // ── File operations ───────────────────────────────────────────────────
    fun deleteFile(path: String) {
        onUserInteraction()
        viewModelScope.launch {
            try { deleteFileUseCase(path); _snackbarEvent.emit("Deleted successfully"); refresh() }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { error = "Failed to delete: ${e.message}" }
        }
    }

    fun renameFile(from: String, to: String) {
        onUserInteraction()
        viewModelScope.launch {
            try { renameFileUseCase(from, to); _snackbarEvent.emit("Renamed successfully"); refresh() }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { error = "Failed to rename: ${e.message}" }
        }
    }

    fun createDirectory(name: String) {
        onUserInteraction()
        viewModelScope.launch {
            try {
                val path = if (currentPath.isEmpty()) name else "$currentPath/$name"
                createDirectoryUseCase(path); _snackbarEvent.emit("Folder created"); refresh()
            } catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { error = "Failed to create folder: ${e.message}" }
        }
    }

    fun uploadFile(fileName: String, uri: Uri, context: Context) {
        val appContext = context.applicationContext
        // Delegar al TransferService (Foreground Service) para que Android
        // no mate el proceso a mitad de la transferencia.
        val remotePath = if (currentPath.isEmpty()) fileName else "$currentPath/$fileName"
        TransferService.startUpload(appContext, remotePath, fileName, uri)
        transferFileName = fileName
        viewModelScope.launch {
            // Observar el progreso que publica el servicio
            TransferService.progress.collect { p ->
                if (p == null || p >= 1f) {
                    uploadProgress = null
                    if (p != null) {
                        _snackbarEvent.emit("Uploaded: $fileName")
                        addTransferRecord(fileName, "Uploaded", true)
                        NotificationHelper.notifyUploadComplete(appContext, fileName)
                        refresh()
                    }
                    return@collect
                }
                uploadProgress = p
            }
        }
        viewModelScope.launch {
            TransferService.error.collect { err ->
                if (err != null) {
                    uploadProgress = null
                    addTransferRecord(fileName, "Uploaded", false)
                    _snackbarEvent.emit("Upload failed: $err")
                }
            }
        }
    }

    fun moveFile(from: String, to: String) {
        onUserInteraction()
        viewModelScope.launch {
            try { moveFileUseCase(from, to); _snackbarEvent.emit("Moved successfully"); refresh() }
            catch (e: UnauthorizedException) { handleUnauthorized() }
            catch (e: Exception) { error = "Failed to move: ${e.message}" }
        }
    }

    fun downloadFile(path: String, fileName: String, context: Context) {
        onUserInteraction()
        val appContext = context.applicationContext
        TransferService.startDownload(appContext, path, fileName)
        transferFileName = fileName
        downloadProgress = 0f
        viewModelScope.launch {
            TransferService.progress.collect { p ->
                if (p == null || p >= 1f) {
                    downloadProgress = null
                    if (p != null) {
                        _snackbarEvent.emit("Downloaded: $fileName")
                        addTransferRecord(fileName, "Downloaded", true)
                        NotificationHelper.notifyDownloadComplete(appContext, fileName)
                    }
                    return@collect
                }
                downloadProgress = p
            }
        }
        viewModelScope.launch {
            TransferService.error.collect { err ->
                if (err != null) {
                    downloadProgress = null
                    addTransferRecord(fileName, "Downloaded", false)
                    _snackbarEvent.emit("Download failed: $err")
                }
            }
        }
    }

    fun shareFile(path: String, fileName: String, context: Context) {
        onUserInteraction()
        viewModelScope.launch {
            try {
                // Limpiar temp files viejos antes de descargar el nuevo
                cleanShareTempFiles(context)

                transferFileName = fileName; downloadProgress = 0f
                val temp = repository.downloadFile(path, fileName, context) { p -> downloadProgress = p }

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    temp
                )

                // Cerrar el overlay ANTES de mostrar el chooser
                downloadProgress = null

                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = getMimeType(fileName)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    // FLAG_GRANT_READ_URI_PERMISSION solo en el intent inner
                    // FLAG_ACTIVITY_NEW_TASK solo en el chooser (startActivity desde coroutine)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(intent, "Share $fileName")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                addTransferRecord(fileName, "Shared", true)
            } catch (e: UnauthorizedException) { downloadProgress = null; handleUnauthorized() }
            catch (e: Exception) {
                downloadProgress = null
                addTransferRecord(fileName, "Shared", false)
                _snackbarEvent.emit("Share failed: ${e.message}")
            }
        }
    }

    private fun cleanShareTempFiles(context: Context) {
        try {
            File(context.filesDir, "downloads")
                .listFiles { f -> f.name.startsWith("dl_") }
                ?.forEach { it.delete() }
        } catch (_: Exception) {}
    }

    private suspend fun saveToDownloads(context: Context, fileName: String, file: File) =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, getMimeType(fileName))
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw Exception("Could not create file in Downloads")
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { inp ->
                    // 256 KB buffer — reduce syscalls from ~131k to ~4k for a 1 GB file
                    inp.copyTo(out, bufferSize = 256 * 1024)
                }
            } ?: throw Exception("Could not open output stream")
        }

    private fun getMimeType(fileName: String): String =
        when (fileName.substringAfterLast(".", "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"
            "pdf" -> "application/pdf"; "mp4" -> "video/mp4"; "mp3" -> "audio/mpeg"
            "zip" -> "application/zip"; "txt" -> "text/plain"; "json" -> "application/json"
            else -> "application/octet-stream"
        }
}
