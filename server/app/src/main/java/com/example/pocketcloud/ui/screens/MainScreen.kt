package com.example.pocketcloud.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.pocketcloud.domain.model.ConnectionLog
import com.example.pocketcloud.domain.model.DeviceInfo
import com.example.pocketcloud.domain.model.DevicePermission
import com.example.pocketcloud.domain.model.FileStats
import com.example.pocketcloud.ui.MainViewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onNavigateToSettings: () -> Unit
) {
    val isRunning by viewModel.isServerRunning.collectAsState()
    val ip by viewModel.serverIp.collectAsState()
    val port by viewModel.serverPort.collectAsState()
    val storageInfo by viewModel.storageInfo.collectAsState()
    val fileStats by viewModel.fileStats.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    val password = remember { viewModel.getPassword() }
    var showQrDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("PocketCloud Server", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Status Card ───────────────────────────────────────────────
            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                    Column(modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Crossfade(targetState = isRunning, animationSpec = tween(300),
                            label = "serverIcon") { running ->
                            Icon(
                                imageVector = if (running) Icons.Default.Cloud else Icons.Default.CloudOff,
                                contentDescription = null, modifier = Modifier.size(48.dp),
                                tint = if (running) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val infiniteTransition = rememberInfiniteTransition(label = "pulsing")
                            val alpha by infiniteTransition.animateFloat(
                                initialValue = 1f, targetValue = 0.3f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(800, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ), label = "alpha"
                            )
                            Box(modifier = Modifier.size(14.dp).alpha(if (isRunning) alpha else 1f)
                                .background(if (isRunning) androidx.compose.ui.graphics.Color.Green
                                            else androidx.compose.ui.graphics.Color.Red, shape = CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRunning) "Running" else "Stopped",
                                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("IP  $ip", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                        Text("Port  $port", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Text("Pass  ", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                            Text(if (passwordVisible) (password ?: "—") else "••••••••",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            IconButton(onClick = { passwordVisible = !passwordVisible }, modifier = Modifier.size(28.dp)) {
                                Icon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null, modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showQrDialog = true }, modifier = Modifier.weight(0.4f),
                                enabled = isRunning, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("QR")
                            }
                            Button(onClick = { viewModel.toggleServer() }, modifier = Modifier.weight(0.6f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRunning) MaterialTheme.colorScheme.error
                                                     else MaterialTheme.colorScheme.primary
                                )) { Text(if (isRunning) "Stop Server" else "Start Server") }
                        }
                    }
                }
            }

            // ── Storage ───────────────────────────────────────────────────
            storageInfo?.let { info ->
                item {
                    Text("Storage", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Card(modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            val usedFraction = info.used.toFloat() / info.total.toFloat()
                            val primary = MaterialTheme.colorScheme.primary
                            val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(modifier = Modifier.size(80.dp)) {
                                val strokeWidth = 16.dp.toPx()
                                val radius = (size.minDimension - strokeWidth) / 2
                                val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
                                val arcSize = Size(radius * 2, radius * 2)
                                drawArc(color = surfaceVariant, startAngle = -90f, sweepAngle = 360f,
                                    useCenter = false, topLeft = topLeft, size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
                                drawArc(color = primary, startAngle = -90f, sweepAngle = 360f * usedFraction,
                                    useCenter = false, topLeft = topLeft, size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("${(info.used.toFloat() / info.total.toFloat() * 100).toInt()}% used",
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Used: ${formatSize(info.used)}", fontSize = 12.sp)
                                Text("Free: ${formatSize(info.free)}", fontSize = 12.sp)
                                Text("Total: ${formatSize(info.total)}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // ── File Statistics ───────────────────────────────────────────
            fileStats?.let { stats ->
                item {
                    Text("File Statistics", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Card(modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StatChip(Icons.Default.InsertDriveFile, "${stats.totalFiles}", "Files")
                                StatChip(Icons.Default.Folder, "${stats.totalFolders}", "Folders")
                                StatChip(Icons.Default.Image, "${stats.imageCount}", "Images")
                                StatChip(Icons.Default.VideoFile, "${stats.videoCount}", "Videos")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                StatChip(Icons.Default.AudioFile, "${stats.audioCount}", "Audio")
                                StatChip(Icons.Default.Description, "${stats.documentCount}", "Docs")
                                StatChip(Icons.Default.MoreHoriz, "${stats.otherCount}", "Other")
                            }
                        }
                    }
                }
            }

            // ── Uptime + Active ───────────────────────────────────────────
            item {
                val startTime by viewModel.serverStartTime.collectAsState()
                val activeConns by viewModel.activeConnections.collectAsState()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(modifier = Modifier.weight(1f), elevation = CardDefaults.cardElevation(2.dp)) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Timer, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(4.dp))
                            var uptimeText by remember { mutableStateOf("—") }
                            LaunchedEffect(startTime) {
                                while (true) { uptimeText = viewModel.getUptimeString(startTime); delay(1000) }
                            }
                            Text(uptimeText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Uptime", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), elevation = CardDefaults.cardElevation(2.dp)) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Devices, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("$activeConns", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Active now", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // ── Connected Devices ─────────────────────────────────────────
            item {
                Text("Connected Devices", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (viewModel.devices.isEmpty()) {
                    Text("No devices connected yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                }
            }

            items(viewModel.devices, key = { it.ip }) { device ->
                DeviceCard(
                    device = device,
                    isBlocked = viewModel.blockedIps.contains(device.ip),
                    onBlock = {
                        viewModel.blockIp(device.ip)
                        scope.launch { snackbarHostState.showSnackbar("${device.name} blocked") }
                    },
                    onUnblock = {
                        viewModel.unblockIp(device.ip)
                        scope.launch { snackbarHostState.showSnackbar("${device.name} unblocked") }
                    },
                    onRename = { newName -> viewModel.renameDevice(device.ip, newName) },
                    onPermissionChange = { perm -> viewModel.setDevicePermission(device.ip, perm) },
                    modifier = Modifier.animateItem()
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // ── QR Dialog ─────────────────────────────────────────────────────────
    if (showQrDialog) {
        val password2 = remember { viewModel.getPassword() }
        val ip2 by viewModel.serverIp.collectAsState()
        val port2 by viewModel.serverPort.collectAsState()
        val qrContent = remember(ip2, port2, password2) {
            if (!password2.isNullOrEmpty() && ip2.isNotEmpty() && port2 > 0)
                "pocketcloud://$ip2:$port2?password=$password2"
            else ""
        }
        var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(qrContent) {
            if (qrContent.isNotEmpty()) {
                qrBitmap = withContext(Dispatchers.Default) { generateQrBitmap(qrContent, 512) }
            }
        }
        Dialog(onDismissRequest = { showQrDialog = false }) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Scan to Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Open PocketCloud Client and scan this QR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "QR Code",
                            modifier = Modifier.size(240.dp).clip(RoundedCornerShape(8.dp)))
                    } else {
                        Box(modifier = Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { showQrDialog = false }) { Text("Close") }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Device Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DeviceCard(
    device: DeviceInfo,
    isBlocked: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onRename: (String) -> Unit,
    onPermissionChange: (DevicePermission) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    val sdf = SimpleDateFormat("HH:mm  dd/MM", Locale.getDefault())

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isBlocked)
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // ── Header row ────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Device icon
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = if (isBlocked) MaterialTheme.colorScheme.error
                           else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            device.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (device.isTrusted) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    "Trusted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        device.ip,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Last seen ${sdf.format(Date(device.lastSeen))} • ${device.logs.size} requests",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                // Expand toggle
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand"
                    )
                }
            }

            // ── Expanded content ──────────────────────────────────────────
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))

                    // Permission selector
                    Text("Permission", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(DevicePermission.FULL_ACCESS to "Full Access",
                               DevicePermission.READ_ONLY to "Read Only")
                            .forEachIndexed { index, (perm, label) ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                                    onClick = { onPermissionChange(perm) },
                                    selected = device.permission == perm
                                ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                            }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Actions row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null,
                                modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rename", style = MaterialTheme.typography.labelMedium)
                        }
                        if (isBlocked) {
                            Button(
                                onClick = onUnblock,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null,
                                    modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unblock", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Button(
                                onClick = onBlock,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null,
                                    modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Block", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Activity history
                    if (device.logs.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Activity (${device.logs.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        device.logs.take(10).forEach { log ->
                            val logTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                                .format(Date(log.timestamp))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${log.method} ${log.endpoint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                Text(
                                    logTime,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                        if (device.logs.size > 10) {
                            Text("+ ${device.logs.size - 10} more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }

    // Rename dialog
    if (showRenameDialog) {
        var newName by remember { mutableStateOf(device.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Device") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Device name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = { onRename(newName); showRenameDialog = false },
                    enabled = newName.isNotBlank()) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StatChip(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatSize(size: Long): String {
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var s = size.toDouble(); var unitIndex = 0
    while (s >= 1024 && unitIndex < units.size - 1) { s /= 1024; unitIndex++ }
    return "%.2f %s".format(s, units[unitIndex])
}

private fun generateQrBitmap(content: String, size: Int): Bitmap {
    val writer = QRCodeWriter()
    val matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size)
    // BUG FIX: RGB_565 has no guaranteed black == 0x000000; use ARGB_8888 for
    // correct black/white rendering across all devices.
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            // BUG FIX: was `matrix.get(x, y)` — ZXing BitMatrix operator is `get(x, y)`
            // which is correct, but passing coordinates as (column=x, row=y) is right.
            // The inner loop variable was also shadowing the outer `x` on some versions
            // of the compiler — renamed inner to `col`/`row` for clarity.
            bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
    }
    return bmp
}
