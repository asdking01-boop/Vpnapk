package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal const val HERO_INFINITE_MULTIPLIER = 2000

/**
 * Maps any virtual pager page index to the valid [0, itemCount - 1] candidate index,
 * supporting seamless infinite left/right looping.
 */
internal fun resolveHeroCarouselIndex(virtualPage: Int, itemCount: Int): Int {
    if (itemCount <= 0) return 0
    return ((virtualPage % itemCount) + itemCount) % itemCount
}

/**
 * Computes the initial virtual page positioned near the center of the virtual range
 * and aligned to [initialIndex] modulo [itemCount] so users can swipe left or right infinitely.
 */
internal fun computeInitialVirtualPage(itemCount: Int, initialIndex: Int = 0): Int {
    if (itemCount <= 1) return 0
    val totalVirtualPages = itemCount * HERO_INFINITE_MULTIPLIER
    val midpoint = totalVirtualPages / 2
    val alignedBase = midpoint - (midpoint % itemCount)
    val safeInitial = ((initialIndex % itemCount) + itemCount) % itemCount
    return alignedBase + safeInitial
}

/**
 * Computes the nearest virtual page matching [targetIndex] relative to [currentVirtualPage]
 * so tapping a pagination dot animates smoothly across the shortest path.
 */
internal fun computeTargetVirtualPage(
    currentVirtualPage: Int,
    targetIndex: Int,
    itemCount: Int
): Int {
    if (itemCount <= 1) return 0
    val currentActual = resolveHeroCarouselIndex(currentVirtualPage, itemCount)
    val normalizedTarget = ((targetIndex % itemCount) + itemCount) % itemCount
    val diff = normalizedTarget - currentActual
    return currentVirtualPage + diff
}

/**
 * High-Precision Pure OLED Black & Luxury Gold Inset Hero Carousel.
 * Matches the reference home showcase:
 * - Clean RTL/LTR top bar ("الرئيسية" / "Home") + subtle hairline divider
 * - Large inset 24dp rounded hero card with bottom cinema scrim
 * - Gold category pill ("مسلسلات" / "أفلام" / "بث مباشر"), crisp white title, and gold "شاهد الآن" CTA button
 * - Elongated gold capsule pagination dots cleanly centered below the card
 */
@Composable
fun HeroBannerCarousel(
    items: List<MediaItem>,
    currentIndex: Int,
    onCurrentIndexChange: (Int) -> Unit,
    onPlayClick: (MediaItem) -> Unit,
    onInfoClick: (MediaItem) -> Unit,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    scrollOffset: Float = 0f,
    autoAdvanceIntervalMs: Long = 9_000L,
    isArabic: Boolean = true,
    onRefreshClick: (() -> Unit)? = null,
    isRefreshing: Boolean = false
) {
    if (items.isEmpty()) return

    val itemCount = items.size
    val isLooping = itemCount > 1
    val totalVirtualPages = if (isLooping) itemCount * HERO_INFINITE_MULTIPLIER else 1
    val initialVirtualPage = computeInitialVirtualPage(itemCount, currentIndex)

    val pagerState = rememberPagerState(
        initialPage = initialVirtualPage,
        pageCount = { totalVirtualPages }
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState, itemCount) {
        snapshotFlow { resolveHeroCarouselIndex(pagerState.currentPage, itemCount) }
            .distinctUntilChanged()
            .collect { actualIdx ->
                onCurrentIndexChange(actualIdx)
            }
    }

    LaunchedEffect(currentIndex, itemCount) {
        if (itemCount > 1 && !pagerState.isScrollInProgress) {
            val activeActual = resolveHeroCarouselIndex(pagerState.currentPage, itemCount)
            val normalizedTarget = resolveHeroCarouselIndex(currentIndex, itemCount)
            if (activeActual != normalizedTarget) {
                val targetVirtual = computeTargetVirtualPage(
                    currentVirtualPage = pagerState.currentPage,
                    targetIndex = normalizedTarget,
                    itemCount = itemCount
                )
                pagerState.animateScrollToPage(
                    page = targetVirtual,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    LaunchedEffect(itemCount, pagerState.settledPage, pagerState.isScrollInProgress) {
        if (itemCount > 1 && !pagerState.isScrollInProgress && autoAdvanceIntervalMs > 0L) {
            delay(autoAdvanceIntervalMs)
            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(
                    page = pagerState.currentPage + 1,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val activeSlideIndex = resolveHeroCarouselIndex(pagerState.currentPage, itemCount)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OledBlack)
            .testTag("hero_banner")
    ) {
        // 1. Clean Top Header Bar ("الرئيسية" / "Home") + Quick Search/Refresh/Account icons
        HeroTopBar(
            title = if (isArabic) "الرئيسية" else "Home",
            onSearchClick = onSearchClick,
            onAccountClick = onAccountClick,
            onRefreshClick = onRefreshClick,
            isRefreshing = isRefreshing
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Large Inset Rounded Hero Card Carousel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(418.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(OledSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = isLooping,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hero_banner_pager")
            ) { virtualPage ->
                val candidateIndex = resolveHeroCarouselIndex(virtualPage, itemCount)
                val slideItem = items[candidateIndex]
                val pageOffset = (
                    (pagerState.currentPage - virtualPage) + pagerState.currentPageOffsetFraction
                ).coerceIn(-1f, 1f)
                val isCurrentPage = virtualPage == pagerState.currentPage

                HeroCardSlide(
                    item = slideItem,
                    isArabic = isArabic,
                    isFavorite = isFavorite(slideItem.id),
                    onPlayClick = {
                        if (!pagerState.isScrollInProgress) {
                            onPlayClick(slideItem)
                        }
                    },
                    onInfoClick = {
                        if (!pagerState.isScrollInProgress) {
                            onInfoClick(slideItem)
                        }
                    },
                    onToggleFavorite = {
                        if (!pagerState.isScrollInProgress) {
                            onToggleFavorite(slideItem)
                        }
                    },
                    pageOffset = pageOffset,
                    includeActionTestTags = isCurrentPage
                )
            }
        }

        // 3. Elongated Gold Capsule Pagination Dots Below Card
        if (itemCount > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 6.dp)
                    .testTag("hero_pagination_dots"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, _ ->
                    val isCurrent = idx == activeSlideIndex
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 24.dp else 7.dp,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        label = "hero_dot_width_$idx"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (isCurrent) LuxuryGold else LuxuryGoldMuted.copy(alpha = 0.65f),
                        animationSpec = tween(durationMillis = 240),
                        label = "hero_dot_color_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.5.dp)
                            .height(6.5.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                val targetVirtual = computeTargetVirtualPage(
                                    currentVirtualPage = pagerState.currentPage,
                                    targetIndex = idx,
                                    itemCount = itemCount
                                )
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        page = targetVirtual,
                                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                            .testTag("hero_dot_$idx")
                    )
                }
            }
        }
    }
}

@Composable
fun HeroBanner(
    item: MediaItem,
    onPlayClick: () -> Unit,
    onInfoClick: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    scrollOffset: Float = 0f,
    isArabic: Boolean = true
) {
    HeroBannerCarousel(
        items = listOf(item),
        currentIndex = 0,
        onCurrentIndexChange = {},
        onPlayClick = { onPlayClick() },
        onInfoClick = { onInfoClick() },
        isFavorite = { isFavorite },
        onToggleFavorite = { onToggleFavorite() },
        onSearchClick = onSearchClick,
        onAccountClick = onAccountClick,
        modifier = modifier,
        scrollOffset = scrollOffset,
        autoAdvanceIntervalMs = 0L,
        isArabic = isArabic
    )
}

@Composable
private fun HeroTopBar(
    title: String,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
    onRefreshClick: (() -> Unit)?,
    isRefreshing: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OledBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clean Bold Screen Title ("الرئيسية" / "Home")
            Text(
                text = title,
                color = Color.White,
                fontSize = 27.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp
            )

            // Minimalist Unobtrusive Quick Action Icons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("hero_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (onRefreshClick != null) {
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("home_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = LuxuryGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onAccountClick,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("hero_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Account",
                        tint = LuxuryGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.8.dp,
            color = OledHairline
        )
    }
}

@Composable
private fun HeroCardSlide(
    item: MediaItem,
    isArabic: Boolean,
    isFavorite: Boolean,
    onPlayClick: () -> Unit,
    onInfoClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    pageOffset: Float,
    includeActionTestTags: Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val artworkUrl = item.streamIcon.ifBlank { item.backdrop }.takeIf { it.isNotBlank() }
    val artworkRequest = androidx.compose.runtime.remember(artworkUrl) {
        artworkUrl?.let { validUrl ->
            coil.request.ImageRequest.Builder(context)
                .data(validUrl)
                .size(1080, 840)
                .precision(coil.size.Precision.INEXACT)
                .crossfade(180)
                .build()
        }
    }
    val categoryBadgeLabel = when (item.type) {
        MediaType.SERIES -> if (isArabic) "مسلسلات" else "Series"
        MediaType.MOVIE -> if (isArabic) "أفلام" else "Movies"
        MediaType.LIVE -> if (isArabic) "بث مباشر" else "Live TV"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onPlayClick)
    ) {
        // High-Resolution Artwork with subtle swipe parallax & bounded decode size
        if (artworkRequest != null) {
            AsyncImage(
                model = artworkRequest,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = pageOffset * 42f
                        scaleX = 1.03f
                        scaleY = 1.03f
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1F1B0E), OledBlack)
                        )
                    )
            )
        }

        // Smooth Deep Cinema Scrim (preserves bright upper visual while making bottom text & gold button pop)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.14f),
                            0.38f to Color.Transparent,
                            0.64f to Color.Black.copy(alpha = 0.48f),
                            0.86f to Color.Black.copy(alpha = 0.84f),
                            1.0f to Color.Black.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        // Subtle Top-End Favorite Star Toggle
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onToggleFavorite)
                .then(if (includeActionTestTags) Modifier.testTag("hero_favorite_button") else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = if (isArabic) "المفضلة" else "Favorite",
                tint = if (isFavorite) LuxuryGold else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Bottom-Start Content Stack (Gold Category Pill -> Crisp White Title -> Large Gold "شاهد الآن" CTA)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Vivid Gold Category Pill (e.g. "مسلسلات")
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(LuxuryGold)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = categoryBadgeLabel,
                    color = Color(0xFF0A0A0A),
                    fontSize = 13.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Crisp White Hero Title
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 26.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 32.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 3f),
                        blurRadius = 10f
                    )
                ),
                modifier = Modifier.clickable(onClick = onInfoClick)
            )

            // Prominent Luxury Gold "شاهد الآن" / "Watch Now" Pill Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = LuxuryGold.copy(alpha = 0.45f),
                        spotColor = LuxuryGold.copy(alpha = 0.45f)
                    )
                    .height(50.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep)
                        )
                    )
                    .liquidPressClickable(pressedScale = 0.96f, onClick = onPlayClick)
                    .padding(horizontal = 28.dp)
                    .then(if (includeActionTestTags) Modifier.testTag("hero_play_button") else Modifier)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF090909),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "شاهد الآن" else "Watch Now",
                    color = Color(0xFF090909),
                    fontSize = 15.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
