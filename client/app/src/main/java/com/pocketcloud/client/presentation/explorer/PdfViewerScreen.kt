package com.pocketcloud.client.presentation.explorer

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketcloud.client.data.models.FileInfo
import com.pocketcloud.client.data.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    file: FileInfo,
    repository: FileRepository,
    token: String?,
    serverUrl: String?,
    context: android.content.Context = LocalContext.current,
    onDismiss: () -> Unit
) {
    var tempFile   by remember { mutableStateOf<File?>(null) }
    var renderer   by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount  by remember { mutableStateOf(0) }
    var isLoading  by remember { mutableStateOf(true) }
    var dlProgress by remember { mutableStateOf(0f) }
    var error      by remember { mutableStateOf<String?>(null) }
    val listState  = rememberLazyListState()

    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    LaunchedEffect(file.path) {
        isLoading  = true
        dlProgress = 0f
        error      = null
        try {
            val downloaded = withContext(Dispatchers.IO) {
                repository.downloadFile(file.path, file.name, context) { p ->
                    dlProgress = p
                }
            }
            val pfd = withContext(Dispatchers.IO) {
                ParcelFileDescriptor.open(downloaded, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            val r = withContext(Dispatchers.IO) { PdfRenderer(pfd) }
            tempFile  = downloaded
            renderer  = r
            pageCount = r.pageCount
        } catch (e: Exception) {
            error = "Could not open PDF: ${e.message}"
        } finally {
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderer?.close()
            tempFile?.delete()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(file.name, maxLines = 1, fontWeight = FontWeight.Medium)
                            AnimatedVisibility(visible = pageCount > 0, enter = fadeIn(tween(300))) {
                                Text(
                                    "Page ${currentPage + 1} of $pageCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color(0xFF2A2A2A)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = Color.White)
                        if (dlProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { dlProgress },
                                modifier = Modifier.width(160.dp).height(4.dp)
                                    .background(Color.Transparent, RoundedCornerShape(2.dp)),
                                color    = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${(dlProgress * 100).toInt()}%",
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    error != null ->
                        Text(error ?: "", color = MaterialTheme.colorScheme.error)
                    renderer == null || pageCount == 0 ->
                        Text("No pages found", color = Color.White)
                    else -> {
                        val r = renderer!!
                        LazyColumn(
                            state           = listState,
                            modifier        = Modifier.fillMaxSize(),
                            contentPadding  = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(count = pageCount) { index ->
                                PdfPageItem(renderer = r, pageIndex = index)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders a single PDF page on demand.
 *
 * The bitmap is created when the composable enters the visible viewport and
 * recycled only AFTER Compose has stopped drawing it (i.e., next frame after
 * onDispose), preventing the "Canvas: trying to use a recycled bitmap" crash.
 */
@Composable
private fun PdfPageItem(renderer: PdfRenderer, pageIndex: Int) {
    // null = not yet rendered | non-null = ready to display
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.Default) {
                renderPage(renderer, pageIndex)
            }
        }
    }

    DisposableEffect(pageIndex) {
        onDispose {
            // Swap to null first so Compose stops referencing the bitmap,
            // then recycle on the next frame to avoid the recycled-bitmap crash.
            val b = bitmap
            bitmap = null
            b?.recycle()
        }
    }

    Card(
        shape     = RoundedCornerShape(4.dp),
        elevation = CardDefaults.cardElevation(4.dp),
        modifier  = Modifier.fillMaxWidth()
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap           = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                modifier         = Modifier.fillMaxWidth(),
                contentScale     = ContentScale.FillWidth
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.LightGray, strokeWidth = 2.dp)
            }
        }
    }
}

/**
 * Thread-safe render — PdfRenderer is NOT thread-safe so we synchronize.
 * Uses RGB_565 (half the memory of ARGB_8888), fine for text PDFs.
 */
private fun renderPage(renderer: PdfRenderer, index: Int): Bitmap {
    synchronized(renderer) {
        val page  = renderer.openPage(index)
        val scale = 1.5f
        val bmp   = Bitmap.createBitmap(
            (page.width  * scale).toInt(),
            (page.height * scale).toInt(),
            Bitmap.Config.RGB_565
        )
        bmp.eraseColor(android.graphics.Color.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        return bmp
    }
}
