package com.example.ui.player

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.BiliFormatters
import com.example.ui.components.StateErrorView
import com.example.ui.components.VideoRowCard
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity

    var descriptionExpanded by remember { mutableStateOf(false) }
    var requestedPanel by remember { mutableStateOf(PlayerOverlayPanel.NONE) }

    // Manage true Fullscreen orientation & immersive system bars
    LaunchedEffect(uiState.isFullscreen) {
        val window = activity?.window ?: return@LaunchedEffect
        val insetsController = WindowCompat.getInsetsController(window, view)
        if (uiState.isFullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Restore orientation and system bars on screen exit
    DisposableEffect(Unit) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-dismiss resume notification after 4s
    LaunchedEffect(uiState.showResumeBanner) {
        if (uiState.showResumeBanner) {
            delay(4000L)
            viewModel.dismissResumeBanner()
        }
    }

    // Back press exits fullscreen first before navigating back
    BackHandler {
        if (uiState.isFullscreen) {
            viewModel.setFullscreen(false)
        } else {
            onNavigateBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (uiState.isFullscreen) Color.Black else MaterialTheme.colorScheme.background)
    ) {
        // Video Player Viewport
        val playerModifier = if (uiState.isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .statusBarsPadding()
                .aspectRatio(16f / 9f)
        }

        CiliVideoPlayerBox(
            title = uiState.detail?.video?.title ?: uiState.bvid,
            selectedQuality = uiState.selectedQuality,
            availableQualities = uiState.availableQualities,
            playbackSpeed = uiState.playbackSpeed,
            aspectRatioMode = uiState.aspectRatioMode,
            isFullscreen = uiState.isFullscreen,
            isScreenLocked = uiState.isScreenLocked,
            initialSeekPositionMs = uiState.initialSeekPositionMs,
            isLoadingStream = uiState.isLoadingStream,
            streamErrorMessage = uiState.streamErrorMessage,
            onBackClick = {
                if (uiState.isFullscreen) viewModel.setFullscreen(false) else onNavigateBack()
            },
            onToggleFullscreen = { viewModel.setFullscreen(!uiState.isFullscreen) },
            onToggleScreenLock = { viewModel.toggleScreenLock() },
            onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
            onSelectQuality = { option, pos -> viewModel.selectQuality(option, pos) },
            onSelectAspectRatio = { viewModel.setAspectRatioMode(it) },
            onRetryStream = { viewModel.retryStream() },
            onSaveProgress = { pos, dur -> viewModel.saveWatchProgress(pos, dur) },
            externalPanel = requestedPanel,
            onDismissExternalPanel = { requestedPanel = PlayerOverlayPanel.NONE },
            modifier = playerModifier
        )

        // Portrait Metadata, Action Strip, Multi-Part Picker, and Related Videos
        if (!uiState.isFullscreen) {
            when {
                uiState.isLoadingDetail -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.errorMessage != null -> {
                    StateErrorView(
                        message = uiState.errorMessage.orEmpty(),
                        onRetry = { viewModel.loadVideo(uiState.bvid) }
                    )
                }

                uiState.detail != null -> {
                    val detail = uiState.detail!!
                    val video = detail.video

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Resume Playback Hint Banner
                        item {
                            AnimatedVisibility(visible = uiState.showResumeBanner) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.player_resume_hint)} (${BiliFormatters.formatDurationMs(uiState.initialSeekPositionMs)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // UP Author & Favorite Row
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AsyncImage(
                                        model = video.authorAvatar,
                                        contentDescription = video.authorName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = video.authorName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(video.bvid)
                                                if (video.categoryName.isNotBlank()) {
                                                    append(" · ").append(video.categoryName)
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Prominent Favorite Toggle Pill
                                Surface(
                                    onClick = { viewModel.toggleFavorite() },
                                    shape = CircleShape,
                                    color = if (uiState.isFavorite) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier.testTag("player_favorite_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isFavorite) Icons.Rounded.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                                            contentDescription = null,
                                            tint = if (uiState.isFavorite) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                if (uiState.isFavorite) R.string.player_favorited else R.string.player_favorite
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (uiState.isFavorite) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Expandable Title & Description + Stats
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { descriptionExpanded = !descriptionExpanded }
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = if (descriptionExpanded) 6 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (descriptionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "展开简介",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${BiliFormatters.formatCount(video.viewCount)}次播放",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Subtitles,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${BiliFormatters.formatCount(video.danmakuCount)}弹幕",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (video.pubDateSeconds > 0L) {
                                        Text(
                                            text = BiliFormatters.formatPubDate(video.pubDateSeconds),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = descriptionExpanded && detail.description.isNotBlank()) {
                                    Text(
                                        text = detail.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }

                        // Quick Player Tools Strip (Speed, Quality, Aspect Ratio, Fullscreen, Share)
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    QuickToolChip(
                                        icon = Icons.Outlined.Speed,
                                        label = "倍速 ${BiliFormatters.formatSpeed(uiState.playbackSpeed)}",
                                        onClick = { requestedPanel = PlayerOverlayPanel.SPEED },
                                        testTag = "quick_speed_button"
                                    )
                                }
                                item {
                                    QuickToolChip(
                                        icon = Icons.Outlined.HighQuality,
                                        label = uiState.selectedQuality?.label ?: "清晰度",
                                        onClick = { requestedPanel = PlayerOverlayPanel.QUALITY },
                                        testTag = "quick_quality_button"
                                    )
                                }
                                item {
                                    QuickToolChip(
                                        icon = Icons.Outlined.AspectRatio,
                                        label = "比例 ${uiState.aspectRatioMode.shortLabel}",
                                        onClick = { requestedPanel = PlayerOverlayPanel.ASPECT_RATIO },
                                        testTag = "quick_ratio_button"
                                    )
                                }
                                item {
                                    QuickToolChip(
                                        icon = Icons.Rounded.Fullscreen,
                                        label = stringResource(R.string.player_fullscreen),
                                        onClick = { viewModel.setFullscreen(true) },
                                        testTag = "quick_fullscreen_button"
                                    )
                                }
                                item {
                                    QuickToolChip(
                                        icon = Icons.Outlined.Share,
                                        label = stringResource(R.string.player_share),
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "${video.title} https://www.bilibili.com/video/${video.bvid}"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "分享视频"))
                                        },
                                        testTag = "quick_share_button"
                                    )
                                }
                            }
                        }

                        // Multi-Part Video Episodes (分P选集)
                        if (detail.pages.size > 1) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${stringResource(R.string.player_parts_title)} (${detail.pages.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(detail.pages, key = { it.cid }) { page ->
                                            val selected = uiState.activePage?.cid == page.cid
                                            FilterChip(
                                                selected = selected,
                                                onClick = { viewModel.selectPage(page) },
                                                label = {
                                                    Text(
                                                        text = "P${page.pageNumber} ${page.partTitle}",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Related Videos List
                        if (uiState.relatedVideos.isNotEmpty()) {
                            item {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.player_related_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            items(
                                items = uiState.relatedVideos,
                                key = { it.bvid }
                            ) { related ->
                                VideoRowCard(
                                    video = related,
                                    onClick = { viewModel.loadVideo(related.bvid) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToolChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
