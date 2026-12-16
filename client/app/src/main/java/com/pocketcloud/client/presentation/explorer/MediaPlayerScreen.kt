package com.pocketcloud.client.presentation.explorer

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pocketcloud.client.data.models.FileInfo
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────
// Image gallery with horizontal swipe
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageGalleryScreen(
    images: List<FileInfo>,
    initialIndex: Int,
    token: String?,
    getDownloadUrl: (String) -> String,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage  = initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0)),
        pageCount    = { images.size }
    )
    val currentPage = pagerState.currentPage
    val current     = images.getOrNull(currentPage)

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        Box(modifier = Modifier.fillMaxSize()) {

            HorizontalPager(
                state    = pagerState,
                modifier = Modifier.fillMaxSize(),
                key      = { images[it].path }   // stable keys → no redundant recomposition
            ) { page ->
                val img = images[page]
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(getDownloadUrl(img.path))
                        .addHeader("Authorization", "Bearer $token")
                        .crossfade(true)
                        .build(),
                    contentDescription = img.name,
                    modifier           = Modifier.fillMaxSize(),
                    contentScale       = ContentScale.Fit
                )
            }

            // ── Top bar ───────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                current?.let {
                    Text(
                        "${currentPage + 1} / ${images.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        it.name,
                        color  = Color.White.copy(alpha = 0.8f),
                        style  = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }

            // ── Dot indicators — sliding window of 8 ─────────────────────
            if (images.size > 1) {
                val maxDots    = 8
                val total      = images.size
                val half       = maxDots / 2
                // Window: keep current page centered when possible
                val windowStart = (currentPage - half).coerceIn(0, (total - maxDots).coerceAtLeast(0))
                val windowEnd   = (windowStart + maxDots).coerceAtMost(total)

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in windowStart until windowEnd) {
                        val selected = i == currentPage
                        Box(
                            modifier = Modifier
                                .size(if (selected) 8.dp else 5.dp)
                                .background(
                                    if (selected) Color.White
                                    else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Media player (video + audio) using ExoPlayer
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPlayerScreen(
    file: FileInfo,
    streamUrl: String,
    token: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = file.mimeType?.startsWith("video/") == true

    val exoPlayer = remember {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("Authorization" to "Bearer $token"))
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(streamUrl))
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(mediaSource)
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        Column(modifier = Modifier.fillMaxSize()) {

            TopAppBar(
                title = {
                    Text(file.name, maxLines = 1, style = MaterialTheme.typography.titleSmall)
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor    = Color.Black.copy(alpha = 0.7f),
                    titleContentColor = Color.White
                )
            )

            if (isVideo) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player      = exoPlayer
                            useController = true
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            } else {
                // ── Audio player ──────────────────────────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        Icon(
                            Icons.Default.AudioFile, null,
                            modifier = Modifier.size(96.dp),
                            tint     = MaterialTheme.colorScheme.primary
                        )
                        Text(file.name, style = MaterialTheme.typography.titleMedium,
                            color = Color.White, maxLines = 2)

                        // ── Playback state (polled every 300ms) ───────────
                        var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
                        var progress  by remember { mutableStateOf(0f) }
                        var hasDuration by remember { mutableStateOf(false) }

                        LaunchedEffect(exoPlayer) {
                            // Register a listener for playback state changes so the
                            // icon updates immediately on play/pause, not just on the
                            // next 300ms tick.
                            val listener = object : Player.Listener {
                                override fun onIsPlayingChanged(playing: Boolean) {
                                    isPlaying = playing
                                }
                            }
                            exoPlayer.addListener(listener)
                            try {
                                while (true) {
                                    val dur = exoPlayer.duration   // C.TIME_UNSET = -1 if unknown
                                    val pos = exoPlayer.currentPosition
                                    hasDuration = dur > 0
                                    progress = if (hasDuration) {
                                        (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    delay(300)
                                }
                            } finally {
                                exoPlayer.removeListener(listener)
                            }
                        }

                        // ── Controls ──────────────────────────────────────
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick  = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Replay10, "-10s",
                                    tint = Color.White, modifier = Modifier.size(32.dp))
                            }

                            FilledIconButton(
                                onClick  = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            IconButton(
                                onClick  = {
                                    val dur = exoPlayer.duration
                                    if (dur > 0) exoPlayer.seekTo(
                                        (exoPlayer.currentPosition + 10_000L).coerceAtMost(dur)
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Forward10, "+10s",
                                    tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }

                        // ── Progress slider ───────────────────────────────
                        // Only show slider when duration is known — avoids crash from
                        // seekTo(C.TIME_UNSET * fraction) when duration is -1.
                        if (hasDuration) {
                            Slider(
                                value         = progress,
                                onValueChange = { v ->
                                    val dur = exoPlayer.duration
                                    if (dur > 0) exoPlayer.seekTo((v * dur).toLong().coerceIn(0L, dur))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors   = SliderDefaults.colors(
                                    thumbColor       = Color.White,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                                color    = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
