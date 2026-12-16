package com.pocketcloud.client.presentation.login

import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(Unit) { viewModel.loginSuccess.collectLatest { onLoginSuccess() } }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { viewModel.onQrScanned(it) }
    }

    var showRenameDialog by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        contentPadding = PaddingValues(vertical = 32.dp)
    ) {
        // ── Icon + Title ──────────────────────────────────────────────────
        item {
            AnimatedVisibility(visible = visible,
                enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.8f)) {
                Icon(Icons.Default.Cloud, contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            AnimatedVisibility(visible = visible,
                enter = fadeIn(tween(350, delayMillis = 80))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PocketCloud", style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text("Your personal cloud server",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        // ── Saved servers ─────────────────────────────────────────────────
        if (viewModel.savedServers.isNotEmpty()) {
            item {
                Text("Saved Servers", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
            }
            items(viewModel.savedServers, key = { it.id }) { server ->
                AnimatedVisibility(visible = visible,
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }) {
                    var showPass by remember { mutableStateOf(false) }
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(server.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("IP  ", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                                    Text(server.ip,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Port  ", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                                    Text(server.port,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Pass  ", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                                    Text(
                                        if (showPass) server.password else "••••••••",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    IconButton(onClick = { showPass = !showPass },
                                        modifier = Modifier.size(24.dp)) {
                                        Icon(
                                            if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = null, modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.loadServer(server)
                                        viewModel.onConnectClick()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Icon(Icons.Default.FlashOn, contentDescription = null,
                                        modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Connect", style = MaterialTheme.typography.labelSmall)
                                }
                                Row {
                                    IconButton(onClick = { showRenameDialog = server.id },
                                        modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                                    }
                                    IconButton(onClick = { viewModel.deleteServer(server.id) },
                                        modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        // ── Login card ────────────────────────────────────────────────────
        item {
            AnimatedVisibility(visible = visible,
                enter = fadeIn(tween(400, delayMillis = 160)) +
                        slideInVertically(tween(400, delayMillis = 160)) { it / 4 }) {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {

                        OutlinedTextField(
                            value = viewModel.ip,
                            onValueChange = { viewModel.ip = it },
                            label = { Text("IP Address") },
                            placeholder = { Text("192.168.1.x") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                        )
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = viewModel.port,
                            onValueChange = { viewModel.port = it.filter { c -> c.isDigit() } },
                            label = { Text("Port") },
                            placeholder = { Text("8080") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Spacer(Modifier.height(12.dp))

                        var passwordVisible by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = viewModel.password,
                            onValueChange = { viewModel.password = it },
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None
                                                   else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(if (passwordVisible) Icons.Default.VisibilityOff
                                         else Icons.Default.Visibility, contentDescription = null)
                                }
                            }
                        )
                        Spacer(Modifier.height(24.dp))

                        if (viewModel.isLoading) {
                            CircularProgressIndicator()
                        } else {
                            Button(
                                onClick = { viewModel.onConnectClick() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Connect") }

                            Spacer(Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = {
                                    qrLauncher.launch(ScanOptions().apply {
                                        setPrompt("")
                                        setBeepEnabled(true)
                                        setOrientationLocked(false)  // false = sigue la orientación del sensor (portrait)
                                        setBarcodeImageEnabled(false)
                                    })
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Scan QR Code") }
                        }
                    }
                }
            }

            viewModel.error?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    // Rename dialog
    if (showRenameDialog != null) {
        val serverId = showRenameDialog!!
        val current = viewModel.savedServers.firstOrNull { it.id == serverId }?.name ?: ""
        var newName by remember { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = null },
            title = { Text("Rename Server") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it },
                    label = { Text("Server name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameServer(serverId, newName)
                    showRenameDialog = null
                }, enabled = newName.isNotBlank()) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = null }) { Text("Cancel") }
            }
        )
    }
}
