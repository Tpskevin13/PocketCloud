package com.pocketcloud.client.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.remote.PocketCloudClient
import com.pocketcloud.client.data.repository.FileRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground service that handles uploads and downloads.
 *
 * WHY THIS EXISTS:
 * Running transfers in viewModelScope means Android can kill the process
 * any time it needs memory — which is exactly what happens with large files.
 * A Foreground Service keeps the process alive for the duration of the
 * transfer and shows a persistent notification with progress.
 */
class TransferService : Service() {

    companion object {
        private const val CHANNEL_ID = "pocketcloud_transfer"
        private const val NOTIF_ID   = 1001

        const val ACTION_UPLOAD   = "com.pocketcloud.UPLOAD"
        const val ACTION_DOWNLOAD = "com.pocketcloud.DOWNLOAD"
        const val ACTION_CANCEL   = "com.pocketcloud.CANCEL"
        const val EXTRA_PATH      = "path"
        const val EXTRA_FILE_NAME = "file_name"
        const val EXTRA_URI       = "uri"

        // Shared state observed by ExplorerViewModel via collectAsState
        private val _progress = MutableStateFlow<Float?>(null)
        private val _fileName = MutableStateFlow("")
        private val _isUpload = MutableStateFlow(true)
        private val _error    = MutableStateFlow<String?>(null)
        private val _done     = MutableStateFlow(false)

        val progress = _progress.asStateFlow()
        val fileName = _fileName.asStateFlow()
        val isUpload = _isUpload.asStateFlow()
        val error    = _error.asStateFlow()
        val done     = _done.asStateFlow()

        fun startUpload(context: Context, remotePath: String, name: String, uri: Uri) {
            context.startForegroundService(
                Intent(context, TransferService::class.java).apply {
                    action = ACTION_UPLOAD
                    putExtra(EXTRA_PATH, remotePath)
                    putExtra(EXTRA_FILE_NAME, name)
                    putExtra(EXTRA_URI, uri.toString())
                }
            )
        }

        fun startDownload(context: Context, remotePath: String, name: String) {
            context.startForegroundService(
                Intent(context, TransferService::class.java).apply {
                    action = ACTION_DOWNLOAD
                    putExtra(EXTRA_PATH, remotePath)
                    putExtra(EXTRA_FILE_NAME, name)
                }
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentJob: Job? = null
    private lateinit var repository: FileRepository

    override fun onCreate() {
        super.onCreate()
        createChannel()
        repository = FileRepository(PocketCloudClient(AuthManager(applicationContext)))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            currentJob?.cancel()
            stopSelf()
            return START_NOT_STICKY
        }

        val path = intent?.getStringExtra(EXTRA_PATH)     ?: return START_NOT_STICKY
        val name = intent.getStringExtra(EXTRA_FILE_NAME) ?: return START_NOT_STICKY
        val up   = intent.action == ACTION_UPLOAD

        _done.value     = false
        _error.value    = null
        _fileName.value = name
        _progress.value = 0f
        _isUpload.value = up

        startForeground(NOTIF_ID, buildNotification(name, 0f, up))

        currentJob = scope.launch {
            try {
                if (up) {
                    val uri = Uri.parse(intent.getStringExtra(EXTRA_URI) ?: error("No URI"))
                    repository.uploadFile(path, uri, applicationContext) { p ->
                        _progress.value = p
                        updateNotif(name, p, true)
                    }
                } else {
                    val file = repository.downloadFile(path, name, applicationContext) { p ->
                        _progress.value = p
                        updateNotif(name, p, false)
                    }
                    try { saveToDownloads(name, file) } finally { file.delete() }
                }
                _progress.value = 1f
                _done.value     = true
            } catch (e: CancellationException) {
                _progress.value = null
            } catch (e: Exception) {
                _error.value    = e.message
                _progress.value = null
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun saveToDownloads(name: String, file: java.io.File) {
        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, getMime(name))
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        contentResolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { it.copyTo(out, bufferSize = 256 * 1024) }
        }
    }

    private fun getMime(name: String) = when (name.substringAfterLast(".").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"
        "pdf" -> "application/pdf"; "mp4" -> "video/mp4"; "mp3" -> "audio/mpeg"
        "zip" -> "application/zip"; "txt" -> "text/plain"; "json" -> "application/json"
        else -> "application/octet-stream"
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "File Transfers", NotificationManager.IMPORTANCE_LOW)
            .apply { description = "Upload and download progress" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun buildNotification(name: String, progress: Float, up: Boolean): Notification {
        val pct = (progress * 100).toInt()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(if (up) "Uploading $name" else "Downloading $name")
            .setContentText("$pct%")
            .setSmallIcon(if (up) android.R.drawable.stat_sys_upload else android.R.drawable.stat_sys_download)
            .setProgress(100, pct, pct == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotif(name: String, progress: Float, up: Boolean) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotification(name, progress, up))
    }
}
