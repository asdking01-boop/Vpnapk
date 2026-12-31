package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChannelNameNormalizer
import com.example.data.model.CardStyle
import com.example.data.model.LiveChannelOrder
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.ui.components.KrasCountBadge
import com.example.ui.components.KrasGoldChip
import com.example.ui.components.KrasGoldSearchBar
import com.example.ui.components.KrasTopScreenHeader
import com.example.ui.components.MediaCard
import com.example.ui.theme.*

@Composable
fun SearchScreen(
    allMedia: List<MediaItem>,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (MediaItem) -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    liveChannelOrder: LiveChannelOrder = LiveChannelOrder.SMART,
    onSearchQueryChanged: ((String) -> Unit)? = null,
    isArabic: Boolean = true
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf("All") }
    val tabs = listOf("All", "Movies", "Series", "Live TV")
    val gridState = rememberLazyGridState()

    LaunchedEffect(query, liveChannelOrder) {
        onSearchQueryChanged?.invoke(query)
    }

    val searchResults = remember(allMedia, query, selectedTab, liveChannelOrder, onSearchQueryChanged) {
        val baseFiltered = allMedia.filter { item ->
            val matchQuery = onSearchQueryChanged != null || query.isBlank() ||
                item.name.contains(query, ignoreCase = true) ||
                item.genre.contains(query, ignoreCase = true) ||
                item.plot.contains(query, ignoreCase = true) ||
                item.categoryName.contains(query, ignoreCase = true)

            val matchTab = when (selectedTab) {
                "Movies" -> item.type == MediaType.MOVIE
                "Series" -> item.type == MediaType.SERIES
                "Live TV" -> item.type == MediaType.LIVE
                else -> true
            }

            matchQuery && matchTab
        }

        if (onSearchQueryChanged != null) {
            baseFiltered
        } else {
            val nonLive = baseFiltered.filter { it.type != MediaType.LIVE }
            val live = ChannelNameNormalizer.sortMediaItems(
                baseFiltered.filter { it.type == MediaType.LIVE },
                liveChannelOrder
            )
            when (selectedTab) {
                "Live TV" -> live
                "Movies", "Series" -> nonLive
                else -> nonLive + live
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .navigationBarsPadding()
            .testTag("search_screen")
    ) {
        KrasTopScreenHeader(
            title = if (isArabic) "البحث" else "Search",
            count = searchResults.size,
            leadingContent = {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(OledSurface)
                        .border(0.8.dp, OledHairline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isArabic) "رجوع" else "Back",
                        tint = Color.White
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            KrasGoldSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = if (isArabic) "ابحث بالاسم، التصنيف، الممثل أو القناة..." else "Search by title, genre, actor...",
                modifier = Modifier.testTag("search_query_input")
            )
        }

        // Filter Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { tab ->
                val isSel = selectedTab == tab
                val label = if (isArabic) {
                    when (tab) {
                        "All" -> "الكل"
                        "Movies" -> "أفلام"
                        "Series" -> "مسلسلات"
                        "Live TV" -> "البث المباشر"
                        else -> tab
                    }
                } else tab
                KrasGoldChip(
                    label = label,
                    selected = isSel,
                    onClick = { selectedTab = tab }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isArabic) "نتائج البحث" else "Search Results",
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold
            )
            KrasCountBadge(count = searchResults.size)
        }

        if (searchResults.isEmpty()) {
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
                        .padding(horizontal = 28.dp, vertical = 26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = LuxuryGoldMuted,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isArabic) "لا توجد نتائج لـ \"$query\"" else "No results for \"$query\"",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isArabic) "جرّب البحث باسم فيلم أو مسلسل أو قناة مباشرة" else "Try searching for movie titles, shows, or channels",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 124.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(searchResults, key = { it.id }) { item ->
                    MediaCard(
                        item = item,
                        onClick = { onMediaClick(item) },
                        cardStyle = CardStyle.POSTER,
                        isFavorite = isFavorite(item.id),
                        onToggleFavorite = { onToggleFavorite(item) }
                    )
                }
            }
        }
    }
}
