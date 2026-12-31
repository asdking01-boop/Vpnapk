package com.example.ui.screens

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.ChannelNameNormalizer
import com.example.data.local.QualityDetector
import com.example.data.model.AspectRatioMode
import com.example.data.model.Category
import com.example.data.model.FullscreenOrientation
import com.example.data.model.LiveChannelOrder
import com.example.data.model.MediaItem
import com.example.player.ExoPlayerWrapper
import com.example.player.PlayerImmersiveHelper
import com.example.player.PlayerTrackOption
import com.example.player.PlayerUiState
import com.example.player.VideoQualityVariant
import com.example.ui.components.DynamicAmbientPosterBackdrop
import com.example.ui.components.KrasGoldSearchBar
import com.example.ui.components.KrasTopScreenHeader
import com.example.ui.components.LiquidGlassChip
import com.example.ui.components.OrientationTransitionBadge
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.ScreenRotationSelectorOverlay
import com.example.ui.components.liquidGlassPanel
import com.example.ui.components.liquidPressClickable
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Computes EPG program metadata (current program title, time slot window, and progress fraction)
 * from channel metadata (`plot`, `categoryName`) or current broadcast clock window.
 */
internal data class LiveEpgProgramInfo(
    val currentTitle: String,
    val nextTitle: String,
    val timeWindowLabel: String,
    val progressFraction: Float
)

internal fun resolveLiveEpgInfo(channel: MediaItem?): LiveEpgProgramInfo {
    if (channel == null) {
        return LiveEpgProgramInfo(
            currentTitle = "Live Broadcast",
            nextTitle = "Up Next • Live Coverage",
            timeWindowLabel = "LIVE",
            progressFraction = 0.45f
        )
    }
    val calendar = Calendar.getInstance()
    val minute = calendar.get(Calendar.MINUTE)
    val second = calendar.get(Calendar.SECOND)
    val startHour = calendar.get(Calendar.HOUR_OF_DAY)
    val isFirstHalfHour = minute < 30
    val slotStartMin = if (isFirstHalfHour) 0 else 30
    val elapsedSecondsInSlot = ((minute - slotStartMin).coerceAtLeast(0) * 60) + second
    val progress = (elapsedSecondsInSlot / 1800f).coerceIn(0.08f, 0.96f)

    val startCal = (calendar.clone() as Calendar).apply {
        set(Calendar.MINUTE, slotStartMin)
        set(Calendar.SECOND, 0)
    }
    val endCal = (startCal.clone() as Calendar).apply {
        add(Calendar.MINUTE, 30)
    }
    val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
    val windowStr = "${timeFormat.format(startCal.time)} – ${timeFormat.format(endCal.time)}"

    val rawPlot = channel.plot.trim()
    val currentProgram = when {
        rawPlot.isNotBlank() -> rawPlot
        channel.categoryName.isNotBlank() -> "${channel.categoryName} • Live Broadcast"
        else -> "${channel.name} • Live Studio Feed"
    }
    val nextProgram = if (channel.categoryName.isNotBlank()) {
        "Next (${timeFormat.format(endCal.time)}): ${channel.categoryName} Spotlight"
    } else {
        "Next (${timeFormat.format(endCal.time)}): Continuous Live Coverage"
    }
    return LiveEpgProgramInfo(
        currentTitle = currentProgram,
        nextTitle = nextProgram,
        timeWindowLabel = windowStr,
        progressFraction = progress
    )
}

@Composable
fun LiveTvScreen(
    channels: List<MediaItem>,
    categories: List<Category>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onChannelClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    totalCount: Int = channels.size,
    liveChannelOrder: LiveChannelOrder = LiveChannelOrder.SMART,
    activeChannel: MediaItem? = null,
    playerWrapper: ExoPlayerWrapper? = null,
    isFullscreen: Boolean = false,
    onToggleFullscreen: (Boolean) -> Unit = {},
    fullscreenOrientation: FullscreenOrientation = FullscreenOrientation.LANDSCAPE,
    onSelectFullscreenOrientation: (FullscreenOrientation) -> Unit = {},
    onRetryPlayback: () -> Unit = {},
    onStopPlayback: () -> Unit = {},
    defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    recentChannels: List<MediaItem> = emptyList(),
    lastWatchedChannel: MediaItem? = null,
    swipeGesturesEnabled: Boolean = true,
    onToggleSwipeGestures: (Boolean) -> Unit = {},
    backgroundPlaybackEnabled: Boolean = true,
    onToggleBackgroundPlayback: (Boolean) -> Unit = {},
    onMinimizeToMiniPlayer: (() -> Unit)? = null,
    onEnterPip: (() -> Unit)? = null,
    onLoadMore: (() -> Unit)? = null,
    onFilterChanged: ((categoryId: String, query: String, qualityFilter: String, sortByQuality: Boolean) -> Unit)? = null,
    isArabic: Boolean = true
) {
    var selectedCategoryId by rememberSaveable { mutableStateOf("all") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedQualityFilter by rememberSaveable { mutableStateOf("All") }
    var sortByQuality by rememberSaveable { mutableStateOf(false) }
    var localSelectedChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    var isFullscreenDrawerOpen by rememberSaveable { mutableStateOf(false) }
    var drawerSearchQuery by rememberSaveable { mutableStateOf("") }
    var localSwipeGestures by rememberSaveable(swipeGesturesEnabled) { mutableStateOf(swipeGesturesEnabled) }
    var localFullscreenOrientation by rememberSaveable(fullscreenOrientation) {
        mutableStateOf(fullscreenOrientation)
    }

    // Persistent LazyListState preserved across channel switches and fullscreen transitions
    val listState = rememberLazyListState()
    val fullscreenDrawerListState = rememberLazyListState()

    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isInPipMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        activity?.isInPictureInPictureMode == true
    } else {
        false
    }

    // Fullscreen layout stays active in both Landscape Fullscreen and Portrait Fullscreen
    val useImmersiveFullscreenLayout = isFullscreen || isLandscape

    val enterLandscapeFullscreen: () -> Unit = {
        localFullscreenOrientation = FullscreenOrientation.LANDSCAPE
        onSelectFullscreenOrientation(FullscreenOrientation.LANDSCAPE)
        onToggleFullscreen(true)
        PlayerImmersiveHelper.enterFullscreenLandscape(activity)
    }

    val exitFullscreenAndRestore: () -> Unit = {
        isFullscreenDrawerOpen = false
        localFullscreenOrientation = FullscreenOrientation.LANDSCAPE
        onToggleFullscreen(false)
        PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
    }

    val switchOrientationInFullscreen: (FullscreenOrientation) -> Unit = { targetOrientation ->
        localFullscreenOrientation = targetOrientation
        onSelectFullscreenOrientation(targetOrientation)
        if (!isFullscreen) {
            onToggleFullscreen(true)
        }
        PlayerImmersiveHelper.setFullscreenOrientation(activity, targetOrientation)
    }

    // Manage immersive system bars & requested orientation when Live TV player is in fullscreen
    DisposableEffect(useImmersiveFullscreenLayout, localFullscreenOrientation) {
        if (activity != null) {
            if (useImmersiveFullscreenLayout) {
                PlayerImmersiveHelper.setFullscreenOrientation(activity, localFullscreenOrientation)
            } else {
                PlayerImmersiveHelper.exitImmersiveMode(activity)
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (useImmersiveFullscreenLayout && activity != null) {
                PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
            }
        }
    }

    // BackHandler in fullscreen or drawer mode
    BackHandler(enabled = useImmersiveFullscreenLayout || isFullscreenDrawerOpen) {
        when {
            isFullscreenDrawerOpen -> isFullscreenDrawerOpen = false
            useImmersiveFullscreenLayout -> exitFullscreenAndRestore()
        }
    }

    val qualityFilterOptions = remember { listOf("All", "4K", "FHD", "HD", "SD") }

    LaunchedEffect(selectedCategoryId, searchQuery, selectedQualityFilter, sortByQuality) {
        onFilterChanged?.invoke(selectedCategoryId, searchQuery, selectedQualityFilter, sortByQuality)
    }

    val filteredChannels = remember(
        channels,
        recentChannels,
        selectedCategoryId,
        searchQuery,
        selectedQualityFilter,
        sortByQuality,
        onFilterChanged,
        liveChannelOrder
    ) {
        if (onFilterChanged != null && selectedCategoryId != "recent") {
            channels
        } else {
            val baseSource = if (selectedCategoryId == "recent" && recentChannels.isNotEmpty()) {
                recentChannels
            } else {
                channels
            }
            val filtered = baseSource.filter { ch ->
                val matchCat = when (selectedCategoryId) {
                    "all", "live_all", "recent" -> true
                    "favorites" -> isFavorite(ch.id)
                    else -> ch.categoryId == selectedCategoryId ||
                            ch.categoryName.contains(selectedCategoryId, ignoreCase = true)
                }
                val matchSearch = searchQuery.isEmpty() ||
                        ch.name.contains(searchQuery, ignoreCase = true)
                val matchQuality = QualityDetector.matchesQualityFilter(
                    ch.quality.ifBlank { ch.resolution },
                    selectedQualityFilter
                )
                matchCat && matchSearch && matchQuality
            }
            val ordered = if (selectedCategoryId == "recent") {
                filtered
            } else {
                ChannelNameNormalizer.sortMediaItems(filtered, liveChannelOrder)
            }
            if (sortByQuality) {
                QualityDetector.sortMediaByQualityDescending(ordered)
            } else {
                ordered
            }
        }
    }

    val drawerFilteredChannels = remember(filteredChannels, drawerSearchQuery) {
        if (drawerSearchQuery.isBlank()) {
            filteredChannels
        } else {
            filteredChannels.filter {
                it.name.contains(drawerSearchQuery, ignoreCase = true) ||
                        it.categoryName.contains(drawerSearchQuery, ignoreCase = true)
            }
        }
    }

    // Resolve currently active/selected channel (supports both ViewModel state and standalone composable usage)
    val currentPlayingChannel = remember(activeChannel, localSelectedChannelId, filteredChannels, channels) {
        activeChannel
            ?: localSelectedChannelId?.let { id ->
                filteredChannels.find { it.id == id } ?: channels.find { it.id == id }
            }
    }

    val handleChannelSelect: (MediaItem) -> Unit = { ch ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        localSelectedChannelId = ch.id
        onChannelClick(ch)
    }

    val handlePrevNextChannel: (Int) -> Unit = { delta ->
        val navPool = filteredChannels.ifEmpty { channels }
        if (navPool.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val curIdx = navPool.indexOfFirst { it.id == currentPlayingChannel?.id }
            val targetIdx = if (curIdx < 0) 0 else (curIdx + delta + navPool.size) % navPool.size
            handleChannelSelect(navPool[targetIdx])
        }
    }

    LaunchedEffect(listState.canScrollForward, filteredChannels.size) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (lastVisible >= filteredChannels.size - 6 && filteredChannels.isNotEmpty()) {
            onLoadMore?.invoke()
        }
    }

    val distinctCategories = remember(categories) {
        categories.filter {
            !it.categoryId.equals("all", ignoreCase = true) &&
                    !it.categoryId.equals("live_all", ignoreCase = true) &&
                    !it.categoryName.equals("All Channels", ignoreCase = true)
        }
    }

    val ambientChannelArt = remember(currentPlayingChannel, filteredChannels) {
        (currentPlayingChannel ?: filteredChannels.firstOrNull())?.let {
            it.streamIcon.ifBlank { it.backdrop }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("live_tv_screen")
    ) {
        // Subtle AMOLED ambient radial backdrop
        DynamicAmbientPosterBackdrop(
            imageUrl = ambientChannelArt,
            ambientAlpha = if (useImmersiveFullscreenLayout) 0.08f else 0.16f
        )

        if (useImmersiveFullscreenLayout || isInPipMode) {
            // IMMERSIVE EDGE-TO-EDGE FULLSCREEN / LANDSCAPE LIVE TV PLAYER
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("live_tv_fullscreen_container")
            ) {
                EmbeddedLiveVideoPlayer(
                    activeChannel = currentPlayingChannel,
                    playerWrapper = playerWrapper,
                    isFullscreen = true,
                    fullscreenOrientation = localFullscreenOrientation,
                    onSelectFullscreenOrientation = switchOrientationInFullscreen,
                    isInPipMode = isInPipMode,
                    isFavorite = currentPlayingChannel?.let { isFavorite(it.id) } ?: false,
                    onToggleFavorite = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentPlayingChannel?.let(onToggleFavorite)
                    },
                    onToggleFullscreen = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        exitFullscreenAndRestore()
                    },
                    onOpenChannelDrawer = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isFullscreenDrawerOpen = !isFullscreenDrawerOpen
                    },
                    onPrevChannel = { handlePrevNextChannel(-1) },
                    onNextChannel = { handlePrevNextChannel(1) },
                    onRetryPlayback = onRetryPlayback,
                    onStopPlayback = {
                        localSelectedChannelId = null
                        onStopPlayback()
                    },
                    onStartFirstChannel = {
                        (lastWatchedChannel ?: filteredChannels.firstOrNull())?.let(handleChannelSelect)
                    },
                    defaultAspectRatio = defaultAspectRatio,
                    swipeGesturesEnabled = localSwipeGestures,
                    onToggleSwipeGestures = { enabled ->
                        localSwipeGestures = enabled
                        onToggleSwipeGestures(enabled)
                    },
                    backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                    onToggleBackgroundPlayback = onToggleBackgroundPlayback,
                    onMinimizeToMiniPlayer = onMinimizeToMiniPlayer,
                    onEnterPip = {
                        if (onEnterPip != null) {
                            onEnterPip()
                        } else {
                            PlayerImmersiveHelper.enterPictureInPicture(activity)
                        }
                    },
                    isArabic = isArabic,
                    modifier = Modifier.fillMaxSize()
                )

                // Translucent Collapsible Floating Channel Drawer (Landscape & Fullscreen)
                if (!isInPipMode) {
                    FloatingLiveChannelDrawer(
                        visible = isFullscreenDrawerOpen,
                        onDismiss = { isFullscreenDrawerOpen = false },
                        channels = drawerFilteredChannels,
                        activeChannelId = currentPlayingChannel?.id,
                        drawerListState = fullscreenDrawerListState,
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = { selectedCategoryId = it },
                        distinctCategories = distinctCategories,
                        hasRecentChannels = recentChannels.isNotEmpty(),
                        drawerSearchQuery = drawerSearchQuery,
                        onDrawerSearchQueryChange = { drawerSearchQuery = it },
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onChannelClick = { ch ->
                            handleChannelSelect(ch)
                        },
                        isArabic = isArabic,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        } else {
            // PURE BLACK & LUXURY GOLD PORTRAIT LIVE TV LAYOUT
            Box(modifier = Modifier.fillMaxSize().background(OledBlack)) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Unified Top Screen Header
                    KrasTopScreenHeader(
                        title = if (isArabic) "البث المباشر" else "Live TV",
                        count = totalCount.coerceAtLeast(filteredChannels.size)
                    )

                    // 1. Top Cinema Video Player Surface with subtle gold rim
                    val hasActiveStream = currentPlayingChannel != null
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .shadow(
                                elevation = if (hasActiveStream) 18.dp else 6.dp,
                                shape = RoundedCornerShape(20.dp),
                                ambientColor = if (hasActiveStream) LuxuryGold.copy(alpha = 0.45f) else Color.Black,
                                spotColor = if (hasActiveStream) LuxuryGold else Color.Black
                            )
                    ) {
                        EmbeddedLiveVideoPlayer(
                            activeChannel = currentPlayingChannel,
                            playerWrapper = playerWrapper,
                            isFullscreen = false,
                            fullscreenOrientation = localFullscreenOrientation,
                            onSelectFullscreenOrientation = switchOrientationInFullscreen,
                            isInPipMode = false,
                            isFavorite = currentPlayingChannel?.let { isFavorite(it.id) } ?: false,
                            onToggleFavorite = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentPlayingChannel?.let(onToggleFavorite)
                            },
                            onToggleFullscreen = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                enterLandscapeFullscreen()
                            },
                            onOpenChannelDrawer = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isFullscreenDrawerOpen = !isFullscreenDrawerOpen
                            },
                            onPrevChannel = { handlePrevNextChannel(-1) },
                            onNextChannel = { handlePrevNextChannel(1) },
                            onRetryPlayback = onRetryPlayback,
                            onStopPlayback = {
                                localSelectedChannelId = null
                                onStopPlayback()
                            },
                            onStartFirstChannel = {
                                (lastWatchedChannel ?: filteredChannels.firstOrNull())?.let(handleChannelSelect)
                            },
                            defaultAspectRatio = defaultAspectRatio,
                            swipeGesturesEnabled = localSwipeGestures,
                            onToggleSwipeGestures = { enabled ->
                                localSwipeGestures = enabled
                                onToggleSwipeGestures(enabled)
                            },
                            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                            onToggleBackgroundPlayback = onToggleBackgroundPlayback,
                            onMinimizeToMiniPlayer = onMinimizeToMiniPlayer,
                            onEnterPip = {
                                if (onEnterPip != null) {
                                    onEnterPip()
                                } else {
                                    PlayerImmersiveHelper.enterPictureInPicture(activity)
                                }
                            },
                            isArabic = isArabic,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .heightIn(min = 196.dp, max = 232.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(0.8.dp, if (hasActiveStream) LuxuryGold.copy(alpha = 0.55f) else OledHairline, RoundedCornerShape(20.dp))
                        )
                    }

                    // 2. Active EPG Program Strip (Current + Up Next) OR Last Watched Channel Quick-Resume Banner
                    if (currentPlayingChannel != null) {
                        PortraitActiveEpgBar(
                            activeChannel = currentPlayingChannel,
                            onOpenDrawer = { isFullscreenDrawerOpen = true },
                            onExpandFullscreen = { enterLandscapeFullscreen() },
                            isArabic = isArabic
                        )
                    } else if (lastWatchedChannel != null) {
                        LastWatchedChannelBanner(
                            channel = lastWatchedChannel,
                            onResumeClick = { handleChannelSelect(lastWatchedChannel) },
                            isArabic = isArabic
                        )
                    }

                    // 3. Category Chips, Search & Stream Quality Filters
                    LiveTvFilterAndCategoryControls(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        isSearchExpanded = isSearchExpanded,
                        onToggleSearchExpanded = { isSearchExpanded = !isSearchExpanded },
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategoryId = it
                        },
                        distinctCategories = distinctCategories,
                        hasRecentChannels = recentChannels.isNotEmpty(),
                        qualityFilterOptions = qualityFilterOptions,
                        selectedQualityFilter = selectedQualityFilter,
                        onSelectQualityFilter = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedQualityFilter = it
                        },
                        sortByQuality = sortByQuality,
                        onToggleSortByQuality = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sortByQuality = !sortByQuality
                        },
                        totalCount = totalCount.coerceAtLeast(filteredChannels.size),
                        activeChannelName = currentPlayingChannel?.name,
                        isArabic = isArabic
                    )

                    // 4. Vertically Scrolling Dark OLED Channel Cards with Luxury Gold Active Highlight
                    PersistentLiveChannelList(
                        channels = filteredChannels,
                        activeChannelId = currentPlayingChannel?.id,
                        listState = listState,
                        isFavorite = isFavorite,
                        onToggleFavorite = { ch ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFavorite(ch)
                        },
                        onChannelClick = handleChannelSelect,
                        bottomPadding = 104.dp,
                        isArabic = isArabic,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Floating Channel Drawer
                FloatingLiveChannelDrawer(
                    visible = isFullscreenDrawerOpen,
                    onDismiss = { isFullscreenDrawerOpen = false },
                    channels = drawerFilteredChannels,
                    activeChannelId = currentPlayingChannel?.id,
                    drawerListState = fullscreenDrawerListState,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = { selectedCategoryId = it },
                    distinctCategories = distinctCategories,
                    hasRecentChannels = recentChannels.isNotEmpty(),
                    drawerSearchQuery = drawerSearchQuery,
                    onDrawerSearchQueryChange = { drawerSearchQuery = it },
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onChannelClick = { ch ->
                        handleChannelSelect(ch)
                        isFullscreenDrawerOpen = false
                    },
                    isArabic = isArabic,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

/**
 * Self-contained pulsing live indicator dot so infinite alpha animation never triggers
 * recompositions on the parent Live TV screen or scrolling channel list.
 */
@Composable
private fun PulsingGoldLiveDot(
    color: Color = LuxuryGold,
    size: androidx.compose.ui.unit.Dp = 7.dp
) {
    val transition = rememberInfiniteTransition(label = "live_dot_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .graphicsLayer { this.alpha = alpha }
            .background(color)
    )
}

@Composable
private fun PortraitActiveEpgBar(
    activeChannel: MediaItem,
    onOpenDrawer: () -> Unit,
    onExpandFullscreen: () -> Unit,
    isArabic: Boolean = true
) {
    val epgInfo = remember(activeChannel.id, activeChannel.plot, activeChannel.categoryName) {
        resolveLiveEpgInfo(activeChannel)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OledSurface)
            .border(0.8.dp, LuxuryGold.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                PulsingGoldLiveDot(color = LuxuryGold, size = 7.dp)
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = epgInfo.currentTitle,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = epgInfo.timeWindowLabel,
                            color = LuxuryGoldText,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = epgInfo.nextTitle,
                        color = TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(OledSurfaceElevated)
                        .border(0.8.dp, OledHairline, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDrawer)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isArabic) "الدليل" else "Guide",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuxuryGold)
                        .clickable(onClick = onExpandFullscreen)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isArabic) "ملء الشاشة" else "Fullscreen",
                        color = KrasOnGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(OledHairline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(epgInfo.progressFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(GoldGradientBrush)
            )
        }
    }
}

@Composable
private fun LastWatchedChannelBanner(
    channel: MediaItem,
    onResumeClick: () -> Unit,
    isArabic: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OledSurface)
            .border(0.8.dp, LuxuryGold.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
            .clickable(onClick = onResumeClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("live_resume_last_channel_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = LuxuryGold,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) "استئناف آخر قناة شاهدتها" else "Resume Last Watched Channel",
                    color = LuxuryGoldText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(GoldGradientBrush)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = KrasOnGold,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isArabic) "شاهد" else "Watch",
                    color = KrasOnGold,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun LiveTvFilterAndCategoryControls(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchExpanded: Boolean,
    onToggleSearchExpanded: () -> Unit,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    distinctCategories: List<Category>,
    hasRecentChannels: Boolean,
    qualityFilterOptions: List<String>,
    selectedQualityFilter: String,
    onSelectQualityFilter: (String) -> Unit,
    sortByQuality: Boolean,
    onToggleSortByQuality: () -> Unit,
    totalCount: Int,
    activeChannelName: String?,
    isArabic: Boolean = true
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        KrasGoldSearchBar(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = if (isArabic) "ابحث في القنوات المباشرة، الرياضة، الأخبار..." else "Search live channels, sports, news...",
            modifier = Modifier.testTag("live_search_input")
        )
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "cat_all") {
            LiquidGlassChip(
                text = if (isArabic) "جميع القنوات" else "All Channels",
                isSelected = selectedCategoryId == "all",
                onClick = { onSelectCategory("all") },
                activeColor = LuxuryGold
            )
        }

        item(key = "cat_favorites") {
            LiquidGlassChip(
                text = if (isArabic) "المفضلة" else "Favorites",
                isSelected = selectedCategoryId == "favorites",
                onClick = { onSelectCategory("favorites") },
                activeColor = LuxuryGold,
                modifier = Modifier.testTag("live_category_chip_favorites")
            )
        }

        item(key = "cat_recent") {
            LiquidGlassChip(
                text = if (isArabic) "الأخيرة" else "Recent",
                isSelected = selectedCategoryId == "recent",
                onClick = { onSelectCategory("recent") },
                activeColor = LuxuryGold,
                modifier = Modifier.testTag("live_category_chip_recent")
            )
        }

        items(distinctCategories, key = { it.categoryId }) { cat ->
            LiquidGlassChip(
                text = cat.categoryName,
                isSelected = selectedCategoryId == cat.categoryId,
                onClick = { onSelectCategory(cat.categoryId) },
                activeColor = LuxuryGold,
                modifier = Modifier.testTag("live_category_chip_${cat.categoryId}")
            )
        }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("live_quality_filter_row")
    ) {
        items(qualityFilterOptions, key = { "q_$it" }) { qOpt ->
            val isSelected = selectedQualityFilter == qOpt
            LiquidGlassChip(
                text = if (qOpt == "All") (if (isArabic) "كل الجودات" else "All Quality") else qOpt,
                isSelected = isSelected,
                onClick = { onSelectQualityFilter(qOpt) },
                activeColor = LuxuryGold,
                modifier = Modifier.testTag("live_quality_chip_$qOpt")
            )
        }

        item(key = "sort_by_quality") {
            LiquidGlassChip(
                text = if (sortByQuality) {
                    if (isArabic) "ترتيب حسب الجودة ↓" else "Sort by quality ↓"
                } else {
                    if (isArabic) "ترتيب حسب الجودة" else "Sort by quality"
                },
                isSelected = sortByQuality,
                onClick = onToggleSortByQuality,
                activeColor = LuxuryGold,
                modifier = Modifier.testTag("live_sort_by_quality_chip")
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            PulsingGoldLiveDot(color = LuxuryGold, size = 7.dp)
            Text(
                text = if (isArabic) "$totalCount قناة مباشرة" else "$totalCount Live Channels",
                color = TextSecondary,
                fontSize = 11.5.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!activeChannelName.isNullOrBlank()) {
            Text(
                text = if (isArabic) "قيد التشغيل: $activeChannelName" else "Playing: $activeChannelName",
                color = LuxuryGold,
                fontSize = 11.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .testTag("live_now_playing_label")
            )
        }
    }
}

@Composable
private fun PersistentLiveChannelList(
    channels: List<MediaItem>,
    activeChannelId: String?,
    listState: LazyListState,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onChannelClick: (MediaItem) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    isArabic: Boolean = true
) {
    val context = LocalContext.current
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.testTag("live_channel_list")
    ) {
        items(
            items = channels,
            key = { it.id },
            contentType = { "live_channel_card" }
        ) { ch ->
            val fav = isFavorite(ch.id)
            val isPlayingThisChannel = ch.id == activeChannelId
            val effectiveQuality = ch.quality.ifBlank { ch.resolution }
            val epgInfo = remember(ch.id, ch.plot, ch.categoryName) {
                resolveLiveEpgInfo(ch)
            }
            val chIcon = ch.streamIcon.ifBlank { ch.backdrop }.takeIf { it.isNotBlank() }
            val logoRequest = remember(chIcon) {
                chIcon?.let { url ->
                    coil.request.ImageRequest.Builder(context)
                        .data(url)
                        .size(160, 120)
                        .precision(coil.size.Precision.INEXACT)
                        .crossfade(120)
                        .build()
                }
            }

            val cardShape = RoundedCornerShape(18.dp)
            val rowModifier = if (isPlayingThisChannel) {
                Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(cardShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(LuxuryGoldBadgeBg, OledSurface)
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        color = LuxuryGold,
                        shape = cardShape
                    )
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(cardShape)
                    .background(OledSurface)
                    .border(
                        width = 0.8.dp,
                        color = OledHairline,
                        shape = cardShape
                    )
            }

            Row(
                modifier = rowModifier
                    .liquidPressClickable { onChannelClick(ch) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("channel_item_${ch.streamId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OledBlack)
                        .border(
                            width = if (isPlayingThisChannel) 1.2.dp else 0.8.dp,
                            color = if (isPlayingThisChannel) LuxuryGold else OledHairline,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (logoRequest != null) {
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = ch.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = ch.name.take(2).uppercase(),
                            color = if (isPlayingThisChannel) LuxuryGold else TextSecondary,
                            fontSize = 16.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isPlayingThisChannel) LuxuryGold else Color.Black.copy(alpha = 0.72f))
                            .border(0.7.dp, if (isPlayingThisChannel) LuxuryGold else OledHairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play Live",
                            tint = if (isPlayingThisChannel) KrasOnGold else LuxuryGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(13.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isPlayingThisChannel) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(LuxuryGold)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("active_channel_badge_${ch.streamId}")
                            ) {
                                Text(
                                    text = if (isArabic) "مباشر" else "LIVE",
                                    color = KrasOnGold,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                        Text(
                            text = ch.name,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        ResolutionBadge(resolution = effectiveQuality, isLive = true)
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = epgInfo.currentTitle,
                        color = if (isPlayingThisChannel) Color.White.copy(alpha = 0.88f) else TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (isPlayingThisChannel) {
                            if (isArabic) "قناة ${ch.streamId} • قيد المشاهدة الآن" else "CH ${ch.streamId} • Watching Now"
                        } else {
                            "CH ${ch.streamId} • ${epgInfo.timeWindowLabel}"
                        },
                        color = if (isPlayingThisChannel) LuxuryGoldText else TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isPlayingThisChannel) FontWeight.Bold else FontWeight.Medium
                    )
                }

                IconButton(
                    onClick = { onToggleFavorite(ch) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (fav) "Remove Favorite" else "Add Favorite",
                        tint = if (fav) LuxuryGold else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingLiveChannelDrawer(
    visible: Boolean,
    onDismiss: () -> Unit,
    channels: List<MediaItem>,
    activeChannelId: String?,
    drawerListState: LazyListState,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    distinctCategories: List<Category>,
    hasRecentChannels: Boolean,
    drawerSearchQuery: String,
    onDrawerSearchQueryChange: (String) -> Unit,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onChannelClick: (MediaItem) -> Unit,
    isArabic: Boolean = true,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(180)),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(180, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(160)),
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 310.dp, max = 385.dp)
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag("live_fullscreen_channel_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black,
                    spotColor = LuxuryGold
                )
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF50A0A0A))
                .border(
                    width = 1.dp,
                    color = LuxuryGold.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(26.dp)
                )
                .systemBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(LuxuryGoldBadgeBg)
                            .border(1.dp, LuxuryGold.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = LuxuryGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isArabic) "دليل القنوات المباشرة" else "Live Channel Guide",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isArabic) "${channels.size} قناة متاحة" else "${channels.size} channels available",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(OledSurfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isArabic) "إغلاق قائمة القنوات" else "Close Channel List",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Compact Search inside Drawer
            OutlinedTextField(
                value = drawerSearchQuery,
                onValueChange = onDrawerSearchQueryChange,
                placeholder = {
                    Text(
                        if (isArabic) "تصفية القنوات..." else "Filter channels...",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    if (drawerSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onDrawerSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LuxuryGold,
                    unfocusedBorderColor = OledHairline,
                    focusedContainerColor = OledSurface,
                    unfocusedContainerColor = OledSurface,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .height(48.dp)
            )

            // Category Chips inside Floating Drawer
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "fs_cat_all") {
                    LiquidGlassChip(
                        text = if (isArabic) "الكل" else "All",
                        isSelected = selectedCategoryId == "all",
                        onClick = { onSelectCategory("all") },
                        activeColor = LuxuryGold
                    )
                }
                item(key = "fs_cat_fav") {
                    LiquidGlassChip(
                        text = if (isArabic) "المفضلة" else "Favorites",
                        isSelected = selectedCategoryId == "favorites",
                        onClick = { onSelectCategory("favorites") },
                        activeColor = LuxuryGold
                    )
                }
                if (hasRecentChannels) {
                    item(key = "fs_cat_recent") {
                        LiquidGlassChip(
                            text = if (isArabic) "الأخيرة" else "Recent",
                            isSelected = selectedCategoryId == "recent",
                            onClick = { onSelectCategory("recent") },
                            activeColor = LuxuryGold
                        )
                    }
                }
                items(distinctCategories, key = { "fs_${it.categoryId}" }) { cat ->
                    LiquidGlassChip(
                        text = cat.categoryName,
                        isSelected = selectedCategoryId == cat.categoryId,
                        onClick = { onSelectCategory(cat.categoryId) },
                        activeColor = LuxuryGold
                    )
                }
            }

            // Channel Cards inside Floating Drawer
            PersistentLiveChannelList(
                channels = channels,
                activeChannelId = activeChannelId,
                listState = drawerListState,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onChannelClick = onChannelClick,
                bottomPadding = 24.dp,
                isArabic = isArabic,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun EmbeddedLiveVideoPlayer(
    activeChannel: MediaItem?,
    playerWrapper: ExoPlayerWrapper?,
    isFullscreen: Boolean,
    fullscreenOrientation: FullscreenOrientation,
    onSelectFullscreenOrientation: (FullscreenOrientation) -> Unit,
    isInPipMode: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenChannelDrawer: () -> Unit,
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onRetryPlayback: () -> Unit,
    onStopPlayback: () -> Unit,
    onStartFirstChannel: () -> Unit,
    defaultAspectRatio: AspectRatioMode,
    swipeGesturesEnabled: Boolean,
    onToggleSwipeGestures: (Boolean) -> Unit,
    backgroundPlaybackEnabled: Boolean,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    onMinimizeToMiniPlayer: (() -> Unit)?,
    onEnterPip: () -> Unit,
    isArabic: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showOverlayControls by remember { mutableStateOf(false) }
    var controlInteractionTick by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showRotationSheet by remember { mutableStateOf(false) }
    var orientationFeedbackText by remember { mutableStateOf<String?>(null) }
    var orientationTransitionTick by remember { mutableIntStateOf(0) }
    var aspectMode by remember(defaultAspectRatio) { mutableStateOf(defaultAspectRatio) }
    var isMuted by remember { mutableStateOf(false) }
    var swipeIndicatorText by remember { mutableStateOf<String?>(null) }
    var surfaceWidthPx by remember { mutableFloatStateOf(1080f) }

    val haptic = LocalHapticFeedback.current

    val uiState = if (playerWrapper != null) {
        playerWrapper.playerUiState.collectAsState().value
    } else {
        PlayerUiState.PLAYING
    }
    val isPlaying = if (playerWrapper != null) {
        playerWrapper.isPlaying.collectAsState().value
    } else {
        activeChannel != null
    }
    val hasRenderedFirstFrame = if (playerWrapper != null) {
        playerWrapper.hasRenderedFirstFrame.collectAsState().value
    } else {
        activeChannel != null
    }
    val reconnectAttempt = if (playerWrapper != null) {
        playerWrapper.reconnectAttempt.collectAsState().value
    } else {
        0
    }
    val errorMessage = if (playerWrapper != null) {
        playerWrapper.errorMessage.collectAsState().value
    } else {
        null
    }
    val detectedQualityBadge = if (playerWrapper != null) {
        playerWrapper.detectedQualityBadge.collectAsState().value
    } else {
        ""
    }
    val realResolutionOverlay = if (playerWrapper != null) {
        playerWrapper.realResolutionOverlay.collectAsState().value
    } else {
        ""
    }
    val mediaController = if (playerWrapper != null) {
        playerWrapper.mediaController.collectAsState().value
    } else {
        null
    }
    val availableVideoVariants = if (playerWrapper != null) {
        playerWrapper.availableVideoVariants.collectAsState().value
    } else {
        listOf(VideoQualityVariant(label = "Auto", height = 0))
    }
    val selectedVideoVariant = if (playerWrapper != null) {
        playerWrapper.selectedVideoVariant.collectAsState().value
    } else {
        VideoQualityVariant(label = "Auto", height = 0)
    }
    val availableAudioTracks = if (playerWrapper != null) {
        playerWrapper.availableAudioTracks.collectAsState().value
    } else {
        listOf(PlayerTrackOption(id = "default_audio", label = "Original Audio (Default)"))
    }
    val selectedAudioTrack = if (playerWrapper != null) {
        playerWrapper.selectedAudioTrack.collectAsState().value
    } else {
        PlayerTrackOption(id = "default_audio", label = "Original Audio (Default)")
    }
    val availableSubtitleTracks = if (playerWrapper != null) {
        playerWrapper.availableSubtitleTracks.collectAsState().value
    } else {
        listOf(PlayerTrackOption(id = "sub_off", label = "Off", isOff = true))
    }
    val selectedSubtitleTrack = if (playerWrapper != null) {
        playerWrapper.selectedSubtitleTrack.collectAsState().value
    } else {
        PlayerTrackOption(id = "sub_off", label = "Off", isOff = true)
    }

    // Delayed minimal gold spinner (shown if preparation/buffering exceeds 450ms or during auto-reconnect)
    val isLoadingState = activeChannel != null &&
            (uiState == PlayerUiState.PREPARING || uiState == PlayerUiState.BUFFERING || reconnectAttempt > 0) &&
            uiState != PlayerUiState.ERROR
    var showDelayedSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(isLoadingState, activeChannel?.id, reconnectAttempt) {
        if (reconnectAttempt > 0 && uiState != PlayerUiState.ERROR) {
            showDelayedSpinner = true
        } else if (isLoadingState) {
            showDelayedSpinner = false
            delay(450)
            showDelayedSpinner = true
        } else {
            showDelayedSpinner = false
        }
    }

    LaunchedEffect(swipeIndicatorText) {
        if (swipeIndicatorText != null) {
            delay(900)
            swipeIndicatorText = null
        }
    }

    LaunchedEffect(orientationFeedbackText) {
        if (orientationFeedbackText != null) {
            delay(1100)
            orientationFeedbackText = null
        }
    }

    var animatedOrientationScale by remember { mutableFloatStateOf(1.0f) }
    val smoothOrientationScale by animateFloatAsState(
        targetValue = animatedOrientationScale,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "smooth_orientation_scale"
    )
    LaunchedEffect(orientationTransitionTick) {
        if (orientationTransitionTick > 0) {
            animatedOrientationScale = 0.965f
            delay(90)
            animatedOrientationScale = 1.0f
        }
    }

    // Automatically hide floating controls after ~3 seconds of inactivity
    LaunchedEffect(showOverlayControls, controlInteractionTick, isPlaying, activeChannel?.id, showSettingsSheet, showRotationSheet) {
        if (showOverlayControls && !showSettingsSheet && !showRotationSheet && activeChannel != null && uiState != PlayerUiState.ERROR) {
            delay(3200)
            showOverlayControls = false
        }
    }

    val bumpInteraction = {
        controlInteractionTick++
    }

    val epgInfo = remember(activeChannel?.id, activeChannel?.plot, activeChannel?.categoryName) {
        resolveLiveEpgInfo(activeChannel)
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .border(
                width = if (isFullscreen) 0.dp else 1.dp,
                color = if (isFullscreen) Color.Transparent else Color.White.copy(alpha = 0.12f),
                shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp)
            )
            .onSizeChanged { size ->
                if (size.width > 0) {
                    surfaceWidthPx = size.width.toFloat()
                }
            }
            .pointerInput(activeChannel?.id, swipeGesturesEnabled, surfaceWidthPx) {
                var totalDragX = 0f
                var dragStartX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        totalDragX = 0f
                        dragStartX = offset.x
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount
                    },
                    onDragEnd = {
                        val edgeZoneStart = surfaceWidthPx * 0.82f
                        val swipeThreshold = 90f
                        if (dragStartX >= edgeZoneStart && totalDragX < -swipeThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenChannelDrawer()
                        } else if (swipeGesturesEnabled && activeChannel != null) {
                            if (totalDragX < -swipeThreshold) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                swipeIndicatorText = if (isArabic) "القناة التالية ⏭" else "Next Channel ⏭"
                                onNextChannel()
                            } else if (totalDragX > swipeThreshold) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                swipeIndicatorText = if (isArabic) "⏮ القناة السابقة" else "⏮ Previous Channel"
                                onPrevChannel()
                            }
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showOverlayControls = !showOverlayControls
                bumpInteraction()
            }
            .testTag("live_embedded_player")
    ) {
        if (activeChannel == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(LuxuryGoldBadgeBg, Color(0xFF0A0A0D), OledBlack)
                        )
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .shadow(12.dp, RoundedCornerShape(8.dp), spotColor = LuxuryGold)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GoldGradientBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "K",
                                color = KrasOnGold,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                        Text(
                            text = if (isArabic) "KRAS TV بث مباشر" else "KRAS TV LIVE",
                            color = Color.White,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isArabic) {
                            "تبديل سريع للقنوات • اختر أي قناة أو ابدأ البث المباشر الآن"
                        } else {
                            "Fast channel switching • Tap any channel or start live broadcast"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onStartFirstChannel,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuxuryGold,
                            contentColor = KrasOnGold
                        ),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 9.dp),
                        modifier = Modifier
                            .shadow(14.dp, RoundedCornerShape(50), spotColor = LuxuryGold)
                            .testTag("live_play_first_channel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = KrasOnGold,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isArabic) "ابدأ البث المباشر" else "Start Live Broadcast",
                            color = KrasOnGold,
                            fontSize = 12.5.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        } else {
            val isPortraitFullscreen = isFullscreen && fullscreenOrientation == FullscreenOrientation.PORTRAIT
            val effectiveResizeMode = if (isPortraitFullscreen) {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            } else {
                when (aspectMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                    AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                }
            }

            val boundPlayer = mediaController ?: playerWrapper?.getPlayer()
            if (boundPlayer != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .graphicsLayer {
                            scaleX = smoothOrientationScale
                            scaleY = smoothOrientationScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = boundPlayer
                                useController = false
                                keepScreenOn = true
                                setKeepContentOnPlayerReset(true)
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                resizeMode = effectiveResizeMode
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { view ->
                            if (view.player !== boundPlayer) {
                                view.player = boundPlayer
                            }
                            view.setKeepContentOnPlayerReset(true)
                            view.resizeMode = effectiveResizeMode
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (!hasRenderedFirstFrame && uiState != PlayerUiState.ERROR) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

            // Minimal Luxury Gold Buffering / Reconnecting Indicator
            if (showDelayedSpinner && uiState != PlayerUiState.ERROR) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("live_embedded_buffering_spinner"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0A0A0A))
                                .border(1.dp, LuxuryGold.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = LuxuryGold,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        if (reconnectAttempt > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xD90D0D0D))
                                    .border(0.8.dp, LuxuryGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isArabic) {
                                        "إعادة الاتصال ($reconnectAttempt/${ExoPlayerWrapper.MAX_AUTO_RETRIES})..."
                                    } else {
                                        "Reconnecting ($reconnectAttempt/${ExoPlayerWrapper.MAX_AUTO_RETRIES})..."
                                    },
                                    color = LuxuryGold,
                                    fontSize = 10.5.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Horizontal Swipe Channel Switch Floating Feedback Pill (Gold)
            AnimatedVisibility(
                visible = swipeIndicatorText != null,
                enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xE60B0B0B))
                        .border(1.dp, LuxuryGold.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = swipeIndicatorText.orEmpty(),
                        color = LuxuryGold,
                        fontSize = 13.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Pure Black & Gold Error & Retry State
            if (uiState == PlayerUiState.ERROR) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.84f))
                        .padding(18.dp)
                        .testTag("live_embedded_error_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(OledSurfaceElevated)
                            .border(1.dp, LuxuryGold.copy(alpha = 0.48f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Stream Error",
                            tint = LuxuryGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage ?: if (isArabic) "البث المباشر غير متاح مؤقتاً" else "Live stream temporarily unavailable",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRetryPlayback()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LuxuryGold,
                                    contentColor = KrasOnGold
                                ),
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("live_player_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = KrasOnGold, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (isArabic) "إعادة المحاولة" else "Retry Stream",
                                    color = KrasOnGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            OutlinedButton(
                                onClick = onNextChannel,
                                shape = RoundedCornerShape(50),
                                border = androidx.compose.foundation.BorderStroke(1.dp, OledHairline),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (isArabic) "القناة التالية" else "Next CH",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Minimal Floating Control Overlay (Pure Black & Gold, Auto-Hides after 3.2s)
            AnimatedVisibility(
                visible = showOverlayControls && !isInPipMode && uiState != PlayerUiState.ERROR,
                enter = fadeIn(tween(200)) + slideInVertically(
                    initialOffsetY = { it / 12 },
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(tween(180)) + slideOutVertically(
                    targetOffsetY = { it / 14 },
                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.76f)
                                )
                            )
                        )
                ) {
                    // TOP FLOATING BAR: [Back to Channels in Fullscreen] + Live Pulse + Channel Info + EPG + Quick Utility Icons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("live_top_status_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Intuitive 1-tap Back to Channel List button in fullscreen mode
                            if (isFullscreen) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleFullscreen()
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(OledSurface.copy(alpha = 0.90f))
                                        .border(0.9.dp, LuxuryGold.copy(alpha = 0.45f), CircleShape)
                                        .testTag("live_fullscreen_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                        contentDescription = if (isArabic) "العودة لقائمة القنوات" else "Back to Channel List",
                                        tint = LuxuryGold,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // Channel Identity + Current/Next EPG Pill
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(OledSurface.copy(alpha = 0.90f))
                                    .border(0.8.dp, OledHairline, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LuxuryGold)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        PulsingGoldLiveDot(color = KrasOnGold, size = 5.5.dp)
                                        Text(
                                            text = if (isArabic) "مباشر" else "LIVE",
                                            color = KrasOnGold,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = activeChannel.name,
                                        color = Color.White,
                                        fontSize = if (isFullscreen) 14.sp else 12.5.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isFullscreen || realResolutionOverlay.isNotBlank()) {
                                        Text(
                                            text = if (realResolutionOverlay.isNotBlank()) {
                                                "${epgInfo.currentTitle} • $realResolutionOverlay"
                                            } else {
                                                epgInfo.currentTitle
                                            },
                                            color = LuxuryGoldText,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isFullscreen) {
                                        Text(
                                            text = epgInfo.nextTitle,
                                            color = TextMuted,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val effectiveBadge = detectedQualityBadge.ifBlank {
                                    activeChannel.quality.ifBlank { activeChannel.resolution }
                                }
                                ResolutionBadge(
                                    resolution = effectiveBadge,
                                    isLive = true,
                                    maxExtraTags = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Right Floating Quick Utility Actions (Favorite, Mute, PiP, Mini-Player, Stop)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(OledSurface.copy(alpha = 0.90f))
                                .border(0.8.dp, OledHairline, RoundedCornerShape(20.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    bumpInteraction()
                                    onToggleFavorite()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite Channel",
                                    tint = if (isFavorite) LuxuryGold else Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    bumpInteraction()
                                    isMuted = !isMuted
                                    playerWrapper?.getPlayer()?.volume = if (isMuted) 0f else 1f
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (isMuted) LuxuryGold else Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                IconButton(
                                    onClick = {
                                        bumpInteraction()
                                        onEnterPip()
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("live_pip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureInPictureAlt,
                                        contentDescription = "Picture in Picture",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            if (onMinimizeToMiniPlayer != null) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMinimizeToMiniPlayer()
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("live_minimize_mini_player_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AspectRatio,
                                        contentDescription = "Mini Player",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStopPlayback()
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("live_embedded_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop Playback",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // BOTTOM FLOATING CONTROL PILL (Pure Black & Luxury Gold)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(if (isFullscreen) Modifier.navigationBarsPadding() else Modifier)
                            .padding(horizontal = 14.dp, vertical = if (isFullscreen) 16.dp else 10.dp)
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = Color.Black,
                                spotColor = LuxuryGold
                            )
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color(0xEB0C0C0C))
                            .border(
                                width = 1.dp,
                                color = LuxuryGold.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(30.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("live_floating_control_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                bumpInteraction()
                                onPrevChannel()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OledSurfaceElevated)
                                .testTag("live_prev_channel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Previous Channel",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Play / Pause (Luminous Luxury Gold Circle)
                        IconButton(
                            onClick = {
                                bumpInteraction()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                playerWrapper?.togglePlayPause()
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(10.dp, CircleShape, spotColor = LuxuryGold)
                                .clip(CircleShape)
                                .background(GoldGradientBrush)
                                .testTag("live_embedded_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = KrasOnGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bumpInteraction()
                                onNextChannel()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OledSurfaceElevated)
                                .testTag("live_next_channel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next Channel",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(OledHairline)
                        )

                        IconButton(
                            onClick = {
                                bumpInteraction()
                                onOpenChannelDrawer()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OledSurfaceElevated)
                                .testTag("live_fullscreen_channels_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Channel List",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bumpInteraction()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSettingsSheet = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (showSettingsSheet) LuxuryGoldBadgeBg else OledSurfaceElevated)
                                .testTag("live_player_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Player Settings",
                                tint = if (showSettingsSheet) LuxuryGold else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bumpInteraction()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showRotationSheet = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (showRotationSheet) LuxuryGoldBadgeBg else OledSurfaceElevated)
                                .testTag("live_rotation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = "Screen Rotation",
                                tint = if (isFullscreen && fullscreenOrientation == FullscreenOrientation.PORTRAIT) {
                                    LuxuryGold
                                } else {
                                    Color.White
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bumpInteraction()
                                onToggleFullscreen()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OledSurfaceElevated)
                                .testTag(if (isFullscreen) "live_exit_fullscreen_button" else "live_embedded_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                tint = LuxuryGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            OrientationTransitionBadge(
                text = orientationFeedbackText,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            )

            ScreenRotationSelectorOverlay(
                visible = showRotationSheet,
                selectedOrientation = fullscreenOrientation,
                onSelectOrientation = { chosenOrientation ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    orientationTransitionTick++
                    orientationFeedbackText = chosenOrientation.label
                    onSelectFullscreenOrientation(chosenOrientation)
                },
                onDismiss = { showRotationSheet = false }
            )

            AnimatedVisibility(
                visible = showSettingsSheet,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.94f),
                modifier = Modifier.fillMaxSize()
            ) {
                LivePlayerSettingsOverlay(
                    aspectMode = aspectMode,
                    onSelectAspectMode = { mode ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        aspectMode = mode
                    },
                    availableVideoVariants = availableVideoVariants,
                    selectedVideoVariant = selectedVideoVariant,
                    onSelectVideoVariant = { variant ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerWrapper?.selectVideoQuality(variant)
                    },
                    availableAudioTracks = availableAudioTracks,
                    selectedAudioTrack = selectedAudioTrack,
                    onSelectAudioTrack = { track ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerWrapper?.selectAudioTrack(track)
                    },
                    availableSubtitleTracks = availableSubtitleTracks,
                    selectedSubtitleTrack = selectedSubtitleTrack,
                    onSelectSubtitleTrack = { sub ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerWrapper?.selectSubtitleTrack(sub)
                    },
                    swipeGesturesEnabled = swipeGesturesEnabled,
                    onToggleSwipeGestures = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSwipeGestures(enabled)
                    },
                    backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                    onToggleBackgroundPlayback = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleBackgroundPlayback(enabled)
                    },
                    isArabic = isArabic,
                    onDismiss = { showSettingsSheet = false }
                )
            }
        }
    }
}

@Composable
private fun LivePlayerSettingsOverlay(
    aspectMode: AspectRatioMode,
    onSelectAspectMode: (AspectRatioMode) -> Unit,
    availableVideoVariants: List<VideoQualityVariant>,
    selectedVideoVariant: VideoQualityVariant,
    onSelectVideoVariant: (VideoQualityVariant) -> Unit,
    availableAudioTracks: List<PlayerTrackOption>,
    selectedAudioTrack: PlayerTrackOption,
    onSelectAudioTrack: (PlayerTrackOption) -> Unit,
    availableSubtitleTracks: List<PlayerTrackOption>,
    selectedSubtitleTrack: PlayerTrackOption,
    onSelectSubtitleTrack: (PlayerTrackOption) -> Unit,
    swipeGesturesEnabled: Boolean,
    onToggleSwipeGestures: (Boolean) -> Unit,
    backgroundPlaybackEnabled: Boolean,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    isArabic: Boolean = true,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(14.dp)
            .testTag("live_settings_sheet"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(OledSurfaceElevated)
                .border(1.dp, LuxuryGold.copy(alpha = 0.48f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isArabic) "إعدادات مشغل البث المباشر" else "Live Player Settings",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Settings",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 1. Aspect Ratio Controls
            Text(
                text = if (isArabic) "نسبة العرض" else "Aspect Ratio",
                color = LuxuryGoldText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AspectRatioMode.entries) { mode ->
                    val selected = aspectMode == mode
                    val modeLabel = when (mode) {
                        AspectRatioMode.FIT -> "Fit"
                        AspectRatioMode.FILL -> "Fill"
                        AspectRatioMode.ZOOM -> "Zoom"
                        AspectRatioMode.STRETCH -> "Stretch"
                        AspectRatioMode.RATIO_16_9 -> "16:9"
                        AspectRatioMode.RATIO_4_3 -> "4:3"
                    }
                    LiquidGlassChip(
                        text = modeLabel,
                        isSelected = selected,
                        onClick = { onSelectAspectMode(mode) },
                        activeColor = LuxuryGold
                    )
                }
            }

            // 2. Stream Quality Variants
            Text(
                text = if (isArabic) "جودة البث" else "Stream Quality",
                color = LuxuryGoldText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableVideoVariants, key = { "${it.label}_${it.height}" }) { variant ->
                    val selected = selectedVideoVariant.label == variant.label &&
                            selectedVideoVariant.height == variant.height
                    LiquidGlassChip(
                        text = variant.label,
                        isSelected = selected,
                        onClick = { onSelectVideoVariant(variant) },
                        activeColor = LuxuryGold
                    )
                }
            }

            // 3. Audio Tracks
            Text(
                text = if (isArabic) "مسار الصوت" else "Audio Track",
                color = LuxuryGoldText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableAudioTracks, key = { it.id }) { track ->
                    val selected = selectedAudioTrack.id == track.id
                    LiquidGlassChip(
                        text = track.label,
                        isSelected = selected,
                        onClick = { onSelectAudioTrack(track) },
                        activeColor = LuxuryGold
                    )
                }
            }

            // 4. Subtitles / CC
            Text(
                text = if (isArabic) "الترجمة (CC)" else "Subtitles / CC",
                color = LuxuryGoldText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableSubtitleTracks, key = { it.id }) { sub ->
                    val selected = selectedSubtitleTrack.id == sub.id
                    LiquidGlassChip(
                        text = sub.label,
                        isSelected = selected,
                        onClick = { onSelectSubtitleTrack(sub) },
                        activeColor = LuxuryGold
                    )
                }
            }

            // 5. Horizontal Swipe Channel Gestures Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OledSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Swipe,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isArabic) "تبديل القنوات بالسحب" else "Horizontal Swipe Channel Switch",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) "اسحب يميناً أو يساراً لتغيير القناة" else "Swipe left or right on video to switch channels",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                Switch(
                    checked = swipeGesturesEnabled,
                    onCheckedChange = onToggleSwipeGestures,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = KrasOnGold,
                        checkedTrackColor = LuxuryGold
                    ),
                    modifier = Modifier.testTag("live_gesture_toggle_switch")
                )
            }

            // 6. Background Audio Playback Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OledSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Audiotrack,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isArabic) "تشغيل الصوت بالخلفية" else "Background Audio & Notification",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) "استمرار الصوت مع تحكم الإشعارات" else "Keep live audio playing with One UI media controls",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                Switch(
                    checked = backgroundPlaybackEnabled,
                    onCheckedChange = onToggleBackgroundPlayback,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = KrasOnGold,
                        checkedTrackColor = LuxuryGold
                    )
                )
            }
        }
    }
}

/**
 * Floating In-App Live TV Mini Player docked cleanly above the bottom navigation bar
 * when the user browses Home, Movies, Series, or Settings while a Live TV channel is active.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveMiniPlayerOverlay(
    channel: MediaItem,
    playerWrapper: ExoPlayerWrapper,
    onExpandClick: () -> Unit,
    onNextChannelClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying by playerWrapper.isPlaying.collectAsState()
    val mediaController by playerWrapper.mediaController.collectAsState()
    val boundPlayer = mediaController ?: playerWrapper.getPlayer()
    val haptic = LocalHapticFeedback.current

    val epgInfo = remember(channel.id, channel.plot, channel.categoryName) {
        resolveLiveEpgInfo(channel)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(74.dp)
            .shadow(
                elevation = 22.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color.Black,
                spotColor = LuxuryGold
            )
            .clip(RoundedCornerShape(22.dp))
            .background(OledSurface)
            .border(
                width = 1.1.dp,
                color = LuxuryGold.copy(alpha = 0.65f),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExpandClick()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("live_mini_player_overlay"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Live Mini Video Surface
        Box(
            modifier = Modifier
                .width(98.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(OledBlack)
                .border(1.dp, LuxuryGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = boundPlayer
                        useController = false
                        setKeepContentOnPlayerReset(true)
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== boundPlayer) {
                        view.player = boundPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(LuxuryGold)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "LIVE",
                    color = KrasOnGold,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Channel Name + EPG Program Info
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = channel.name,
                color = Color.White,
                fontSize = 13.5.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = epgInfo.currentTitle,
                color = TextSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Mini Player Controls: Play/Pause, Next Channel, Expand, Close
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    playerWrapper.togglePlayPause()
                },
                modifier = Modifier
                    .size(38.dp)
                    .testTag("mini_player_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNextChannelClick()
                },
                modifier = Modifier
                    .size(38.dp)
                    .testTag("mini_player_next")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next Channel",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExpandClick()
                },
                modifier = Modifier
                    .size(38.dp)
                    .testTag("mini_player_expand")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = "Expand Live Player",
                    tint = LuxuryGold,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCloseClick()
                },
                modifier = Modifier
                    .size(38.dp)
                    .testTag("mini_player_close")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Stop Live Player",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
