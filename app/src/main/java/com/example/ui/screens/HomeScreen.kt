package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.TmdbMetadataMatcher
import com.example.data.model.CardStyle
import com.example.data.model.FavoriteItem
import com.example.data.model.MediaItem
import com.example.data.model.WatchProgress
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.HeroBannerSkeleton
import com.example.ui.components.LocalPreferArabicMetadata
import com.example.ui.components.MediaRow
import com.example.ui.components.MediaRowSkeleton
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.liquidGlassPanel
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    movies: List<MediaItem>,
    series: List<MediaItem>,
    liveStreams: List<MediaItem>,
    watchHistory: List<WatchProgress>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
    onRefreshClick: () -> Unit,
    isRefreshing: Boolean,
    isLoading: Boolean,
    cardStyle: CardStyle,
    modifier: Modifier = Modifier,
    favorites: List<FavoriteItem> = emptyList(),
    onEnsureLocalizedMetadata: (MediaItem) -> Unit = {},
    isArabic: Boolean = true
) {
    val preferArabicMetadata = LocalPreferArabicMetadata.current
    var showHeroInfoDialog by remember { mutableStateOf<MediaItem?>(null) }

    val listState = rememberLazyListState()

    val heroParallaxOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                500f
            }
        }
    }

    // Featured hero showcase candidates (mix of series + movies, up to 10 slides matching screenshot dots)
    val heroCandidates = remember(movies, series, liveStreams) {
        val mixed = buildList {
            val sList = series.take(5)
            val mList = movies.take(5)
            val maxLen = maxOf(sList.size, mList.size)
            for (i in 0 until maxLen) {
                sList.getOrNull(i)?.let { add(it) }
                mList.getOrNull(i)?.let { add(it) }
            }
        }.distinctBy { it.id }
        mixed.ifEmpty { liveStreams.take(5) }
    }
    var currentHeroIndex by remember { mutableIntStateOf(0) }

    val featuredItem = remember(heroCandidates, currentHeroIndex) {
        if (heroCandidates.isEmpty()) null
        else heroCandidates[
            ((currentHeroIndex % heroCandidates.size) + heroCandidates.size) % heroCandidates.size
        ]
    }

    // Lightweight on-demand localization for the active Hero Banner item
    LaunchedEffect(featuredItem?.id, preferArabicMetadata) {
        featuredItem?.let(onEnsureLocalizedMetadata)
    }

    val continueWatchingItems = remember(watchHistory, movies, series) {
        val playableById = (movies + series).associateBy { it.id }
        watchHistory
            .filter { it.type != com.example.data.model.MediaType.LIVE && it.durationMs > 0L && it.progressFraction < 0.96f }
            .mapNotNull { progress ->
                playableById[progress.mediaId] ?: run {
                    if (progress.streamUrl.isNotBlank() || progress.type == com.example.data.model.MediaType.SERIES) {
                        val parsedStreamId = progress.mediaId.substringAfterLast('_').toIntOrNull() ?: 0
                        MediaItem(
                            id = progress.mediaId,
                            streamId = parsedStreamId,
                            name = progress.title,
                            title = progress.title,
                            type = progress.type,
                            streamIcon = progress.posterUrl,
                            backdrop = progress.posterUrl,
                            streamUrl = progress.streamUrl
                        )
                    } else null
                }
            }
            .distinctBy { it.id }
    }

    val favoriteItems = remember(favorites, movies, series, liveStreams) {
        val loadedById = (movies + series + liveStreams).associateBy { it.id }
        favorites.map { fav ->
            loadedById[fav.mediaId] ?: MediaItem(
                id = fav.mediaId,
                streamId = fav.mediaId.substringAfterLast('_').toIntOrNull() ?: 0,
                name = fav.title,
                title = fav.title,
                type = fav.type,
                streamIcon = fav.posterUrl,
                backdrop = fav.posterUrl,
                categoryName = fav.categoryName,
                rating = fav.rating,
                year = fav.year,
                resolution = fav.quality,
                quality = fav.quality,
                streamUrl = fav.streamUrl,
                groupKey = fav.groupKey,
                seq = fav.seq,
                groupOrder = fav.groupOrder,
                serverOrder = fav.serverOrder,
                tmdbId = fav.tmdbId
            )
        }.distinctBy { it.id }
    }

    val fourKMovies = remember(movies) {
        movies.filter {
            val q = it.quality.ifBlank { it.resolution }
            q.contains("4K", ignoreCase = true) ||
                q.contains("8K", ignoreCase = true) ||
                it.categoryName.contains("4K", ignoreCase = true)
        }.ifEmpty { movies.take(8) }
    }

    val topRatedMovies = remember(movies) {
        movies.sortedByDescending { it.rating }.take(12)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("home_screen")
    ) {
        if (isLoading && movies.isEmpty() && series.isEmpty() && liveStreams.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {
                item {
                    HeroBannerSkeleton(
                        onSearchClick = onSearchClick,
                        onAccountClick = onAccountClick
                    )
                }
                item { MediaRowSkeleton(title = if (isArabic) "متابعة المشاهدة" else "Continue Watching", cardStyle = CardStyle.WIDE) }
                item { MediaRowSkeleton(title = if (isArabic) "أحدث الأفلام" else "Trending Movies", cardStyle = cardStyle) }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 104.dp)
            ) {
                // 1. Clean Top Header + Inset Luxury Gold Hero Card Carousel + Gold Capsule Dots
                item(key = "hero_section") {
                    if (heroCandidates.isNotEmpty()) {
                        HeroBannerCarousel(
                            items = heroCandidates,
                            currentIndex = currentHeroIndex,
                            onCurrentIndexChange = { currentHeroIndex = it },
                            onPlayClick = { item -> onMediaClick(item) },
                            onInfoClick = { item -> showHeroInfoDialog = item },
                            isFavorite = { id -> isFavorite(id) },
                            onToggleFavorite = { item -> onToggleFavorite(item) },
                            onSearchClick = onSearchClick,
                            onAccountClick = onAccountClick,
                            scrollOffset = heroParallaxOffset,
                            isArabic = isArabic,
                            onRefreshClick = onRefreshClick,
                            isRefreshing = isRefreshing
                        )
                    }
                }

                // 2. Continue Watching Row ("متابعة المشاهدة" — Wide cards with gold bottom progress bar)
                if (continueWatchingItems.isNotEmpty()) {
                    item(key = "row_continue_watching") {
                        MediaRow(
                            title = if (isArabic) "متابعة المشاهدة" else "Continue Watching",
                            items = continueWatchingItems,
                            onItemClick = onMediaClick,
                            cardStyle = CardStyle.WIDE,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }

                // 3. Favorites / My List Row
                if (favoriteItems.isNotEmpty()) {
                    item(key = "row_favorites") {
                        MediaRow(
                            title = if (isArabic) "قائمتي والمفضلة" else "My List & Favorites",
                            items = favoriteItems,
                            onItemClick = onMediaClick,
                            cardStyle = cardStyle,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }

                // 4. Live TV Highlights (Wide clean cards matching screenshot)
                if (liveStreams.isNotEmpty()) {
                    item(key = "row_live_tv") {
                        MediaRow(
                            title = if (isArabic) "القنوات المباشرة" else "Live TV Now",
                            items = liveStreams.take(15),
                            onItemClick = onMediaClick,
                            cardStyle = CardStyle.WIDE,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }

                // 5. Latest / Trending Movies
                if (movies.isNotEmpty()) {
                    item(key = "row_trending_movies") {
                        MediaRow(
                            title = if (isArabic) "أحدث الأفلام" else "Trending Movies",
                            items = movies.take(20),
                            onItemClick = onMediaClick,
                            cardStyle = cardStyle,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }

                // 6. Binge-Worthy TV Series
                if (series.isNotEmpty()) {
                    item(key = "row_series") {
                        MediaRow(
                            title = if (isArabic) "مسلسلات مختارة" else "Featured Series",
                            items = series.take(20),
                            onItemClick = onMediaClick,
                            cardStyle = cardStyle,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }

                // 7. 4K Ultra HD Showcase
                if (fourKMovies.isNotEmpty()) {
                    item(key = "row_4k_uhd") {
                        MediaRow(
                            title = if (isArabic) "أفلام 4K فائقة الدقة" else "4K Ultra HD",
                            items = fourKMovies.take(12),
                            onItemClick = onMediaClick,
                            cardStyle = CardStyle.WIDE,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }

                // 8. Top Rated
                if (topRatedMovies.isNotEmpty()) {
                    item(key = "row_top_rated") {
                        MediaRow(
                            title = if (isArabic) "الأعلى تقييماً" else "Top Rated",
                            items = topRatedMovies,
                            onItemClick = onMediaClick,
                            cardStyle = cardStyle,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            watchHistory = watchHistory
                        )
                    }
                }
            }
        }
    }

    // Hero Info Details Liquid Glass Modal
    AnimatedVisibility(
        visible = showHeroInfoDialog != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val item = showHeroInfoDialog
        if (item != null) {
            AlertDialog(
                onDismissRequest = { showHeroInfoDialog = null },
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ResolutionBadge(
                                resolution = item.quality.ifBlank { item.resolution },
                                isLive = false
                            )
                            if (item.rating > 0.0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = RatingYellow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = String.format("%.1f", item.rating),
                                        color = RatingYellow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.name,
                            color = Color.White,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                    }
                },
                text = {
                    val localizedDialogGenre = TmdbMetadataMatcher.localizeGenres(
                        item.genre.ifEmpty { item.categoryName },
                        preferArabic = preferArabicMetadata
                    )
                    val verifiedDialogPlot = TmdbMetadataMatcher.sanitizeSynopsis(item.plot, item.name)
                    val dialogPlotIsArabic = TmdbMetadataMatcher.containsArabicScript(verifiedDialogPlot)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${item.year.ifEmpty { "2025" }} • ${item.duration.ifEmpty { "Full HD / 4K" }} • $localizedDialogGenre",
                            color = LuxuryGoldText,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(
                                textDirection = if (TmdbMetadataMatcher.containsArabicScript(localizedDialogGenre)) TextDirection.Rtl else TextDirection.Ltr
                            )
                        )
                        if (verifiedDialogPlot.isNotEmpty()) {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (dialogPlotIsArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                Text(
                                    text = verifiedDialogPlot,
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Start,
                                    style = TextStyle(
                                        textDirection = if (dialogPlotIsArabic) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Text(
                                text = if (preferArabicMetadata) "ملخص القصة غير متوفر" else "Story synopsis not available",
                                color = TextMuted,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showHeroInfoDialog = null
                            onMediaClick(item)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuxuryGold,
                            contentColor = KrasOnGold
                        ),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = KrasOnGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isArabic) "شاهد الآن" else "Watch Now",
                            color = KrasOnGold,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showHeroInfoDialog = null }) {
                        Text(if (isArabic) "إغلاق" else "Close", color = TextSecondary)
                    }
                },
                containerColor = OledSurfaceElevated,
                shape = RoundedCornerShape(22.dp)
            )
        }
    }
}
