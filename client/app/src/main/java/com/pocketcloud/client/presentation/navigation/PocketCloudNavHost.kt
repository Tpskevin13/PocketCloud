package com.pocketcloud.client.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.repository.FileRepository
import com.pocketcloud.client.domain.usecase.*
import com.pocketcloud.client.presentation.explorer.ExplorerScreen
import com.pocketcloud.client.presentation.explorer.ExplorerViewModel
import com.pocketcloud.client.presentation.login.LoginScreen
import com.pocketcloud.client.presentation.login.LoginViewModel
import com.pocketcloud.client.presentation.pin.PinManager
import com.pocketcloud.client.presentation.settings.SettingsScreen
import com.pocketcloud.client.presentation.settings.SettingsViewModel

@Composable
fun PocketCloudNavHost(
    navController: NavHostController,
    authManager: AuthManager,
    repository: FileRepository,
    pinManager: PinManager,
    onThemeChange: (String) -> Unit
) {
    // Si hay sesión activa (token + url guardados), ir directo al Explorer.
    // Si no, ir al Login.
    val startDestination = if (authManager.isLoggedIn) Screen.Explorer.route else Screen.Login.route

    NavHost(
        navController = navController,
        startDestination = startDestination,
        // BUG FIX: removed stray `androidx.compose.animation.core.` qualified names —
        // they are now resolved via the imports above.
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        },
        exitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(durationMillis = 300, easing = FastOutLinearInEasing)
            )
        },
        popEnterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(durationMillis = 300, easing = FastOutLinearInEasing)
            )
        }
    ) {
        // BUG FIX: removed unused lambda parameter `_ ->` (causes a warning treated as
        // error in strict builds). NavBackStackEntry is simply not captured.
        composable(Screen.Login.route) {
            val loginViewModel: LoginViewModel = viewModel(
                factory = LoginViewModelFactory(LoginUseCase(repository), authManager, repository)
            )
            LoginScreen(
                viewModel = loginViewModel,
                onLoginSuccess = {
                    navController.navigate(Screen.Explorer.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Explorer.route) {
            val explorerViewModel: ExplorerViewModel = viewModel(
                factory = ExplorerViewModelFactory(
                    GetFilesUseCase(repository),
                    GetStorageInfoUseCase(repository),
                    DeleteFileUseCase(repository),
                    RenameFileUseCase(repository),
                    MoveFileUseCase(repository),
                    CreateDirectoryUseCase(repository),
                    UploadFileUseCase(repository),
                    repository,
                    authManager
                )
            )

            LaunchedEffect(Unit) {
                explorerViewModel.initRoot()
            }

            ExplorerScreen(
                viewModel = explorerViewModel,
                onSettingsClick = { navController.navigate(Screen.Settings.route) },
                onNavigateInto = { path -> explorerViewModel.navigateTo(path) },
                onBackClick = {
                    if (!explorerViewModel.navigateBack()) {
                        navController.popBackStack()
                    }
                },
                onSessionExpired = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Settings.route) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModelFactory(authManager, LoginUseCase(repository), repository)
            )
            SettingsScreen(
                viewModel = settingsViewModel,
                pinManager = pinManager,
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBackClick = { navController.popBackStack() },
                onThemeChange = onThemeChange
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ViewModel factories
// ─────────────────────────────────────────────────────────────────────────────

class LoginViewModelFactory(
    private val loginUseCase: LoginUseCase,
    private val authManager: AuthManager,
    private val repository: FileRepository
) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(LoginViewModel::class.java))
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        @Suppress("UNCHECKED_CAST")
        return LoginViewModel(loginUseCase, authManager, repository) as T
    }
}

class ExplorerViewModelFactory(
    private val getFilesUseCase: GetFilesUseCase,
    private val getStorageInfoUseCase: GetStorageInfoUseCase,
    private val deleteFileUseCase: DeleteFileUseCase,
    private val renameFileUseCase: RenameFileUseCase,
    private val moveFileUseCase: MoveFileUseCase,
    private val createDirectoryUseCase: CreateDirectoryUseCase,
    private val uploadFileUseCase: UploadFileUseCase,
    private val repository: FileRepository,
    private val authManager: AuthManager
) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ExplorerViewModel::class.java))
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        @Suppress("UNCHECKED_CAST")
        return ExplorerViewModel(
            getFilesUseCase, getStorageInfoUseCase, deleteFileUseCase,
            renameFileUseCase, moveFileUseCase, createDirectoryUseCase,
            uploadFileUseCase, repository, authManager
        ) as T
    }
}

class SettingsViewModelFactory(
    private val authManager: AuthManager,
    private val loginUseCase: LoginUseCase,
    private val repository: FileRepository
) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(SettingsViewModel::class.java))
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        @Suppress("UNCHECKED_CAST")
        return SettingsViewModel(authManager, loginUseCase, repository) as T
    }
}
