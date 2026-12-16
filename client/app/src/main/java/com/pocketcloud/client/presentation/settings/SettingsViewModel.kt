package com.pocketcloud.client.presentation.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.repository.FileRepository
import com.pocketcloud.client.domain.usecase.LoginUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val authManager: AuthManager,
    private val loginUseCase: LoginUseCase,
    private val repository: FileRepository
) : ViewModel() {

    var themeMode by mutableStateOf(authManager.themeMode)
        private set

    fun onThemeModeChange(mode: String) {
        authManager.themeMode = mode
        themeMode = mode
    }

    // Shows "192.168.1.x:8080" in the Session section so the user knows
    // which server they're connected to before deciding to logout.
    val currentServerDisplay: String
        get() = (authManager.serverUrl ?: "")
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')

    var keepSession by mutableStateOf(authManager.keepSession)
        private set

    fun onKeepSessionChange(value: Boolean) {
        authManager.keepSession = value
        keepSession = value
    }

    private val _logoutEvent = MutableSharedFlow<Unit>()
    val logoutEvent = _logoutEvent.asSharedFlow()

    fun onLogoutClick() {
        authManager.clear()
        viewModelScope.launch { _logoutEvent.emit(Unit) }
    }
}
