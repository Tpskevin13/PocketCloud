package com.pocketcloud.client.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.pocketcloud.client.data.models.*
import com.pocketcloud.client.data.remote.PocketCloudClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder

class UnauthorizedException : Exception("Session expired")

// ─── Transfer strategy ────────────────────────────────────────────────────────
// FAST  (<50 MB) : file loaded into ByteArray, sent as raw body.
//                  No multipart overhead, maximum speed, uses RAM.
// STREAM (≥50 MB): streamed chunk by chunk via InputStreamBody.
//                  Never buffers full file in RAM, safe for 600 MB+.
private const val LARGE_FILE_THRESHOLD = 50L * 1024 * 1024  // 50 MB

// ─── True streaming body ──────────────────────────────────────────────────────
// Ktor's WriteChannelContent tells OkHttp to pull from the InputStream
// in 256 KB chunks instead of loading the entire file into memory first.
// This is the correct fix for OOM crashes on large uploads.
private class InputStreamBody(
    private val stream: InputStream,
    private val length: Long
) : OutgoingContent.WriteChannelContent() {
    override val contentLength: Long? = if (length > 0) length else null
    override val contentType: ContentType = ContentType.Application.OctetStream

    override suspend fun writeTo(channel: ByteWriteChannel) = withContext(Dispatchers.IO) {
        val buf = ByteArray(256 * 1024)
        stream.use { s ->
            while (true) {
                val n = s.read(buf)
                if (n <= 0) break
                channel.writeFully(buf, 0, n)
            }
        }
    }
}

class FileRepository(private val api: PocketCloudClient) {

    fun reinitialize() { api.rebuild() }

    // ── Internal helpers ──────────────────────────────────────────────────

    private suspend fun <T> handleApiCall(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: ResponseException) {
            if (e.response.status == HttpStatusCode.Unauthorized) throw UnauthorizedException()
            throw e
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx != -1 && c.moveToFirst()) c.getLong(idx) else -1L
            } ?: -1L

    private fun trackingStream(
        source: InputStream,
        totalBytes: Long,
        onProgress: (Float) -> Unit
    ): InputStream {
        var read = 0L
        return object : InputStream() {
            override fun read(): Int {
                val b = source.read()
                if (b != -1) tick(1)
                return b
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val n = source.read(b, off, len)
                if (n > 0) tick(n)
                return n
            }
            private fun tick(n: Int) {
                read += n
                if (totalBytes > 0) onProgress(minOf(1f, read.toFloat() / totalBytes))
            }
            override fun close() = source.close()
        }
    }

    // ── Auth ──────────────────────────────────────────────────────────────

    suspend fun login(password: String): LoginResponse = withContext(Dispatchers.IO) {
        handleApiCall {
            api.client.post("/auth/login") {
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(password))
            }.body()
        }
    }

    // ── File listing ──────────────────────────────────────────────────────

    suspend fun getFiles(path: String): List<FileInfo> = withContext(Dispatchers.IO) {
        handleApiCall {
            api.client.get("/files") { parameter("path", path) }.body()
        }
    }

    suspend fun getStorageInfo(): StorageInfo = withContext(Dispatchers.IO) {
        handleApiCall { api.client.get("/storage/info").body() }
    }

    // ── File mutations ────────────────────────────────────────────────────

    suspend fun deleteFile(path: String): HttpResponse = withContext(Dispatchers.IO) {
        handleApiCall { api.client.delete("/files/delete") { parameter("path", path) } }
    }

    suspend fun renameFile(from: String, to: String): HttpResponse = withContext(Dispatchers.IO) {
        handleApiCall {
            api.client.post("/files/rename") {
                contentType(ContentType.Application.Json)
                setBody(RenameRequest(from, to))
            }
        }
    }

    suspend fun moveFile(from: String, to: String): HttpResponse = withContext(Dispatchers.IO) {
        handleApiCall {
            api.client.post("/files/move") {
                contentType(ContentType.Application.Json)
                setBody(MoveRequest(from, to))
            }
        }
    }

    suspend fun createDirectory(path: String): HttpResponse = withContext(Dispatchers.IO) {
        handleApiCall { api.client.post("/files/mkdir") { parameter("path", path) } }
    }

    // ── Text editor ───────────────────────────────────────────────────────

    suspend fun readTextFile(path: String): String = withContext(Dispatchers.IO) {
        handleApiCall { api.client.get("/files/read") { parameter("path", path) }.body() }
    }

    suspend fun writeTextFile(path: String, content: String): HttpResponse =
        withContext(Dispatchers.IO) {
            handleApiCall {
                api.client.post("/files/write") {
                    parameter("path", path)
                    setBody(content.toByteArray(Charsets.UTF_8))
                    header(HttpHeaders.ContentType, "text/plain; charset=UTF-8")
                }
            }
        }

    // ── Upload ────────────────────────────────────────────────────────────
    //
    // [remotePath] already includes the filename — do NOT append fileName again.
    //
    // Strategy:
    //   FAST   (<50 MB) → ByteArray in RAM, raw PUT body, zero overhead, max speed.
    //   STREAM (≥50 MB) → InputStreamBody streams 256 KB at a time, never OOM.
    //
    // Note: multipart/form-data is intentionally avoided. Ktor's
    // MultiPartFormDataContent buffers parts before sending, which causes
    // OOM crashes on files above ~100–200 MB.

    suspend fun uploadFile(
        remotePath: String,
        uri: Uri,
        context: Context,
        onProgress: ((Float) -> Unit)? = null
    ): HttpResponse = withContext(Dispatchers.IO) {
        handleApiCall {
            val fileSize = queryFileSize(context, uri)
            val isLarge  = fileSize < 0 || fileSize >= LARGE_FILE_THRESHOLD

            if (!isLarge) {
                // ── FAST path ─────────────────────────────────────────────
                val bytes = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() }
                    ?: throw IllegalStateException("Cannot open URI: $uri")
                onProgress?.invoke(0.3f)
                val resp = api.uploadClient.put("/files/upload-raw") {
                    parameter("path", remotePath)
                    header(HttpHeaders.ContentType, "application/octet-stream")
                    header(HttpHeaders.ContentLength, bytes.size.toString())
                    setBody(bytes)
                }
                onProgress?.invoke(1f)
                resp
            } else {
                // ── STREAM path ───────────────────────────────────────────
                val raw     = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open URI: $uri")
                val tracked = if (onProgress != null)
                    trackingStream(raw, fileSize, onProgress)
                else raw

                api.uploadClient.put("/files/upload-raw") {
                    parameter("path", remotePath)
                    setBody(InputStreamBody(tracked, fileSize))
                }
            }
        }
    }

    // ── Download ──────────────────────────────────────────────────────────

    suspend fun downloadFile(
        path: String,
        fileName: String,
        context: Context,
        onProgress: ((Float) -> Unit)? = null
    ): File = withContext(Dispatchers.IO) {
        handleApiCall {
            val safeName = fileName.replace("/", "_")
            val dlDir    = File(context.filesDir, "downloads").also { it.mkdirs() }
            val tmp      = File(dlDir, "dl_${System.currentTimeMillis()}_$safeName")

            api.uploadClient.prepareGet("/files/download") {
                parameter("path", path)
            }.execute { response ->
                if (response.status == HttpStatusCode.Unauthorized) throw UnauthorizedException()

                val total = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L

                if (total > 0 && dlDir.freeSpace < total + 50L * 1024 * 1024)
                    throw IOException(
                        "Not enough storage: need ${total / (1024 * 1024)} MB, " +
                        "available ${dlDir.freeSpace / (1024 * 1024)} MB"
                    )

                val channel: ByteReadChannel = response.body()
                var read = 0L
                val buf  = ByteArray(256 * 1024)

                tmp.outputStream().buffered(256 * 1024).use { out ->
                    while (!channel.isClosedForRead) {
                        val n = channel.readAvailable(buf, 0, buf.size)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress?.invoke(minOf(1f, read.toFloat() / total))
                    }
                }
            }
            tmp
        }
    }

    // ── Utility ───────────────────────────────────────────────────────────

    fun getDownloadUrl(path: String, serverUrl: String): String =
        "$serverUrl/files/download?path=${URLEncoder.encode(path, "UTF-8")}"
}
