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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.api.TmdbCastMember
import com.example.data.api.TmdbMediaMetadata
import com.example.data.api.TmdbMetadataMatcher
import com.example.data.api.TmdbSearchCandidate
import com.example.data.model.*
import com.example.ui.components.CinematicDetailsBackdrop
import com.example.ui.components.DetailsOverviewSection
import com.example.ui.components.MediaCard
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.TmdbCastCarouselSection
import com.example.ui.components.TmdbManualMatchDialog
import com.example.ui.components.liquidPressClickable
import com.example.ui.theme.*
import java.util.Locale

enum class EpisodeWatchStatus {
    UNWATCHED,
    IN_PROGRESS,
    WATCHED
}

internal fun resolveEpisodeWatchStatus(progressRatio: Float): EpisodeWatchStatus {
    return when {
        progressRatio >= 0.90f -> EpisodeWatchStatus.WATCHED
        progressRatio > 0.02f -> EpisodeWatchStatus.IN_PROGRESS
        else -> EpisodeWatchStatus.UNWATCHED
    }
}

private fun formatSeriesResumeClock(millis: Long): String {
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

/**
 * High-Precision Pure OLED Black & Luxury Gold TV Series Details Screen.
 *
 * Matches the luxury gold aesthetic across the app with:
 * - Seamless full-bleed top hero backdrop fading into pure OLED black
 * - Minimal floating Back arrow & Favorite star icons
 * - Crisp bold title + single warm gold metadata row (Year • Seasons • Rating ★)
 * - Tall Luxury Gold Resume Episode card with timestamp + gold "من البداية" pill when watch history exists,
 *   or full-width gold "شاهد الآن" CTA pill
 * - Compact gold "الإعلان / Trailer" pill button
 * - Dark OLED "تنزيل / Download" card bar with gold icon & "حفظ / Save" label
 * - Warm gold "القصة / Story" section, TMDB Cast Carousel & Manual Match
 * - Gold Season selector tabs, sleek OLED Episode rows with Watched/In-Progress indicators, and Similar Series
 */
@Composable
fun SeriesDetailsScreen(
    seriesItem: MediaItem,
    seriesDetails: SeriesDetails?,
    allSeries: List<MediaItem>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onPlayEpisode: (MediaItem, Episode) -> Unit,
    onDownloadEpisode: (MediaItem, Episode) -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    watchHistory: List<WatchProgress>,
    onSeriesClick: (MediaItem) -> Unit,
    isArabic: Boolean = false,
    preferArabicMetadata: Boolean = isArabic,
    richMetadata: TmdbMediaMetadata? = null,
    onActorClick: ((TmdbCastMember) -> Unit)? = null,
    manualMatchCandidates: List<TmdbSearchCandidate> = emptyList(),
    isManualMatchSearching: Boolean = false,
    onSearchManualMatch: (String, String) -> Unit = { _, _ -> },
    onApplyManualMatch: (TmdbSearchCandidate) -> Unit = {},
    onClearManualMatch: () -> Unit = {},
    onPlayEpisodeFromBeginning: ((MediaItem, Episode) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    var selectedSeasonIndex by remember(seriesItem.id) { mutableStateOf(0) }
    var hasAutoSelectedSeason by remember(seriesItem.id) { mutableStateOf(false) }
    var showManualMatchDialog by remember(seriesItem.id) { mutableStateOf(false) }

    val details = seriesDetails ?: SeriesDetails(
        seriesId = seriesItem.streamId,
        name = seriesItem.name,
        cover = seriesItem.streamIcon,
        backdrop = seriesItem.backdrop,
        plot = seriesItem.plot,
        rating = seriesItem.rating,
        releaseDate = seriesItem.year,
        seasons = listOf(
            Season(
                seasonNumber = 1,
                name = if (isArabic) "الموسم 1" else "Season 1",
                episodeCount = 1,
                episodes = listOf(
                    Episode(
                        id = "ep_${seriesItem.streamId}_1",
                        episodeNum = 1,
                        title = if (isArabic) "الحلقة 1: البداية" else "Episode 1: Pilot",
                        plot = seriesItem.plot,
                        streamUrl = seriesItem.streamUrl,
                        seriesId = seriesItem.streamId
                    )
                )
            )
        )
    )

    val activeSeason = details.seasons.getOrNull(selectedSeasonIndex) ?: details.seasons.firstOrNull()

    // Find the last-watched episode in watchHistory (matches Xtream numeric episode IDs, M3U IDs, and parent series ID)
    val allSeasonEpisodes = remember(details.seasons) {
        details.seasons.flatMap { it.episodes }
    }
    val allEpisodeIds = remember(allSeasonEpisodes) {
        allSeasonEpisodes.map { it.id }.toSet()
    }
    val lastWatched = remember(watchHistory, seriesItem.id, seriesItem.streamId, allEpisodeIds) {
        watchHistory.firstOrNull { wp ->
            wp.mediaId in allEpisodeIds ||
                wp.mediaId.startsWith("ep_${seriesItem.streamId}") ||
                wp.mediaId == seriesItem.id
        }
    }

    // Automatically focus the season containing the user's last watched episode
    LaunchedEffect(details.seasons, lastWatched?.seasonNum, lastWatched?.mediaId) {
        if (!hasAutoSelectedSeason && lastWatched != null && details.seasons.size > 1) {
            val targetIdx = details.seasons.indexOfFirst { season ->
                (lastWatched.seasonNum != null && season.seasonNumber == lastWatched.seasonNum) ||
                    season.episodes.any { it.id == lastWatched.mediaId }
            }
            if (targetIdx >= 0) {
                selectedSeasonIndex = targetIdx
                hasAutoSelectedSeason = true
            }
        }
    }

    // Determine target episode for primary action (resume last watched or first episode)
    val targetResumeEpisode: Episode? = remember(activeSeason, allSeasonEpisodes, lastWatched) {
        if (lastWatched != null) {
            allSeasonEpisodes.find { it.id == lastWatched.mediaId }
                ?: if (lastWatched.episodeNum != null) {
                    allSeasonEpisodes.find {
                        it.episodeNum == lastWatched.episodeNum &&
                            (lastWatched.seasonNum == null || it.seasonNumber == lastWatched.seasonNum)
                    }
                } else {
                    null
                }
                ?: activeSeason?.episodes?.firstOrNull()
                ?: allSeasonEpisodes.firstOrNull()
        } else {
            activeSeason?.episodes?.firstOrNull()
                ?: allSeasonEpisodes.firstOrNull()
        }
    }

    // Similar series recommendations (prioritize TMDb similar matches in catalog, then same category/genre)
    val similarSeries = remember(seriesItem, allSeries, richMetadata?.similarItems) {
        val tmdbSimilar = richMetadata?.similarItems.orEmpty()
        val tmdbSimIds = tmdbSimilar.map { it.tmdbId }.toSet()
        val tmdbSimTitles = tmdbSimilar.map { TmdbMetadataMatcher.cleanIptvTitle(it.title).cleanTitle.lowercase() }.toSet()

        val matchedByTmdb = if (tmdbSimIds.isNotEmpty() || tmdbSimTitles.isNotEmpty()) {
            allSeries.filter { other ->
                other.id != seriesItem.id && (
                    (other.tmdbId > 0 && other.tmdbId in tmdbSimIds) ||
                        TmdbMetadataMatcher.cleanIptvTitle(other.name).cleanTitle.lowercase() in tmdbSimTitles
                    )
            }
        } else {
            emptyList()
        }
        val matchedIds = matchedByTmdb.map { it.id }.toSet()
        val fallbackByCategory = allSeries.filter { other ->
            other.id != seriesItem.id && other.id !in matchedIds && (
                other.categoryId == seriesItem.categoryId ||
                    other.categoryName.equals(seriesItem.categoryName, ignoreCase = true) ||
                    (other.genre.isNotBlank() && seriesItem.genre.isNotBlank() && other.genre.contains(seriesItem.genre.split(",").firstOrNull()?.trim() ?: "", ignoreCase = true))
                )
        }
        (matchedByTmdb + fallbackByCategory).take(15)
    }

    val officialTrailerKey = richMetadata?.trailerYoutubeKey.orEmpty().trim()
    val trailerQuery = remember(seriesItem) {
        val y = seriesItem.year.take(4)
        val clean = TmdbMetadataMatcher.cleanIptvTitle(seriesItem.name).cleanTitle.ifBlank { seriesItem.name }
        if (y.isNotBlank()) "$clean $y official trailer" else "$clean official trailer"
    }

    val effectiveBackdropUrl = remember(details.backdrop, richMetadata?.backdropUrl) {
        richMetadata?.backdropUrl?.takeIf { it.isNotBlank() } ?: details.backdrop
    }
    val effectivePosterUrl = remember(details.cover, seriesItem.streamIcon, richMetadata?.posterUrl) {
        details.cover.ifBlank { seriesItem.streamIcon.ifBlank { richMetadata?.posterUrl.orEmpty() } }
    }

    val goldBrush = Brush.horizontalGradient(
        colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("series_details_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 72.dp)
        ) {
            // 1. Seamless Full-Bleed Dark-Faded Top Hero Backdrop + Floating Back & Star + Title/Metadata
            item(key = "series_backdrop_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(370.dp)
                ) {
                    CinematicDetailsBackdrop(
                        backdropUrl = effectiveBackdropUrl,
                        posterUrl = effectivePosterUrl,
                        contentDescription = details.name,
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
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("series_details_back_button")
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
                                .testTag("series_details_fav_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isArabic) "المفضلة" else "Favorite",
                                tint = if (isFavorite) LuxuryGold else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Bottom Title & Single Gold Metadata Line
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = details.name,
                            color = Color.White,
                            fontSize = 27.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 33.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        val metaParts = buildList {
                            val yearStr = details.releaseDate.take(4).ifBlank { seriesItem.year.take(4) }
                            if (yearStr.isNotBlank()) add(yearStr)
                            if (details.seasons.isNotEmpty()) {
                                add(
                                    if (isArabic) "${details.seasons.size} مواسم"
                                    else "${details.seasons.size} Seasons"
                                )
                            }
                            if (details.rating > 0.0) {
                                add("${String.format(Locale.US, "%.1f", details.rating)} ★")
                            }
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
            item(key = "series_action_buttons") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val hasResume = lastWatched != null && lastWatched.positionMs > 5_000L
                    val activeEpisode = targetResumeEpisode ?: activeSeason?.episodes?.firstOrNull()

                    if (hasResume && lastWatched != null) {
                        val epTag = if (lastWatched.seasonNum != null && lastWatched.episodeNum != null) {
                            if (isArabic) "م${lastWatched.seasonNum}:ح${lastWatched.episodeNum} • ${formatSeriesResumeClock(lastWatched.positionMs)}"
                            else "S${lastWatched.seasonNum}:E${lastWatched.episodeNum} • ${formatSeriesResumeClock(lastWatched.positionMs)}"
                        } else {
                            formatSeriesResumeClock(lastWatched.positionMs)
                        }

                        // Tall Gold "Resume Where You Left Off" Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(goldBrush)
                                .liquidPressClickable(pressedScale = 0.98f) {
                                    if (activeEpisode != null) onPlayEpisode(seriesItem, activeEpisode)
                                }
                                .padding(horizontal = 20.dp)
                                .testTag("series_play_primary_button"),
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
                                    contentDescription = if (isArabic) "تشغيل" else "Play",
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
                                        text = epTag,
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
                                    if (activeEpisode != null) {
                                        if (onPlayEpisodeFromBeginning != null) {
                                            onPlayEpisodeFromBeginning(seriesItem, activeEpisode)
                                        } else {
                                            onPlayEpisode(seriesItem, activeEpisode)
                                        }
                                    }
                                }
                                .testTag("series_play_from_beginning_button"),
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
                                .liquidPressClickable(pressedScale = 0.98f) {
                                    if (activeEpisode != null) onPlayEpisode(seriesItem, activeEpisode)
                                }
                                .testTag("series_play_primary_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = if (isArabic) "تشغيل" else "Play",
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

                    // Compact Gold "الإعلان / Trailer" Pill Button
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
                            .testTag("series_trailer_button"),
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

                    // Dark OLED "تنزيل / Download" + Gold "حفظ / Save" Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OledSurface)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(16.dp))
                            .liquidPressClickable(pressedScale = 0.98f) {
                                if (activeEpisode != null) {
                                    onDownloadEpisode(seriesItem, activeEpisode)
                                    Toast.makeText(
                                        context,
                                        if (isArabic) "تمت إضافة الحلقة ${activeEpisode.episodeNum} إلى التنزيلات"
                                        else "Added Episode ${activeEpisode.episodeNum} to Downloads",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(horizontal = 18.dp)
                            .testTag("series_download_button"),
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

            // 3. Story Section ("القصة"), Genre, Manual TMDb Match & Cast Carousel
            item(key = "series_synopsis_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    DetailsOverviewSection(
                        itemKey = "${seriesItem.id}_${details.seriesId}",
                        mediaTitle = details.name,
                        sectionTitle = if (isArabic) "القصة" else "Story",
                        plot = details.plot,
                        isLoading = isLoading,
                        isArabic = isArabic
                    )

                    val localizedSeriesGenre = remember(details.genre, seriesItem.genre, seriesItem.categoryName, preferArabicMetadata) {
                        TmdbMetadataMatcher.localizeGenres(
                            details.genre.ifBlank { seriesItem.genre.ifBlank { seriesItem.categoryName } },
                            preferArabic = preferArabicMetadata
                        )
                    }
                    val firstAir = richMetadata?.releaseDate?.takeIf { it.isNotBlank() } ?: details.releaseDate
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val genreIsArabic = TmdbMetadataMatcher.containsArabicScript(localizedSeriesGenre)
                        Text(
                            text = listOf(localizedSeriesGenre, firstAir).filter { it.isNotBlank() }.joinToString(" • "),
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                textDirection = if (genreIsArabic) TextDirection.Rtl else TextDirection.Ltr
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("series_details_genre_text")
                        )

                        TextButton(
                            onClick = { showManualMatchDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("series_fix_match_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ManageSearch,
                                contentDescription = if (isArabic) "تصحيح مطابقة TMDb" else "Fix TMDb Match",
                                tint = LuxuryGoldText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (details.tmdbId <= 0) {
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

                    Spacer(modifier = Modifier.height(8.dp))

                    TmdbCastCarouselSection(
                        castMembers = richMetadata?.castMembers.orEmpty(),
                        fallbackCastCsv = details.cast,
                        director = richMetadata?.director?.ifBlank { details.director } ?: details.director,
                        isArabic = isArabic,
                        onActorClick = onActorClick
                    )
                }
            }

            // 4. Seasons Selector Tabs (Luxury Gold pills)
            if (details.seasons.isNotEmpty()) {
                item(key = "seasons_selector_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isArabic) "الحلقات والمواسم" else "Episodes & Seasons",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(LuxuryGoldBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${activeSeason?.episodes?.size ?: 0}",
                                    color = LuxuryGold,
                                    fontSize = 12.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(details.seasons.indices.toList()) { index ->
                                val season = details.seasons[index]
                                val isSelected = index == selectedSeasonIndex
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected) LuxuryGold else OledSurface)
                                        .border(
                                            0.8.dp,
                                            if (isSelected) LuxuryGold else OledHairline,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { selectedSeasonIndex = index }
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                        .testTag("season_tab_$index")
                                ) {
                                    Text(
                                        text = season.name,
                                        color = if (isSelected) Color(0xFF0A0A0A) else Color.White,
                                        fontSize = 13.sp,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        // Localized Season description (Arabic with proper RTL alignment, or English fallback)
                        val seasonOverview = remember(activeSeason?.seasonNumber, activeSeason?.overview, activeSeason?.name) {
                            TmdbMetadataMatcher.sanitizeSynopsis(
                                activeSeason?.overview.orEmpty(),
                                activeSeason?.name.orEmpty()
                            )
                        }
                        if (seasonOverview.isNotEmpty()) {
                            val seasonOverviewIsArabic = TmdbMetadataMatcher.containsArabicScript(seasonOverview)
                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (seasonOverviewIsArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                Text(
                                    text = seasonOverview,
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    textAlign = TextAlign.Start,
                                    style = TextStyle(
                                        textDirection = if (seasonOverviewIsArabic) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp)
                                        .testTag("season_overview_text")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }

            // 5. Sleek OLED Episode List with Gold Accents + Watched / In-Progress / Unwatched Indicators
            if (activeSeason != null && activeSeason.episodes.isNotEmpty()) {
                items(activeSeason.episodes, key = { it.id }) { ep ->
                    val epProgress = watchHistory.firstOrNull { it.mediaId == ep.id && it.durationMs > 0L }
                    val epProgressRatio = if (epProgress != null && epProgress.durationMs > 0L) {
                        (epProgress.positionMs.toFloat() / epProgress.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val watchStatus = resolveEpisodeWatchStatus(epProgressRatio)
                    val epThumb = ep.coverUrl.ifBlank { details.backdrop.ifBlank { details.cover } }.takeIf { it.isNotBlank() }
                    val epThumbRequest = remember(epThumb) {
                        epThumb?.let { url ->
                            coil.request.ImageRequest.Builder(context)
                                .data(url)
                                .size(240, 150)
                                .precision(coil.size.Precision.INEXACT)
                                .crossfade(140)
                                .build()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OledSurface)
                            .border(
                                width = if (watchStatus == EpisodeWatchStatus.IN_PROGRESS) 1.dp else 0.8.dp,
                                color = if (watchStatus == EpisodeWatchStatus.IN_PROGRESS) LuxuryGold.copy(alpha = 0.55f) else OledHairline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onPlayEpisode(seriesItem, ep) }
                            .padding(10.dp)
                            .testTag("episode_item_${ep.episodeNum}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Episode Thumbnail with Play / Watched Badge & gold progress bar
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(OledSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            if (epThumbRequest != null) {
                                AsyncImage(
                                    model = epThumbRequest,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.35f))
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = if (isArabic) "تشغيل الحلقة" else "Play Episode",
                                tint = LuxuryGold,
                                modifier = Modifier.size(26.dp)
                            )

                            if (epProgressRatio > 0.02f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(epProgressRatio)
                                            .fillMaxHeight()
                                            .background(LuxuryGold)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Episode Details
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${ep.episodeNum}. ${ep.title}",
                                    color = if (watchStatus == EpisodeWatchStatus.WATCHED) Color.White.copy(alpha = 0.78f) else Color.White,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                val epBadge = ep.quality.ifBlank {
                                    details.quality.ifBlank { seriesItem.quality.ifBlank { seriesItem.resolution } }
                                }
                                ResolutionBadge(resolution = epBadge, isLive = false)
                            }

                            val verifiedEpPlot = TmdbMetadataMatcher.sanitizeSynopsis(ep.plot, ep.title)
                            if (verifiedEpPlot.isNotEmpty()) {
                                val epPlotIsArabic = TmdbMetadataMatcher.containsArabicScript(verifiedEpPlot)
                                Spacer(modifier = Modifier.height(3.dp))
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (epPlotIsArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = verifiedEpPlot,
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start,
                                        style = TextStyle(
                                            textDirection = if (epPlotIsArabic) TextDirection.Rtl else TextDirection.Ltr
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (ep.durationSec > 0) {
                                    Text(
                                        text = if (isArabic) "${ep.durationSec / 60} دقيقة" else "${ep.durationSec / 60}m",
                                        color = LuxuryGoldText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                when (watchStatus) {
                                    EpisodeWatchStatus.WATCHED -> {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(LuxuryGoldBadgeBg)
                                                .border(0.7.dp, LuxuryGold.copy(alpha = 0.6f), RoundedCornerShape(50))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isArabic) "✓ تمت المشاهدة" else "✓ Watched",
                                                color = LuxuryGold,
                                                fontSize = 9.5.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    EpisodeWatchStatus.IN_PROGRESS -> {
                                        val remainingMin = if (epProgress != null && epProgress.durationMs > epProgress.positionMs) {
                                            ((epProgress.durationMs - epProgress.positionMs) / 60_000L).coerceAtLeast(1L)
                                        } else null
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(LuxuryGold.copy(alpha = 0.14f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (remainingMin != null) {
                                                    if (isArabic) "باقي $remainingMin د" else "${remainingMin}m left"
                                                } else {
                                                    if (isArabic) "قيد المشاهدة" else "In Progress"
                                                },
                                                color = LuxuryGoldLight,
                                                fontSize = 9.5.sp,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    EpisodeWatchStatus.UNWATCHED -> {
                                        Text(
                                            text = if (isArabic) "غير مشاهدة" else "Unwatched",
                                            color = TextMuted,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Download Episode button
                        IconButton(onClick = { onDownloadEpisode(seriesItem, ep) }) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = if (isArabic) "تنزيل الحلقة" else "Download Episode",
                                tint = LuxuryGold,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            } else if (isLoading) {
                item(key = "series_episodes_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = LuxuryGold,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // 6. Similar Series Recommendations Row
            if (similarSeries.isNotEmpty()) {
                item(key = "similar_series_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = if (isArabic) "مسلسلات مشابهة" else "More Like This",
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
                            items(similarSeries, key = { it.id }) { sim ->
                                MediaCard(
                                    item = sim,
                                    onClick = { onSeriesClick(sim) },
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
                initialTitle = seriesItem.name,
                initialYear = details.releaseDate.ifBlank { seriesItem.year },
                isSeries = true,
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
