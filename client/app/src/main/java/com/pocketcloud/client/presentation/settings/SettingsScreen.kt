package com.pocketcloud.client.presentation.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketcloud.client.presentation.pin.PIN_LENGTH
import com.pocketcloud.client.presentation.pin.PinManager
import com.pocketcloud.client.presentation.pin.PinMode
import com.pocketcloud.client.presentation.pin.PinScreen
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    pinManager: PinManager,
    onLogout: () -> Unit,
    onBackClick: () -> Unit,
    onThemeChange: (String) -> Unit
) {
    LaunchedEffect(Unit) { viewModel.logoutEvent.collectLatest { onLogout() } }
    val context = LocalContext.current

    var showPinSetup by remember { mutableStateOf(false) }
    var hasPinNow by remember { mutableStateOf(pinManager.hasPin()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {

            // ── Appearance ────────────────────────────────────────────────
            item {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val themeOptions = listOf(
                    Triple("system", "System", Icons.Default.SettingsBrightness),
                    Triple("light",  "Light",  Icons.Default.LightMode),
                    Triple("dark",   "Dark",   Icons.Default.DarkMode)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    themeOptions.forEachIndexed { index, (mode, label, icon) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                            onClick = { viewModel.onThemeModeChange(mode); onThemeChange(mode) },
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
                Spacer(Modifier.height(24.dp))
            }

            // ── Session ───────────────────────────────────────────────────
            item {
                Text("Session", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                val currentServer = viewModel.currentServerDisplay
                if (currentServer.isNotBlank()) {
                    Text(
                        "Connected to: $currentServer",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Keep session open",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            if (viewModel.keepSession)
                                "You'll stay connected when you close the app"
                            else
                                "You'll need to log in again every time you open the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = viewModel.keepSession,
                        onCheckedChange = { viewModel.onKeepSessionChange(it) }
                    )
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { viewModel.onLogoutClick() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Logout")
                }
                Spacer(Modifier.height(24.dp))
            }

            // ── Security / PIN ────────────────────────────────────────────
            item {
                Text("Security", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("PIN Lock", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (hasPinNow) "PIN configured ($PIN_LENGTH digits)"
                            else "No PIN configured",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        if (hasPinNow) {
                            TextButton(onClick = { pinManager.clearPin(); hasPinNow = false }) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        Button(onClick = { showPinSetup = true }) {
                            Text(if (hasPinNow) "Change PIN" else "Set PIN")
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            // ── About ─────────────────────────────────────────────────────
            item {
                HorizontalDivider(modifier = Modifier.padding(bottom = 16.dp))
                Text("About", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Tpskevin13/PocketCloud"))
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PocketCloud", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold)
                            Text("Open source — Support us on GitHub",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("PocketCloud Client v1.0.7",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // PIN setup dialog
    if (showPinSetup) {
        Dialog(
            onDismissRequest = { showPinSetup = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                PinScreen(
                    mode = PinMode.SET,
                    onSuccess = { pin ->
                        pinManager.setPin(pin)
                        hasPinNow = true
                        showPinSetup = false
                    }
                )
            }
        }
    }
}
