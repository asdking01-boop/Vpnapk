package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.QualityDetector
import com.example.data.model.CardStyle
import com.example.data.model.Category
import com.example.data.model.MediaItem
import com.example.data.model.MediaSortOrder
import com.example.data.model.WatchProgress
import com.example.ui.components.KrasCountBadge
import com.example.ui.components.KrasGoldPrimaryButton
import com.example.ui.components.KrasGoldSearchBar
import com.example.ui.components.KrasTopScreenHeader
import com.example.ui.components.LiquidGlassChip
import com.example.ui.components.MediaCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatAddedDateBadge(timestampMs: Long): String {
    if (timestampMs <= 0L) {
        return "Recently Added"
    }
    val dateStr = try {
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMs))
    } catch (_: Exception) {
        ""
    }
    return if (dateStr.isNotEmpty()) "Added • $dateStr" else "Recently Added"
}

internal fun computeFallbackLatest20(
    items: List<MediaItem>,
    categoryId: String,
    limit: Int = 20
): List<MediaItem> {
    val categoryFiltered = items.filter { item ->
        categoryId == "all" ||
            categoryId == "vod_all" ||
            categoryId == "series_all" ||
            item.categoryId == categoryId ||
            item.categoryName.contains(categoryId, ignoreCase = true)
    }
    val sorted = categoryFiltered.sortedWith(
        compareByDescending<MediaItem> { it.addedTimestamp }
            .thenByDescending { it.streamId }
            .thenBy { it.name.lowercase() }
    )
    val seenIds = HashSet<String>()
    val seenStreamIds = HashSet<Int>()
    val seenTitles = HashSet<String>()
    val result = ArrayList<MediaItem>(limit)
    for (item in sorted) {
        if (!seenIds.add(item.id)) continue
        if (item.streamId > 0 && !seenStreamIds.add(item.streamId)) continue
        val titleKey = "${item.categoryId}_${item.name.trim().lowercase()}"
        if (!seenTitles.add(titleKey)) continue
        result.add(item)
        if (result.size >= limit) break
    }
    return result
}

internal fun computeAvailableYears(
    providedYears: List<String>,
    items: List<MediaItem>,
    latestItems: List<MediaItem>,
    selectedCategoryId: String
): List<String> {
    val fromItems = (items + latestItems)
        .filter { item ->
            selectedCategoryId == "all" ||
                selectedCategoryId == "vod_all" ||
                selectedCategoryId == "series_all" ||
                item.categoryId == selectedCategoryId ||
                item.categoryName.contains(selectedCategoryId, ignoreCase = true)
        }
        .map { it.year.trim() }
    return (providedYears + fromItems)
        .mapNotNull { it.toIntOrNull() }
        .filter { it in 1900..2100 }
        .distinct()
        .sortedDescending()
        .map { it.toString() }
}

internal fun applyMediaSortOrder(
    items: List<MediaItem>,
    sortOrder: MediaSortOrder,
    sortByQuality: Boolean = false
): List<MediaItem> {
    val comparator = when (sortOrder) {
        MediaSortOrder.RECENTLY_ADDED -> compareByDescending<MediaItem> { it.addedTimestamp }
            .thenByDescending { it.streamId }
            .thenBy { it.name.trim().lowercase() }

        MediaSortOrder.YEAR_NEWEST -> compareBy<MediaItem> {
            val yr = it.year.trim().toIntOrNull() ?: 0
            if (yr in 1900..2100) 0 else 1
        }
            .thenByDescending { it.year.trim().toIntOrNull() ?: 0 }
            .thenByDescending { it.addedTimestamp }
            .thenBy { it.name.trim().lowercase() }

        MediaSortOrder.YEAR_OLDEST -> compareBy<MediaItem> {
            val yr = it.year.trim().toIntOrNull() ?: 0
            if (yr in 1900..2100) 0 else 1
        }
            .thenBy { it.year.trim().toIntOrNull() ?: Int.MAX_VALUE }
            .thenByDescending { it.addedTimestamp }
            .thenBy { it.name.trim().lowercase() }

        MediaSortOrder.TITLE_AZ -> compareBy<MediaItem> { it.name.trim().lowercase() }
            .thenByDescending { it.addedTimestamp }

        MediaSortOrder.TITLE_ZA -> compareByDescending<MediaItem> { it.name.trim().lowercase() }
            .thenByDescending { it.addedTimestamp }
    }

    val sorted = items.sortedWith(comparator)
    return if (sortByQuality) {
        QualityDetector.sortMediaByQualityDescending(sorted)
    } else {
        sorted
    }
}

@Composable
fun MoviesScreen(
    movies: List<MediaItem>,
    categories: List<Category>,
    watchHistory: List<WatchProgress>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onMovieClick: (MediaItem) -> Unit,
    cardStyle: CardStyle,
    modifier: Modifier = Modifier,
    totalCount: Int = movies.size,
    latestMoviesForCategory: List<MediaItem> = emptyList(),
    latestMoviesByCategoryMap: Map<String, List<MediaItem>> = emptyMap(),
    availableYears: List<String> = emptyList(),
    onLoadMore: (() -> Unit)? = null,
    onFilterChanged: ((categoryId: String, query: String, minRating: Double, year: String, qualityFilter: String, sortByQuality: Boolean, sortOrder: MediaSortOrder) -> Unit)? = null,
    isArabic: Boolean = true
) {
    var selectedCategoryId by rememberSaveable { mutableStateOf("all") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var minRating by rememberSaveable { mutableStateOf(0.0) }
    var selectedYear by rememberSaveable { mutableStateOf("All") }
    var selectedQualityFilter by rememberSaveable { mutableStateOf("All") }
    var sortByQuality by rememberSaveable { mutableStateOf(false) }
    var selectedSortOrderName by rememberSaveable { mutableStateOf(MediaSortOrder.RECENTLY_ADDED.name) }
    val selectedSortOrder = remember(selectedSortOrderName) {
        try {
            MediaSortOrder.valueOf(selectedSortOrderName)
        } catch (_: Exception) {
            MediaSortOrder.RECENTLY_ADDED
        }
    }
    var showOnlyLatest20 by rememberSaveable { mutableStateOf(false) }
    var showLatest20ViewAllScreen by rememberSaveable { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val qualityFilterOptions = remember { listOf("All", "4K", "FHD", "HD", "SD") }
    val configuration = LocalConfiguration.current
    val isTvOrLargeScreen = configuration.screenWidthDp >= 720

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    val activeCategoryName = remember(selectedCategoryId, categories, isArabic) {
        if (selectedCategoryId == "all" || selectedCategoryId == "vod_all") {
            if (isArabic) "جميع الأفلام" else "All Movies"
        } else {
            categories.find { it.categoryId == selectedCategoryId }?.categoryName
                ?: if (isArabic) "التصنيف المحدد" else "Selected Category"
        }
    }

    LaunchedEffect(
        selectedCategoryId,
        searchQuery,
        minRating,
        selectedYear,
        selectedQualityFilter,
        sortByQuality,
        selectedSortOrder
    ) {
        onFilterChanged?.invoke(
            selectedCategoryId,
            searchQuery,
            minRating,
            selectedYear,
            selectedQualityFilter,
            sortByQuality,
            selectedSortOrder
        )
    }

    val resolvedLatest20Movies = remember(
        latestMoviesForCategory,
        latestMoviesByCategoryMap,
        movies,
        selectedCategoryId
    ) {
        val fromMap = latestMoviesByCategoryMap[selectedCategoryId]
        when {
            !fromMap.isNullOrEmpty() -> fromMap.take(20)
            latestMoviesForCategory.isNotEmpty() -> computeFallbackLatest20(latestMoviesForCategory, selectedCategoryId, 20)
            else -> computeFallbackLatest20(movies, selectedCategoryId, 20)
        }
    }

    val effectiveAvailableYears = remember(
        availableYears,
        movies,
        resolvedLatest20Movies,
        selectedCategoryId
    ) {
        computeAvailableYears(
            providedYears = availableYears,
            items = movies,
            latestItems = resolvedLatest20Movies,
            selectedCategoryId = selectedCategoryId
        )
    }

    val filteredMovies = remember(
        movies,
        resolvedLatest20Movies,
        selectedCategoryId,
        searchQuery,
        minRating,
        selectedYear,
        selectedQualityFilter,
        sortByQuality,
        selectedSortOrder,
        showOnlyLatest20,
        onFilterChanged
    ) {
        val baseSource = if (showOnlyLatest20) {
            resolvedLatest20Movies
        } else if (onFilterChanged != null) {
            applyMediaSortOrder(movies, selectedSortOrder, sortByQuality)
        } else {
            val filtered = movies.filter { movie ->
                val matchCategory = selectedCategoryId == "all" ||
                    selectedCategoryId == "vod_all" ||
                    movie.categoryId == selectedCategoryId ||
                    movie.categoryName.contains(selectedCategoryId, ignoreCase = true)
                val matchSearch = searchQuery.isEmpty() ||
                    movie.name.contains(searchQuery, ignoreCase = true) ||
                    movie.genre.contains(searchQuery, ignoreCase = true)
                val matchRating = movie.rating >= minRating
                val matchYear = selectedYear == "All" || movie.year == selectedYear
                val matchQuality = QualityDetector.matchesQualityFilter(
                    movie.quality.ifBlank { movie.resolution },
                    selectedQualityFilter
                )
                matchCategory && matchSearch && matchRating && matchYear && matchQuality
            }
            applyMediaSortOrder(filtered, selectedSortOrder, sortByQuality)
        }

        if (showOnlyLatest20) {
            val filteredLatest = baseSource.filter { movie ->
                val matchSearch = searchQuery.isEmpty() ||
                    movie.name.contains(searchQuery, ignoreCase = true) ||
                    movie.genre.contains(searchQuery, ignoreCase = true)
                val matchRating = movie.rating >= minRating
                val matchYear = selectedYear == "All" || movie.year == selectedYear
                val matchQuality = QualityDetector.matchesQualityFilter(
                    movie.quality.ifBlank { movie.resolution },
                    selectedQualityFilter
                )
                matchSearch && matchRating && matchYear && matchQuality
            }
            applyMediaSortOrder(filteredLatest, selectedSortOrder, sortByQuality)
        } else {
            baseSource
        }
    }

    LaunchedEffect(gridState.canScrollForward, filteredMovies.size, showOnlyLatest20) {
        if (!showOnlyLatest20) {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= filteredMovies.size - 6 && filteredMovies.isNotEmpty()) {
                onLoadMore?.invoke()
            }
        }
    }

    LaunchedEffect(listState.canScrollForward, filteredMovies.size, showOnlyLatest20) {
        if (!showOnlyLatest20) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= filteredMovies.size - 6 && filteredMovies.isNotEmpty()) {
                onLoadMore?.invoke()
            }
        }
    }

    if (showLatest20ViewAllScreen) {
        BackHandler { showLatest20ViewAllScreen = false }
        Latest20DedicatedGridScreen(
            title = if (isArabic) "أحدث الأفلام المضافة" else "Recently Added Movies",
            categoryLabel = activeCategoryName,
            items = resolvedLatest20Movies,
            cardStyle = cardStyle,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onItemClick = onMovieClick,
            watchHistory = watchHistory,
            onBack = { showLatest20ViewAllScreen = false },
            screenTestTag = "latest_movies_grid_screen",
            isArabic = isArabic
        )
        return
    }

    val hasActiveExtraFilter = minRating > 0.0 ||
        selectedYear != "All" ||
        selectedQualityFilter != "All" ||
        sortByQuality ||
        selectedSortOrder != MediaSortOrder.RECENTLY_ADDED ||
        showOnlyLatest20

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("movies_screen")
    ) {
        // Unified Pure Black & Luxury Gold Header
        KrasTopScreenHeader(
            title = if (isArabic) "أفلام" else "Movies",
            count = totalCount.coerceAtLeast(filteredMovies.size),
            actions = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (hasActiveExtraFilter) LuxuryGold else OledSurface)
                        .border(0.8.dp, if (hasActiveExtraFilter) LuxuryGold else OledHairline, CircleShape)
                        .clickable { showFilterDialog = true }
                        .testTag("movies_filter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = if (isArabic) "تصفية وترتيب" else "Filter & Sort",
                        tint = if (hasActiveExtraFilter) KrasOnGold else LuxuryGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        // Search Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            KrasGoldSearchBar(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = if (isArabic) "ابحث في الأفلام، التصنيفات..." else "Search movies, genres...",
                modifier = Modifier.testTag("movies_search_input")
            )
        }

        // Category Chips Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "cat_all_movies") {
                LiquidGlassChip(
                    text = if (isArabic) "الكل" else "All Movies",
                    isSelected = selectedCategoryId == "all",
                    onClick = { selectedCategoryId = "all" },
                    activeColor = LuxuryGold
                )
            }

            items(categories.filter { !it.categoryId.equals("vod_all", ignoreCase = true) }, key = { it.categoryId }) { cat ->
                LiquidGlassChip(
                    text = cat.categoryName,
                    isSelected = selectedCategoryId == cat.categoryId,
                    onClick = { selectedCategoryId = cat.categoryId },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movie_category_chip_${cat.categoryId}")
                )
            }
        }

        // Sort Selector + Release Year Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("movies_year_filter_row")
        ) {
            item(key = "movies_sort_selector") {
                Box {
                    LiquidGlassChip(
                        text = if (isArabic) "ترتيب: ${selectedSortOrder.shortLabel} ▾" else "Sort: ${selectedSortOrder.shortLabel} ▾",
                        isSelected = selectedSortOrder != MediaSortOrder.RECENTLY_ADDED,
                        onClick = { showSortMenu = true },
                        activeColor = LuxuryGold,
                        modifier = Modifier.testTag("movies_sort_order_chip")
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier
                            .background(OledSurfaceElevated)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(8.dp))
                    ) {
                        MediaSortOrder.entries.forEach { orderOption ->
                            val isCurrent = selectedSortOrder == orderOption
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = LuxuryGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = orderOption.label,
                                            color = if (isCurrent) LuxuryGold else Color.White,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    }
                                },
                                onClick = {
                                    selectedSortOrderName = orderOption.name
                                    showSortMenu = false
                                },
                                modifier = Modifier.testTag("movies_sort_option_${orderOption.name}")
                            )
                        }
                    }
                }
            }

            item(key = "year_all_movies") {
                LiquidGlassChip(
                    text = if (isArabic) "كل السنوات" else "All Years",
                    isSelected = selectedYear == "All",
                    onClick = { selectedYear = "All" },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movies_year_chip_All")
                )
            }

            items(effectiveAvailableYears, key = { "yr_$it" }) { yr ->
                LiquidGlassChip(
                    text = yr,
                    isSelected = selectedYear == yr,
                    onClick = { selectedYear = if (selectedYear == yr) "All" else yr },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movies_year_chip_$yr")
                )
            }
        }

        // Recently Added (20) + Quality Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("movies_quality_filter_row")
        ) {
            item(key = "latest_20_movies_chip") {
                LiquidGlassChip(
                    text = if (isArabic) "★ أحدث الإضافات (20)" else "★ Recently Added (20)",
                    isSelected = showOnlyLatest20,
                    onClick = { showOnlyLatest20 = !showOnlyLatest20 },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movies_latest_20_chip")
                )
            }

            items(qualityFilterOptions, key = { "q_$it" }) { qOpt ->
                val isSelected = selectedQualityFilter == qOpt
                LiquidGlassChip(
                    text = if (qOpt == "All") (if (isArabic) "كل الجودات" else "All Quality") else qOpt,
                    isSelected = isSelected,
                    onClick = { selectedQualityFilter = qOpt },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movies_quality_chip_$qOpt")
                )
            }

            item(key = "sort_by_quality") {
                LiquidGlassChip(
                    text = if (sortByQuality) {
                        if (isArabic) "أولوية الجودة ↓" else "Quality Priority ↓"
                    } else {
                        if (isArabic) "أولوية الجودة" else "Quality Priority"
                    },
                    isSelected = sortByQuality,
                    onClick = { sortByQuality = !sortByQuality },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("movies_sort_by_quality_chip")
                )
            }
        }

        // Results Summary + Reset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val yearSuffix = if (selectedYear != "All") " • $selectedYear" else ""
            Text(
                text = if (showOnlyLatest20) {
                    if (isArabic) "أحدث الإضافات (${filteredMovies.size}) في $activeCategoryName$yearSuffix"
                    else "Recently Added (${filteredMovies.size}) in $activeCategoryName$yearSuffix"
                } else {
                    if (isArabic) "${totalCount.coerceAtLeast(filteredMovies.size)} فيلم في $activeCategoryName$yearSuffix"
                    else "${totalCount.coerceAtLeast(filteredMovies.size)} Movies in $activeCategoryName$yearSuffix • ${selectedSortOrder.label}"
                },
                color = LuxuryGoldText,
                fontSize = 12.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (hasActiveExtraFilter) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "إعادة ضبط" else "Reset",
                    color = LuxuryGold,
                    fontSize = 12.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable {
                            minRating = 0.0
                            selectedYear = "All"
                            selectedQualityFilter = "All"
                            sortByQuality = false
                            selectedSortOrderName = MediaSortOrder.RECENTLY_ADDED.name
                            showOnlyLatest20 = false
                        }
                        .testTag("movies_clear_filters_button")
                )
            }
        }

        // Content Grid / List
        if (filteredMovies.isEmpty() && resolvedLatest20Movies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(OledSurface)
                        .border(0.8.dp, OledHairline, RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Text(
                        text = if (isArabic) "لا توجد أفلام مطابقة للبحث" else "No movies match your filter",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isArabic) "جرّب تغيير البحث أو التصنيف أو سنة الإصدار" else "Try clearing your search, release year, or category filter",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            val minGridColWidth = when {
                cardStyle == CardStyle.WIDE -> if (isTvOrLargeScreen) 210.dp else 180.dp
                isTvOrLargeScreen -> 142.dp
                else -> 118.dp
            }

            if (cardStyle == CardStyle.COMPACT) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (resolvedLatest20Movies.isNotEmpty() && searchQuery.isEmpty() && !showOnlyLatest20) {
                        item(key = "latest_20_movies_carousel_header") {
                            Latest20CarouselSection(
                                sectionTitle = if (isArabic) "أحدث الإضافات" else "Recently Added",
                                categoryLabel = activeCategoryName,
                                items = resolvedLatest20Movies,
                                isFavorite = isFavorite,
                                onToggleFavorite = onToggleFavorite,
                                onItemClick = onMovieClick,
                                watchHistory = watchHistory,
                                onViewAllClick = { showLatest20ViewAllScreen = true },
                                carouselTestTag = "latest_movies_carousel",
                                viewAllTestTag = "latest_movies_view_all",
                                isArabic = isArabic
                            )
                        }

                        item(key = "complete_library_header_compact") {
                            CompleteCategoryLibraryHeader(
                                categoryLabel = activeCategoryName,
                                sortLabel = selectedSortOrder.label,
                                selectedYear = selectedYear,
                                isArabic = isArabic
                            )
                        }
                    }

                    items(filteredMovies, key = { it.id }) { movie ->
                        MediaCard(
                            item = movie,
                            onClick = { onMovieClick(movie) },
                            cardStyle = CardStyle.COMPACT,
                            isFavorite = isFavorite(movie.id),
                            onToggleFavorite = { onToggleFavorite(movie) },
                            watchProgress = watchHistory.find { it.mediaId == movie.id }
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = minGridColWidth),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (resolvedLatest20Movies.isNotEmpty() && searchQuery.isEmpty() && !showOnlyLatest20) {
                        item(
                            key = "latest_20_movies_carousel_span",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Latest20CarouselSection(
                                sectionTitle = if (isArabic) "أحدث الإضافات" else "Recently Added",
                                categoryLabel = activeCategoryName,
                                items = resolvedLatest20Movies,
                                isFavorite = isFavorite,
                                onToggleFavorite = onToggleFavorite,
                                onItemClick = onMovieClick,
                                watchHistory = watchHistory,
                                onViewAllClick = { showLatest20ViewAllScreen = true },
                                carouselTestTag = "latest_movies_carousel",
                                viewAllTestTag = "latest_movies_view_all",
                                isArabic = isArabic
                            )
                        }

                        item(
                            key = "complete_library_header_span",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            CompleteCategoryLibraryHeader(
                                categoryLabel = activeCategoryName,
                                sortLabel = selectedSortOrder.label,
                                selectedYear = selectedYear,
                                isArabic = isArabic
                            )
                        }
                    }

                    items(filteredMovies, key = { it.id }) { movie ->
                        MediaCard(
                            item = movie,
                            onClick = { onMovieClick(movie) },
                            cardStyle = cardStyle,
                            isFavorite = isFavorite(movie.id),
                            onToggleFavorite = { onToggleFavorite(movie) },
                            watchProgress = watchHistory.find { it.mediaId == movie.id }
                        )
                    }
                }
            }
        }
    }

    // Luxury Black & Gold Filter & Sort Dialog
    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = {
                Text(
                    text = if (isArabic) "تصفية وترتيب الأفلام" else "Sort & Filter Movies",
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        if (isArabic) "ترتيب حسب:" else "Sort Order:",
                        color = LuxuryGoldText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MediaSortOrder.entries.forEach { orderOpt ->
                            val isSel = selectedSortOrder == orderOpt
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) LuxuryGold else OledSurface)
                                    .border(0.8.dp, if (isSel) LuxuryGold else OledHairline, RoundedCornerShape(12.dp))
                                    .clickable { selectedSortOrderName = orderOpt.name }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = orderOpt.label,
                                    color = if (isSel) KrasOnGold else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium
                                )
                                if (isSel) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = KrasOnGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        if (isArabic) "سنة الإصدار:" else "Release Year:",
                        color = LuxuryGoldText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val yearDialogOptions = listOf("All") + effectiveAvailableYears.ifEmpty {
                            listOf("2026", "2025", "2024", "2023")
                        }
                        items(yearDialogOptions, key = { "dlg_yr_$it" }) { yr ->
                            val isSel = selectedYear == yr
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSel) LuxuryGold else OledSurface)
                                    .border(0.8.dp, if (isSel) LuxuryGold else OledHairline, RoundedCornerShape(50))
                                    .clickable { selectedYear = yr }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (yr == "All") (if (isArabic) "الكل" else "All Years") else yr,
                                    color = if (isSel) KrasOnGold else Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        if (isArabic) "الحد الأدنى للتقييم:" else "Minimum Rating:",
                        color = LuxuryGoldText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.0 to (if (isArabic) "الكل" else "All"), 7.0 to "★ 7+", 8.0 to "★ 8+", 9.0 to "★ 9+").forEach { (rating, label) ->
                            val isSel = minRating == rating
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSel) LuxuryGold else OledSurface)
                                    .border(0.8.dp, if (isSel) LuxuryGold else OledHairline, RoundedCornerShape(50))
                                    .clickable { minRating = rating }
                                    .padding(horizontal = 11.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (isSel) KrasOnGold else Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "تطبيق" else "Apply",
                    onClick = { showFilterDialog = false },
                    height = 42.dp
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    minRating = 0.0
                    selectedYear = "All"
                    selectedQualityFilter = "All"
                    sortByQuality = false
                    selectedSortOrderName = MediaSortOrder.RECENTLY_ADDED.name
                    showFilterDialog = false
                }) {
                    Text(if (isArabic) "إعادة ضبط" else "Reset", color = TextSecondary)
                }
            },
            containerColor = OledSurfaceElevated
        )
    }
}

@Composable
internal fun CompleteCategoryLibraryHeader(
    categoryLabel: String,
    sortLabel: String,
    selectedYear: String,
    isArabic: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (selectedYear == "All") {
                if (isArabic) "المكتبة الكاملة • $categoryLabel" else "Complete Library • $categoryLabel"
            } else {
                if (isArabic) "المكتبة الكاملة • $categoryLabel ($selectedYear)" else "Complete Library • $categoryLabel ($selectedYear)"
            },
            color = Color.White,
            fontSize = 15.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = sortLabel,
            color = LuxuryGold,
            fontSize = 11.5.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun Latest20CarouselSection(
    sectionTitle: String,
    categoryLabel: String,
    items: List<MediaItem>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    watchHistory: List<WatchProgress>,
    onViewAllClick: () -> Unit,
    carouselTestTag: String,
    viewAllTestTag: String,
    isArabic: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(OledSurface)
            .border(0.8.dp, OledHairline, RoundedCornerShape(18.dp))
            .padding(vertical = 12.dp)
            .testTag(carouselTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = LuxuryGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$sectionTitle • $categoryLabel",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    KrasCountBadge(count = items.size)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isArabic) "أحدث ${items.size} إضافة • الأحدث أولاً" else "Latest ${items.size} added • Newest additions first",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(LuxuryGoldBadgeBg)
                    .border(0.8.dp, LuxuryGold.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable(onClick = onViewAllClick)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
                    .testTag(viewAllTestTag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "عرض الكل" else "View All",
                    color = LuxuryGold,
                    fontSize = 11.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (isArabic) "عرض الكل" else "View All",
                    tint = LuxuryGold,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(items, key = { _, item -> "latest_${item.id}" }) { index, item ->
                Latest20PosterItem(
                    rank = index + 1,
                    item = item,
                    isFavorite = isFavorite(item.id),
                    onToggleFavorite = { onToggleFavorite(item) },
                    watchProgress = watchHistory.find { it.mediaId == item.id },
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

@Composable
internal fun Latest20PosterItem(
    rank: Int,
    item: MediaItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    watchProgress: WatchProgress?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(135.dp)
            .testTag("latest_20_item_${item.id}")
    ) {
        Box {
            MediaCard(
                item = item,
                onClick = onClick,
                cardStyle = CardStyle.POSTER,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                watchProgress = watchProgress
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp, start = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LuxuryGold)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "#$rank",
                    color = KrasOnGold,
                    fontSize = 10.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Black
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = LuxuryGoldText,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = formatAddedDateBadge(item.addedTimestamp),
                color = TextSecondary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun Latest20DedicatedGridScreen(
    title: String,
    categoryLabel: String,
    items: List<MediaItem>,
    cardStyle: CardStyle,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    watchHistory: List<WatchProgress>,
    onBack: () -> Unit,
    screenTestTag: String,
    isArabic: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag(screenTestTag)
    ) {
        KrasTopScreenHeader(
            title = title,
            subtitle = categoryLabel,
            count = items.size,
            leadingContent = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(OledSurface)
                        .border(0.8.dp, OledHairline, CircleShape)
                        .testTag("latest_20_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isArabic) "رجوع" else "Back",
                        tint = Color.White
                    )
                }
            }
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (cardStyle == CardStyle.WIDE) 180.dp else 118.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(items, key = { _, item -> "grid_latest_${item.id}" }) { index, item ->
                Column {
                    Box {
                        MediaCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            cardStyle = cardStyle,
                            isFavorite = isFavorite(item.id),
                            onToggleFavorite = { onToggleFavorite(item) },
                            watchProgress = watchHistory.find { it.mediaId == item.id }
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 8.dp, start = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LuxuryGold)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "#${index + 1}",
                                color = KrasOnGold,
                                fontSize = 10.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatAddedDateBadge(item.addedTimestamp),
                        color = TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
