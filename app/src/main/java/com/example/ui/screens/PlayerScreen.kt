package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.KrasRepository
import com.example.data.model.*
import com.example.player.ExoPlayerWrapper
import com.example.player.PlayerUiState
import com.example.player.SeekResult
import com.example.player.VideoQualityVariant
import com.example.player.PlayerImmersiveHelper
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.components.KrasLogo
import com.example.ui.components.OrientationTransitionBadge
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.ScreenRotationSelectorOverlay
import com.example.ui.components.liquidGlassPanel
import com.example.ui.components.liquidPressClickable
import com.example.ui.premium.AmbientCinemaBackdrop
import com.example.ui.premium.AmbientCinemaEdgeAura
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    mediaItem: MediaItem,
    episode: Episode?,
    playerWrapper: ExoPlayerWrapper,
    userSettings: UserSettings = UserSettings(),
    onClose: () -> Unit,
    liveChannels: List<MediaItem>,
    onSwitchChannel: (MediaItem) -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
    seriesDetails: SeriesDetails? = null,
    moviesPlaylist: List<MediaItem> = emptyList(),
    onPlayEpisode: ((Episode) -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    isArabic: Boolean = false,
    onEnterPip: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val repository = remember { KrasRepository(context) }

    var isFullscreen by rememberSaveable { mutableStateOf(true) }
    var fullscreenOrientation by rememberSaveable { mutableStateOf(FullscreenOrientation.LANDSCAPE) }
    var showRotationDialog by remember { mutableStateOf(false) }
    var orientationFeedbackText by remember { mutableStateOf<String?>(null) }
    var orientationTransitionTick by remember { mutableIntStateOf(0) }

    // Screen Lock Mode (prevents accidental taps & swipes during playback)
    var isScreenLocked by rememberSaveable { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }

    // Sleep Timer (countdown in seconds or end-of-video pause)
    var sleepTimerRemainingSec by rememberSaveable { mutableIntStateOf(0) }
    var sleepAtEndOfVideo by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    // Smart Cinema Gestures: Brightness (left swipe), Volume (right swipe), Double-tap ±10s
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var gestureHudMode by remember { mutableStateOf<String?>(null) } // "BRIGHTNESS" or "VOLUME"
    var gestureHudPercent by remember { mutableFloatStateOf(0.5f) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1.0f } ?: 0.5f
        )
    }
    var hasModifiedBrightness by remember { mutableStateOf(false) }
    var doubleTapSide by remember { mutableStateOf<String?>(null) } // "LEFT", "RIGHT", "CENTER"
    var doubleTapTick by remember { mutableIntStateOf(0) }

    // Restore system brightness when leaving the player if user adjusted brightness via gesture
    DisposableEffect(Unit) {
        onDispose {
            if (hasModifiedBrightness && activity != null) {
                try {
                    val lp = activity.window.attributes
                    lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    activity.window.attributes = lp
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(showUnlockHint) {
        if (showUnlockHint) {
            delay(2500L)
            showUnlockHint = false
        }
    }

    LaunchedEffect(doubleTapTick) {
        if (doubleTapTick > 0) {
            delay(650L)
            doubleTapSide = null
        }
    }

    // Default Fullscreen Behavior: Landscape is always the default orientation when entering fullscreen
    DisposableEffect(isFullscreen, fullscreenOrientation) {
        if (isFullscreen) {
            PlayerImmersiveHelper.setFullscreenOrientation(activity, fullscreenOrientation)
        } else {
            PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
        }
        onDispose { }
    }

    // Immersive Fullscreen & Do Not Disturb management while playing
    DisposableEffect(Unit) {
        PlayerImmersiveHelper.enterFullscreenLandscape(activity)
        if (userSettings.silenceNotificationsWhileWatching) {
            PlayerImmersiveHelper.enableDndIfAllowed(context, repository)
        }
        onDispose {
            PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
            if (userSettings.silenceNotificationsWhileWatching) {
                PlayerImmersiveHelper.restoreDnd(context, repository)
            }
        }
    }

    // Re-apply immersive fullscreen on Window Focus change when in fullscreen mode
    DisposableEffect(view, isFullscreen) {
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus && isFullscreen) {
                PlayerImmersiveHelper.enterImmersiveMode(activity)
            }
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
    }

    BackHandler(enabled = true) {
        when {
            isScreenLocked -> {
                showUnlockHint = true
            }
            showSleepTimerDialog -> {
                showSleepTimerDialog = false
            }
            showRotationDialog -> {
                showRotationDialog = false
            }
            else -> {
                PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
                onClose()
            }
        }
    }

    // Lifecycle-aware player & immersive management (respects Background Playback setting for Live TV)
    val currentBackgroundPlayback by rememberUpdatedState(userSettings.backgroundPlayback)
    val isLiveMedia by rememberUpdatedState(mediaItem.type == MediaType.LIVE)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    PlayerImmersiveHelper.enterImmersiveMode(activity)
                    playerWrapper.setBackgroundAudioOnlyMode(false)
                    if (!isLiveMedia || !currentBackgroundPlayback) {
                        playerWrapper.resumeForLifecycle()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (activity?.isInPictureInPictureMode != true) {
                        if (isLiveMedia && currentBackgroundPlayback) {
                            playerWrapper.setBackgroundAudioOnlyMode(true)
                        } else {
                            playerWrapper.pauseForLifecycle()
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val mediaController by playerWrapper.mediaController.collectAsState()
    val playerUiState by playerWrapper.playerUiState.collectAsState()
    val hasRenderedFirstFrame by playerWrapper.hasRenderedFirstFrame.collectAsState()
    val isPlaying by playerWrapper.isPlaying.collectAsState()
    val isBuffering by playerWrapper.isBuffering.collectAsState()
    val currentPos by playerWrapper.currentPosition.collectAsState()
    val duration by playerWrapper.duration.collectAsState()
    val isSeekable by playerWrapper.isSeekable.collectAsState()
    val errorMessage by playerWrapper.errorMessage.collectAsState()
    val realResolutionOverlay by playerWrapper.realResolutionOverlay.collectAsState()
    val detectedQualityBadge by playerWrapper.detectedQualityBadge.collectAsState()
    val availableVariants by playerWrapper.availableVideoVariants.collectAsState()
    val selectedVariant by playerWrapper.selectedVideoVariant.collectAsState()
    val availableAudioTracks by playerWrapper.availableAudioTracks.collectAsState()
    val selectedAudioTrack by playerWrapper.selectedAudioTrack.collectAsState()
    val availableSubtitleTracks by playerWrapper.availableSubtitleTracks.collectAsState()
    val selectedSubtitleTrack by playerWrapper.selectedSubtitleTrack.collectAsState()
    val subtitleStyle by playerWrapper.subtitleStyle.collectAsState()
    val reconnectAttempt by playerWrapper.reconnectAttempt.collectAsState()
    val playbackSpeed by playerWrapper.playbackSpeed.collectAsState()

    val effectiveQualityString = remember(detectedQualityBadge, episode?.quality, mediaItem.quality, mediaItem.resolution) {
        detectedQualityBadge.ifBlank {
            episode?.quality?.ifBlank { null }
                ?: mediaItem.quality.ifBlank { mediaItem.resolution }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var currentAspectRatio by remember { mutableStateOf(userSettings.defaultAspectRatio) }

    // Sleep Timer countdown loop
    LaunchedEffect(sleepTimerRemainingSec > 0) {
        while (sleepTimerRemainingSec > 0) {
            delay(1000L)
            sleepTimerRemainingSec = (sleepTimerRemainingSec - 1).coerceAtLeast(0)
            if (sleepTimerRemainingSec == 0) {
                playerWrapper.pauseForLifecycle()
                controlsVisible = true
                Toast.makeText(
                    context,
                    if (isArabic) "انتهى مؤقت النوم — تم إيقاف التشغيل" else "Sleep timer finished — playback paused",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // End-of-video Sleep Timer trigger
    LaunchedEffect(playerUiState, sleepAtEndOfVideo) {
        if (sleepAtEndOfVideo && playerUiState == PlayerUiState.ENDED) {
            sleepAtEndOfVideo = false
            controlsVisible = true
            Toast.makeText(
                context,
                if (isArabic) "انتهى الفيديو — تم إيقاف التشغيل بمؤقت النوم" else "Sleep timer: paused at end of video",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Resolve Previous & Next Episodes for effortless binge navigation and Auto-Play Up Next card
    val (previousEpisode, nextEpisode) = remember(seriesDetails, episode, mediaItem.type) {
        if (mediaItem.type != MediaType.SERIES || episode == null) {
            Pair<Episode?, Episode?>(null, null)
        } else {
            val allEps = seriesDetails?.seasons
                ?.sortedBy { it.seasonNumber }
                ?.flatMap { season -> season.episodes.sortedBy { it.episodeNum } }
                .orEmpty()
            val idx = allEps.indexOfFirst {
                it.id == episode.id ||
                    (it.seasonNumber == episode.seasonNumber && it.episodeNum == episode.episodeNum)
            }
            val prev = if (idx > 0) allEps[idx - 1] else null
            val next = if (idx >= 0 && idx + 1 < allEps.size) allEps[idx + 1] else null
            Pair(prev, next)
        }
    }
    var upNextDismissedForEpId by remember(episode?.id) { mutableStateOf<String?>(null) }
    val isNearEpisodeEnd = nextEpisode != null &&
        onPlayEpisode != null &&
        !sleepAtEndOfVideo &&
        !isScreenLocked &&
        upNextDismissedForEpId != episode?.id &&
        (playerUiState == PlayerUiState.ENDED ||
            (duration > 60_000L && currentPos >= duration - 15_000L && currentPos < duration))
    var upNextCountdownSec by remember(episode?.id, isNearEpisodeEnd) { mutableIntStateOf(10) }

    LaunchedEffect(isNearEpisodeEnd, nextEpisode?.id) {
        if (isNearEpisodeEnd && nextEpisode != null && onPlayEpisode != null) {
            upNextCountdownSec = 10
            while (upNextCountdownSec > 0) {
                delay(1000L)
                upNextCountdownSec--
            }
            onPlayEpisode(nextEpisode)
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
        label = "player_orientation_scale"
    )
    LaunchedEffect(orientationTransitionTick) {
        if (orientationTransitionTick > 0) {
            animatedOrientationScale = 0.965f
            delay(90)
            animatedOrientationScale = 1.0f
        }
    }

    // Delayed minimal gold spinner: only shown if preparation > 500ms or mid-stream buffering > 350ms,
    // and removed immediately when the first video frame renders.
    var showDelayedSpinner by remember { mutableStateOf(false) }

    LaunchedEffect(playerUiState, hasRenderedFirstFrame, mediaItem.id, episode?.id) {
        when {
            playerUiState == PlayerUiState.ERROR -> {
                showDelayedSpinner = false
            }
            playerUiState == PlayerUiState.PREPARING && !hasRenderedFirstFrame -> {
                showDelayedSpinner = false
                delay(500L)
                showDelayedSpinner = true
            }
            playerUiState == PlayerUiState.BUFFERING -> {
                showDelayedSpinner = false
                delay(350L)
                showDelayedSpinner = true
            }
            else -> {
                showDelayedSpinner = false
            }
        }
    }

    // Fallback for software/headless surfaces where STATE_READY is active
    LaunchedEffect(playerUiState, isPlaying, hasRenderedFirstFrame) {
        if ((playerUiState == PlayerUiState.PLAYING || playerUiState == PlayerUiState.PAUSED) && !hasRenderedFirstFrame) {
            delay(250L)
            playerWrapper.markFirstFrameRenderedFallback()
        }
    }

    // Watchdog timeout so the user is never left stuck on an infinite spinner
    LaunchedEffect(playerUiState, hasRenderedFirstFrame, mediaItem.id, episode?.id) {
        if (playerUiState == PlayerUiState.PREPARING && !hasRenderedFirstFrame) {
            delay(25_000L)
            if (playerWrapper.playerUiState.value == PlayerUiState.PREPARING &&
                !playerWrapper.hasRenderedFirstFrame.value
            ) {
                playerWrapper.failWithError(
                    if (isArabic) "انتهت مهلة الاتصال بالبث. يرجى المحاولة مجدداً."
                    else "Stream connection timed out. Please try again."
                )
            }
        }
    }

    // Display controls when playback becomes ready
    var wasPreparing by remember(mediaItem.id, episode?.id) { mutableStateOf(true) }
    LaunchedEffect(playerUiState) {
        if (playerUiState == PlayerUiState.PREPARING) {
            wasPreparing = true
        } else if (wasPreparing && (playerUiState == PlayerUiState.PLAYING || playerUiState == PlayerUiState.PAUSED)) {
            wasPreparing = false
            controlsVisible = true
        }
    }

    // Interactive scrubbing state for smooth timeline seeking
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var lastSeekInteractionTick by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            playerWrapper.setScrubbing(false)
        }
    }

    // Smoothly refresh timeline position while controls are visible and playing
    LaunchedEffect(controlsVisible, isPlaying, isScrubbing, mediaItem.id, episode?.id) {
        if (controlsVisible && isPlaying && !isScrubbing) {
            while (true) {
                playerWrapper.updatePosition()
                delay(300L)
            }
        }
    }

    // Subtle visual cue when 10s rewind / forward is triggered (or stream is unseekable)
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekFeedbackText) {
        val text = seekFeedbackText
        if (text != null) {
            delay(if (text.length > 8) 1400L else 650L)
            seekFeedbackText = null
        }
    }

    // Dialog / Sheet states
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioSubtitleDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }

    val anyModalOpen = showSpeedDialog || showQualityDialog || showAudioSubtitleDialog || showPlaylistDialog || showCastDialog || showRotationDialog || showSleepTimerDialog

    // Auto-hide controls after 3.5 seconds of inactivity while video is actively playing
    LaunchedEffect(controlsVisible, playerUiState, isPlaying, isScrubbing, anyModalOpen, lastSeekInteractionTick) {
        if (controlsVisible && playerUiState == PlayerUiState.PLAYING && isPlaying && !isScrubbing && !anyModalOpen) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Subtle fade-in of the video surface when the first video frame is rendered
    val firstFrameShutterAlpha by animateFloatAsState(
        targetValue = if (hasRenderedFirstFrame) 0f else 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "first_frame_shutter_alpha"
    )

    val isSpinnerVisible = (showDelayedSpinner || reconnectAttempt > 0) &&
        playerUiState != PlayerUiState.ERROR &&
        (playerUiState == PlayerUiState.PREPARING || playerUiState == PlayerUiState.BUFFERING || (isBuffering && !hasRenderedFirstFrame))

    val showCenterControls = playerUiState != PlayerUiState.PREPARING &&
        playerUiState != PlayerUiState.BUFFERING &&
        playerUiState != PlayerUiState.ERROR &&
        !isSpinnerVisible

    val latestIsLocked by rememberUpdatedState(isScreenLocked)
    val latestIsSeekable by rememberUpdatedState(isSeekable)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (latestIsLocked) {
                            showUnlockHint = !showUnlockHint
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (latestIsLocked || size.width <= 0) return@detectTapGestures
                        val fractionX = offset.x / size.width.toFloat()
                        when {
                            fractionX < 0.36f -> {
                                if (latestIsSeekable) {
                                    lastSeekInteractionTick++
                                    when (val result = playerWrapper.seekBackward(10_000L)) {
                                        is SeekResult.Seeked -> {
                                            scrubFraction = (result.targetPositionMs.toFloat() / result.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                            doubleTapSide = "LEFT"
                                            doubleTapTick++
                                        }
                                        SeekResult.NotSeekable -> {
                                            seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                        }
                                    }
                                }
                            }
                            fractionX > 0.64f -> {
                                if (latestIsSeekable) {
                                    lastSeekInteractionTick++
                                    when (val result = playerWrapper.seekForward(10_000L)) {
                                        is SeekResult.Seeked -> {
                                            scrubFraction = (result.targetPositionMs.toFloat() / result.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                            doubleTapSide = "RIGHT"
                                            doubleTapTick++
                                        }
                                        SeekResult.NotSeekable -> {
                                            seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                        }
                                    }
                                }
                            }
                            else -> {
                                playerWrapper.togglePlayPause()
                                doubleTapSide = "CENTER"
                                doubleTapTick++
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                var dragMode: String? = null
                var volumeFloat = 0.5f
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        if (latestIsLocked || size.width <= 0 || size.height <= 0) {
                            dragMode = null
                            return@detectVerticalDragGestures
                        }
                        if (startOffset.x < size.width * 0.5f) {
                            dragMode = "BRIGHTNESS"
                            val currentWinBrightness = activity?.window?.attributes?.screenBrightness
                            if (currentWinBrightness != null && currentWinBrightness in 0.01f..1.0f) {
                                brightnessLevel = currentWinBrightness
                            }
                            gestureHudMode = "BRIGHTNESS"
                            gestureHudPercent = brightnessLevel
                        } else {
                            dragMode = "VOLUME"
                            val maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                            val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                            volumeFloat = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                            gestureHudMode = "VOLUME"
                            gestureHudPercent = volumeFloat
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val activeMode = dragMode ?: return@detectVerticalDragGestures
                        if (latestIsLocked || size.height <= 0) return@detectVerticalDragGestures
                        change.consume()
                        val deltaFraction = (-dragAmount) / (size.height * 0.65f)
                        if (activeMode == "BRIGHTNESS") {
                            brightnessLevel = (brightnessLevel + deltaFraction).coerceIn(0.05f, 1.0f)
                            gestureHudPercent = brightnessLevel
                            activity?.window?.let { win ->
                                try {
                                    val lp = win.attributes
                                    lp.screenBrightness = brightnessLevel
                                    win.attributes = lp
                                    hasModifiedBrightness = true
                                } catch (_: Exception) {
                                }
                            }
                        } else if (activeMode == "VOLUME") {
                            volumeFloat = (volumeFloat + deltaFraction).coerceIn(0f, 1f)
                            gestureHudPercent = volumeFloat
                            audioManager?.let { am ->
                                try {
                                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val targetIdx = (volumeFloat * maxVol).toInt().coerceIn(0, maxVol)
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        dragMode = null
                        gestureHudMode = null
                    },
                    onDragCancel = {
                        dragMode = null
                        gestureHudMode = null
                    }
                )
            }
            .testTag("player_screen")
    ) {
        // 1. Video Surface (Media3 PlayerView connected via MediaController / single ExoPlayer)
        // Portrait Fullscreen: preserve original video aspect ratio (RESIZE_MODE_FIT) with black letterboxing
        // Landscape Fullscreen: support Fit, Fill, and Zoom
        val isPortraitFullscreen = isFullscreen && fullscreenOrientation == FullscreenOrientation.PORTRAIT
        val effectiveResizeMode = if (!isFullscreen || isPortraitFullscreen) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        } else {
            when (currentAspectRatio) {
                AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        }

        val boundPlayer = mediaController ?: playerWrapper.getPlayer()
        val ambientArtworkUrl = remember(mediaItem.backdrop, mediaItem.streamIcon) {
            mediaItem.backdrop.ifBlank { mediaItem.streamIcon }
        }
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
            AmbientCinemaBackdrop(
                enabled = userSettings.ambientCinemaModeEnabled,
                intensity = userSettings.ambientCinemaIntensity,
                artworkUrl = ambientArtworkUrl,
                isPlaying = isPlaying
            )

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = boundPlayer
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        setKeepContentOnPlayerReset(true)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        resizeMode = effectiveResizeMode
                    }
                },
                update = { playerView ->
                    if (playerView.player !== boundPlayer) {
                        playerView.player = boundPlayer
                    }
                    playerView.resizeMode = effectiveResizeMode
                    playerView.subtitleView?.let { subView ->
                        val edgeType = when (subtitleStyle.edgePreset) {
                            com.example.player.SubtitleEdgePreset.OUTLINE -> androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE
                            com.example.player.SubtitleEdgePreset.SHADOW -> androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                        }
                        subView.setApplyEmbeddedStyles(false)
                        subView.setStyle(
                            androidx.media3.ui.CaptionStyleCompat(
                                subtitleStyle.colorPreset.argb,
                                subtitleStyle.backgroundPreset.argb,
                                android.graphics.Color.TRANSPARENT,
                                edgeType,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                        subView.setFractionalTextSize(
                            androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleStyle.fontScale
                        )
                    }
                },
                modifier = if (isFullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                }
            )

            if (isFullscreen) {
                AmbientCinemaEdgeAura(
                    enabled = userSettings.ambientCinemaModeEnabled,
                    intensity = userSettings.ambientCinemaIntensity,
                    artworkUrl = ambientArtworkUrl,
                    isPlaying = isPlaying
                )
            }
        }

        // Pure black video surface before the first frame is rendered, with subtle fade-out on first frame
        if (firstFrameShutterAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = firstFrameShutterAlpha }
                    .background(Color.Black)
            )
        }

        // 2. Minimal Luxury Gold Spinner + Auto-Reconnect Status Pill
        AnimatedVisibility(
            visible = isSpinnerVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("player_loading_spinner")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = LuxuryGold,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
                if (reconnectAttempt > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xD90E0E0E))
                            .border(0.8.dp, LuxuryGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "جاري إعادة الاتصال ($reconnectAttempt/${ExoPlayerWrapper.MAX_AUTO_RETRIES})..."
                            } else {
                                "Reconnecting ($reconnectAttempt/${ExoPlayerWrapper.MAX_AUTO_RETRIES})..."
                            },
                            color = LuxuryGold,
                            fontSize = 11.5.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Minimal In-Player Error State with Gold Retry Button
        AnimatedVisibility(
            visible = playerUiState == PlayerUiState.ERROR,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Playback Error",
                    tint = LuxuryGold,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = errorMessage ?: if (isArabic) "تعذر تشغيل هذا البث حالياً." else "Unable to play this stream right now.",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.sp,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        if (onRetry != null) {
                            onRetry()
                        } else {
                            playerWrapper.retry()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuxuryGold,
                        contentColor = KrasOnGold
                    ),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("player_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = KrasOnGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "إعادة المحاولة" else "Retry",
                        color = KrasOnGold,
                        fontSize = 13.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // 4. Main Cinematic Controls Overlay (Top Bar, Center Controls, Bottom Timeline & Pill Bar)
        AnimatedVisibility(
            visible = !isScreenLocked && (controlsVisible || playerUiState == PlayerUiState.ERROR),
            enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            val horizontalEdgePadding = if (isLandscape) 28.dp else 18.dp
            val verticalEdgePadding = if (isLandscape) 14.dp else 16.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val topScrim = Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.88f),
                            0.26f to Color.Black.copy(alpha = 0.28f),
                            0.50f to Color.Black.copy(alpha = 0.34f),
                            0.74f to Color.Black.copy(alpha = 0.44f),
                            1.0f to Color.Black.copy(alpha = 0.94f)
                        )
                        val ambientGoldGlow = Brush.radialGradient(
                            colors = listOf(
                                LuxuryGold.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.minDimension * 0.52f
                        )
                        onDrawBehind {
                            drawRect(topScrim)
                            drawRect(ambientGoldGlow)
                        }
                    }
            ) {
                // =========================================================================
                // TOP CONTROL BAR: Back | KRAS TV Logo + Title & Specs | Fit | Sleep | Lock | PiP | Cast | CC | Rotation | Fullscreen
                // =========================================================================
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .displayCutoutPadding()
                        .statusBarsPadding()
                ) {
                    val isWideToolbar = maxWidth >= 600.dp
                    val isUltraCompact = maxWidth < 375.dp

                    val topBarHorizontalPadding = when {
                        isWideToolbar -> 28.dp
                        isUltraCompact -> 10.dp
                        else -> 14.dp
                    }
                    val topBarVerticalPadding = 14.dp

                    val backBtnSize = when {
                        isWideToolbar -> 42.dp
                        isUltraCompact -> 34.dp
                        else -> 36.dp
                    }
                    val backIconSize = when {
                        isWideToolbar -> 20.dp
                        isUltraCompact -> 16.dp
                        else -> 18.dp
                    }
                    val logoHeight = when {
                        isWideToolbar -> 22.dp
                        isUltraCompact -> 15.5.dp
                        else -> 17.5.dp
                    }
                    val leftSpacing = when {
                        isWideToolbar -> 12.dp
                        isUltraCompact -> 6.dp
                        else -> 8.dp
                    }

                    val fitChipHeight = when {
                        isWideToolbar -> 36.dp
                        isUltraCompact -> 31.dp
                        else -> 33.dp
                    }
                    val fitChipHorizontalPadding = when {
                        isWideToolbar -> 10.dp
                        isUltraCompact -> 7.dp
                        else -> 8.5.dp
                    }
                    val fitIconSize = if (isWideToolbar) 14.dp else 12.dp
                    val fitFontSize = if (isWideToolbar) 10.sp else 9.sp

                    val rightBtnSize = when {
                        isWideToolbar -> 40.dp
                        isUltraCompact -> 33.dp
                        else -> 35.dp
                    }
                    val rightIconSize = when {
                        isWideToolbar -> 19.dp
                        isUltraCompact -> 15.5.dp
                        else -> 17.dp
                    }
                    val fullscreenIconSize = when {
                        isWideToolbar -> 21.dp
                        isUltraCompact -> 17.dp
                        else -> 18.5.dp
                    }
                    val rightSpacing = when {
                        isWideToolbar -> 8.dp
                        isUltraCompact -> 4.dp
                        else -> 5.5.dp
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = topBarHorizontalPadding,
                                vertical = topBarVerticalPadding
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Brand Group: Back to Details/Previous + KRAS TV Wordmark
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(leftSpacing)
                        ) {
                            PlayerGlassIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isArabic) "العودة للتفاصيل" else "Back to Details",
                                onClick = onClose,
                                size = backBtnSize,
                                iconSize = backIconSize,
                                modifier = Modifier.testTag("player_back_button")
                            )

                            KrasLogo(
                                height = logoHeight,
                                modifier = Modifier.testTag("player_kras_logo")
                            )
                        }

                        if (isWideToolbar) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(22.dp)
                                        .background(LuxuryGold.copy(alpha = 0.28f))
                                )

                                Column(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = episode?.title ?: mediaItem.name,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (episode != null) {
                                            Text(
                                                text = "S${episode.seasonNumber}:E${episode.episodeNum}",
                                                color = LuxuryGold,
                                                fontSize = 10.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }

                                        ResolutionBadge(
                                            resolution = effectiveQualityString,
                                            isLive = mediaItem.type == MediaType.LIVE,
                                            maxExtraTags = 2
                                        )

                                        if (realResolutionOverlay.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.White.copy(alpha = 0.12f))
                                                    .border(0.5.dp, LuxuryGold.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    .testTag("player_real_resolution_overlay")
                                            ) {
                                                Text(
                                                    text = realResolutionOverlay,
                                                    color = LuxuryGoldLight,
                                                    fontSize = 9.sp,
                                                    fontFamily = OutfitFontFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).widthIn(min = 6.dp))
                        }

                        // Right Side Quick Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(rightSpacing)
                        ) {
                            // Aspect Ratio Cycle Chip (Fit -> Fill -> Zoom)
                            Box(
                                modifier = Modifier
                                    .height(fitChipHeight)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xB30F0F0F))
                                    .border(0.9.dp, LuxuryGold.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                                    .liquidPressClickable {
                                        currentAspectRatio = when (currentAspectRatio) {
                                            AspectRatioMode.FIT -> AspectRatioMode.FILL
                                            AspectRatioMode.FILL -> AspectRatioMode.ZOOM
                                            AspectRatioMode.ZOOM -> AspectRatioMode.FIT
                                            else -> AspectRatioMode.FIT
                                        }
                                    }
                                    .padding(horizontal = fitChipHorizontalPadding)
                                    .testTag("player_aspect_ratio_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AspectRatio,
                                        contentDescription = "Aspect Ratio",
                                        tint = LuxuryGold,
                                        modifier = Modifier.size(fitIconSize)
                                    )
                                    Text(
                                        text = if (isFullscreen && fullscreenOrientation == FullscreenOrientation.PORTRAIT) {
                                            "FIT"
                                        } else {
                                            currentAspectRatio.label.uppercase()
                                        },
                                        color = Color.White,
                                        fontSize = fitFontSize,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            // Sleep Timer Button
                            val isSleepTimerActive = sleepTimerRemainingSec > 0 || sleepAtEndOfVideo
                            Box {
                                PlayerGlassIconButton(
                                    icon = Icons.Default.Bedtime,
                                    contentDescription = if (isArabic) "مؤقت النوم" else "Sleep Timer",
                                    onClick = { showSleepTimerDialog = true },
                                    size = rightBtnSize,
                                    iconSize = rightIconSize,
                                    isHighlighted = isSleepTimerActive,
                                    modifier = Modifier.testTag("player_sleep_timer_button")
                                )
                                if (isSleepTimerActive) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(LuxuryGold)
                                    )
                                }
                            }

                            // Screen Lock Button
                            PlayerGlassIconButton(
                                icon = Icons.Default.LockOpen,
                                contentDescription = if (isArabic) "قفل الشاشة" else "Lock Screen",
                                onClick = {
                                    isScreenLocked = true
                                    controlsVisible = false
                                    showUnlockHint = true
                                },
                                size = rightBtnSize,
                                iconSize = rightIconSize,
                                modifier = Modifier.testTag("player_lock_button")
                            )

                            // Picture-in-Picture Button
                            if (onEnterPip != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isWideToolbar) {
                                PlayerGlassIconButton(
                                    icon = Icons.Default.PictureInPictureAlt,
                                    contentDescription = if (isArabic) "صورة داخل صورة" else "Picture-in-Picture",
                                    onClick = {
                                        controlsVisible = false
                                        onEnterPip()
                                    },
                                    size = rightBtnSize,
                                    iconSize = rightIconSize,
                                    modifier = Modifier.testTag("player_pip_button")
                                )
                            }

                            // Cast Button
                            PlayerGlassIconButton(
                                icon = Icons.Default.Cast,
                                contentDescription = if (isArabic) "بث إلى التلفاز" else "Cast to Device",
                                onClick = { showCastDialog = true },
                                size = rightBtnSize,
                                iconSize = rightIconSize,
                                modifier = Modifier.testTag("player_cast_button")
                            )

                            // Subtitle / CC & Audio Button
                            Box {
                                PlayerGlassIconButton(
                                    icon = Icons.Default.Subtitles,
                                    contentDescription = if (isArabic) "الصوت والترجمة" else "Subtitles and Audio",
                                    onClick = { showAudioSubtitleDialog = true },
                                    size = rightBtnSize,
                                    iconSize = rightIconSize,
                                    isHighlighted = !selectedSubtitleTrack.isOff || subtitleStyle.syncOffsetMs != 0L,
                                    modifier = Modifier.testTag("player_subtitles_button")
                                )
                                if (!selectedSubtitleTrack.isOff) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(LuxuryGold)
                                    )
                                }
                            }

                            // Screen Rotation Button
                            PlayerGlassIconButton(
                                icon = Icons.Default.ScreenRotation,
                                contentDescription = if (isArabic) "تدوير الشاشة" else "Screen Rotation",
                                onClick = { showRotationDialog = true },
                                size = rightBtnSize,
                                iconSize = rightIconSize,
                                isHighlighted = showRotationDialog || (isFullscreen && fullscreenOrientation == FullscreenOrientation.PORTRAIT),
                                modifier = Modifier.testTag("player_rotation_button")
                            )

                            // Fullscreen / Exit Fullscreen Button
                            PlayerGlassIconButton(
                                icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                onClick = {
                                    orientationTransitionTick++
                                    if (isFullscreen) {
                                        isFullscreen = false
                                        fullscreenOrientation = FullscreenOrientation.LANDSCAPE
                                        PlayerImmersiveHelper.exitFullscreenAndRestoreOrientation(activity)
                                    } else {
                                        isFullscreen = true
                                        fullscreenOrientation = FullscreenOrientation.LANDSCAPE
                                        orientationFeedbackText = FullscreenOrientation.LANDSCAPE.label
                                        PlayerImmersiveHelper.enterFullscreenLandscape(activity)
                                    }
                                },
                                size = rightBtnSize,
                                iconSize = fullscreenIconSize,
                                modifier = Modifier.testTag("player_fullscreen_button")
                            )
                        }
                    }
                }

                // =========================================================================
                // CENTER PLAYER CONTROLS: [Prev Ep] | -10s | Luxury Gold Play/Pause | +10s | [Next Ep]
                // =========================================================================
                AnimatedVisibility(
                    visible = showCenterControls,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 26.dp else 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Previous Episode button (when watching a series with a prior episode)
                            if (previousEpisode != null && onPlayEpisode != null) {
                                CenterSeekButton(
                                    icon = Icons.Default.SkipPrevious,
                                    contentDescription = if (isArabic) "الحلقة السابقة" else "Previous Episode",
                                    enabled = true,
                                    onClick = { onPlayEpisode(previousEpisode) },
                                    modifier = Modifier.testTag("player_prev_episode_button")
                                )
                            }

                            // 10-Second Rewind Button
                            CenterSeekButton(
                                icon = Icons.Default.Replay10,
                                contentDescription = if (isArabic) "رجوع 10 ثوانٍ" else "Rewind 10 seconds",
                                enabled = isSeekable,
                                onClick = {
                                    lastSeekInteractionTick++
                                    when (val result = playerWrapper.seekBackward(10_000L)) {
                                        is SeekResult.Seeked -> {
                                            scrubFraction = (result.targetPositionMs.toFloat() / result.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                            seekFeedbackText = "-10s"
                                        }
                                        SeekResult.NotSeekable -> {
                                            seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("player_rewind_button")
                            )

                            // Center: Large Luxury Gold Play/Pause Circle
                            CenterPlayPauseButton(
                                isPlaying = isPlaying,
                                isEnded = playerUiState == PlayerUiState.ENDED,
                                onClick = { playerWrapper.togglePlayPause() },
                                modifier = Modifier.testTag("player_play_pause_button")
                            )

                            // 10-Second Forward Button
                            CenterSeekButton(
                                icon = Icons.Default.Forward10,
                                contentDescription = if (isArabic) "تقديم 10 ثوانٍ" else "Forward 10 seconds",
                                enabled = isSeekable,
                                onClick = {
                                    lastSeekInteractionTick++
                                    when (val result = playerWrapper.seekForward(10_000L)) {
                                        is SeekResult.Seeked -> {
                                            scrubFraction = (result.targetPositionMs.toFloat() / result.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                            seekFeedbackText = "+10s"
                                        }
                                        SeekResult.NotSeekable -> {
                                            seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("player_forward_button")
                            )

                            // Next Episode button (when watching a series with a next episode)
                            if (nextEpisode != null && onPlayEpisode != null) {
                                CenterSeekButton(
                                    icon = Icons.Default.SkipNext,
                                    contentDescription = if (isArabic) "الحلقة التالية" else "Next Episode",
                                    enabled = true,
                                    onClick = { onPlayEpisode(nextEpisode) },
                                    modifier = Modifier.testTag("player_next_episode_button")
                                )
                            }
                        }

                        // Subtle gold seek feedback pill (-10s / +10s)
                        AnimatedVisibility(
                            visible = seekFeedbackText != null,
                            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
                            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.9f)
                        ) {
                            if (seekFeedbackText != null) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(LuxuryGold)
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = seekFeedbackText!!,
                                        color = KrasOnGold,
                                        fontSize = 11.5.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // BOTTOM PANEL: Live Channel Strip (optional) + Gold Timeline + 4 Equal Pill Buttons
                // =========================================================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .displayCutoutPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = horizontalEdgePadding, vertical = verticalEdgePadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quick Live TV Channel Carousel when watching Live TV
                    if (mediaItem.type == MediaType.LIVE && liveChannels.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(liveChannels.take(25), key = { it.id }) { ch ->
                                val isSelected = ch.id == mediaItem.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isSelected) {
                                                Brush.horizontalGradient(listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep))
                                            } else {
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xB3121212), Color(0xCC0A0A0A))
                                                )
                                            }
                                        )
                                        .border(
                                            width = 0.9.dp,
                                            color = if (isSelected) LuxuryGoldLight else OledHairline,
                                            shape = RoundedCornerShape(50)
                                        )
                                        .clickable { onSwitchChannel(ch) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(KrasOnGold)
                                        )
                                    }
                                    Text(
                                        text = ch.name,
                                        color = if (isSelected) KrasOnGold else Color.White,
                                        fontSize = 11.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // PLAYBACK TIMELINE: Current Time | Luxury Gold Progress Bar + Smooth Circular Handle | Total Duration
                    val actualDuration = duration.coerceAtLeast(0L)
                    val hasKnownDuration = actualDuration > 0L
                    val canSeek = isSeekable && hasKnownDuration
                    val safeDuration = actualDuration.coerceAtLeast(1L)
                    val safePosition = currentPos.coerceIn(0L, safeDuration)
                    val liveProgressFraction = when {
                        !hasKnownDuration && mediaItem.type == MediaType.LIVE -> 1f
                        !hasKnownDuration -> 0f
                        else -> (safePosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    }
                    val displayedFraction = if (isScrubbing && canSeek) scrubFraction else liveProgressFraction
                    val smoothFraction by animateFloatAsState(
                        targetValue = displayedFraction,
                        animationSpec = tween(durationMillis = if (isScrubbing) 0 else 120),
                        label = "timeline_progress"
                    )
                    val displayedTimeMs = if (isScrubbing && canSeek) {
                        ExoPlayerWrapper.computeFractionSeekTargetMs(scrubFraction, actualDuration)
                    } else {
                        currentPos.coerceAtLeast(0L)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = formatTime(displayedTimeMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.widthIn(min = 44.dp)
                        )

                        val thumbScale by animateFloatAsState(
                            targetValue = if (isScrubbing) 1.35f else 1.0f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "thumb_scale"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("player_seek_bar")
                                .semantics {
                                    progressBarRangeInfo = ProgressBarRangeInfo(
                                        current = displayedFraction,
                                        range = 0f..1f
                                    )
                                    if (canSeek) {
                                        setProgress { targetFrac ->
                                            val clamped = targetFrac.coerceIn(0f, 1f)
                                            scrubFraction = clamped
                                            lastSeekInteractionTick++
                                            playerWrapper.seekToFraction(clamped) is SeekResult.Seeked
                                        }
                                    }
                                }
                                .pointerInput(canSeek, actualDuration) {
                                    detectTapGestures(
                                        onTap = { offset ->
                                            lastSeekInteractionTick++
                                            if (!canSeek || size.width <= 0) {
                                                seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                                return@detectTapGestures
                                            }
                                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            scrubFraction = frac
                                            if (playerWrapper.seekToFraction(frac) is SeekResult.NotSeekable) {
                                                seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                            }
                                        }
                                    )
                                }
                                .pointerInput(canSeek, actualDuration) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            lastSeekInteractionTick++
                                            if (!canSeek || size.width <= 0) {
                                                seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                                return@detectHorizontalDragGestures
                                            }
                                            isScrubbing = true
                                            playerWrapper.setScrubbing(true)
                                            scrubFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            if (!canSeek || size.width <= 0) return@detectHorizontalDragGestures
                                            change.consume()
                                            isScrubbing = true
                                            playerWrapper.setScrubbing(true)
                                            scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        },
                                        onDragEnd = {
                                            if (!canSeek) {
                                                playerWrapper.setScrubbing(false)
                                                isScrubbing = false
                                                return@detectHorizontalDragGestures
                                            }
                                            lastSeekInteractionTick++
                                            val finalFrac = scrubFraction.coerceIn(0f, 1f)
                                            val result = playerWrapper.seekToFraction(finalFrac)
                                            playerWrapper.setScrubbing(false)
                                            isScrubbing = false
                                            if (result is SeekResult.NotSeekable) {
                                                seekFeedbackText = if (isArabic) "التقديم غير مدعوم" else "Seeking not supported"
                                            }
                                        },
                                        onDragCancel = {
                                            playerWrapper.setScrubbing(false)
                                            isScrubbing = false
                                        }
                                    )
                                }
                                .drawWithCache {
                                    val trackHeight = 4.dp.toPx()
                                    val trackRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                                    val activeGrad = Brush.horizontalGradient(
                                        colors = listOf(LuxuryGoldDeep, LuxuryGold, LuxuryGoldLight)
                                    )
                                    onDrawBehind {
                                        val cy = size.height / 2f
                                        val trackTop = cy - trackHeight / 2f
                                        // Inactive track
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.22f),
                                            topLeft = Offset(0f, trackTop),
                                            size = androidx.compose.ui.geometry.Size(size.width, trackHeight),
                                            cornerRadius = trackRadius
                                        )
                                        // Active Luxury Gold progress indicator
                                        val activeWidth = (size.width * smoothFraction).coerceIn(0f, size.width)
                                        if (activeWidth > 0f) {
                                            drawRoundRect(
                                                brush = activeGrad,
                                                topLeft = Offset(0f, trackTop),
                                                size = androidx.compose.ui.geometry.Size(activeWidth, trackHeight),
                                                cornerRadius = trackRadius
                                            )
                                        }
                                        if (canSeek || mediaItem.type != MediaType.LIVE) {
                                            val handleAlpha = if (canSeek) 1f else 0.45f
                                            val thumbX = activeWidth.coerceIn(6.dp.toPx(), (size.width - 6.dp.toPx()).coerceAtLeast(6.dp.toPx()))
                                            drawCircle(
                                                color = LuxuryGold.copy(alpha = 0.38f * handleAlpha),
                                                radius = 10.dp.toPx() * thumbScale,
                                                center = Offset(thumbX, cy)
                                            )
                                            drawCircle(
                                                color = LuxuryGold.copy(alpha = handleAlpha),
                                                radius = 6.5.dp.toPx() * thumbScale,
                                                center = Offset(thumbX, cy)
                                            )
                                            drawCircle(
                                                color = Color.White.copy(alpha = handleAlpha),
                                                radius = 2.8.dp.toPx() * thumbScale,
                                                center = Offset(thumbX, cy)
                                            )
                                        }
                                    }
                                }
                        )

                        // Total duration on the right (or Gold LIVE badge for unbounded live stream)
                        if (mediaItem.type == MediaType.LIVE && !hasKnownDuration) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(LuxuryGoldBadgeBg)
                                    .border(0.8.dp, LuxuryGold.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(LuxuryGold)
                                )
                                Text(
                                    text = if (isArabic) "مباشر" else "LIVE",
                                    color = LuxuryGold,
                                    fontSize = 10.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else {
                            Text(
                                text = formatTime(actualDuration),
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.widthIn(min = 44.dp)
                            )
                        }
                    }

                    // =====================================================================
                    // BOTTOM SETTINGS BAR: 4 Equally Sized Luxury Black & Gold Pill Buttons
                    // 1. Speed | 2. Quality | 3. Download | 4. Episodes / Channels / Playlist
                    // =====================================================================
                    val qualityPillLabel = remember(selectedVariant, realResolutionOverlay, isArabic) {
                        if (selectedVariant.label.equals("Auto", ignoreCase = true) && realResolutionOverlay.isNotBlank()) {
                            val autoWord = if (isArabic) "تلقائي" else "Auto"
                            "$autoWord (${realResolutionOverlay.substringBefore(" ")})"
                        } else if (selectedVariant.label.equals("Auto", ignoreCase = true)) {
                            if (isArabic) "تلقائي" else "Auto"
                        } else {
                            selectedVariant.label
                        }
                    }

                    val playlistPillLabel = remember(mediaItem.type, isArabic) {
                        when (mediaItem.type) {
                            MediaType.SERIES -> if (isArabic) "الحلقات" else "Episodes"
                            MediaType.LIVE -> if (isArabic) "القنوات" else "Channels"
                            MediaType.MOVIE -> if (isArabic) "القائمة" else "Playlist"
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomSettingPillButton(
                            icon = Icons.Default.Speed,
                            label = "${playbackSpeed}x",
                            onClick = { showSpeedDialog = true },
                            isActive = playbackSpeed != 1.0f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_speed_button")
                        )

                        BottomSettingPillButton(
                            icon = Icons.Default.HighQuality,
                            label = qualityPillLabel,
                            onClick = { showQualityDialog = true },
                            isActive = !selectedVariant.label.equals("Auto", ignoreCase = true),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_quality_button")
                        )

                        BottomSettingPillButton(
                            icon = Icons.Default.FileDownload,
                            label = if (isArabic) "تنزيل" else "Download",
                            onClick = {
                                if (mediaItem.type == MediaType.LIVE) {
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "لا يمكن تحميل قنوات البث المباشر" else "Live TV channels cannot be downloaded",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    onDownloadClick()
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "تمت الإضافة إلى التنزيلات" else "Added \"${episode?.title ?: mediaItem.name}\" to Downloads",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_download_button")
                        )

                        BottomSettingPillButton(
                            icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                            label = playlistPillLabel,
                            onClick = { showPlaylistDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_playlist_button")
                        )
                    }
                }
            }
        }

        // Subtle Orientation Switch Feedback Badge
        OrientationTransitionBadge(
            text = orientationFeedbackText,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        )

        // Active Sleep Timer Countdown Badge
        AnimatedVisibility(
            visible = !isScreenLocked && controlsVisible && (sleepTimerRemainingSec > 0 || sleepAtEndOfVideo),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xD90E0E0E))
                    .border(1.dp, LuxuryGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .clickable { showSleepTimerDialog = true }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("player_sleep_timer_badge")
            ) {
                Icon(
                    imageVector = Icons.Default.Bedtime,
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (sleepAtEndOfVideo) {
                        if (isArabic) "نهاية الفيديو" else "End of video"
                    } else {
                        formatTime(sleepTimerRemainingSec * 1000L)
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Brightness / Volume Swipe Gesture HUD Pill
        AnimatedVisibility(
            visible = gestureHudMode != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("player_gesture_hud")
        ) {
            val isBrightness = gestureHudMode == "BRIGHTNESS"
            val pctInt = (gestureHudPercent * 100f).toInt().coerceIn(0, 100)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE60B0B0B))
                    .border(1.dp, LuxuryGold.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = when {
                        isBrightness -> Icons.Default.Brightness6
                        pctInt == 0 -> Icons.AutoMirrored.Filled.VolumeOff
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(20.dp)
                )
                LinearProgressIndicator(
                    progress = { gestureHudPercent.coerceIn(0f, 1f) },
                    color = LuxuryGold,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .width(110.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Text(
                    text = "$pctInt%",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.widthIn(min = 34.dp)
                )
            }
        }

        // Double-Tap ±10s Seek / Center Play-Pause Feedback Indicator
        AnimatedVisibility(
            visible = doubleTapSide != null,
            enter = fadeIn(tween(100)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(
                    when (doubleTapSide) {
                        "LEFT" -> Alignment.CenterStart
                        "RIGHT" -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                )
                .padding(horizontal = 42.dp)
                .testTag("player_double_tap_indicator")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xD90E0E0E))
                    .border(1.dp, LuxuryGold.copy(alpha = 0.75f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = when (doubleTapSide) {
                        "LEFT" -> Icons.Default.Replay10
                        "RIGHT" -> Icons.Default.Forward10
                        else -> if (isPlaying) Icons.Default.PlayArrow else Icons.Default.Pause
                    },
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(22.dp)
                )
                if (doubleTapSide == "LEFT" || doubleTapSide == "RIGHT") {
                    Text(
                        text = if (doubleTapSide == "LEFT") "-10s" else "+10s",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Floating Screen Lock Unlock Pill
        AnimatedVisibility(
            visible = isScreenLocked && showUnlockHint,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xEB0E0E0E))
                    .border(1.2.dp, LuxuryGold, RoundedCornerShape(50))
                    .clickable {
                        isScreenLocked = false
                        showUnlockHint = false
                        controlsVisible = true
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("player_unlock_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isArabic) "إلغاء قفل الشاشة" else "Unlock Screen",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Netflix-Style "Up Next Episode" Auto-Play Countdown Card (Pure Black & Luxury Gold)
        AnimatedVisibility(
            visible = isNearEpisodeEnd && nextEpisode != null && onPlayEpisode != null,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .displayCutoutPadding()
                .navigationBarsPadding()
                .padding(end = 22.dp, bottom = if (controlsVisible) 130.dp else 28.dp)
                .testTag("player_up_next_card")
        ) {
            val targetEp = nextEpisode
            if (targetEp != null && onPlayEpisode != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 310.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xF20D0D0D))
                        .border(1.dp, LuxuryGold.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isArabic) "الحلقة التالية خلال ${upNextCountdownSec}ث" else "Up Next in ${upNextCountdownSec}s",
                            color = LuxuryGold,
                            fontSize = 11.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                        IconButton(
                            onClick = { upNextDismissedForEpId = episode?.id },
                            modifier = Modifier
                                .size(22.dp)
                                .testTag("player_next_episode_cancel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isArabic) "إلغاء" else "Cancel",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = "S${targetEp.seasonNumber}:E${targetEp.episodeNum} • ${targetEp.title}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    LinearProgressIndicator(
                        progress = { ((10 - upNextCountdownSec) / 10f).coerceIn(0f, 1f) },
                        color = LuxuryGold,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )

                    Button(
                        onClick = { onPlayEpisode(targetEp) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuxuryGold,
                            contentColor = KrasOnGold
                        ),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_next_episode_play_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = KrasOnGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isArabic) "تشغيل الآن" else "Play Next Episode",
                            color = KrasOnGold,
                            fontSize = 12.5.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Screen Rotation Selector Overlay
        ScreenRotationSelectorOverlay(
            visible = showRotationDialog,
            selectedOrientation = fullscreenOrientation,
            onSelectOrientation = { chosenOrientation ->
                isFullscreen = true
                fullscreenOrientation = chosenOrientation
                orientationTransitionTick++
                orientationFeedbackText = chosenOrientation.label
                PlayerImmersiveHelper.setFullscreenOrientation(activity, chosenOrientation)
            },
            onDismiss = { showRotationDialog = false }
        )
    }

    // =========================================================================
    // LUXURY BLACK & GOLD DIALOGS (Sleep Timer, Speed, Quality, Audio & Subtitles, Playlist/Episodes, Cast)
    // =========================================================================

    // 0. Sleep Timer Dialog
    if (showSleepTimerDialog) {
        val timerOptions = listOf(
            0 to (if (isArabic) "إيقاف المؤقت" else "Off"),
            15 to (if (isArabic) "15 دقيقة" else "15 minutes"),
            30 to (if (isArabic) "30 دقيقة" else "30 minutes"),
            45 to (if (isArabic) "45 دقيقة" else "45 minutes"),
            60 to (if (isArabic) "60 دقيقة" else "60 minutes"),
            90 to (if (isArabic) "90 دقيقة" else "90 minutes"),
            -1 to (if (isArabic) "عند نهاية الفيديو" else "End of video")
        )
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Bedtime, contentDescription = null, tint = LuxuryGold)
                    Text(
                        text = if (isArabic) "مؤقت النوم" else "Sleep Timer",
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (sleepTimerRemainingSec > 0) {
                        Text(
                            text = if (isArabic) {
                                "الوقت المتبقي: ${formatTime(sleepTimerRemainingSec * 1000L)}"
                            } else {
                                "Time remaining: ${formatTime(sleepTimerRemainingSec * 1000L)}"
                            },
                            color = LuxuryGold,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    timerOptions.forEach { (mins, label) ->
                        val isSelected = when (mins) {
                            0 -> sleepTimerRemainingSec == 0 && !sleepAtEndOfVideo
                            -1 -> sleepAtEndOfVideo
                            else -> !sleepAtEndOfVideo && sleepTimerRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) LuxuryGoldBadgeBg else OledSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LuxuryGold else OledHairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    when (mins) {
                                        0 -> {
                                            sleepTimerRemainingSec = 0
                                            sleepAtEndOfVideo = false
                                        }
                                        -1 -> {
                                            sleepTimerRemainingSec = 0
                                            sleepAtEndOfVideo = true
                                        }
                                        else -> {
                                            sleepAtEndOfVideo = false
                                            sleepTimerRemainingSec = mins * 60
                                        }
                                    }
                                    showSleepTimerDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) LuxuryGold else Color.White,
                                fontSize = 14.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    when (mins) {
                                        0 -> {
                                            sleepTimerRemainingSec = 0
                                            sleepAtEndOfVideo = false
                                        }
                                        -1 -> {
                                            sleepTimerRemainingSec = 0
                                            sleepAtEndOfVideo = true
                                        }
                                        else -> {
                                            sleepAtEndOfVideo = false
                                            sleepTimerRemainingSec = mins * 60
                                        }
                                    }
                                    showSleepTimerDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = LuxuryGold,
                                    unselectedColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = LuxuryGoldText)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 1. Playback Speed Dialog
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = LuxuryGold)
                    Text(
                        text = if (isArabic) "سرعة التشغيل" else "Playback Speed",
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        val isSelected = (playbackSpeed == speed)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) LuxuryGoldBadgeBg else OledSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LuxuryGold else OledHairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    playerWrapper.setPlaybackSpeed(speed)
                                    showSpeedDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (speed == 1.0f) {
                                    if (isArabic) "1.0x (عادي)" else "1.0x (Normal)"
                                } else {
                                    "${speed}x"
                                },
                                color = if (isSelected) LuxuryGold else Color.White,
                                fontSize = 14.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    playerWrapper.setPlaybackSpeed(speed)
                                    showSpeedDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = LuxuryGold,
                                    unselectedColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = LuxuryGoldText)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 2. Video Quality Selector Dialog (Auto + real detected stream variants only; never forces unsupported bitrates)
    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.HighQuality, contentDescription = null, tint = LuxuryGold)
                    Text(
                        text = if (isArabic) "جودة الفيديو" else "Video Quality",
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (realResolutionOverlay.isNotBlank()) {
                        Text(
                            text = if (isArabic) "البث النشط: $realResolutionOverlay" else "Active stream output: $realResolutionOverlay",
                            color = LuxuryGold,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    availableVariants.forEach { variant ->
                        val isSelected = (selectedVariant.label == variant.label)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) LuxuryGoldBadgeBg else OledSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LuxuryGold else OledHairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    playerWrapper.selectVideoQuality(variant)
                                    showQualityDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (variant.height == 0 && realResolutionOverlay.isNotBlank()) {
                                    val autoWord = if (isArabic) "تلقائي" else "Auto"
                                    "$autoWord ($realResolutionOverlay)"
                                } else if (variant.height == 0) {
                                    if (isArabic) "تلقائي (الأفضل)" else "Auto (Adaptive)"
                                } else {
                                    variant.label
                                },
                                color = if (isSelected) LuxuryGold else Color.White,
                                fontSize = 14.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    playerWrapper.selectVideoQuality(variant)
                                    showQualityDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = LuxuryGold,
                                    unselectedColor = TextSecondary
                                )
                            )
                        }
                    }
                    if (availableVariants.size <= 1) {
                        Text(
                            text = if (isArabic) {
                                "هذا البث يوفر جودة أصلية واحدة مباشرة من الخادم."
                            } else {
                                "This stream provides a single native source quality from the server."
                            },
                            color = TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = LuxuryGoldText)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 3. Audio, Subtitles, Subtitle Appearance & Sync Offset Dialog
    if (showAudioSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showAudioSubtitleDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Subtitles, contentDescription = null, tint = LuxuryGold)
                    Text(
                        text = if (isArabic) "الصوت والترجمة" else "Audio & Subtitles",
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    item(key = "audio_header") {
                        Text(
                            text = if (isArabic) "مسارات الصوت" else "AUDIO TRACKS",
                            color = LuxuryGoldText,
                            fontSize = 11.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    items(availableAudioTracks, key = { it.id }) { track ->
                        val isSel = (selectedAudioTrack.id == track.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) LuxuryGoldBadgeBg else OledSurface)
                                .border(0.8.dp, if (isSel) LuxuryGold else OledHairline, RoundedCornerShape(10.dp))
                                .clickable { playerWrapper.selectAudioTrack(track) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = track.label,
                                color = if (isSel) LuxuryGold else Color.White,
                                fontSize = 13.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = isSel,
                                onClick = { playerWrapper.selectAudioTrack(track) },
                                colors = RadioButtonDefaults.colors(selectedColor = LuxuryGold, unselectedColor = TextSecondary)
                            )
                        }
                    }

                    item(key = "sub_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isArabic) "الترجمة (CC)" else "SUBTITLES / CC",
                            color = LuxuryGoldText,
                            fontSize = 11.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    items(availableSubtitleTracks, key = { it.id }) { sub ->
                        val isSel = (selectedSubtitleTrack.id == sub.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) LuxuryGoldBadgeBg else OledSurface)
                                .border(0.8.dp, if (isSel) LuxuryGold else OledHairline, RoundedCornerShape(10.dp))
                                .clickable { playerWrapper.selectSubtitleTrack(sub) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (sub.isOff && isArabic) "إيقاف" else sub.label,
                                color = if (isSel) LuxuryGold else Color.White,
                                fontSize = 13.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = isSel,
                                onClick = { playerWrapper.selectSubtitleTrack(sub) },
                                colors = RadioButtonDefaults.colors(selectedColor = LuxuryGold, unselectedColor = TextSecondary)
                            )
                        }
                    }

                    // Subtitle Size, Appearance & Timing Sync Offset Controls
                    item(key = "sub_appearance_controls") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledSurface)
                                .border(0.8.dp, OledHairline, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (isArabic) "مظهر وحجم الترجمة" else "SUBTITLE APPEARANCE",
                                color = LuxuryGoldText,
                                fontSize = 10.5.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp
                            )

                            // Font Size Presets
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0.75f to "75%", 1.0f to "100%", 1.25f to "125%", 1.5f to "150%").forEach { (scale, lbl) ->
                                    val selected = kotlin.math.abs(subtitleStyle.fontScale - scale) < 0.05f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) LuxuryGold else OledSurfaceElevated)
                                            .clickable {
                                                playerWrapper.updateSubtitleStyle { it.copy(fontScale = scale) }
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lbl,
                                            color = if (selected) KrasOnGold else Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Subtitle Color Presets
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.player.SubtitleColorPreset.entries.forEach { preset ->
                                    val selected = subtitleStyle.colorPreset == preset
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) LuxuryGoldBadgeBg else OledSurfaceElevated)
                                            .border(0.8.dp, if (selected) LuxuryGold else OledHairline, RoundedCornerShape(8.dp))
                                            .clickable {
                                                playerWrapper.updateSubtitleStyle { it.copy(colorPreset = preset) }
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isArabic) preset.arabicLabel else preset.label,
                                            color = Color(preset.argb),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Subtitle Background Presets
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.player.SubtitleBackgroundPreset.entries.forEach { bgPreset ->
                                    val selected = subtitleStyle.backgroundPreset == bgPreset
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) LuxuryGoldBadgeBg else OledSurfaceElevated)
                                            .border(0.8.dp, if (selected) LuxuryGold else OledHairline, RoundedCornerShape(8.dp))
                                            .clickable {
                                                playerWrapper.updateSubtitleStyle { it.copy(backgroundPreset = bgPreset) }
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isArabic) bgPreset.arabicLabel else bgPreset.label,
                                            color = if (selected) LuxuryGold else Color.White,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Subtitle Timing Sync Offset (-250ms / Reset / +250ms)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isArabic) "تزامن الترجمة" else "Subtitle Sync",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(OledSurfaceElevated)
                                            .border(0.8.dp, OledHairline, RoundedCornerShape(8.dp))
                                            .clickable { playerWrapper.adjustSubtitleSyncOffset(-250L) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text("-0.25s", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    val secOffset = subtitleStyle.syncOffsetMs / 1000f
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(LuxuryGoldBadgeBg)
                                            .clickable { playerWrapper.resetSubtitleSyncOffset() }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = String.format(java.util.Locale.US, "%+.2fs", secOffset),
                                            color = LuxuryGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(OledSurfaceElevated)
                                            .border(0.8.dp, OledHairline, RoundedCornerShape(8.dp))
                                            .clickable { playerWrapper.adjustSubtitleSyncOffset(250L) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text("+0.25s", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAudioSubtitleDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuxuryGold,
                        contentColor = KrasOnGold
                    ),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (isArabic) "تم" else "Done", color = KrasOnGold, fontFamily = OutfitFontFamily, fontWeight = FontWeight.ExtraBold)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 4. Playlist / Episodes / Live Channels Drawer Modal
    if (showPlaylistDialog) {
        val allSeriesEpisodes = remember(seriesDetails) {
            seriesDetails?.seasons?.flatMap { it.episodes }.orEmpty()
        }

        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = LuxuryGold
                    )
                    Text(
                        text = when (mediaItem.type) {
                            MediaType.SERIES -> if (isArabic) "الحلقات • ${mediaItem.name}" else "Episodes • ${mediaItem.name}"
                            MediaType.LIVE -> if (isArabic) "قنوات البث (${liveChannels.size})" else "Live TV Channels (${liveChannels.size})"
                            MediaType.MOVIE -> if (isArabic) "التالي في السينما" else "Up Next in Cinema"
                        },
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Box(modifier = Modifier.heightIn(max = 340.dp)) {
                    when {
                        mediaItem.type == MediaType.SERIES && allSeriesEpisodes.isNotEmpty() -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(allSeriesEpisodes, key = { it.id }) { ep ->
                                    val isCurrent = (episode?.id == ep.id)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isCurrent) LuxuryGoldBadgeBg else OledSurface)
                                            .border(
                                                1.dp,
                                                if (isCurrent) LuxuryGold else OledHairline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                showPlaylistDialog = false
                                                onPlayEpisode?.invoke(ep)
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayCircleFilled,
                                            contentDescription = null,
                                            tint = if (isCurrent) LuxuryGold else Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "S${ep.seasonNumber}:E${ep.episodeNum} • ${ep.title}",
                                                color = if (isCurrent) LuxuryGold else Color.White,
                                                fontSize = 13.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (ep.plot.isNotBlank()) {
                                                Text(
                                                    text = ep.plot,
                                                    color = TextSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        mediaItem.type == MediaType.LIVE && liveChannels.isNotEmpty() -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(liveChannels.take(60), key = { it.id }) { ch ->
                                    val isCurrent = (ch.id == mediaItem.id)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isCurrent) LuxuryGoldBadgeBg else OledSurface)
                                            .border(
                                                1.dp,
                                                if (isCurrent) LuxuryGold else OledHairline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                showPlaylistDialog = false
                                                onSwitchChannel(ch)
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val iconUrl = ch.streamIcon.ifBlank { ch.backdrop }.takeIf { it.isNotBlank() }
                                        if (iconUrl != null) {
                                            AsyncImage(
                                                model = iconUrl,
                                                contentDescription = ch.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(OledBlack)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ch.name,
                                                color = if (isCurrent) LuxuryGold else Color.White,
                                                fontSize = 13.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = ch.categoryName,
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                        ResolutionBadge(
                                            resolution = ch.quality.ifBlank { ch.resolution },
                                            isLive = true
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            val listItems = moviesPlaylist.ifEmpty { liveChannels }.take(30)
                            if (listItems.isEmpty()) {
                                Text(
                                    text = if (isArabic) "يعمل الآن: ${episode?.title ?: mediaItem.name}" else "Now playing: ${episode?.title ?: mediaItem.name}",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listItems, key = { it.id }) { item ->
                                        val isCurrent = (item.id == mediaItem.id)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isCurrent) LuxuryGoldBadgeBg else OledSurface)
                                                .border(
                                                    1.dp,
                                                    if (isCurrent) LuxuryGold else OledHairline,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    showPlaylistDialog = false
                                                    onSwitchChannel(item)
                                                }
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Movie,
                                                contentDescription = null,
                                                tint = if (isCurrent) LuxuryGold else Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = item.name,
                                                color = if (isCurrent) LuxuryGold else Color.White,
                                                fontSize = 13.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ResolutionBadge(
                                                resolution = item.quality.ifBlank { item.resolution },
                                                isLive = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = LuxuryGoldText)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 5. Cast / Wireless Display Dialog
    if (showCastDialog) {
        AlertDialog(
            onDismissRequest = { showCastDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Cast, contentDescription = null, tint = LuxuryGold)
                    Text(
                        text = if (isArabic) "البث إلى التلفاز الذكي" else "Cast to Smart TV",
                        color = Color.White,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) {
                            "بث \"${episode?.title ?: mediaItem.name}\" إلى تلفاز ذكي أو Chromecast على نفس شبكة Wi-Fi."
                        } else {
                            "Stream \"${episode?.title ?: mediaItem.name}\" to a Smart TV, Chromecast, or Wireless Display on the same Wi-Fi network."
                        },
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OledSurface)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(12.dp))
                            .clickable {
                                showCastDialog = false
                                try {
                                    val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(castIntent)
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "إعدادات البث اللاسلكي غير متاحة" else "Wireless Display settings unavailable on this device",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.ConnectedTv, contentDescription = null, tint = LuxuryGold)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "فتح شاشة البث اللاسلكي" else "Open Wireless Cast Display",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isArabic) "الاتصال بـ Chromecast / Miracast" else "Connect to Chromecast / Miracast TV",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val activeStreamUrl = episode?.streamUrl?.ifBlank { mediaItem.streamUrl } ?: mediaItem.streamUrl
                    if (activeStreamUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OledSurface)
                                .border(0.8.dp, OledHairline, RoundedCornerShape(12.dp))
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("KRAS TV Stream URL", activeStreamUrl))
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "تم نسخ رابط البث" else "Stream URL copied for external DLNA/Cast player",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    showCastDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = LuxuryGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) "نسخ رابط البث المباشر" else "Copy Direct Stream URL",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isArabic) "للاستخدام مع مشغلات خارجية أو DLNA" else "Use with external DLNA or network receivers",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCastDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = LuxuryGoldText)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(22.dp)
        )
    }
}

/**
 * Circular dark translucent top-bar icon button with Luxury Gold active highlight.
 */
@Composable
private fun PlayerGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    isHighlighted: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .drawWithCache {
                val r = this.size.minDimension / 2f
                val fillBrush = Brush.verticalGradient(
                    colors = if (isHighlighted) {
                        listOf(LuxuryGold.copy(alpha = 0.28f), Color(0xCC0C0C0C))
                    } else {
                        listOf(Color(0xB3161616), Color(0xCC0A0A0A))
                    }
                )
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        if (isHighlighted) LuxuryGold else Color.White.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.10f),
                        if (isHighlighted) LuxuryGoldDeep else Color.White.copy(alpha = 0.18f)
                    ),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height)
                )
                onDrawBehind {
                    drawCircle(brush = fillBrush, radius = r)
                    drawCircle(
                        brush = rimBrush,
                        radius = r - 0.5.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            .liquidPressClickable(pressedScale = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isHighlighted) LuxuryGold else Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Center 10-second rewind / forward / prev / next episode button with dark cinema glass & subtle gold rim.
 */
@Composable
private fun CenterSeekButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "seek_btn_scale"
    )

    Box(
        modifier = modifier
            .size(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.40f
            }
            .clip(CircleShape)
            .drawWithCache {
                val r = size.minDimension / 2f
                val bgBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xCC181818),
                        Color(0xE6080808)
                    )
                )
                val borderBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.10f),
                        LuxuryGold.copy(alpha = 0.42f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawBehind {
                    drawCircle(brush = bgBrush, radius = r)
                    drawCircle(
                        brush = borderBrush,
                        radius = r - 0.6.dp.toPx(),
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * Large circular center Play/Pause control in Luminous Luxury Gold with crisp pure black icon.
 */
@Composable
private fun CenterPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnded: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "play_pause_scale"
    )

    Box(
        modifier = modifier
            .size(78.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawWithCache {
                val r = size.minDimension / 2f
                val innerRadius = r * 0.86f
                val outerHalo = Brush.radialGradient(
                    colors = listOf(
                        LuxuryGold.copy(alpha = 0.36f),
                        LuxuryGold.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = r
                )
                val goldCore = Brush.linearGradient(
                    colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawBehind {
                    drawCircle(brush = outerHalo, radius = r)
                    drawCircle(brush = goldCore, radius = innerRadius)
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = when {
                isEnded -> Icons.Default.Replay
                isPlaying -> Icons.Default.Pause
                else -> Icons.Default.PlayArrow
            },
            contentDescription = when {
                isEnded -> "Replay"
                isPlaying -> "Pause"
                else -> "Play"
            },
            tint = KrasOnGold,
            modifier = Modifier.size(38.dp)
        )
    }
}

/**
 * Equal-sized rounded pill button for the Bottom Settings Bar (Pure Black & Luxury Gold).
 */
@Composable
private fun BottomSettingPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val fillBrush = Brush.verticalGradient(
                    colors = if (isActive) {
                        listOf(LuxuryGold.copy(alpha = 0.25f), Color(0xD90E0E0E))
                    } else {
                        listOf(Color(0xCC161616), Color(0xE00A0A0A))
                    }
                )
                val borderBrush = Brush.linearGradient(
                    colors = if (isActive) {
                        listOf(LuxuryGoldLight, LuxuryGold)
                    } else {
                        listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f))
                    },
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawBehind {
                    drawRoundRect(brush = fillBrush, cornerRadius = corner)
                    drawRoundRect(
                        brush = borderBrush,
                        cornerRadius = corner,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            .liquidPressClickable(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) LuxuryGold else Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (isActive) LuxuryGold else Color.White,
                fontSize = 11.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatTime(millis: Long): String {
    val totalSec = (millis / 1000).coerceAtLeast(0L)
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hrs = totalSec / 3600
    return if (hrs > 0) {
        String.format("%d:%02d:%02d", hrs, min, sec)
    } else {
        String.format("%02d:%02d", min, sec)
    }
}
