package com.pocketcloud.client.presentation.explorer

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pocketcloud.client.data.models.FileInfo
import com.pocketcloud.client.presentation.util.formatDate
import com.pocketcloud.client.presentation.util.formatFileSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExplorerScreen(
    viewModel: ExplorerViewModel,
    onSettingsClick: () -> Unit,
    onNavigateInto: (String) -> Unit,
    onBackClick: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    var selectedFile by remember { mutableStateOf<FileInfo?>(null) }
    var showBottomSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf<FileInfo?>(null) }
    var showDeleteDialog by remember { mutableStateOf<FileInfo?>(null) }
    var showDeleteMultipleDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf<FileInfo?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var mediaPlayerFile by remember { mutableStateOf<FileInfo?>(null) }
    var galleryImages by remember { mutableStateOf<List<FileInfo>>(emptyList()) }
    var galleryInitialIndex by remember { mutableStateOf(0) }
    var showSearch by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    val historySheetState = rememberModalBottomSheetState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            var fileName = "uploaded_file"
            context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) fileName = cursor.getString(nameIndex)
            }
            viewModel.uploadFile(fileName, it, context)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        viewModel.sessionExpired.collectLatest { onSessionExpired() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                // ── Connectivity banner ───────────────────────────────────
                AnimatedVisibility(
                    visible = !viewModel.isServerReachable,
                    enter = slideInVertically(
                        animationSpec = tween(350, easing = FastOutSlowInEasing)
                    ) { -it } + fadeIn(tween(250)),
                    exit = slideOutVertically(
                        animationSpec = tween(280, easing = FastOutLinearInEasing)
                    ) { -it } + fadeOut(tween(200))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (viewModel.isOffline) "Offline — showing cached files"
                            else "Server unreachable",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // ── TopAppBar ─────────────────────────────────────────────
                if (viewModel.isSelectMode) {
                    TopAppBar(
                        title = { Text("${viewModel.selectedPaths.size} selected") },
                        navigationIcon = {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear selection")
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.selectAll() }) {
                                Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                            }
                            IconButton(onClick = { viewModel.downloadSelected(context) }) {
                                Icon(Icons.Default.Download, contentDescription = "Download selected")
                            }
                            IconButton(onClick = { viewModel.compressSelected(context) }) {
                                Icon(Icons.Default.FolderZip, contentDescription = "Compress to ZIP")
                            }
                            IconButton(onClick = { showDeleteMultipleDialog = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete selected",
                                    tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                } else {
                    TopAppBar(
                        title = {
                            if (showSearch) {
                                OutlinedTextField(
                                    value = viewModel.searchQuery,
                                    onValueChange = { viewModel.searchQuery = it },
                                    placeholder = { Text("Search files...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    trailingIcon = {
                                        if (viewModel.searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { viewModel.searchQuery = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                                            }
                                        }
                                    }
                                )
                            } else {
                                Text(viewModel.currentPath.substringAfterLast("/").ifEmpty { "Root" })
                            }
                        },
                        navigationIcon = {
                            if (viewModel.canGoBack) {
                                IconButton(onClick = onBackClick) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        actions = {
                            // History button
                            IconButton(onClick = { showHistorySheet = true }) {
                                Icon(Icons.Default.History, contentDescription = "Transfer History")
                            }
                            IconButton(onClick = {
                                showSearch = !showSearch
                                if (!showSearch) viewModel.searchQuery = ""
                            }) {
                                Icon(if (showSearch) Icons.Default.SearchOff else Icons.Default.Search,
                                    contentDescription = "Search")
                            }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                                }
                                DropdownMenu(expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }) {
                                    Text("Sort by", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                                    SortBy.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (viewModel.sortBy == sort) {
                                                        Icon(
                                                            if (viewModel.sortOrder == SortOrder.ASC)
                                                                Icons.Default.ArrowUpward
                                                            else Icons.Default.ArrowDownward,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                    }
                                                    Text(sort.name.lowercase().replaceFirstChar { it.uppercase() })
                                                }
                                            },
                                            onClick = {
                                                if (viewModel.sortBy == sort) {
                                                    viewModel.sortOrder = if (viewModel.sortOrder == SortOrder.ASC)
                                                        SortOrder.DESC else SortOrder.ASC
                                                } else {
                                                    viewModel.sortBy = sort
                                                    viewModel.sortOrder = SortOrder.ASC
                                                }
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { viewModel.isGridView = !viewModel.isGridView }) {
                                Icon(
                                    if (viewModel.isGridView) Icons.AutoMirrored.Filled.List
                                    else Icons.Default.GridView,
                                    contentDescription = "Toggle View"
                                )
                            }
                            IconButton(onClick = onSettingsClick) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                }

                // ── Breadcrumb ────────────────────────────────────────────
                if (!viewModel.isSelectMode && !showSearch && viewModel.pathSegments.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        viewModel.pathSegments.forEachIndexed { index, (label, path) ->
                            val isLast = index == viewModel.pathSegments.lastIndex
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLast) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = if (!isLast) Modifier.clickable {
                                    viewModel.navigateToSegment(path)
                                } else Modifier
                            )
                            if (!isLast) {
                                Icon(Icons.Default.ChevronRight, contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!viewModel.isSelectMode) {
                var showFabMenu by remember { mutableStateOf(false) }
                Column(horizontalAlignment = Alignment.End) {
                    val fabItems = listOf(
                        Triple(Icons.Default.CreateNewFolder, "Create Folder") { showCreateFolderDialog = true; showFabMenu = false },
                        Triple(Icons.Default.NoteAdd, "New Text File") { showCreateFileDialog = true; showFabMenu = false },
                        Triple(Icons.Default.UploadFile, "Upload File") { filePickerLauncher.launch("*/*"); showFabMenu = false }
                    )
                    fabItems.forEachIndexed { i, (icon, label, action) ->
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showFabMenu,
                            enter = androidx.compose.animation.fadeIn(
                                animationSpec = tween(
                                    durationMillis = 200,
                                    delayMillis = i * 40,
                                    easing = FastOutSlowInEasing
                                )
                            ) + androidx.compose.animation.slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 250,
                                    delayMillis = i * 40,
                                    easing = FastOutSlowInEasing
                                )
                            ) { it / 2 },
                            exit = androidx.compose.animation.fadeOut(tween(150)) +
                                   androidx.compose.animation.slideOutVertically(tween(150)) { it / 2 }
                        ) {
                            SmallFloatingActionButton(
                                onClick = action,
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) { Icon(icon, contentDescription = label) }
                        }
                    }
                    FloatingActionButton(onClick = { showFabMenu = !showFabMenu }) {
                        Icon(
                            if (showFabMenu) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "Add"
                        )
                    }
                }
            }
        }
    ) { padding ->

        // ── Transfer progress overlay ─────────────────────────────────────
        val uploadProgress = viewModel.uploadProgress
        val downloadProgress = viewModel.downloadProgress
        if (uploadProgress != null || downloadProgress != null) {
            val isUpload = uploadProgress != null
            val progress = if (isUpload) uploadProgress!! else downloadProgress!!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f))
                    .zIndex(10f),
                contentAlignment = Alignment.Center
            ) {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(32.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (isUpload) "Uploading..." else "Downloading...",
                            style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(viewModel.transferFileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1)
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(padding)) {
            viewModel.storageInfo?.let {
                StorageBar(total = it.total, used = it.used)
            }

            if (viewModel.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = viewModel.isRefreshing,
                    onRefresh = { viewModel.onUserInteraction(); viewModel.refresh(context) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val onFileClick: (FileInfo) -> Unit = { file ->
                        viewModel.onUserInteraction()
                        if (viewModel.isSelectMode) {
                            viewModel.toggleSelection(file.path)
                        } else if (file.isDirectory) {
                            onNavigateInto(file.path)
                        } else {
                            val mime = file.mimeType ?: ""
                            when {
                                mime.startsWith("image/") -> {
                                    // Open gallery with all images in current folder
                                    val imgs = viewModel.filteredFiles.filter {
                                        it.mimeType?.startsWith("image/") == true
                                    }
                                    val idx = imgs.indexOfFirst { it.path == file.path }
                                    galleryImages = imgs
                                    galleryInitialIndex = if (idx >= 0) idx else 0
                                }
                                mime.startsWith("video/") || mime.startsWith("audio/") -> {
                                    mediaPlayerFile = file
                                }
                                mime == "application/pdf" || file.name.endsWith(".pdf", ignoreCase = true) -> {
                                    viewModel.openPdfViewer(file)
                                }
                            }
                        }
                    }

                    val onFileLongClick: (FileInfo) -> Unit = { file ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onUserInteraction()
                        if (viewModel.isSelectMode) {
                            viewModel.toggleSelection(file.path)
                        } else {
                            selectedFile = file
                            showBottomSheet = true
                        }
                    }

                    if (viewModel.filteredFiles.isEmpty() && !viewModel.isRefreshing) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (viewModel.searchQuery.isNotEmpty())
                                        "No results for \"${viewModel.searchQuery}\""
                                    else "This folder is empty",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else if (viewModel.isGridView) {
                        FileGrid(
                            files = viewModel.filteredFiles,
                            token = viewModel.getToken(),
                            getDownloadUrl = { viewModel.getDownloadUrl(it) },
                            selectedPaths = viewModel.selectedPaths,
                            onFileClick = onFileClick,
                            onFileLongClick = onFileLongClick
                        )
                    } else {
                        FileList(
                            files = viewModel.filteredFiles,
                            token = viewModel.getToken(),
                            getDownloadUrl = { viewModel.getDownloadUrl(it) },
                            selectedPaths = viewModel.selectedPaths,
                            onFileClick = onFileClick,
                            onFileLongClick = onFileLongClick
                        )
                    }
                }
            }
        }

        // ── File action bottom sheet ───────────────────────────────────────
        if (showBottomSheet && selectedFile != null) {
            ModalBottomSheet(onDismissRequest = { showBottomSheet = false }, sheetState = sheetState) {
                FileActionMenu(
                    file = selectedFile!!,
                    onDownload = { viewModel.downloadFile(selectedFile!!.path, selectedFile!!.name, context); showBottomSheet = false },
                    onShare = { viewModel.shareFile(selectedFile!!.path, selectedFile!!.name, context); showBottomSheet = false },
                    onRename = { showRenameDialog = selectedFile; showBottomSheet = false },
                    onMove = { showMoveDialog = selectedFile; showBottomSheet = false },
                    onDelete = { showDeleteDialog = selectedFile; showBottomSheet = false },
                    onEdit = { viewModel.openTextEditor(selectedFile!!); showBottomSheet = false },
                    onExtractZip = { viewModel.extractZip(selectedFile!!, context); showBottomSheet = false }
                )
            }
        }

        // ── Transfer history sheet ─────────────────────────────────────────
        if (showHistorySheet) {
            ModalBottomSheet(onDismissRequest = { showHistorySheet = false },
                sheetState = historySheetState) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Transfer History", style = MaterialTheme.typography.titleMedium)
                        if (viewModel.transferHistory.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearHistory() }) {
                                Text("Clear")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (viewModel.transferHistory.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No transfers yet",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                            items(viewModel.transferHistory) { record ->
                                val sdf = SimpleDateFormat("HH:mm  dd/MM", Locale.getDefault())
                                ListItem(
                                    headlineContent = { Text(record.fileName, maxLines = 1) },
                                    supportingContent = {
                                        Text("${record.type} • ${sdf.format(Date(record.timestamp))}")
                                    },
                                    leadingContent = {
                                        Icon(
                                            when (record.type) {
                                                "Downloaded" -> Icons.Default.Download
                                                "Uploaded"   -> Icons.Default.Upload
                                                else         -> Icons.Default.Share
                                            },
                                            contentDescription = null,
                                            tint = if (record.success) MaterialTheme.colorScheme.primary
                                                   else MaterialTheme.colorScheme.error
                                        )
                                    },
                                    trailingContent = {
                                        Icon(
                                            if (record.success) Icons.Default.CheckCircle
                                            else Icons.Default.Error,
                                            contentDescription = null,
                                            tint = if (record.success) MaterialTheme.colorScheme.primary
                                                   else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }

        // ── Dialogs ───────────────────────────────────────────────────────
        if (showCreateFolderDialog) {
            var folderName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateFolderDialog = false },
                title = { Text("Create Folder") },
                text = {
                    OutlinedTextField(value = folderName, onValueChange = { folderName = it },
                        label = { Text("Folder Name") }, singleLine = true)
                },
                confirmButton = {
                    Button(onClick = { viewModel.createDirectory(folderName); showCreateFolderDialog = false },
                        enabled = folderName.isNotBlank()) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
                }
            )
        }

        if (showCreateFileDialog) {
            var fileName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateFileDialog = false },
                title = { Text("New Text File") },
                text = {
                    OutlinedTextField(value = fileName, onValueChange = { fileName = it },
                        label = { Text("File name (e.g. notes.txt)") }, singleLine = true)
                },
                confirmButton = {
                    Button(onClick = { if (fileName.isNotBlank()) { viewModel.createTextFile(fileName); showCreateFileDialog = false } },
                        enabled = fileName.isNotBlank()) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateFileDialog = false }) { Text("Cancel") }
                }
            )
        }

        if (showRenameDialog != null) {
            var newName by remember { mutableStateOf(showRenameDialog!!.name) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = null },
                title = { Text("Rename") },
                text = {
                    OutlinedTextField(value = newName, onValueChange = { newName = it },
                        label = { Text("New Name") }, singleLine = true)
                },
                confirmButton = {
                    Button(onClick = {
                        val from = showRenameDialog!!.path
                        val parent = from.substringBeforeLast("/", missingDelimiterValue = "")
                        val to = if (parent.isEmpty()) newName else "$parent/$newName"
                        viewModel.renameFile(from, to); showRenameDialog = null
                    }) { Text("Rename") }
                },
                dismissButton = { TextButton(onClick = { showRenameDialog = null }) { Text("Cancel") } }
            )
        }

        if (showDeleteDialog != null) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = null },
                title = { Text("Delete") },
                text = { Text("Are you sure you want to delete \"${showDeleteDialog!!.name}\"?") },
                confirmButton = {
                    Button(
                        onClick = { viewModel.deleteFile(showDeleteDialog!!.path); showDeleteDialog = null },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { showDeleteDialog = null }) { Text("Cancel") } }
            )
        }

        if (showDeleteMultipleDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteMultipleDialog = false },
                title = { Text("Delete ${viewModel.selectedPaths.size} items") },
                text = { Text("This action cannot be undone.") },
                confirmButton = {
                    Button(
                        onClick = { viewModel.deleteSelected(); showDeleteMultipleDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete All") }
                },
                dismissButton = { TextButton(onClick = { showDeleteMultipleDialog = false }) { Text("Cancel") } }
            )
        }

        if (showMoveDialog != null) {
            var pickerPath by remember { mutableStateOf("") }
            LaunchedEffect(pickerPath) { viewModel.loadFoldersForPicker(pickerPath) }
            Dialog(onDismissRequest = { showMoveDialog = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Move to...") },
                            navigationIcon = {
                                IconButton(onClick = {
                                    if (pickerPath.isNotEmpty())
                                        pickerPath = pickerPath.substringBeforeLast("/", "")
                                    else showMoveDialog = null
                                }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                            }
                        )
                    },
                    bottomBar = {
                        BottomAppBar {
                            Button(
                                onClick = {
                                    val from = showMoveDialog!!.path
                                    val to = (if (pickerPath.isEmpty()) "" else "$pickerPath/") + showMoveDialog!!.name
                                    viewModel.moveFile(from, to); showMoveDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().padding(8.dp)
                            ) { Text("Move Here") }
                        }
                    }
                ) { pickerPadding ->
                    Column(modifier = Modifier.padding(pickerPadding)) {
                        Text("Path: ${pickerPath.ifEmpty { "Root" }}",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.labelLarge)
                        if (viewModel.isPickerLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else {
                            LazyColumn {
                                items(viewModel.pickerFolders) { folder ->
                                    ListItem(
                                        headlineContent = { Text(folder.name) },
                                        leadingContent = { Icon(Icons.Default.Folder, null) },
                                        modifier = Modifier.clickable { pickerPath = folder.path }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── PDF Viewer ────────────────────────────────────────────────
        if (viewModel.pdfViewerFile != null) {
            PdfViewerScreen(
                file = viewModel.pdfViewerFile!!,
                repository = viewModel.getRepository(),
                token = viewModel.getToken(),
                serverUrl = viewModel.getServerUrl(),
                context = context,
                onDismiss = { viewModel.closePdfViewer() }
            )
        }
        // ── Text Editor ────────────────────────────────────────────────
        if (viewModel.editorFile != null) {
            TextEditorDialog(
                file = viewModel.editorFile!!,
                content = viewModel.editorContent,
                isLoading = viewModel.editorLoading,
                isSaving = viewModel.editorSaving,
                onSave = { viewModel.saveTextFile(it) },
                onDismiss = { viewModel.closeEditor() }
            )
        }

        // ── Image gallery ─────────────────────────────────────────────
        if (galleryImages.isNotEmpty()) {
            Dialog(onDismissRequest = { galleryImages = emptyList() },
                properties = DialogProperties(usePlatformDefaultWidth = false)) {
                ImageGalleryScreen(
                    images = galleryImages,
                    initialIndex = galleryInitialIndex,
                    token = viewModel.getToken(),
                    getDownloadUrl = { viewModel.getDownloadUrl(it) },
                    onDismiss = { galleryImages = emptyList() }
                )
            }
        }

        // ── Media player ──────────────────────────────────────────────────
        if (mediaPlayerFile != null) {
            val file = mediaPlayerFile!!
            val streamUrl = "${viewModel.getServerUrl()}/files/download?path=${URLEncoder.encode(file.path, "UTF-8")}"
            Dialog(onDismissRequest = { mediaPlayerFile = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)) {
                MediaPlayerScreen(
                    file = file,
                    streamUrl = streamUrl,
                    token = viewModel.getToken(),
                    onDismiss = { mediaPlayerFile = null }
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FileList(files: List<FileInfo>, token: String?, getDownloadUrl: (String) -> String,
             selectedPaths: Set<String>, onFileClick: (FileInfo) -> Unit, onFileLongClick: (FileInfo) -> Unit) {
    LazyColumn {
        items(files, key = { it.path }) { file ->
            FileListItem(file = file, thumbnailUrl = getDownloadUrl(file.path), token = token,
                isSelected = file.path in selectedPaths, onClick = { onFileClick(file) },
                onLongClick = { onFileLongClick(file) }, modifier = Modifier.animateItem())
        }
    }
}

@Composable
fun FileGrid(files: List<FileInfo>, token: String?, getDownloadUrl: (String) -> String,
             selectedPaths: Set<String>, onFileClick: (FileInfo) -> Unit, onFileLongClick: (FileInfo) -> Unit) {
    LazyVerticalGrid(columns = GridCells.Adaptive(100.dp)) {
        items(files, key = { it.path }) { file ->
            FileGridItem(file = file, thumbnailUrl = getDownloadUrl(file.path), token = token,
                isSelected = file.path in selectedPaths, onClick = { onFileClick(file) },
                onLongClick = { onFileLongClick(file) }, modifier = Modifier.animateItem())
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListItem(file: FileInfo, thumbnailUrl: String, token: String?, isSelected: Boolean,
                 onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        headlineContent = { Text(file.name) },
        supportingContent = {
            Text(if (file.isDirectory) "Folder • ${formatDate(file.lastModified)}"
                 else "${formatFileSize(file.size)} • ${formatDate(file.lastModified)}")
        },
        leadingContent = {
            Box {
                if (file.mimeType?.startsWith("image/") == true) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(thumbnailUrl)
                            .addHeader("Authorization", "Bearer $token").crossfade(true).size(48).build(),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Crop,
                        error = painterResource(android.R.drawable.ic_menu_gallery),
                        placeholder = painterResource(android.R.drawable.ic_menu_gallery)
                    )
                } else {
                    Icon(getFileIcon(file), contentDescription = null, modifier = Modifier.size(48.dp))
                }
                if (isSelected) {
                    Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                    }
                }
            }
        },
        modifier = modifier
            .then(if (isSelected)
                Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
            else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridItem(file: FileInfo, thumbnailUrl: String, token: String?, isSelected: Boolean,
                 onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(8.dp).clip(RoundedCornerShape(8.dp))
            .then(if (isSelected) Modifier
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
            else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                if (file.mimeType?.startsWith("image/") == true) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(thumbnailUrl)
                            .addHeader("Authorization", "Bearer $token").crossfade(true).size(100).build(),
                        contentDescription = null,
                        modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                        error = painterResource(android.R.drawable.ic_menu_gallery),
                        placeholder = painterResource(android.R.drawable.ic_menu_gallery)
                    )
                } else {
                    Icon(getFileIcon(file), contentDescription = null, modifier = Modifier.size(48.dp))
                }
                if (isSelected) {
                    Box(modifier = Modifier.size(20.dp).align(Alignment.TopEnd).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(file.name, maxLines = 1, style = MaterialTheme.typography.bodySmall)
            if (!file.isDirectory) {
                Text(formatFileSize(file.size), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileActionMenu(file: FileInfo, onDownload: () -> Unit, onShare: () -> Unit,
                   onRename: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit,
                   onEdit: (() -> Unit)? = null, onExtractZip: (() -> Unit)? = null) {
    Column(modifier = Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Icon(getFileIcon(file), contentDescription = null, modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (!file.isDirectory) {
                    Text(formatFileSize(file.size), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
        if (!file.isDirectory) {
            ListItem(headlineContent = { Text("Download") },
                leadingContent = { Icon(Icons.Default.Download, null) },
                modifier = Modifier.combinedClickable(onClick = onDownload))
            ListItem(headlineContent = { Text("Share") },
                leadingContent = { Icon(Icons.Default.Share, null) },
                modifier = Modifier.combinedClickable(onClick = onShare))
        }
        val isText = file.mimeType?.startsWith("text/") == true ||
            file.name.substringAfterLast(".").lowercase() in
            listOf("txt","md","json","xml","csv","log","yaml","yml","kt","py","js","html","ts","sh","toml","gradle")
        if (!file.isDirectory && isText && onEdit != null) {
            ListItem(headlineContent = { Text("Edit") },
                leadingContent = { Icon(Icons.Default.Edit, null) },
                modifier = Modifier.combinedClickable(onClick = onEdit))
        }
        val isZip = file.mimeType == "application/zip" ||
            file.name.endsWith(".zip", ignoreCase = true)
        if (!file.isDirectory && isZip && onExtractZip != null) {
            ListItem(headlineContent = { Text("Extract here") },
                leadingContent = { Icon(Icons.Default.FolderZip, null) },
                modifier = Modifier.combinedClickable(onClick = onExtractZip))
        }
        ListItem(headlineContent = { Text("Rename") },
            leadingContent = { Icon(Icons.Default.DriveFileRenameOutline, null) },
            modifier = Modifier.combinedClickable(onClick = onRename))
        ListItem(headlineContent = { Text("Move") },
            leadingContent = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
            modifier = Modifier.combinedClickable(onClick = onMove))
        ListItem(headlineContent = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingContent = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            modifier = Modifier.combinedClickable(onClick = onDelete))
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun StorageBar(total: Long, used: Long) {
    val progress = if (total > 0) used.toFloat() / total.toFloat() else 0f
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${formatFileSize(used)} used", style = MaterialTheme.typography.labelSmall)
            Text("${formatFileSize(total)} total", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorDialog(file: FileInfo, content: String, isLoading: Boolean, isSaving: Boolean,
                     onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember(content) { mutableStateOf(content) }
    val hasChanges = text != content
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(file.name, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    actions = {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp).padding(end = 16.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = { onSave(text) }, enabled = hasChanges) {
                                Icon(Icons.Default.Save, contentDescription = "Save",
                                    tint = if (hasChanges) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                            }
                        }
                    }
                )
            }
        ) { editorPadding ->
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                BasicTextField(
                    value = text, onValueChange = { text = it },
                    modifier = Modifier.fillMaxSize().padding(editorPadding)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace),
                    decorationBox = { inner ->
                        if (text.isEmpty()) {
                            Text("Start typing...", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        inner()
                    }
                )
            }
        }
    }
}

fun getFileIcon(file: FileInfo): ImageVector {
    if (file.isDirectory) return Icons.Default.Folder
    return when (file.mimeType?.substringBefore("/")) {
        "image" -> Icons.Default.Image
        "video" -> Icons.Default.VideoFile
        "audio" -> Icons.Default.AudioFile
        "application" -> when (file.mimeType?.substringAfter("/")) {
            "pdf" -> Icons.Default.PictureAsPdf
            "zip", "x-zip-compressed" -> Icons.Default.FolderZip
            else -> Icons.Default.Description
        }
        else -> Icons.Default.Description
    }
}
