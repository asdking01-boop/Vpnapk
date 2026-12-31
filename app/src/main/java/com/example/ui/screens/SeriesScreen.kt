package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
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
import com.example.ui.components.KrasGoldPrimaryButton
import com.example.ui.components.KrasGoldSearchBar
import com.example.ui.components.KrasTopScreenHeader
import com.example.ui.components.LiquidGlassChip
import com.example.ui.components.MediaCard
import com.example.ui.theme.*

@Composable
fun SeriesScreen(
    seriesList: List<MediaItem>,
    categories: List<Category>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onSeriesClick: (MediaItem) -> Unit,
    cardStyle: CardStyle,
    modifier: Modifier = Modifier,
    totalCount: Int = seriesList.size,
    latestSeriesForCategory: List<MediaItem> = emptyList(),
    latestSeriesByCategoryMap: Map<String, List<MediaItem>> = emptyMap(),
    availableYears: List<String> = emptyList(),
    watchHistory: List<WatchProgress> = emptyList(),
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

    val gridState = rememberLazyGridState()
    val qualityFilterOptions = remember { listOf("All", "4K", "FHD", "HD", "SD") }
    val configuration = LocalConfiguration.current
    val isTvOrLargeScreen = configuration.screenWidthDp >= 720

    val activeCategoryName = remember(selectedCategoryId, categories, isArabic) {
        if (selectedCategoryId == "all" || selectedCategoryId == "series_all") {
            if (isArabic) "جميع المسلسلات" else "All TV Series"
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

    val resolvedLatest20Series = remember(
        latestSeriesForCategory,
        latestSeriesByCategoryMap,
        seriesList,
        selectedCategoryId
    ) {
        val fromMap = latestSeriesByCategoryMap[selectedCategoryId]
        when {
            !fromMap.isNullOrEmpty() -> fromMap.take(20)
            latestSeriesForCategory.isNotEmpty() -> computeFallbackLatest20(latestSeriesForCategory, selectedCategoryId, 20)
            else -> computeFallbackLatest20(seriesList, selectedCategoryId, 20)
        }
    }

    val effectiveAvailableYears = remember(
        availableYears,
        seriesList,
        resolvedLatest20Series,
        selectedCategoryId
    ) {
        computeAvailableYears(
            providedYears = availableYears,
            items = seriesList,
            latestItems = resolvedLatest20Series,
            selectedCategoryId = selectedCategoryId
        )
    }

    val filteredSeries = remember(
        seriesList,
        resolvedLatest20Series,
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
            resolvedLatest20Series
        } else if (onFilterChanged != null) {
            applyMediaSortOrder(seriesList, selectedSortOrder, sortByQuality)
        } else {
            val filtered = seriesList.filter { s ->
                val matchCat = selectedCategoryId == "all" ||
                    selectedCategoryId == "series_all" ||
                    s.categoryId == selectedCategoryId ||
                    s.categoryName.contains(selectedCategoryId, ignoreCase = true)
                val matchSearch = searchQuery.isEmpty() ||
                    s.name.contains(searchQuery, ignoreCase = true) ||
                    s.genre.contains(searchQuery, ignoreCase = true)
                val matchRating = s.rating >= minRating
                val matchYear = selectedYear == "All" || s.year == selectedYear
                val matchQuality = QualityDetector.matchesQualityFilter(
                    s.quality.ifBlank { s.resolution },
                    selectedQualityFilter
                )
                matchCat && matchSearch && matchRating && matchYear && matchQuality
            }
            applyMediaSortOrder(filtered, selectedSortOrder, sortByQuality)
        }

        if (showOnlyLatest20) {
            val filteredLatest = baseSource.filter { s ->
                val matchSearch = searchQuery.isEmpty() ||
                    s.name.contains(searchQuery, ignoreCase = true) ||
                    s.genre.contains(searchQuery, ignoreCase = true)
                val matchRating = s.rating >= minRating
                val matchYear = selectedYear == "All" || s.year == selectedYear
                val matchQuality = QualityDetector.matchesQualityFilter(
                    s.quality.ifBlank { s.resolution },
                    selectedQualityFilter
                )
                matchSearch && matchRating && matchYear && matchQuality
            }
            applyMediaSortOrder(filteredLatest, selectedSortOrder, sortByQuality)
        } else {
            baseSource
        }
    }

    LaunchedEffect(gridState.canScrollForward, filteredSeries.size, showOnlyLatest20) {
        if (!showOnlyLatest20) {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= filteredSeries.size - 6 && filteredSeries.isNotEmpty()) {
                onLoadMore?.invoke()
            }
        }
    }

    if (showLatest20ViewAllScreen) {
        BackHandler { showLatest20ViewAllScreen = false }
        Latest20DedicatedGridScreen(
            title = if (isArabic) "أحدث المسلسلات المضافة" else "Recently Added Series",
            categoryLabel = activeCategoryName,
            items = resolvedLatest20Series,
            cardStyle = cardStyle,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onItemClick = onSeriesClick,
            watchHistory = watchHistory,
            onBack = { showLatest20ViewAllScreen = false },
            screenTestTag = "latest_series_grid_screen",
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
            .testTag("series_screen")
    ) {
        // Unified Pure Black & Luxury Gold Header
        KrasTopScreenHeader(
            title = if (isArabic) "مسلسلات" else "Series",
            count = totalCount.coerceAtLeast(filteredSeries.size),
            actions = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (hasActiveExtraFilter) LuxuryGold else OledSurface)
                        .border(0.8.dp, if (hasActiveExtraFilter) LuxuryGold else OledHairline, CircleShape)
                        .clickable { showFilterDialog = true }
                        .testTag("series_filter_button"),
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
                placeholder = if (isArabic) "ابحث في المسلسلات والمواسم..." else "Search TV Series, seasons...",
                modifier = Modifier.testTag("series_search_input")
            )
        }

        // Category Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "cat_all_series") {
                LiquidGlassChip(
                    text = if (isArabic) "الكل" else "All TV Series",
                    isSelected = selectedCategoryId == "all",
                    onClick = { selectedCategoryId = "all" },
                    activeColor = LuxuryGold
                )
            }

            items(categories.filter { !it.categoryId.equals("series_all", ignoreCase = true) }, key = { it.categoryId }) { cat ->
                LiquidGlassChip(
                    text = cat.categoryName,
                    isSelected = selectedCategoryId == cat.categoryId,
                    onClick = { selectedCategoryId = cat.categoryId },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("series_category_chip_${cat.categoryId}")
                )
            }
        }

        // Sort Selector + Release Year Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("series_year_filter_row")
        ) {
            item(key = "series_sort_selector") {
                Box {
                    LiquidGlassChip(
                        text = if (isArabic) "ترتيب: ${selectedSortOrder.shortLabel} ▾" else "Sort: ${selectedSortOrder.shortLabel} ▾",
                        isSelected = selectedSortOrder != MediaSortOrder.RECENTLY_ADDED,
                        onClick = { showSortMenu = true },
                        activeColor = LuxuryGold,
                        modifier = Modifier.testTag("series_sort_order_chip")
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
                                modifier = Modifier.testTag("series_sort_option_${orderOption.name}")
                            )
                        }
                    }
                }
            }

            item(key = "year_all_series") {
                LiquidGlassChip(
                    text = if (isArabic) "كل السنوات" else "All Years",
                    isSelected = selectedYear == "All",
                    onClick = { selectedYear = "All" },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("series_year_chip_All")
                )
            }

            items(effectiveAvailableYears, key = { "yr_$it" }) { yr ->
                LiquidGlassChip(
                    text = yr,
                    isSelected = selectedYear == yr,
                    onClick = { selectedYear = if (selectedYear == yr) "All" else yr },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("series_year_chip_$yr")
                )
            }
        }

        // Recently Added 20 + Quality Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("series_quality_filter_row")
        ) {
            item(key = "latest_20_series_chip") {
                LiquidGlassChip(
                    text = if (isArabic) "★ أحدث الإضافات (20)" else "★ Recently Added (20)",
                    isSelected = showOnlyLatest20,
                    onClick = { showOnlyLatest20 = !showOnlyLatest20 },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("series_latest_20_chip")
                )
            }

            items(qualityFilterOptions, key = { "q_$it" }) { qOpt ->
                val isSelected = selectedQualityFilter == qOpt
                LiquidGlassChip(
                    text = if (qOpt == "All") (if (isArabic) "كل الجودات" else "All Quality") else qOpt,
                    isSelected = isSelected,
                    onClick = { selectedQualityFilter = qOpt },
                    activeColor = LuxuryGold,
                    modifier = Modifier.testTag("series_quality_chip_$qOpt")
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
                    modifier = Modifier.testTag("series_sort_by_quality_chip")
                )
            }
        }

        // Count + Clear Filters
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
                    if (isArabic) "أحدث الإضافات (${filteredSeries.size}) في $activeCategoryName$yearSuffix"
                    else "Recently Added (${filteredSeries.size}) in $activeCategoryName$yearSuffix"
                } else {
                    if (isArabic) "${totalCount.coerceAtLeast(filteredSeries.size)} مسلسل في $activeCategoryName$yearSuffix"
                    else "${totalCount.coerceAtLeast(filteredSeries.size)} Shows in $activeCategoryName$yearSuffix • ${selectedSortOrder.label}"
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
                        .testTag("series_clear_filters_button")
                )
            }
        }

        val minGridColWidth = when {
            cardStyle == CardStyle.WIDE -> if (isTvOrLargeScreen) 210.dp else 180.dp
            isTvOrLargeScreen -> 142.dp
            else -> 118.dp
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = minGridColWidth),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (resolvedLatest20Series.isNotEmpty() && searchQuery.isEmpty() && !showOnlyLatest20) {
                item(
                    key = "latest_20_series_carousel_span",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Latest20CarouselSection(
                        sectionTitle = if (isArabic) "أحدث الإضافات" else "Recently Added",
                        categoryLabel = activeCategoryName,
                        items = resolvedLatest20Series,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onItemClick = onSeriesClick,
                        watchHistory = watchHistory,
                        onViewAllClick = { showLatest20ViewAllScreen = true },
                        carouselTestTag = "latest_series_carousel",
                        viewAllTestTag = "latest_series_view_all",
                        isArabic = isArabic
                    )
                }

                item(
                    key = "complete_series_library_header_span",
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

            items(filteredSeries, key = { it.id }) { s ->
                MediaCard(
                    item = s,
                    onClick = { onSeriesClick(s) },
                    cardStyle = cardStyle,
                    isFavorite = isFavorite(s.id),
                    onToggleFavorite = { onToggleFavorite(s) }
                )
            }
        }
    }

    // Luxury Black & Gold Filter & Sort Dialog
    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = {
                Text(
                    text = if (isArabic) "تصفية وترتيب المسلسلات" else "Sort & Filter TV Series",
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
                        items(yearDialogOptions, key = { "dlg_ser_yr_$it" }) { yr ->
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
