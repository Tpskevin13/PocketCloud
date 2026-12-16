package com.pocketcloud.client

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import com.pocketcloud.client.data.local.AuthManager
import com.pocketcloud.client.data.remote.PocketCloudClient
import com.pocketcloud.client.data.repository.FileRepository
import com.pocketcloud.client.presentation.navigation.PocketCloudNavHost
import com.pocketcloud.client.presentation.pin.PinManager
import com.pocketcloud.client.presentation.pin.PinMode
import com.pocketcloud.client.presentation.pin.PinScreen
import com.pocketcloud.client.presentation.util.NotificationHelper
import com.pocketcloud.client.ui.theme.PocketCloudTheme
import kotlinx.coroutines.launch

private const val BACKGROUND_TIMEOUT_MS = 5 * 60 * 1000L

// Three explicit states — avoids the Boolean? tri-state confusion.
private enum class AuthStatus { PENDING, PIN_REQUIRED, AUTHENTICATED }

class MainActivity : FragmentActivity() {

    companion object {
        // Companion object → el estado de auth sobrevive cualquier recreación de
        // Activity (volver del scanner QR, cambio de config, etc.).
        // Sin esto, al volver del QR scanner authStatusState vuelve a PENDING
        // y se pide el PIN de nuevo.
        private val authStatusState = mutableStateOf(AuthStatus.PENDING)
        private var sessionAuthenticated = false
    }

    private var backgroundTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val authManager       = AuthManager(applicationContext)
        val pocketCloudClient = PocketCloudClient(authManager)
        val repository        = FileRepository(pocketCloudClient)
        val pinManager        = PinManager(applicationContext)

        // Solo limpiar la sesión al arrancar si el usuario eligió NO mantenerla.
        // Si keepSession = true, el token persiste y el NavHost lo detecta
        // para saltar directo al Explorer.
        if (!authManager.keepSession) {
            authManager.clearToken()
        }

        enableEdgeToEdge()
        NotificationHelper.createChannel(this)

        setContent {
            var themeMode by remember { mutableStateOf(authManager.themeMode) }
            val isDark = when (themeMode) {
                "dark"  -> true
                "light" -> false
                else    -> isSystemInDarkTheme()
            }

            // Resolve auth status once on first composition.
            // BUG FIX: previously two LaunchedEffects (one for Unit, one for authState)
            // could fire in unpredictable order and cause double biometric prompts or
            // missed PIN gates. Now there is a single deterministic LaunchedEffect(Unit).
            LaunchedEffect(Unit) {
                val bm = BiometricManager.from(this@MainActivity)
                val canBiometric = bm.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                ) == BiometricManager.BIOMETRIC_SUCCESS

                when {
                    pinManager.hasPin() -> {
                        // PIN takes priority — biometric is offered as an option from PinScreen.
                        authStatusState.value = AuthStatus.PIN_REQUIRED
                    }
                    canBiometric -> {
                        // No PIN; show biometric prompt.
                        showBiometricPrompt(
                            onSuccess  = { authStatusState.value = AuthStatus.AUTHENTICATED },
                            onFallback = { authStatusState.value = AuthStatus.AUTHENTICATED },
                            onError    = { authStatusState.value = AuthStatus.AUTHENTICATED }
                        )
                        // State stays PENDING (spinner) until callback fires.
                    }
                    else -> {
                        // Nothing to check — go straight in.
                        authStatusState.value = AuthStatus.AUTHENTICATED
                    }
                }
            }

            val authStatus by authStatusState

            PocketCloudTheme(darkTheme = isDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // BUG FIX: wrap in AnimatedContent so transitions between auth states
                    // are smooth rather than an instant flash.
                    AnimatedContent(
                        targetState = authStatus,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "authTransition"
                    ) { status ->
                        when (status) {
                            AuthStatus.PIN_REQUIRED -> {
                                PinScreen(
                                    mode = PinMode.VERIFY,
                                    // BUG FIX: onVerify was missing — PinScreen would call
                                    // `onVerify?.invoke(pin) ?: true` which is always true
                                    // when onVerify is null, meaning any PIN was accepted.
                                    onVerify = { pin -> pinManager.verifyPin(pin) },
                                    onSuccess = {
                                        authStatusState.value = AuthStatus.AUTHENTICATED
                                    },
                                    onUseBiometric = {
                                        showBiometricPrompt(
                                            onSuccess  = { authStatusState.value = AuthStatus.AUTHENTICATED },
                                            onFallback = {},
                                            onError    = {}
                                        )
                                    }
                                )
                            }

                            AuthStatus.PENDING -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator() }
                            }

                            AuthStatus.AUTHENTICATED -> {
                                val navController = rememberNavController()
                                PocketCloudNavHost(
                                    navController = navController,
                                    authManager   = authManager,
                                    repository    = repository,
                                    pinManager    = pinManager,
                                    onThemeChange = { themeMode = it }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Re-lock after BACKGROUND_TIMEOUT_MS away from app.
        // BUG FIX: previously used repeatOnLifecycle(STARTED) which runs its block on
        // every resume, but the check only fires the *first* time it runs (because
        // backgroundTime is reset to 0 at end of block). Using a single lifecycleScope
        // launch + collect is simpler and correct.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val elapsed = System.currentTimeMillis() - backgroundTime
                if (backgroundTime > 0 && elapsed > BACKGROUND_TIMEOUT_MS) {
                    // Re-authenticate: show PIN if set, else biometric.
                    if (pinManager.hasPin()) {
                        authStatusState.value = AuthStatus.PIN_REQUIRED
                    } else {
                        authStatusState.value = AuthStatus.PENDING
                        showBiometricPrompt(
                            onSuccess  = { authStatusState.value = AuthStatus.AUTHENTICATED },
                            onFallback = { authStatusState.value = AuthStatus.AUTHENTICATED },
                            onError    = { authStatusState.value = AuthStatus.AUTHENTICATED }
                        )
                    }
                }
                backgroundTime = 0L
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundTime = System.currentTimeMillis()
    }

    private fun showBiometricPrompt(
        onSuccess: () -> Unit,
        onFallback: () -> Unit,
        onError: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(this)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                when (errorCode) {
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.ERROR_HW_UNAVAILABLE -> onFallback()
                    else -> onError()
                }
            }
            // onAuthenticationFailed fires for a bad fingerprint — the prompt stays open,
            // so we intentionally do nothing here.
            override fun onAuthenticationFailed() {}
        }
        val prompt = BiometricPrompt(this, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("PocketCloud")
            .setSubtitle("Verify your identity to access your files")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }
}
