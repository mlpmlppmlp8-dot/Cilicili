package com.example.ui.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.remote.BiliNetworkModule
import com.example.domain.model.AspectRatioMode
import com.example.domain.model.BiliFormatters
import com.example.domain.model.VideoQualityOption
import kotlinx.coroutines.delay

enum class PlayerOverlayPanel {
    NONE, SPEED, QUALITY, ASPECT_RATIO
}

@OptIn(UnstableApi::class)
@Composable
fun CiliVideoPlayerBox(
    title: String,
    selectedQuality: VideoQualityOption?,
    availableQualities: List<VideoQualityOption>,
    playbackSpeed: Float,
    aspectRatioMode: AspectRatioMode,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    initialSeekPositionMs: Long,
    isLoadingStream: Boolean,
    streamErrorMessage: String?,
    onBackClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleScreenLock: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (VideoQualityOption, Long) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onRetryStream: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    externalPanel: PlayerOverlayPanel = PlayerOverlayPanel.NONE,
    onDismissExternalPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isUserScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var activePanel by remember { mutableStateOf(PlayerOverlayPanel.NONE) }
    var isLongPressBoosting by remember { mutableStateOf(false) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }

    val latestSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestSpeed by rememberUpdatedState(playbackSpeed)

    LaunchedEffect(externalPanel) {
        if (externalPanel != PlayerOverlayPanel.NONE) {
            activePanel = externalPanel
            controlsVisible = true
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Listen to ExoPlayer playback states
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playbackError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = "播放出错 (${error.errorCodeName})，请尝试切换清晰度或重试"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            latestSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Pause on background & persist progress
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                latestSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Prepare media source whenever selectedQuality changes
    LaunchedEffect(selectedQuality?.videoUrl, selectedQuality?.audioUrl) {
        val option = selectedQuality ?: return@LaunchedEffect
        playbackError = null
        isBuffering = true

        val dataSourceFactory = OkHttpDataSource.Factory(BiliNetworkModule.mediaOkHttpClient)
        val mediaSource = if (option.isDash && !option.audioUrl.isNullOrBlank()) {
            val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(option.videoUrl))
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(option.audioUrl))
            MergingMediaSource(true, videoSource, audioSource)
        } else {
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(option.videoUrl))
        }

        exoPlayer.setMediaSource(mediaSource)
        if (initialSeekPositionMs > 0L) {
            exoPlayer.seekTo(initialSeekPositionMs)
        }
        exoPlayer.playbackParameters = PlaybackParameters(latestSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Sync playback speed (respecting temporary long-press 2.0x boost)
    LaunchedEffect(playbackSpeed, isLongPressBoosting) {
        val effectiveSpeed = if (isLongPressBoosting) 2.0f else playbackSpeed
        exoPlayer.playbackParameters = PlaybackParameters(effectiveSpeed)
    }

    // Poll playback position & periodically persist watch history
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isUserScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur

            tick++
            if (tick % 10 == 0 && exoPlayer.isPlaying && currentPositionMs > 1000L) {
                latestSaveProgress(currentPositionMs, durationMs)
            }
            delay(500L)
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(controlsVisible, isPlaying, activePanel, isScreenLocked) {
        if (controlsVisible && isPlaying && activePanel == PlayerOverlayPanel.NONE && !isScreenLocked) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Clear seek gesture feedback badge
    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(900L)
            seekFeedbackText = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(isScreenLocked, activePanel) {
                detectTapGestures(
                    onTap = {
                        if (activePanel != PlayerOverlayPanel.NONE) {
                            activePanel = PlayerOverlayPanel.NONE
                            onDismissExternalPanel()
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isScreenLocked) return@detectTapGestures
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        when {
                            offset.x < width * 0.35f -> {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPositionMs = target
                                seekFeedbackText = "快退 10 秒"
                            }
                            offset.x > width * 0.65f -> {
                                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                val target = (exoPlayer.currentPosition + 10_000L)
                                    .let { if (maxDur > 0L) it.coerceAtMost(maxDur) else it }
                                exoPlayer.seekTo(target)
                                currentPositionMs = target
                                seekFeedbackText = "快进 10 秒"
                            }
                            else -> {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                    },
                    onLongPress = {
                        if (!isScreenLocked && exoPlayer.isPlaying) {
                            isLongPressBoosting = true
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isLongPressBoosting) {
                            isLongPressBoosting = false
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Video Surface Frame respecting custom AspectRatioMode
        val videoContainerModifier = when (aspectRatioMode) {
            AspectRatioMode.RATIO_16_9 -> Modifier
                .fillMaxHeight()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
            AspectRatioMode.RATIO_4_3 -> Modifier
                .fillMaxHeight()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
            else -> Modifier.fillMaxSize()
        }

        val exoResizeMode = when (aspectRatioMode) {
            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioMode.RATIO_16_9, AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        }

        Box(modifier = videoContainerModifier, contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                        resizeMode = exoResizeMode
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    view.resizeMode = exoResizeMode
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Long-press 2.0x boost indicator
        AnimatedVisibility(
            visible = isLongPressBoosting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            Surface(
                color = Color(0xCC0D1018),
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.player_boost_2x),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Double-tap seek feedback pill
        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color(0xCC0D1018),
                shape = CircleShape
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Loading / Buffering State
        if (isLoadingStream || (isBuffering && playbackError == null && streamErrorMessage == null)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp)
                )
                if (isLoadingStream) {
                    Text(
                        text = stringResource(R.string.player_loading_stream),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Error State inside player
        val activeError = streamErrorMessage ?: playbackError
        if (activeError != null && !isLoadingStream) {
            Column(
                modifier = Modifier
                    .background(Color(0xCC0C0E14))
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = activeError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        playbackError = null
                        onRetryStream()
                    },
                    modifier = Modifier.testTag("player_retry_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        }

        // Locked Screen Minimal Unlock Button
        AnimatedVisibility(
            visible = isScreenLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp)
        ) {
            Surface(
                color = Color(0xAA0C0E14),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = onToggleScreenLock,
                    modifier = Modifier.testTag("player_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.player_unlock),
                        tint = Color.White
                    )
                }
            }
        }

        // Full Controls Overlay (when not locked)
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && activePanel == PlayerOverlayPanel.NONE && activeError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xCC090B10), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isFullscreen) {
                        IconButton(
                            onClick = onToggleScreenLock,
                            modifier = Modifier.testTag("player_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.player_lock),
                                tint = Color.White
                            )
                        }
                    }
                }

                // Center Transport Controls
                if (!isLoadingStream && !isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Surface(
                            color = Color(0x88000000),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = {
                                    val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    currentPositionMs = target
                                },
                                modifier = Modifier.testTag("player_rewind_10s")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "快退10秒",
                                    tint = Color.White
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "暂停" else "播放",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Surface(
                            color = Color(0x88000000),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = {
                                    val target = (exoPlayer.currentPosition + 10_000L)
                                        .let { if (durationMs > 0L) it.coerceAtMost(durationMs) else it }
                                    exoPlayer.seekTo(target)
                                    currentPositionMs = target
                                },
                                modifier = Modifier.testTag("player_forward_10s")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "快进10秒",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom Controls Bar (Scrubbing + Speed + Quality + Aspect Ratio + Fullscreen)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xDD090B10))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val displayPos = if (isUserScrubbing) scrubPositionMs else currentPositionMs
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    val sliderVal = (displayPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = BiliFormatters.formatDurationMs(displayPos),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Slider(
                            value = sliderVal,
                            onValueChange = { fraction ->
                                isUserScrubbing = true
                                scrubPositionMs = (fraction * safeDuration).toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(scrubPositionMs)
                                currentPositionMs = scrubPositionMs
                                isUserScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                                .height(28.dp)
                                .testTag("player_seek_slider")
                        )
                        Text(
                            text = BiliFormatters.formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlayerControlPill(
                                text = BiliFormatters.formatSpeed(playbackSpeed),
                                highlighted = playbackSpeed != 1.0f,
                                onClick = { activePanel = PlayerOverlayPanel.SPEED },
                                testTag = "player_speed_chip"
                            )
                            PlayerControlPill(
                                text = selectedQuality?.label?.substringBefore(" ") ?: "清晰度",
                                highlighted = false,
                                onClick = { activePanel = PlayerOverlayPanel.QUALITY },
                                testTag = "player_quality_chip"
                            )
                            PlayerControlPill(
                                text = aspectRatioMode.shortLabel,
                                highlighted = aspectRatioMode != AspectRatioMode.FIT,
                                onClick = { activePanel = PlayerOverlayPanel.ASPECT_RATIO },
                                testTag = "player_ratio_chip"
                            )
                        }

                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(
                                    if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen
                                ),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Translucent Side Selector Panel (Works smoothly in both Portrait & Fullscreen Landscape!)
        AnimatedVisibility(
            visible = activePanel != PlayerOverlayPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                color = Color(0xEB10131C),
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (isFullscreen) 240.dp else 196.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val panelTitle = when (activePanel) {
                        PlayerOverlayPanel.SPEED -> "播放倍速"
                        PlayerOverlayPanel.QUALITY -> "切换清晰度"
                        PlayerOverlayPanel.ASPECT_RATIO -> "画面比例"
                        PlayerOverlayPanel.NONE -> ""
                    }
                    Text(
                        text = panelTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    when (activePanel) {
                        PlayerOverlayPanel.SPEED -> {
                            BiliFormatters.supportedSpeeds.forEach { speed ->
                                OverlayOptionRow(
                                    label = BiliFormatters.formatSpeed(speed),
                                    selected = playbackSpeed == speed,
                                    onClick = {
                                        onSelectSpeed(speed)
                                        activePanel = PlayerOverlayPanel.NONE
                                        onDismissExternalPanel()
                                    }
                                )
                            }
                        }

                        PlayerOverlayPanel.QUALITY -> {
                            if (availableQualities.isEmpty()) {
                                Text(
                                    text = "当前仅有一种可用清晰度",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            } else {
                                availableQualities.forEach { option ->
                                    OverlayOptionRow(
                                        label = option.label,
                                        selected = selectedQuality?.qn == option.qn,
                                        onClick = {
                                            onSelectQuality(option, exoPlayer.currentPosition)
                                            activePanel = PlayerOverlayPanel.NONE
                                            onDismissExternalPanel()
                                        }
                                    )
                                }
                            }
                        }

                        PlayerOverlayPanel.ASPECT_RATIO -> {
                            AspectRatioMode.entries.forEach { mode ->
                                OverlayOptionRow(
                                    label = mode.label,
                                    selected = aspectRatioMode == mode,
                                    onClick = {
                                        onSelectAspectRatio(mode)
                                        activePanel = PlayerOverlayPanel.NONE
                                        onDismissExternalPanel()
                                    }
                                )
                            }
                        }

                        PlayerOverlayPanel.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerControlPill(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun OverlayOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
