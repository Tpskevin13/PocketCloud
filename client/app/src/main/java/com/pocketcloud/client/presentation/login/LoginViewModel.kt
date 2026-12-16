package com.pocketcloud.client.presentation.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.local.SavedServer
import com.pocketcloud.client.data.repository.FileRepository
import com.pocketcloud.client.domain.usecase.LoginUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.UUID

class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val authManager: AuthManager,
    private val repository: FileRepository
) : ViewModel() {

    var ip by mutableStateOf(
        (authManager.serverUrl ?: "")
            .removePrefix("http://").removePrefix("https://").substringBefore(":")
    )
    var port by mutableStateOf(run {
        val url = authManager.serverUrl ?: ""
        val idx = url.lastIndexOf(':')
        if (idx > 6) url.substring(idx + 1).trimEnd('/') else ""
    })
    var password by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    // Saved servers list
    var savedServers by mutableStateOf(authManager.getSavedServers())
        private set

    fun loadServer(server: SavedServer) {
        ip = server.ip
        port = server.port
        password = server.password
    }

    fun deleteServer(id: String) {
        authManager.removeServer(id)
        savedServers = authManager.getSavedServers()
    }

    private val _loginSuccess = MutableSharedFlow<Unit>()
    val loginSuccess = _loginSuccess.asSharedFlow()

    fun onQrScanned(content: String) {
        try {
            val stripped = content.removePrefix("pocketcloud://")
            val hostPart = stripped.substringBefore("?")
            val queryPart = stripped.substringAfter("?", "")
            ip = hostPart.substringBefore(":")
            port = hostPart.substringAfter(":", "")
            password = queryPart.split("&")
                .firstOrNull { it.startsWith("password=") }
                ?.removePrefix("password=") ?: ""
            onConnectClick()
        } catch (e: Exception) {
            error = "Invalid QR code"
        }
    }

    fun onConnectClick() {
        if (ip.isBlank() || port.isBlank() || password.isBlank()) {
            error = "IP, Port and Password cannot be empty"
            return
        }
        val url = "http://${ip.trim()}:${port.trim()}"
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                authManager.serverUrl = url
                val response = loginUseCase(password)
                authManager.token = response.token
                authManager.savedPassword = password
                // Save server for future use
                val existing = authManager.getSavedServers()
                    .firstOrNull { it.ip == ip.trim() && it.port == port.trim() }
                val server = SavedServer(
                    id       = existing?.id ?: UUID.randomUUID().toString(),
                    name     = existing?.name ?: ip.trim(),
                    ip       = ip.trim(),
                    port     = port.trim(),
                    password = password
                )
                authManager.saveServer(server)
                savedServers = authManager.getSavedServers()
                repository.reinitialize()
                _loginSuccess.emit(Unit)
            } catch (e: Exception) {
                error = "Login failed: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    fun renameServer(id: String, newName: String) {
        val list = authManager.getSavedServers()
        list.firstOrNull { it.id == id }?.let {
            authManager.saveServer(it.copy(name = newName))
            savedServers = authManager.getSavedServers()
        }
    }
}
