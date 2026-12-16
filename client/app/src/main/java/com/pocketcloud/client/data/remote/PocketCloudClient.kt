package com.pocketcloud.client.data.remote

import com.pocketcloud.client.data.local.AuthManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Encapsulates the Ktor HTTP client.
 *
 * Two separate clients are exposed:
 *  - [client]       → regular requests (short timeout)
 *  - [uploadClient] → file uploads / downloads (no timeout, streaming)
 *
 * Previously a single client with no timeout was used, which caused the
 * Android engine to silently drop large transfers mid-stream.
 */
class PocketCloudClient(private val authManager: AuthManager) {

    /** For normal API calls (list, delete, rename, login …) */
    var client: HttpClient = buildClient(isTransfer = false)
        private set

    /** For uploads and downloads — no read/write timeout so large files work */
    var uploadClient: HttpClient = buildClient(isTransfer = true)
        private set

    fun rebuild() {
        client.close()
        uploadClient.close()
        client       = buildClient(isTransfer = false)
        uploadClient = buildClient(isTransfer = true)
    }

    private fun buildClient(isTransfer: Boolean): HttpClient = HttpClient(OkHttp) {

        engine {
            config {
                // OkHttp: sin timeout de lectura para transferencias grandes
                readTimeout(if (isTransfer) 0L else 30_000L, java.util.concurrent.TimeUnit.MILLISECONDS)
                writeTimeout(if (isTransfer) 0L else 30_000L, java.util.concurrent.TimeUnit.MILLISECONDS)
                connectTimeout(15_000L, java.util.concurrent.TimeUnit.MILLISECONDS)
            }
        }

        install(ContentNegotiation) {
            json(Json {
                prettyPrint        = true
                isLenient          = true
                ignoreUnknownKeys  = true
            })
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 15_000L
            // For transfers: no request or socket timeout (file can be arbitrarily large)
            requestTimeoutMillis = if (isTransfer) Long.MAX_VALUE else 30_000L
            socketTimeoutMillis  = if (isTransfer) Long.MAX_VALUE else 30_000L
        }

        install(Logging) {
            // Avoid logging bodies for transfers — would buffer the whole file in memory
            level = if (isTransfer) LogLevel.INFO else LogLevel.BODY
        }

        install(Auth) {
            bearer {
                loadTokens {
                    authManager.token?.let { BearerTokens(it, "") }
                }
            }
        }

        defaultRequest {
            url(authManager.serverUrl ?: "")
        }
    }
}
