package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.TmdbMetadataMatcher
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.LuxuryGoldText
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextMuted

/**
 * Reusable Overview section for Movie and TV Series Details screens.
 *
 * Behavior:
 * - Displays the verified real plot synopsis with a Read More / Read Less toggle for long descriptions.
 * - Automatically applies proper RTL layout & text alignment whenever the synopsis is in Arabic.
 * - Shows a subtle loading indicator while fetching details if no verified plot is available yet.
 * - Never displays invented or generic placeholder text; shows "Story synopsis not available"
 *   (Arabic: "ملخص القصة غير متوفر") when no verified synopsis exists.
 */
@Composable
fun DetailsOverviewSection(
    itemKey: String,
    mediaTitle: String,
    sectionTitle: String,
    plot: String,
    isLoading: Boolean,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
    collapsedMaxLines: Int = 4
) {
    val verifiedPlot = remember(plot, mediaTitle) {
        TmdbMetadataMatcher.sanitizeSynopsis(plot, mediaTitle)
    }
    val plotIsArabic = remember(verifiedPlot) {
        TmdbMetadataMatcher.containsArabicScript(verifiedPlot)
    }

    var isExpanded by remember(itemKey) { mutableStateOf(false) }
    var hasOverflow by remember(itemKey, verifiedPlot) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Text(
            text = sectionTitle,
            color = com.example.ui.theme.LuxuryGoldText,
            fontSize = 15.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        when {
            verifiedPlot.isNotEmpty() -> {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (plotIsArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = verifiedPlot,
                            color = Color(0xFFD2D4DB),
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            style = TextStyle(
                                textDirection = if (plotIsArabic) TextDirection.Rtl else TextDirection.Ltr
                            ),
                            onTextLayout = { layoutResult ->
                                if (!isExpanded) {
                                    hasOverflow = layoutResult.hasVisualOverflow || layoutResult.lineCount > collapsedMaxLines
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overview_text")
                        )

                        val showReadMoreToggle = hasOverflow || isExpanded || verifiedPlot.length > 220
                        if (showReadMoreToggle) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clickable { isExpanded = !isExpanded }
                                    .padding(top = 6.dp, bottom = 4.dp)
                                    .testTag("overview_read_more_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (isExpanded) {
                                        if (isArabic) "عرض أقل" else "Show less"
                                    } else {
                                        if (isArabic) "عرض المزيد" else "Show more"
                                    },
                                    color = com.example.ui.theme.LuxuryGold,
                                    fontSize = 14.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            isLoading -> {
                Row(
                    modifier = Modifier
                        .padding(vertical = 6.dp)
                        .testTag("overview_loading_indicator"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = com.example.ui.theme.LuxuryGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isArabic) "جاري تحميل ملخص القصة..." else "Loading story synopsis...",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }

            else -> {
                Text(
                    text = if (isArabic) "ملخص القصة غير متوفر" else "Story synopsis not available",
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    lineHeight = 20.sp,
                    modifier = Modifier.testTag("overview_unavailable_text")
                )
            }
        }
    }
}
