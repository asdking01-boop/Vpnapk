package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.res.Configuration
import android.os.Build
import com.example.data.local.KrasRepository
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.StartupAnimationMode
import com.example.data.model.TmdbAuthStatus
import com.example.player.PlayerImmersiveHelper
import com.example.ui.components.AppUpdateDialogs
import com.example.ui.components.BottomNavBar
import com.example.ui.components.LocalPreferArabicMetadata
import com.example.ui.components.NavScreen
import com.example.ui.components.TmdbActorBioDialog
import com.example.ui.components.liquidGlassPanel
import com.example.ui.premium.LocalPremiumExperienceState
import com.example.ui.premium.MovieReelsScreen
import com.example.ui.premium.PremiumLiquidGlassNavBar
import com.example.ui.premium.rememberPremiumExperienceState
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.KrasViewModel

class MainActivity : ComponentActivity() {

    companion object {
        private var hasColdStarted = false
    }

    private val viewModel: KrasViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep the system window pure AMOLED black so there is zero white flash or duplicate splash
        window.setBackgroundDrawableResource(android.R.color.black)

        // Restore any interrupted Do Not Disturb state from a previous session on IO dispatcher
        lifecycleScope.launch(Dispatchers.IO) {
            PlayerImmersiveHelper.restoreDnd(this@MainActivity, KrasRepository(this@MainActivity))
        }

        val isColdStart = (savedInstanceState == null && !hasColdStarted)
        hasColdStarted = true
        val initialStartupMode = if (isColdStart) {
            viewModel.getInitialStartupSettings().startupAnimationMode
        } else {
            StartupAnimationMode.DISABLED
        }

        intent?.data?.let { deepLinkUri ->
            viewModel.handleTmdbAuthCallback(deepLinkUri)
        }

        setContent {
            val userSettings by viewModel.userSettings.collectAsState()
            val premiumExperience = rememberPremiumExperienceState(userSettings)
            val isArabic = remember(userSettings.language) {
                userSettings.language.equals("Arabic", ignoreCase = true) ||
                    userSettings.language == "العربية"
            }

            // Smooth 60Hz / 120Hz display refresh rate optimization (respects Battery Saving Mode)
            LaunchedEffect(premiumExperience.batterySavingActive) {
                configurePreferredRefreshRate(preferHighRefreshRate = !premiumExperience.batterySavingActive)
            }

            val accentColor = remember(userSettings.accentColorIndex) {
                when (userSettings.accentColorIndex) {
                    1 -> AccentCyan
                    2 -> KrasRed
                    3 -> AccentEmerald
                    4 -> AccentPurple
                    else -> LuxuryGold
                }
            }

            val preferArabicMetadata = remember(userSettings.tmdbMetadataLanguage, userSettings.language) {
                userSettings.resolvePreferArabicMetadata()
            }

            CompositionLocalProvider(
                LocalPremiumExperienceState provides premiumExperience,
                LocalPreferArabicMetadata provides preferArabicMetadata,
                LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
            KrasTvTheme(
                accentColor = accentColor,
                isPremiumStyle = premiumExperience.isPremiumStyle,
                premiumTheme = userSettings.premiumTheme
            ) {
                val context = LocalContext.current
                val crashPrefs = remember {
                    context.getSharedPreferences(KrasApplication.PREFS_CRASH, Context.MODE_PRIVATE)
                }
                var crashReportText by remember {
                    mutableStateOf(crashPrefs.getString(KrasApplication.KEY_CRASH_REPORT, null))
                }

                var isSplashActive by remember {
                    mutableStateOf(isColdStart && initialStartupMode != StartupAnimationMode.DISABLED)
                }
                var currentScreen by remember { mutableStateOf(NavScreen.HOME) }
                var isSearchOpen by remember { mutableStateOf(false) }
                var isLoginOpen by remember { mutableStateOf(false) }

                val selectedMovieForDetails by viewModel.selectedMovieForDetails.collectAsState()
                val selectedSeriesForDetails by viewModel.selectedSeriesForDetails.collectAsState()
                val isMovieDetailsLoading by viewModel.isMovieDetailsLoading.collectAsState()

                val activeAccount by viewModel.activeAccount.collectAsState()
                val accounts by viewModel.accounts.collectAsState()
                val movies by viewModel.movies.collectAsState()
                val movieCategories by viewModel.movieCategories.collectAsState()
                val latestMoviesForCategory by viewModel.latestMoviesForCategory.collectAsState()
                val latestMoviesByCategoryMap by viewModel.latestMoviesByCategoryMap.collectAsState()
                val availableMovieYears by viewModel.availableMovieYears.collectAsState()
                val series by viewModel.series.collectAsState()
                val seriesCategories by viewModel.seriesCategories.collectAsState()
                val latestSeriesForCategory by viewModel.latestSeriesForCategory.collectAsState()
                val latestSeriesByCategoryMap by viewModel.latestSeriesByCategoryMap.collectAsState()
                val availableSeriesYears by viewModel.availableSeriesYears.collectAsState()
                val currentSeriesDetails by viewModel.currentSeriesDetails.collectAsState()
                val isSeriesDetailsLoading by viewModel.isSeriesDetailsLoading.collectAsState()
                val liveStreams by viewModel.liveStreams.collectAsState()
                val liveCategories by viewModel.liveCategories.collectAsState()
                val activeLiveChannel by viewModel.activeLiveChannel.collectAsState()
                val isLiveFullscreen by viewModel.isLiveFullscreen.collectAsState()
                val liveFullscreenOrientation by viewModel.liveFullscreenOrientation.collectAsState()
                val isLiveMiniPlayerActive by viewModel.isLiveMiniPlayerActive.collectAsState()
                val recentLiveChannels by viewModel.recentLiveChannels.collectAsState()
                val lastWatchedLiveChannel by viewModel.lastWatchedLiveChannel.collectAsState()
                val favorites by viewModel.favorites.collectAsState()
                val searchResults by viewModel.searchResults.collectAsState()
                val watchHistory by viewModel.watchHistory.collectAsState()
                val isRefreshing by viewModel.isRefreshing.collectAsState()
                val isLoading by viewModel.isLoading.collectAsState()

                val configuration = LocalConfiguration.current
                val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val isInPip = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    isInPictureInPictureMode
                } else {
                    false
                }

                val nowPlayingItem by viewModel.nowPlayingItem.collectAsState()
                val nowPlayingEpisode by viewModel.nowPlayingEpisode.collectAsState()
                var lastActivePlayingItem by remember { mutableStateOf<MediaItem?>(null) }
                var lastActivePlayingEpisode by remember { mutableStateOf< com.example.data.model.Episode?>(null) }
                if (nowPlayingItem != null) {
                    lastActivePlayingItem = nowPlayingItem
                    lastActivePlayingEpisode = nowPlayingEpisode
                }
                val syncProgress by viewModel.syncProgress.collectAsState()
                val errorMessage by viewModel.errorMessage.collectAsState()
                val totalMoviesCount by viewModel.totalMoviesCount.collectAsState()
                val totalSeriesCount by viewModel.totalSeriesCount.collectAsState()
                val totalLiveCount by viewModel.totalLiveCount.collectAsState()
                val updateState by viewModel.updateState.collectAsState()
                val tmdbAccountState by viewModel.tmdbAccountState.collectAsState()
                val smartSyncState by viewModel.smartSyncState.collectAsState()
                val tmdbDiagnosticsReport by viewModel.tmdbDiagnosticsReport.collectAsState()
                val selectedMovieRichMetadata by viewModel.selectedMovieRichMetadata.collectAsState()
                val selectedSeriesRichMetadata by viewModel.selectedSeriesRichMetadata.collectAsState()
                val selectedActorBiography by viewModel.selectedActorBiography.collectAsState()
                val isActorBioLoading by viewModel.isActorBioLoading.collectAsState()
                val manualMatchCandidates by viewModel.manualMatchCandidates.collectAsState()
                val isManualMatchSearching by viewModel.isManualMatchSearching.collectAsState()
                val navigateToSettingsFromAuth by viewModel.navigateToSettingsFromAuth.collectAsState()

                LaunchedEffect(navigateToSettingsFromAuth) {
                    if (navigateToSettingsFromAuth) {
                        isSearchOpen = false
                        isLoginOpen = false
                        viewModel.dismissMediaDetails()
                        currentScreen = NavScreen.SETTINGS
                        viewModel.consumeNavigateToSettingsFromAuth()
                    }
                }

                // If Movie Reels is disabled or user restores Classic Original, leave REELS tab cleanly
                LaunchedEffect(premiumExperience.movieReelsActive) {
                    if (currentScreen == NavScreen.REELS && !premiumExperience.movieReelsActive) {
                        currentScreen = NavScreen.HOME
                    }
                }

                // Play startup audio on cold start launch only, matching selected Startup Animation mode
                LaunchedEffect(Unit) {
                    if (isSplashActive) {
                        when (initialStartupMode) {
                            StartupAnimationMode.CLASSIC_ORIGINAL -> viewModel.playIntroSoundIfEnabled()
                            StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH -> viewModel.playZoomThroughBassIfEnabled()
                            StartupAnimationMode.DISABLED -> Unit
                        }
                    }
                }

                // Lifecycle-aware Live TV Background Audio & One UI Media Notification Management
                val lifecycleOwner = LocalLifecycleOwner.current
                val currentBgPlayback by rememberUpdatedState(userSettings.backgroundPlayback)
                val currentActiveLive by rememberUpdatedState(activeLiveChannel)
                val currentNowPlaying by rememberUpdatedState(nowPlayingItem)
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                if (currentActiveLive != null && currentNowPlaying == null) {
                                    viewModel.playerWrapper.setBackgroundAudioOnlyMode(false)
                                    if (!currentBgPlayback) {
                                        viewModel.playerWrapper.resumeForLifecycle()
                                    }
                                }
                            }
                            Lifecycle.Event.ON_STOP -> {
                                val inPip = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                                    isInPictureInPictureMode
                                } else {
                                    false
                                }
                                if (!inPip && currentActiveLive != null && currentNowPlaying == null) {
                                    if (currentBgPlayback) {
                                        viewModel.playerWrapper.setBackgroundAudioOnlyMode(true)
                                    } else {
                                        viewModel.playerWrapper.pauseForLifecycle()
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

                // Android Back Handling
                BackHandler {
                    when {
                        nowPlayingItem != null -> viewModel.stopPlayback()
                        currentScreen == NavScreen.LIVE_TV && isLiveFullscreen -> viewModel.setLiveFullscreen(false)
                        selectedMovieForDetails != null -> viewModel.dismissMovieDetails()
                        selectedSeriesForDetails != null -> viewModel.dismissSeriesDetails()
                        isSearchOpen -> isSearchOpen = false
                        isLoginOpen -> isLoginOpen = false
                        currentScreen != NavScreen.HOME -> {
                            if (currentScreen == NavScreen.LIVE_TV && activeLiveChannel != null) {
                                viewModel.setLiveMiniPlayer(true)
                            }
                            currentScreen = NavScreen.HOME
                        }
                        else -> finish()
                    }
                }

                // Global Crash Report Dialog (Shown if app closed unexpectedly in a previous session)
                if (crashReportText != null) {
                    AlertDialog(
                        onDismissRequest = {
                            crashPrefs.edit().remove(KrasApplication.KEY_CRASH_REPORT).apply()
                            crashReportText = null
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Crash Detected",
                                    tint = KrasRedBright,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Crash Report Detected",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        },
                        text = {
                            Column {
                                Text(
                                    text = "Kras TV recovered from an unexpected error in the previous session. Diagnostic report:",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0F0F0F))
                                        .border(1.dp, GlassBorder, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = crashReportText!!,
                                            color = Color(0xFFFFB4AB),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }
                        },
                                confirmButton = {
                            Button(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Kras TV Crash Report", crashReportText))
                                    Toast.makeText(context, "Crash log copied to clipboard", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LuxuryGold,
                                    contentColor = KrasOnGold
                                )
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = KrasOnGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", color = KrasOnGold, fontWeight = FontWeight.ExtraBold)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    crashPrefs.edit().remove(KrasApplication.KEY_CRASH_REPORT).apply()
                                    crashReportText = null
                                }
                            ) {
                                Text("Dismiss", color = TextSecondary)
                            }
                        },
                        containerColor = OledSurfaceElevated
                    )
                }

                // In-App GitHub Release Update & Download Dialogs
                if (!isSplashActive) {
                    AppUpdateDialogs(
                        updateState = updateState,
                        onStartUpdate = { viewModel.startUpdateDownload() },
                        onDismissDialog = { viewModel.dismissUpdateDialog() },
                        onCancelDownload = { viewModel.cancelUpdateDownload() },
                        onRetryDownload = { viewModel.startUpdateDownload() },
                        onOpenInstallPermissionSettings = {
                            viewModel.openInstallPermissionSettings(context)
                        },
                        onDismissInstallPermissionDialog = {
                            viewModel.dismissInstallPermissionDialog()
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OledBlack)
                ) {
                    if (isLoginOpen && !isSplashActive) {
                        // Login / Account Manager Screen
                        LoginScreen(
                            onLoginSuccess = { isLoginOpen = false },
                            savedAccounts = accounts,
                            onSelectAccount = { acc ->
                                viewModel.switchAccount(acc.id)
                                isLoginOpen = false
                            },
                            onDemoLogin = {
                                viewModel.loginDemoMode()
                                isLoginOpen = false
                            },
                            onPerformLogin = { serverUrl, user, pass, callback ->
                                viewModel.login(serverUrl, user, pass, callback)
                            },
                            isArabic = isArabic
                        )
                    } else if (isSearchOpen && !isSplashActive) {
                    // Full Screen Global Search (Room-backed & LiveChannelOrder-sorted)
                    val activeSearchQuery by viewModel.activeSearchQuery.collectAsState()
                    val allMedia = remember(searchResults, activeSearchQuery, movies, series, liveStreams) {
                        if (activeSearchQuery.isNotBlank()) {
                            searchResults
                        } else if (searchResults.isNotEmpty()) {
                            searchResults
                        } else {
                            movies + series + liveStreams
                        }
                    }
                    SearchScreen(
                        allMedia = allMedia,
                        isFavorite = { id -> viewModel.isFavorite(id) },
                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                        onMediaClick = { item ->
                            when (item.type) {
                                MediaType.SERIES, MediaType.MOVIE -> {
                                    viewModel.showMediaDetails(item)
                                }
                                MediaType.LIVE -> {
                                    isSearchOpen = false
                                    currentScreen = NavScreen.LIVE_TV
                                    viewModel.selectLiveChannel(item)
                                }
                            }
                        },
                        onClose = { isSearchOpen = false },
                        liveChannelOrder = userSettings.liveChannelOrder,
                        onSearchQueryChanged = { q -> viewModel.performSearch(q) },
                        isArabic = isArabic
                    )
                } else {
                    // Main App Shell — Unified Pure Black (#000000) & Mandatory 5-Item Luxury Gold Bottom Navigation
                    val shellBackground = OledBlack
                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(shellBackground),
                        containerColor = shellBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            val hideBottomBar = nowPlayingItem != null ||
                                isInPip ||
                                (currentScreen == NavScreen.LIVE_TV && (isLiveFullscreen || isLandscape))
                            if (!hideBottomBar) {
                                val handleScreenSelect: (NavScreen) -> Unit = { screen ->
                                    if (currentScreen == NavScreen.LIVE_TV && screen != NavScreen.LIVE_TV && activeLiveChannel != null) {
                                        viewModel.setLiveMiniPlayer(true)
                                    } else if (screen == NavScreen.LIVE_TV) {
                                        viewModel.setLiveMiniPlayer(false)
                                    }
                                    currentScreen = screen
                                }
                                BottomNavBar(
                                    currentScreen = currentScreen,
                                    onScreenSelected = handleScreenSelect,
                                    isArabic = isArabic
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding())
                        ) {
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = {
                                    if (!premiumExperience.animationsEnabled) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                        (fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                            slideInHorizontally(
                                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                                initialOffsetX = { fullWidth -> (fullWidth * 0.06f * direction).toInt() }
                                            ) +
                                            scaleIn(
                                                initialScale = 0.98f,
                                                animationSpec = tween(240, easing = FastOutSlowInEasing)
                                            )).togetherWith(
                                            fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                                slideOutHorizontally(
                                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                    targetOffsetX = { fullWidth -> (-fullWidth * 0.04f * direction).toInt() }
                                                )
                                        )
                                    }
                                },
                                label = "nav_screen_transition"
                            ) { targetScreen ->
                                when (targetScreen) {
                                    NavScreen.HOME -> HomeScreen(
                                        movies = movies,
                                        series = series,
                                        liveStreams = liveStreams,
                                        watchHistory = watchHistory,
                                        isFavorite = { id -> viewModel.isFavorite(id) },
                                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                                        onMediaClick = { item ->
                                            when (item.type) {
                                                MediaType.SERIES, MediaType.MOVIE -> {
                                                    viewModel.showMediaDetails(item)
                                                }
                                                MediaType.LIVE -> {
                                                    currentScreen = NavScreen.LIVE_TV
                                                    viewModel.selectLiveChannel(item)
                                                }
                                            }
                                        },
                                        onSearchClick = { isSearchOpen = true },
                                        onAccountClick = { isLoginOpen = true },
                                        onRefreshClick = { viewModel.refreshContent() },
                                        isRefreshing = isRefreshing,
                                        isLoading = isLoading,
                                        cardStyle = userSettings.cardStyle,
                                        favorites = favorites,
                                        onEnsureLocalizedMetadata = { item -> viewModel.ensureLocalizedMetadataOnDemand(item) },
                                        isArabic = isArabic
                                    )

                                    NavScreen.MOVIES -> MoviesScreen(
                                        movies = movies,
                                        categories = movieCategories,
                                        watchHistory = watchHistory,
                                        isFavorite = { id -> viewModel.isFavorite(id) },
                                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                                        onMovieClick = { movie -> viewModel.showMediaDetails(movie) },
                                        cardStyle = userSettings.cardStyle,
                                        totalCount = totalMoviesCount,
                                        latestMoviesForCategory = latestMoviesForCategory,
                                        latestMoviesByCategoryMap = latestMoviesByCategoryMap,
                                        availableYears = availableMovieYears,
                                        onLoadMore = { viewModel.loadMoreMovies() },
                                        onFilterChanged = { cat, q, rating, yr, qFilter, sortQ, sortOrder ->
                                            viewModel.filterMovies(cat, q, rating, yr, qFilter, sortQ, sortOrder)
                                        },
                                        isArabic = isArabic
                                    )

                                    NavScreen.SERIES -> SeriesScreen(
                                        seriesList = series,
                                        categories = seriesCategories,
                                        isFavorite = { id -> viewModel.isFavorite(id) },
                                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                                        onSeriesClick = { s ->
                                            viewModel.showMediaDetails(s)
                                        },
                                        cardStyle = userSettings.cardStyle,
                                        totalCount = totalSeriesCount,
                                        latestSeriesForCategory = latestSeriesForCategory,
                                        latestSeriesByCategoryMap = latestSeriesByCategoryMap,
                                        availableYears = availableSeriesYears,
                                        watchHistory = watchHistory,
                                        onLoadMore = { viewModel.loadMoreSeries() },
                                        onFilterChanged = { cat, q, rating, yr, qFilter, sortQ, sortOrder ->
                                            viewModel.filterSeries(cat, q, rating, yr, qFilter, sortQ, sortOrder)
                                        },
                                        isArabic = isArabic
                                    )

                                    NavScreen.REELS -> MovieReelsScreen(
                                        movies = movies,
                                        series = series,
                                        userSettings = userSettings,
                                        isFavorite = { id -> viewModel.isFavorite(id) },
                                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                                        onWatchNow = { item ->
                                            when (item.type) {
                                                MediaType.MOVIE -> viewModel.startPlayback(item)
                                                MediaType.SERIES -> viewModel.showMediaDetails(item)
                                                MediaType.LIVE -> {
                                                    currentScreen = NavScreen.LIVE_TV
                                                    viewModel.selectLiveChannel(item)
                                                }
                                            }
                                        },
                                        onOpenDetails = { item -> viewModel.showMediaDetails(item) },
                                        onResolveTrailerKey = { item -> viewModel.resolveOfficialTrailerKey(item) },
                                        onUpdateSettings = { updated -> viewModel.updateSettings(updated) },
                                        isArabic = isArabic,
                                        onEnsureLocalizedMetadata = { item -> viewModel.ensureLocalizedMetadataOnDemand(item) }
                                    )

                                    NavScreen.LIVE_TV -> LiveTvScreen(
                                        channels = liveStreams,
                                        categories = liveCategories,
                                        isFavorite = { id -> viewModel.isFavorite(id) },
                                        onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                                        onChannelClick = { channel -> viewModel.selectLiveChannel(channel) },
                                        totalCount = totalLiveCount,
                                        liveChannelOrder = userSettings.liveChannelOrder,
                                        activeChannel = activeLiveChannel,
                                        playerWrapper = viewModel.playerWrapper,
                                        isFullscreen = isLiveFullscreen,
                                        onToggleFullscreen = { fullscreen -> viewModel.setLiveFullscreen(fullscreen) },
                                        fullscreenOrientation = liveFullscreenOrientation,
                                        onSelectFullscreenOrientation = { orientation ->
                                            viewModel.setLiveFullscreenOrientation(orientation)
                                        },
                                        onRetryPlayback = { viewModel.retryLiveChannel() },
                                        onStopPlayback = { viewModel.stopLiveChannelPlayback() },
                                        defaultAspectRatio = userSettings.defaultAspectRatio,
                                        recentChannels = recentLiveChannels,
                                        lastWatchedChannel = lastWatchedLiveChannel,
                                        swipeGesturesEnabled = userSettings.liveSwipeGesturesEnabled,
                                        onToggleSwipeGestures = { enabled ->
                                            viewModel.updateSettings(userSettings.copy(liveSwipeGesturesEnabled = enabled))
                                        },
                                        backgroundPlaybackEnabled = userSettings.backgroundPlayback,
                                        onToggleBackgroundPlayback = { enabled ->
                                            viewModel.updateSettings(userSettings.copy(backgroundPlayback = enabled))
                                        },
                                        onMinimizeToMiniPlayer = {
                                            viewModel.setLiveMiniPlayer(true)
                                            currentScreen = NavScreen.HOME
                                        },
                                        onEnterPip = {
                                            PlayerImmersiveHelper.enterPictureInPicture(this@MainActivity)
                                        },
                                        onLoadMore = { viewModel.loadMoreLive() },
                                        onFilterChanged = { cat, q, qFilter, sortQ ->
                                            viewModel.filterLive(cat, q, qFilter, sortQ)
                                        },
                                        isArabic = isArabic
                                    )

                                    NavScreen.SETTINGS -> SettingsScreen(
                                        userSettings = userSettings,
                                        onUpdateSettings = { newSettings -> viewModel.updateSettings(newSettings) },
                                        activeAccount = activeAccount,
                                        accounts = accounts,
                                        onSwitchAccount = { accId -> viewModel.switchAccount(accId) },
                                        onAddAccountClick = { isLoginOpen = true },
                                        onRemoveAccount = { accId -> viewModel.removeAccount(accId) },
                                        onClearCache = { viewModel.clearCache() },
                                        updateState = updateState,
                                        onCheckForUpdatesClick = { viewModel.checkForUpdates(isManual = true) },
                                        onRefreshSubscriptionClick = { viewModel.refreshSubscriptionInfo(isManual = true) },
                                        tmdbAccountState = tmdbAccountState,
                                        onLoginTmdbAccountClick = { apiKey, username, password ->
                                            viewModel.loginToTmdbAccount(apiKey, username, password)
                                        },
                                        onSyncTmdbNowClick = {
                                            viewModel.syncTmdbAccountNow(isAuto = false)
                                        },
                                        onToggleTmdbAutoSync = { enabled ->
                                            viewModel.setTmdbAutoSyncEnabled(enabled)
                                        },
                                        onDisconnectTmdbAccountClick = {
                                            viewModel.disconnectTmdbAccount()
                                        },
                                        smartSyncState = smartSyncState,
                                        onSyncNowClick = { viewModel.syncNowManual() },
                                        onFullRefreshClick = { viewModel.fullRefreshManual() },
                                        onSyncSingleTypeClick = { type -> viewModel.syncSingleContentTypeManual(type) },
                                        tmdbDiagnosticsReport = tmdbDiagnosticsReport,
                                        onTestTmdbConnectionClick = { viewModel.runTmdbConnectionDiagnostics() },
                                        onRefreshTmdbMetadataClick = { viewModel.refreshTmdbMetadataManual() },
                                        favorites = favorites,
                                        watchHistory = watchHistory,
                                        onOpenMediaItem = { mediaItem ->
                                            when (mediaItem.type) {
                                                MediaType.MOVIE, MediaType.SERIES -> viewModel.showMediaDetails(mediaItem)
                                                MediaType.LIVE -> {
                                                    currentScreen = NavScreen.LIVE_TV
                                                    viewModel.selectLiveChannel(mediaItem)
                                                }
                                            }
                                        }
                                    )
                                }
                            }

                            // Floating In-App Live TV Mini Player (shown when browsing other tabs while a live channel is playing)
                            val showMiniPlayer = !isInPip &&
                                    nowPlayingItem == null &&
                                    activeLiveChannel != null &&
                                    (currentScreen != NavScreen.LIVE_TV || isLiveMiniPlayerActive)
                            if (showMiniPlayer && activeLiveChannel != null) {
                                LiveMiniPlayerOverlay(
                                    channel = activeLiveChannel!!,
                                    playerWrapper = viewModel.playerWrapper,
                                    onExpandClick = {
                                        viewModel.setLiveMiniPlayer(false)
                                        currentScreen = NavScreen.LIVE_TV
                                    },
                                    onNextChannelClick = {
                                        viewModel.switchLiveChannelByOffset(1)
                                    },
                                    onCloseClick = {
                                        viewModel.stopLiveChannelPlayback()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(bottom = 86.dp)
                                )
                            }

                            // Non-blocking sync progress indicator
                            if (syncProgress != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 92.dp)
                                        .liquidGlassPanel(cornerRadius = 22.dp, accentGlow = LuxuryGold)
                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            color = LuxuryGold,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = syncProgress!!,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // Friendly Error banner with Retry
                            if (errorMessage != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .statusBarsPadding()
                                        .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xF01C1606))
                                        .border(1.dp, LuxuryGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Error",
                                                tint = LuxuryGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = errorMessage!!,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                maxLines = 2
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        TextButton(
                                            onClick = {
                                                viewModel.clearErrorMessage()
                                                viewModel.refreshContent()
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = LuxuryGold)
                                        ) {
                                            Text(
                                                if (isArabic) "إعادة المحاولة" else "Retry",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }

                    // Movie Details Screen Overlay (works across Home, Search, Movies, Favorites & Recommendations)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isSplashActive && selectedMovieForDetails != null && nowPlayingItem == null,
                        enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val activeMovie = selectedMovieForDetails
                        if (activeMovie != null) {
                            MovieDetailsScreen(
                                movie = activeMovie,
                                allMovies = movies,
                                isFavorite = viewModel.isFavorite(activeMovie.id),
                                onToggleFavorite = { viewModel.toggleFavorite(activeMovie) },
                                onPlayMovie = { movieToPlay ->
                                    viewModel.dismissMovieDetails()
                                    viewModel.startPlayback(movieToPlay)
                                },
                                onPlayFromBeginning = { movieToPlay ->
                                    viewModel.dismissMovieDetails()
                                    viewModel.startPlayback(movieToPlay, startFromBeginning = true)
                                },
                                onDownloadMovie = { movieToDownload ->
                                    viewModel.downloadItem(movieToDownload)
                                },
                                onMovieClick = { nextMovie ->
                                    viewModel.showMediaDetails(nextMovie)
                                },
                                onBack = { viewModel.dismissMovieDetails() },
                                watchHistory = watchHistory,
                                isLoadingDetails = isMovieDetailsLoading,
                                isArabic = isArabic,
                                preferArabicMetadata = preferArabicMetadata,
                                richMetadata = selectedMovieRichMetadata,
                                onActorClick = { member -> viewModel.loadActorBiography(member) },
                                manualMatchCandidates = manualMatchCandidates,
                                isManualMatchSearching = isManualMatchSearching,
                                onSearchManualMatch = { q, y ->
                                    viewModel.searchManualTmdbMatches(q, y, isSeries = false)
                                },
                                onApplyManualMatch = { candidate ->
                                    viewModel.applyManualTmdbMatch(activeMovie, candidate)
                                },
                                onClearManualMatch = { viewModel.clearManualMatchState() }
                            )
                        }
                    }

                    // Series Details Screen Overlay (works across Home, Search, Series, Favorites & Recommendations)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isSplashActive && selectedSeriesForDetails != null && nowPlayingItem == null,
                        enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val activeSeries = selectedSeriesForDetails
                        if (activeSeries != null) {
                            SeriesDetailsScreen(
                                seriesItem = activeSeries,
                                seriesDetails = currentSeriesDetails,
                                allSeries = series,
                                isLoading = isSeriesDetailsLoading,
                                onDismiss = { viewModel.dismissSeriesDetails() },
                                onPlayEpisode = { seriesItem, episode ->
                                    viewModel.dismissSeriesDetails()
                                    viewModel.startPlayback(seriesItem, episode)
                                },
                                onPlayEpisodeFromBeginning = { seriesItem, episode ->
                                    viewModel.dismissSeriesDetails()
                                    viewModel.startPlayback(seriesItem, episode, startFromBeginning = true)
                                },
                                onDownloadEpisode = { seriesItem, episode ->
                                    viewModel.downloadItem(
                                        seriesItem.copy(
                                            id = episode.id,
                                            name = "${seriesItem.name} - ${episode.title}",
                                            streamUrl = episode.streamUrl
                                        )
                                    )
                                },
                                isFavorite = viewModel.isFavorite(activeSeries.id),
                                onToggleFavorite = { viewModel.toggleFavorite(activeSeries) },
                                watchHistory = watchHistory,
                                onSeriesClick = { nextSeries ->
                                    viewModel.showMediaDetails(nextSeries)
                                },
                                isArabic = isArabic,
                                preferArabicMetadata = preferArabicMetadata,
                                richMetadata = selectedSeriesRichMetadata,
                                onActorClick = { member -> viewModel.loadActorBiography(member) },
                                manualMatchCandidates = manualMatchCandidates,
                                isManualMatchSearching = isManualMatchSearching,
                                onSearchManualMatch = { q, y ->
                                    viewModel.searchManualTmdbMatches(q, y, isSeries = true)
                                },
                                onApplyManualMatch = { candidate ->
                                    viewModel.applyManualTmdbMatch(activeSeries, candidate)
                                },
                                onClearManualMatch = { viewModel.clearManualMatchState() }
                            )
                        }
                    }

                    // Localized TMDb Actor Biography Modal (Arabic ar-SA with English fallback, original actor name preserved)
                    selectedActorBiography?.let { actorBio ->
                        TmdbActorBioDialog(
                            biography = actorBio,
                            isLoading = isActorBioLoading,
                            isUiArabic = isArabic,
                            onDismiss = { viewModel.dismissActorBiography() }
                        )
                    }

                    // Unified Seamless Fullscreen Video Player Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isSplashActive && nowPlayingItem != null,
                        enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val activeMedia = nowPlayingItem ?: lastActivePlayingItem
                        val activeEpisode = if (nowPlayingItem != null) nowPlayingEpisode else lastActivePlayingEpisode
                        if (activeMedia != null) {
                            PlayerScreen(
                                mediaItem = activeMedia,
                                episode = activeEpisode,
                                playerWrapper = viewModel.playerWrapper,
                                userSettings = userSettings,
                                onClose = { viewModel.stopPlayback() },
                                liveChannels = liveStreams,
                                onSwitchChannel = { channel ->
                                    viewModel.startPlayback(channel)
                                },
                                onDownloadClick = {
                                    if (activeEpisode != null) {
                                        viewModel.downloadItem(
                                            activeMedia.copy(
                                                id = activeEpisode.id,
                                                name = "${activeMedia.name} - ${activeEpisode.title}",
                                                streamUrl = activeEpisode.streamUrl.ifBlank { activeMedia.streamUrl }
                                            )
                                        )
                                    } else if (activeMedia.type != MediaType.LIVE) {
                                        viewModel.downloadItem(activeMedia)
                                    }
                                },
                                seriesDetails = currentSeriesDetails,
                                moviesPlaylist = movies,
                                onPlayEpisode = { ep ->
                                    viewModel.startPlayback(activeMedia, ep)
                                },
                                onRetry = {
                                    viewModel.retryPlayback()
                                },
                                isArabic = isArabic,
                                onEnterPip = {
                                    PlayerImmersiveHelper.enterPictureInPicture(this@MainActivity)
                                }
                            )
                        }
                    }

                    // Cold-Start Startup Animation Overlay (preloads live HomeScreen underneath)
                    if (isSplashActive) {
                        val finishSplash: () -> Unit = {
                            viewModel.stopIntroSound()
                            isSplashActive = false
                            if (activeAccount == null) {
                                isLoginOpen = true
                            }
                        }
                        when (initialStartupMode) {
                            StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH -> {
                                CinematicKZoomThroughSplash(
                                    onSplashFinished = finishSplash
                                )
                            }
                            StartupAnimationMode.CLASSIC_ORIGINAL -> {
                                SplashScreen(
                                    isLoading = isLoading,
                                    onSplashFinished = finishSplash
                                )
                            }
                            StartupAnimationMode.DISABLED -> {
                                isSplashActive = false
                            }
                        }
                    }
                }
            }
            }
        }
    }

    /**
     * Enables smooth high refresh rate (up to 120Hz on flagship displays such as Galaxy S24/S25 Ultra)
     * while honoring Battery Saving Mode by returning to the system default display mode.
     */
    private fun configurePreferredRefreshRate(preferHighRefreshRate: Boolean) {
        try {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay
            } ?: return

            val currentMode = activeDisplay.mode
            val params = window.attributes
            if (!preferHighRefreshRate) {
                if (params.preferredDisplayModeId != 0) {
                    params.preferredDisplayModeId = 0
                    window.attributes = params
                }
                return
            }

            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight &&
                        it.refreshRate <= 120.5f
                }
                .maxByOrNull { it.refreshRate }

            if (bestMode != null && params.preferredDisplayModeId != bestMode.modeId) {
                params.preferredDisplayModeId = bestMode.modeId
                window.attributes = params
            }
        } catch (_: Exception) {
            // Gracefully ignore on devices/emulators that restrict display mode switching
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { deepLinkUri ->
            viewModel.handleTmdbAuthCallback(deepLinkUri)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumeCheckPendingInstall()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (viewModel.nowPlayingItem.value != null || viewModel.isLiveFullscreen.value)) {
            PlayerImmersiveHelper.enterImmersiveMode(this)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (!isInPictureInPictureMode && (viewModel.nowPlayingItem.value != null || viewModel.isLiveFullscreen.value)) {
            PlayerImmersiveHelper.enterImmersiveMode(this)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (viewModel.nowPlayingItem.value != null || viewModel.isLiveFullscreen.value) {
            PlayerImmersiveHelper.enterImmersiveMode(this)
        }
    }
}

