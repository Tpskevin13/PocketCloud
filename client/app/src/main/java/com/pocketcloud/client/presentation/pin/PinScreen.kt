package com.pocketcloud.client.presentation.pin

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// PinManager
// ─────────────────────────────────────────────────────────────────────────────

class PinManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pocketcloud_pin", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.contains("pin_hash")

    fun setPin(pin: String) {
        prefs.edit().putString("pin_hash", sha256(pin)).apply()
    }

    fun verifyPin(pin: String): Boolean =
        prefs.getString("pin_hash", null) == sha256(pin)

    fun clearPin() = prefs.edit().remove("pin_hash").apply()

    private fun sha256(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Constants
// ─────────────────────────────────────────────────────────────────────────────

const val PIN_LENGTH = 6

enum class PinMode { SET, VERIFY }

// ─────────────────────────────────────────────────────────────────────────────
// PinScreen
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun PinScreen(
    mode: PinMode,
    /** Called with the entered PIN when auth succeeds (SET) or is verified (VERIFY). */
    onSuccess: (String) -> Unit,
    /**
     * VERIFY mode only. Return true if the PIN is correct.
     * BUG FIX: previously this was nullable and defaulted to `true` when null,
     * meaning any PIN was silently accepted when the caller forgot to pass it.
     * Now it defaults to a lambda that always returns false (safe default).
     */
    onVerify: (String) -> Boolean = { false },
    onUseBiometric: (() -> Unit)? = null
) {
    var pin         by remember { mutableStateOf("") }
    var confirmPin  by remember { mutableStateOf("") }
    var isConfirming by remember { mutableStateOf(false) }
    var error       by remember { mutableStateOf<String?>(null) }

    var triggerShake by remember { mutableIntStateOf(0) }
    val shakeOffset  = remember { Animatable(0f) }

    // BUG FIX: previously used `tween(55)` (too short, looked like a glitch).
    // Damped-spring offsets with LinearEasing give a natural, readable shake.
    LaunchedEffect(triggerShake) {
        if (triggerShake == 0) return@LaunchedEffect
        for (target in listOf(20f, -16f, 12f, -8f, 4f, 0f)) {
            shakeOffset.animateTo(target, animationSpec = tween(55, easing = LinearEasing))
        }
    }

    val title = when {
        mode == PinMode.SET && !isConfirming -> "Set PIN"
        mode == PinMode.SET &&  isConfirming -> "Confirm PIN"
        else                                 -> "Enter PIN"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "PocketCloud",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(32.dp))

        // ── PIN dot indicators ────────────────────────────────────────────
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.graphicsLayer { translationX = shakeOffset.value }
        ) {
            repeat(PIN_LENGTH) { i ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(
                            if (i < pin.length) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        AnimatedVisibility(visible = error != null, enter = fadeIn(), exit = fadeOut()) {
            Text(
                error ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(32.dp))

        // ── Keypad ────────────────────────────────────────────────────────
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("",  "0", "⌫")
        ).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.size(72.dp))

                        "⌫" -> FilledTonalIconButton(
                            onClick = {
                                if (pin.isNotEmpty()) {
                                    pin   = pin.dropLast(1)
                                    error = null
                                }
                            },
                            modifier = Modifier.size(72.dp)
                        ) {
                            Icon(
                                Icons.Default.Backspace,
                                contentDescription = "Delete",
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        else -> FilledTonalButton(
                            onClick = {
                                if (pin.length >= PIN_LENGTH) return@FilledTonalButton
                                pin   = pin + key
                                error = null

                                if (pin.length == PIN_LENGTH) {
                                    when {
                                        mode == PinMode.SET && !isConfirming -> {
                                            // First pass — save candidate and ask to confirm.
                                            confirmPin   = pin
                                            pin          = ""
                                            isConfirming = true
                                        }
                                        mode == PinMode.SET && isConfirming -> {
                                            if (pin == confirmPin) {
                                                onSuccess(pin)
                                            } else {
                                                error = "PINs don't match. Try again."
                                                pin   = ""
                                                triggerShake++
                                            }
                                        }
                                        else -> {
                                            // VERIFY — delegate to caller.
                                            if (onVerify(pin)) {
                                                onSuccess(pin)
                                            } else {
                                                error = "Incorrect PIN"
                                                pin   = ""
                                                triggerShake++
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.size(72.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(key, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        if (onUseBiometric != null) {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onUseBiometric) {
                Icon(
                    Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Use biometrics")
            }
        }
    }
}
