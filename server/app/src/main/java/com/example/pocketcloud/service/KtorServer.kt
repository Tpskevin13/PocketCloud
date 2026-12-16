package com.example.pocketcloud.service

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.example.pocketcloud.data.FileRepository
import com.example.pocketcloud.data.PreferencesManager
import com.example.pocketcloud.domain.model.*
import com.example.pocketcloud.security.AuthManager
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import org.slf4j.event.Level
import java.util.*

@Serializable
private data class StatusResponse(
    val online: Boolean,
    val uptime: String,
    val activeConnections: Int
)

class KtorServer(
    private val preferencesManager: PreferencesManager,
    private val fileRepository: FileRepository,
    private val authManager: AuthManager
) {
    private var server: EmbeddedServer<NettyApplicationEngine, NettyApplicationEngine.Configuration>? = null
    val connectionLogs = MutableSharedFlow<ConnectionLog>(extraBufferCapacity = 100)

    // En Ktor 3.x embeddedServer es extension de CoroutineScope — necesita un scope propio.
    private val serverScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun start(port: Int) {
        server = serverScope.embeddedServer(Netty, port = port) {
            setupApplication()
        }
        server?.start(wait = false)
    }

    private fun Application.setupApplication() {
        install(ContentNegotiation) { json() }

        install(CallLogging) {
            level = Level.INFO
            filter { call -> call.request.path().startsWith("/") }
        }

        val secret   = preferencesManager.getJwtSecret()
        val issuer   = "pocketcloud"
        val audience = "pocketcloud-client"

        install(Authentication) {
            jwt("auth-jwt") {
                realm = "pocketcloud server"
                verifier(
                    JWT.require(Algorithm.HMAC256(secret))
                        .withAudience(audience)
                        .withIssuer(issuer)
                        .build()
                )
                validate { credential ->
                    if (credential.payload.audience.contains(audience))
                        JWTPrincipal(credential.payload)
                    else null
                }
            }
        }

        routing {
            intercept(ApplicationCallPipeline.Plugins) {
                val clientIp = call.request.local.remoteHost
                if (preferencesManager.isIpBlocked(clientIp)) {
                    call.respond(HttpStatusCode.Forbidden, "Your IP has been blocked")
                    finish()
                    return@intercept
                }
                val log = ConnectionLog(
                    timestamp = System.currentTimeMillis(),
                    clientIp  = clientIp,
                    endpoint  = call.request.path(),
                    method    = call.request.httpMethod.value
                )
                connectionLogs.tryEmit(log)
            }

            post("/auth/login") {
                val request = call.receive<LoginRequest>()
                if (authManager.verifyPassword(request.password)) {
                    val token = JWT.create()
                        .withAudience(audience)
                        .withIssuer(issuer)
                        .withExpiresAt(Date(System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L))
                        .sign(Algorithm.HMAC256(secret))
                    call.respond(LoginResponse(token))
                } else {
                    if (authManager.isLocked()) {
                        call.respond(
                            HttpStatusCode.Forbidden,
                            "Locked out for ${authManager.getLockoutTimeRemainingMinutes()} minutes"
                        )
                    } else {
                        call.respond(HttpStatusCode.Unauthorized, "Invalid password")
                    }
                }
            }

            get("/status") {
                val isRunning   = ServerService.isRunning.value
                val uptimeMs    = ServerService.serverStartTime.value
                val activeConns = ServerService.activeConnections.value
                val elapsed     = if (uptimeMs > 0) System.currentTimeMillis() - uptimeMs else 0L
                val uptimeStr   = "%02d:%02d:%02d".format(
                    elapsed / 3600000,
                    (elapsed % 3600000) / 60000,
                    (elapsed % 60000) / 1000
                )
                call.respond(StatusResponse(isRunning, uptimeStr, activeConns))
            }

            authenticate("auth-jwt") {

                get("/files") {
                    val path = call.parameters["path"]
                    try {
                        call.respond(fileRepository.listFiles(path))
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    }
                }

                get("/files/download") {
                    val path = call.parameters["path"]
                        ?: return@get call.respond(HttpStatusCode.BadRequest)
                    try {
                        val file = fileRepository.getFile(path)
                        call.response.header(
                            HttpHeaders.ContentDisposition,
                            ContentDisposition.Attachment
                                .withParameter(ContentDisposition.Parameters.FileName, file.name)
                                .toString()
                        )
                        call.response.header(HttpHeaders.ContentLength, file.length().toString())
                        call.respondFile(file)
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.NotFound)
                    }
                }

                post("/files/upload") {
                    val path = call.parameters["path"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest)
                    // Sin parámetros: streamProvider() ya hace streaming directo a disco,
                    // no acumula el archivo en RAM sin importar el tamaño.
                    val multipart = call.receiveMultipart()
                    var fileSaved = false
                    multipart.forEachPart { part ->
                        if (part is PartData.FileItem) {
                            part.streamProvider().use { input ->
                                fileRepository.saveFile(path, input)
                            }
                            fileSaved = true
                        }
                        part.dispose()
                    }
                    if (fileSaved) call.respond(HttpStatusCode.OK)
                    else call.respond(HttpStatusCode.BadRequest)
                }

                // Raw binary upload (cliente usa FAST path <50 MB o STREAM path ≥50 MB).
                // receiveStream() da un InputStream que Ktor/Netty entrega chunk a chunk
                // sin cargar el archivo entero en RAM — safe para 600 MB+.
                put("/files/upload-raw") {
                    val path = call.parameters["path"]
                        ?: return@put call.respond(HttpStatusCode.BadRequest)
                    try {
                        call.receiveStream().use { input ->
                            fileRepository.saveFile(path, input)
                        }
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "Upload failed")
                    }
                }

                delete("/files/delete") {
                    val path = call.parameters["path"]
                        ?: return@delete call.respond(HttpStatusCode.BadRequest)
                    try {
                        fileRepository.deleteFile(path)
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "Delete failed")
                    }
                }

                post("/files/rename") {
                    val request = call.receive<RenameRequest>()
                    try {
                        fileRepository.renameFile(request.from, request.to)
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "Rename failed")
                    }
                }

                post("/files/move") {
                    val request = call.receive<MoveRequest>()
                    try {
                        fileRepository.moveFile(request.from, request.to)
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "Move failed")
                    }
                }

                post("/files/mkdir") {
                    val path = call.parameters["path"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest)
                    try {
                        fileRepository.createDirectory(path)
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "mkdir failed")
                    }
                }

                get("/storage/info") {
                    call.respond(fileRepository.getStorageInfo())
                }

                get("/logs/export") {
                    val logs = ServerService.connectionLogs.value
                    val sb   = StringBuilder("Timestamp,IP,Method,Endpoint\n")
                    val fmt  = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                    logs.forEach { log ->
                        sb.append("${fmt.format(Date(log.timestamp))},${log.clientIp},${log.method},${log.endpoint}\n")
                    }
                    val filename = "pocketcloud_logs_${System.currentTimeMillis()}.csv"
                    call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"$filename\"")
                    call.respondText(sb.toString(), ContentType.Text.CSV)
                }

                get("/files/read") {
                    val path = call.parameters["path"]
                        ?: return@get call.respond(HttpStatusCode.BadRequest)
                    try {
                        val content = fileRepository.readTextFile(path)
                        call.respondText(content, ContentType.Text.Plain)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.NotFound, e.message ?: "File not found")
                    }
                }

                post("/files/write") {
                    val path = call.parameters["path"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest)
                    try {
                        val content = call.receiveChannel().readRemaining().readByteArray()
                            .toString(Charsets.UTF_8)
                        fileRepository.writeTextFile(path, content)
                        call.respond(HttpStatusCode.OK)
                    } catch (e: SecurityException) {
                        call.respond(HttpStatusCode.Forbidden, e.message ?: "Access denied")
                    } catch (e: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, e.message ?: "Write failed")
                    }
                }
            }
        }
    }

    fun stop() {
        server?.stop(1000, 5000)
        server = null
    }

    fun isRunning(): Boolean = server != null
}
