package com.example.pocketcloud.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pocketcloud.data.UserPermission
import com.example.pocketcloud.ui.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // State
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var port by remember { mutableStateOf(viewModel.getPort().toString()) }
    var startOnBoot by remember { mutableStateOf(viewModel.isStartOnBootEnabled()) }
    var showNotifications by remember { mutableStateOf(viewModel.isShowNotificationsEnabled()) }
    var manualBlockIp by remember { mutableStateOf("") }
    var showUnblockDialog by remember { mutableStateOf<String?>(null) }
    var showDeleteUserDialog by remember { mutableStateOf<String?>(null) }
    var newUserName by remember { mutableStateOf("") }
    var newUserIp by remember { mutableStateOf("") }
    var newUserPermission by remember { mutableStateOf(UserPermission.FULL_ACCESS) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {

            // ── 1. Appearance ─────────────────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Palette, title = "Appearance")
                Spacer(Modifier.height(10.dp))
                val themeOptions = listOf(
                    Triple("system", "System", Icons.Default.SettingsBrightness),
                    Triple("light",  "Light",  Icons.Default.LightMode),
                    Triple("dark",   "Dark",   Icons.Default.DarkMode)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    themeOptions.forEachIndexed { index, (mode, label, icon) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                            onClick = { viewModel.updateThemeMode(mode) },
                            selected = viewModel.themeMode == mode,
                            icon = {
                                SegmentedButtonDefaults.Icon(
                                    active = viewModel.themeMode == mode,
                                    activeContent = { Icon(icon, null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize)) },
                                    inactiveContent = { Icon(icon, null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize)) }
                                )
                            }
                        ) { Text(label) }
                    }
                }
            }

            // ── 2. Server Configuration ───────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Dns, title = "Server Configuration")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter { c -> c.isDigit() } },
                    label = { Text("Server Port") },
                    placeholder = { Text("8080") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    leadingIcon = { Icon(Icons.Default.Lan, contentDescription = null) }
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        port.toIntOrNull()?.let {
                            viewModel.setPort(it)
                            scope.launch { snackbarHostState.showSnackbar("Port updated — restart the server to apply") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = port.isNotBlank()
                ) { Text("Save Port") }
                Spacer(Modifier.height(12.dp))
                SettingsSwitch(
                    icon = Icons.Default.PowerSettingsNew,
                    label = "Start on Boot",
                    description = "Auto-start the server when the device boots",
                    checked = startOnBoot,
                    onCheckedChange = { startOnBoot = it; viewModel.setStartOnBoot(it) }
                )
                Spacer(Modifier.height(4.dp))
                SettingsSwitch(
                    icon = Icons.Default.Notifications,
                    label = "Connection Notifications",
                    description = "Show a notification when a client connects",
                    checked = showNotifications,
                    onCheckedChange = { showNotifications = it; viewModel.setShowNotifications(it) }
                )
            }

            // ── 3. Security ───────────────────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Lock, title = "Security")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("New Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None
                                           else PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(if (passwordVisible) Icons.Default.VisibilityOff
                                 else Icons.Default.Visibility, null)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (confirmVisible) VisualTransformation.None
                                           else PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { confirmVisible = !confirmVisible }) {
                            Icon(if (confirmVisible) Icons.Default.VisibilityOff
                                 else Icons.Default.Visibility, null)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        when {
                            password.length < 4 ->
                                scope.launch { snackbarHostState.showSnackbar("Password must be at least 4 characters") }
                            password != confirmPassword ->
                                scope.launch { snackbarHostState.showSnackbar("Passwords do not match") }
                            else -> {
                                viewModel.setPassword(password)
                                password = ""; confirmPassword = ""
                                scope.launch { snackbarHostState.showSnackbar("Password updated") }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = password.isNotBlank() && confirmPassword.isNotBlank()
                ) { Text("Update Password") }
            }

            // ── 4. Trusted Devices (Users) ────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Devices, title = "Trusted Devices")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Devices added here are recognized by name and have a fixed permission level.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                if (viewModel.users.isEmpty()) {
                    Text("No trusted devices added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(8.dp))
                } else {
                    viewModel.users.forEach { user ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium)
                                    Text(user.passwordHash, // passwordHash stores IP in this context
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        if (user.permission == UserPermission.READ_ONLY)
                                            "Read only" else "Full access",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.permission == UserPermission.READ_ONLY)
                                            MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { showDeleteUserDialog = user.id },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // Add trusted device
                Text("Add Trusted Device",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newUserName,
                    onValueChange = { newUserName = it },
                    label = { Text("Device Name") },
                    placeholder = { Text("e.g. My Phone") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newUserIp,
                    onValueChange = { newUserIp = it },
                    label = { Text("Device IP") },
                    placeholder = { Text("192.168.1.x") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    leadingIcon = { Icon(Icons.Default.Router, contentDescription = null) }
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(UserPermission.FULL_ACCESS to "Full Access",
                           UserPermission.READ_ONLY to "Read Only")
                        .forEachIndexed { index, (perm, label) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                                onClick = { newUserPermission = perm },
                                selected = newUserPermission == perm
                            ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                        }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (newUserName.isNotBlank() && newUserIp.isNotBlank()) {
                            viewModel.addUser(newUserName, newUserIp, newUserPermission)
                            newUserName = ""; newUserIp = ""
                            scope.launch { snackbarHostState.showSnackbar("Trusted device added") }
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("Name and IP are required") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = newUserName.isNotBlank() && newUserIp.isNotBlank()
                ) { Text("Add Device") }
            }

            // ── 5. IP Blocker ─────────────────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Block, title = "IP Blocker")
                Spacer(Modifier.height(4.dp))
                Text("Blocked IPs are refused connection immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualBlockIp,
                        onValueChange = { manualBlockIp = it },
                        label = { Text("IP to block") },
                        placeholder = { Text("192.168.1.x") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        leadingIcon = { Icon(Icons.Default.NoEncryption, contentDescription = null) }
                    )
                    Button(
                        onClick = {
                            if (manualBlockIp.isNotBlank()) {
                                viewModel.blockIp(manualBlockIp.trim())
                                scope.launch { snackbarHostState.showSnackbar("${manualBlockIp.trim()} blocked") }
                                manualBlockIp = ""
                            }
                        },
                        enabled = manualBlockIp.isNotBlank()
                    ) { Text("Block") }
                }

                Spacer(Modifier.height(8.dp))

                if (viewModel.blockedIps.isEmpty()) {
                    Text("No blocked IPs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                } else {
                    viewModel.blockedIps.forEach { ip ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(ip,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { showUnblockDialog = ip },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = "Unblock",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // ── 5b. Storage Limit ─────────────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.Storage, title = "Storage Limit")
                Spacer(Modifier.height(4.dp))
                Text(
                    if (viewModel.storageLimitGb <= 0f) "No limit set — server can use all available storage."
                    else "Limit: ${viewModel.storageLimitGb} GB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                var limitText by remember { mutableStateOf(
                    if (viewModel.storageLimitGb > 0f) viewModel.storageLimitGb.toString() else ""
                )}
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Limit (GB, 0 = no limit)") },
                    placeholder = { Text("e.g. 10") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    leadingIcon = { Icon(Icons.Default.Storage, contentDescription = null) }
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val gb = limitText.toFloatOrNull() ?: 0f
                        viewModel.updateStorageLimitGb(gb)
                        scope.launch { snackbarHostState.showSnackbar(
                            if (gb > 0f) "Limit set to $gb GB" else "Storage limit removed"
                        )}
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Limit") }
            }

            // ── 5c. Session History ───────────────────────────────────────
            item {
                SectionHeader(icon = Icons.Default.History, title = "Session History")
                Spacer(Modifier.height(4.dp))
                Text(
                    "${viewModel.sessionHistory.size} session(s) recorded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val sdf = remember { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()) }
                if (viewModel.sessionHistory.isEmpty()) {
                    Text(
                        "No sessions recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                } else {
                    viewModel.sessionHistory.take(10).forEach { session ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (session.disconnectedAt == null) Icons.Default.PhoneAndroid
                                    else Icons.Default.History,
                                    contentDescription = null,
                                    tint = if (session.disconnectedAt == null)
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        session.deviceName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        session.deviceIp,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        sdf.format(java.util.Date(session.connectedAt)),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        if (session.disconnectedAt != null)
                                            sdf.format(java.util.Date(session.disconnectedAt))
                                        else "Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (session.disconnectedAt == null)
                                            MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (viewModel.sessionHistory.size > 10) {
                        Text(
                            "+ ${viewModel.sessionHistory.size - 10} more sessions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val csv = viewModel.exportSessionsCsv()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_TEXT, csv)
                                putExtra(Intent.EXTRA_SUBJECT, "PocketCloud Session History")
                            }
                            context.startActivity(Intent.createChooser(intent, "Export sessions"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = { viewModel.clearSessionHistory(); scope.launch { snackbarHostState.showSnackbar("History cleared") } },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            // ── 6. About ──────────────────────────────────────────────────
            item {
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                SectionHeader(icon = Icons.Default.Info, title = "About")
                Spacer(Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/Tpskevin13/PocketCloud")))
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PocketCloud", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold)
                            Text("Open source — View on GitHub",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("PocketCloud Server v1.0.7",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ── Dialogs ───────────────────────────────────────────────────────────
    if (showUnblockDialog != null) {
        AlertDialog(
            onDismissRequest = { showUnblockDialog = null },
            title = { Text("Unblock IP") },
            text = { Text("Allow ${showUnblockDialog} to connect again?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.unblockIp(showUnblockDialog!!)
                    scope.launch { snackbarHostState.showSnackbar("${showUnblockDialog} unblocked") }
                    showUnblockDialog = null
                }) { Text("Unblock") }
            },
            dismissButton = {
                TextButton(onClick = { showUnblockDialog = null }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteUserDialog != null) {
        val userId = showDeleteUserDialog!!
        val userName = viewModel.users.firstOrNull { it.id == userId }?.name ?: ""
        AlertDialog(
            onDismissRequest = { showDeleteUserDialog = null },
            title = { Text("Remove Device") },
            text = { Text("Remove \"$userName\" from trusted devices?") },
            confirmButton = {
                Button(
                    onClick = { viewModel.removeUser(userId); showDeleteUserDialog = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteUserDialog = null }) { Text("Cancel") }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Reusable components
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SettingsSwitch(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
