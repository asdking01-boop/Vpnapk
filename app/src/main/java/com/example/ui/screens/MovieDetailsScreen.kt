package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.TmdbCastMember
import com.example.data.api.TmdbMediaMetadata
import com.example.data.api.TmdbMetadataMatcher
import com.example.data.api.TmdbSearchCandidate
import com.example.data.model.CardStyle
import com.example.data.model.MediaItem
import com.example.data.model.WatchProgress
import com.example.ui.components.CinematicDetailsBackdrop
import com.example.ui.components.DetailsOverviewSection
import com.example.ui.components.MediaCard
import com.example.ui.components.TmdbCastCarouselSection
import com.example.ui.components.TmdbManualMatchDialog
import com.example.ui.components.liquidPressClickable
import com.example.ui.theme.*
import java.util.Locale

private fun formatResumeClock(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private fun formatRuntimeDisplay(rawDuration: String, runtimeMinutes: Int, durationMs: Long): String {
    if (durationMs > 0L) {
        val totalSec = durationMs / 1000L
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    }
    if (rawDuration.isNotBlank()) return rawDuration
    if (runtimeMinutes > 0) {
        val hrs = runtimeMinutes / 60
        val mins = runtimeMinutes % 60
        return String.format(Locale.US, "%02d:%02d:00", hrs, mins)
    }
    return ""
}

/**
 * High-Precision Pure OLED Black & Luxury Gold Movie Details Screen.
 * Matches the reference screenshot with:
 * - Full-bleed dark-faded top hero artwork + minimalist Back arrow & Favorite star icons
 * - Crisp bold title + single warm gold metadata row (Rating ★ • Duration • Year)
 * - Tall gold Resume card with timestamp + gold "من البداية" pill (when watch history exists),
 *   or full-width gold "شاهد الآن" CTA pill
 * - Compact gold "Trailer" pill button
 * - Dark OLED "تنزيل / Download" card bar with gold icon & "حفظ / Save" label
 * - Warm gold "القصة / Story" section with expandable gold "عرض المزيد / Show more"
 * - TMDB Cast Carousel, Manual Match, and Similar Movies
 */
@Composable
fun MovieDetailsScreen(
    movie: MediaItem,
    allMovies: List<MediaItem>,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlayMovie: (MediaItem) -> Unit,
    onMovieClick: (MediaItem) -> Unit,
    onBack: () -> Unit,
    watchHistory: List<WatchProgress> = emptyList(),
    isLoadingDetails: Boolean = false,
    isArabic: Boolean = false,
    preferArabicMetadata: Boolean = isArabic,
    richMetadata: TmdbMediaMetadata? = null,
    onActorClick: ((TmdbCastMember) -> Unit)? = null,
    manualMatchCandidates: List<TmdbSearchCandidate> = emptyList(),
    isManualMatchSearching: Boolean = false,
    onSearchManualMatch: (String, String) -> Unit = { _, _ -> },
    onApplyManualMatch: (TmdbSearchCandidate) -> Unit = {},
    onClearManualMatch: () -> Unit = {},
    onPlayFromBeginning: ((MediaItem) -> Unit)? = null,
    onDownloadMovie: ((MediaItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showManualMatchDialog by remember(movie.id) { mutableStateOf(false) }

    val existingProgress = remember(watchHistory, movie.id) {
        watchHistory.firstOrNull { it.mediaId == movie.id && it.positionMs > 5_000L }
    }

    val effectiveBackdropUrl = remember(movie.backdrop, richMetadata?.backdropUrl) {
        richMetadata?.backdropUrl?.takeIf { it.isNotBlank() } ?: movie.backdrop
    }
    val posterUrl = remember(movie.streamIcon, richMetadata?.posterUrl) {
        movie.streamIcon.ifBlank { richMetadata?.posterUrl.orEmpty() }.takeIf { it.isNotBlank() }
    }

    val similarMovies = remember(movie, allMovies, richMetadata?.similarItems) {
        val tmdbSimilar = richMetadata?.similarItems.orEmpty()
        val tmdbSimIds = tmdbSimilar.map { it.tmdbId }.toSet()
        val tmdbSimTitles = tmdbSimilar.map { TmdbMetadataMatcher.cleanIptvTitle(it.title).cleanTitle.lowercase() }.toSet()

        val matchedByTmdb = if (tmdbSimIds.isNotEmpty() || tmdbSimTitles.isNotEmpty()) {
            allMovies.filter { other ->
                other.id != movie.id && (
                    (other.tmdbId > 0 && other.tmdbId in tmdbSimIds) ||
                        TmdbMetadataMatcher.cleanIptvTitle(other.name).cleanTitle.lowercase() in tmdbSimTitles
                    )
            }
        } else {
            emptyList()
        }
        val matchedIds = matchedByTmdb.map { it.id }.toSet()
        val fallbackByCategory = allMovies.filter { other ->
            other.id != movie.id && other.id !in matchedIds && (
                other.categoryId == movie.categoryId ||
                    (other.genre.isNotBlank() && movie.genre.isNotBlank() && other.genre.contains(movie.genre.split(",").firstOrNull()?.trim() ?: "", ignoreCase = true)) ||
                    other.categoryName.equals(movie.categoryName, ignoreCase = true)
                )
        }
        (matchedByTmdb + fallbackByCategory).take(15)
    }

    val officialTrailerKey = richMetadata?.trailerYoutubeKey.orEmpty().trim()
    val trailerQuery = remember(movie) {
        val y = movie.year.take(4)
        val clean = TmdbMetadataMatcher.cleanIptvTitle(movie.name).cleanTitle.ifBlank { movie.name }
        if (y.isNotBlank()) "$clean $y official trailer" else "$clean official trailer"
    }

    val goldBrush = Brush.horizontalGradient(
        colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("movie_details_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 64.dp)
        ) {
            // 1. Full-Bleed Dark-Faded Top Hero Backdrop + Floating Minimal Back & Star Icons + Title/Metadata
            item(key = "movie_backdrop_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(370.dp)
                ) {
                    CinematicDetailsBackdrop(
                        backdropUrl = effectiveBackdropUrl,
                        posterUrl = posterUrl,
                        contentDescription = movie.name,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Minimalist Top Floating Bar (Back Arrow on Start, Favorite Star on End)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("movie_details_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isArabic) "رجوع" else "Back",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("movie_details_fav_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isArabic) "المفضلة" else "Favorite",
                                tint = if (isFavorite) LuxuryGold else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Bottom Title & Single Gold Metadata Line (Rating ★ • Duration • Year)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = movie.name,
                            color = Color.White,
                            fontSize = 27.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 33.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        val runtimeStr = remember(movie.duration, richMetadata?.runtimeMinutes, existingProgress?.durationMs) {
                            formatRuntimeDisplay(
                                rawDuration = movie.duration,
                                runtimeMinutes = richMetadata?.runtimeMinutes ?: 0,
                                durationMs = existingProgress?.durationMs ?: 0L
                            )
                        }
                        val metaParts = buildList {
                            if (movie.year.isNotBlank()) add(movie.year.take(4))
                            if (runtimeStr.isNotBlank()) add(runtimeStr)
                            if (movie.rating > 0.0) add("${String.format(Locale.US, "%.1f", movie.rating)} ★")
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString("  •  "),
                                color = LuxuryGoldText,
                                fontSize = 14.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Luxury Gold Action Stack (Resume / Watch Now -> From Beginning -> Trailer -> Download Bar)
            item(key = "movie_action_buttons") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (existingProgress != null) {
                        // Tall Gold "Resume Where You Left Off" Card with timestamp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(goldBrush)
                                .liquidPressClickable(pressedScale = 0.98f) { onPlayMovie(movie) }
                                .padding(horizontal = 20.dp)
                                .testTag("movie_play_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF0A0A0A),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = if (isArabic) "استئناف من حيث توقفت" else "Resume Where You Left Off",
                                        color = Color(0xFF0A0A0A),
                                        fontSize = 16.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatResumeClock(existingProgress.positionMs),
                                        color = Color(0xFF3E3204),
                                        fontSize = 13.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color(0xFF0A0A0A),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Full-Width Gold "من البداية / From Beginning" Pill
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(50))
                                .background(goldBrush)
                                .liquidPressClickable(pressedScale = 0.98f) {
                                    if (onPlayFromBeginning != null) {
                                        onPlayFromBeginning(movie)
                                    } else {
                                        onPlayMovie(movie)
                                    }
                                }
                                .testTag("movie_play_from_beginning_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "من البداية" else "From Beginning",
                                color = Color(0xFF0A0A0A),
                                fontSize = 16.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        // Full-Width Gold "شاهد الآن / Watch Now" Pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(50))
                                .background(goldBrush)
                                .liquidPressClickable(pressedScale = 0.98f) { onPlayMovie(movie) }
                                .testTag("movie_play_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFF0A0A0A),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "شاهد الآن" else "Watch Now",
                                color = Color(0xFF0A0A0A),
                                fontSize = 16.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Compact Gold "Trailer" Pill Button (aligned Start)
                    Box(
                        modifier = Modifier
                            .height(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(goldBrush)
                            .liquidPressClickable(pressedScale = 0.96f) {
                                try {
                                    val trailerUri = if (officialTrailerKey.isNotBlank()) {
                                        Uri.parse("https://www.youtube.com/watch?v=${Uri.encode(officialTrailerKey)}")
                                    } else {
                                        Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(trailerQuery)}")
                                    }
                                    context.startActivity(Intent(Intent.ACTION_VIEW, trailerUri))
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            .padding(horizontal = 26.dp)
                            .testTag("movie_trailer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) "الإعلان" else "Trailer",
                            color = Color(0xFF0A0A0A),
                            fontSize = 15.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    // Dark OLED "تنزيل / Download" + Gold "حفظ / Save" Row Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OledSurface)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(16.dp))
                            .liquidPressClickable(pressedScale = 0.98f) {
                                onDownloadMovie?.invoke(movie)
                                Toast.makeText(
                                    context,
                                    if (isArabic) "تمت إضافة \"${movie.name}\" إلى التنزيلات" else "Added \"${movie.name}\" to Downloads",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(horizontal = 18.dp)
                            .testTag("movie_download_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = LuxuryGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isArabic) "تنزيل" else "Download",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = if (isArabic) "حفظ" else "Save",
                            color = LuxuryGold,
                            fontSize = 14.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Story Section ("القصة") + TMDb Cast Carousel & Manual Match
            item(key = "movie_description_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    DetailsOverviewSection(
                        itemKey = movie.id,
                        mediaTitle = movie.name,
                        sectionTitle = if (isArabic) "القصة" else "Story",
                        plot = movie.plot,
                        isLoading = isLoadingDetails,
                        isArabic = isArabic
                    )

                    val localizedGenre = remember(movie.genre, movie.categoryName, preferArabicMetadata) {
                        TmdbMetadataMatcher.localizeGenres(
                            movie.genre.ifBlank { movie.categoryName },
                            preferArabic = preferArabicMetadata
                        )
                    }
                    val releaseDateText = richMetadata?.releaseDate?.takeIf { it.isNotBlank() } ?: movie.year
                    if (localizedGenre.isNotBlank() || releaseDateText.isNotBlank() || movie.tmdbId > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = listOf(localizedGenre, releaseDateText).filter { it.isNotBlank() }.joinToString(" • "),
                                color = TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("movie_details_genre_text")
                            )

                            TextButton(
                                onClick = { showManualMatchDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("movie_fix_match_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ManageSearch,
                                    contentDescription = if (isArabic) "تصحيح مطابقة TMDb" else "Fix TMDb Match",
                                    tint = LuxuryGoldText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (movie.tmdbId <= 0) {
                                        if (isArabic) "مطابقة TMDb" else "Match TMDb"
                                    } else {
                                        if (isArabic) "تصحيح المطابقة" else "Fix Match"
                                    },
                                    color = LuxuryGoldText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TmdbCastCarouselSection(
                        castMembers = richMetadata?.castMembers.orEmpty(),
                        fallbackCastCsv = movie.cast,
                        director = richMetadata?.director?.ifBlank { movie.director } ?: movie.director,
                        isArabic = isArabic,
                        onActorClick = onActorClick
                    )
                }
            }

            // 4. Similar Movies Row
            if (similarMovies.isNotEmpty()) {
                item(key = "similar_movies_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = if (isArabic) "أفلام مشابهة" else "More Like This",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(similarMovies, key = { it.id }) { sim ->
                                MediaCard(
                                    item = sim,
                                    onClick = { onMovieClick(sim) },
                                    cardStyle = CardStyle.POSTER,
                                    isFavorite = false,
                                    onToggleFavorite = null
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showManualMatchDialog) {
            TmdbManualMatchDialog(
                initialTitle = movie.name,
                initialYear = movie.year,
                isSeries = false,
                candidates = manualMatchCandidates,
                isSearching = isManualMatchSearching,
                isArabic = isArabic,
                onSearch = { query, year -> onSearchManualMatch(query, year) },
                onSelectCandidate = { candidate ->
                    showManualMatchDialog = false
                    onApplyManualMatch(candidate)
                    onClearManualMatch()
                },
                onDismiss = {
                    showManualMatchDialog = false
                    onClearManualMatch()
                }
            )
        }
    }
}
