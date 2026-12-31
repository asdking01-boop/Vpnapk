package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.LuxuryGoldMuted
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledHairline
import com.example.ui.theme.OutfitFontFamily

enum class NavScreen {
    HOME, MOVIES, SERIES, REELS, LIVE_TV, SETTINGS
}

/**
 * Mandatory 5-item Pure Black & Luxury Gold Bottom Navigation Bar for KRAS TV:
 * 1. Home – الرئيسية (House)
 * 2. Live TV – البث المباشر (Television)
 * 3. Movies – أفلام (Clapperboard)
 * 4. Series – مسلسلات (Play / Film)
 * 5. More – المزيد (Three horizontal dots)
 *
 * Equally spaced, full RTL/LTR support, smooth spring selection animation,
 * and safe Android navigation bar insets.
 */
@Composable
fun BottomNavBar(
    currentScreen: NavScreen,
    onScreenSelected: (NavScreen) -> Unit,
    modifier: Modifier = Modifier,
    isArabic: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OledBlack)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("bottom_nav_bar")
    ) {
        HorizontalDivider(
            thickness = 0.8.dp,
            color = OledHairline
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Home – الرئيسية
            GoldOledNavItem(
                label = if (isArabic) "الرئيسية" else "Home",
                tagKey = "home",
                isSelected = currentScreen == NavScreen.HOME,
                onClick = { onScreenSelected(NavScreen.HOME) },
                modifier = Modifier.weight(1f),
                icon = { _, color ->
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = if (isArabic) "الرئيسية" else "Home",
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                }
            )

            // 2. Live TV – البث المباشر
            GoldOledNavItem(
                label = if (isArabic) "البث المباشر" else "Live TV",
                tagKey = "live_tv",
                isSelected = currentScreen == NavScreen.LIVE_TV,
                onClick = { onScreenSelected(NavScreen.LIVE_TV) },
                modifier = Modifier.weight(1f),
                icon = { isSel, color ->
                    LiveTvCustomIcon(color = color, isSelected = isSel)
                }
            )

            // 3. Movies – أفلام
            GoldOledNavItem(
                label = if (isArabic) "أفلام" else "Movies",
                tagKey = "movies",
                isSelected = currentScreen == NavScreen.MOVIES,
                onClick = { onScreenSelected(NavScreen.MOVIES) },
                modifier = Modifier.weight(1f),
                icon = { isSel, color ->
                    MovieCustomIcon(color = color, isSelected = isSel)
                }
            )

            // 4. Series – مسلسلات
            GoldOledNavItem(
                label = if (isArabic) "مسلسلات" else "Series",
                tagKey = "series",
                isSelected = currentScreen == NavScreen.SERIES,
                onClick = { onScreenSelected(NavScreen.SERIES) },
                modifier = Modifier.weight(1f),
                icon = { _, color ->
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = if (isArabic) "مسلسلات" else "Series",
                        tint = color,
                        modifier = Modifier.size(26.dp)
                    )
                }
            )

            // 5. More – المزيد
            GoldOledNavItem(
                label = if (isArabic) "المزيد" else "More",
                tagKey = "settings",
                isSelected = currentScreen == NavScreen.SETTINGS,
                onClick = { onScreenSelected(NavScreen.SETTINGS) },
                modifier = Modifier.weight(1f),
                icon = { _, color ->
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = if (isArabic) "المزيد" else "More",
                        tint = color,
                        modifier = Modifier.size(25.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun GoldOledNavItem(
    label: String,
    tagKey: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (isSelected: Boolean, color: Color) -> Unit
) {
    val iconColor by animateColorAsState(
        targetValue = if (isSelected) LuxuryGold else LuxuryGoldMuted,
        animationSpec = tween(200),
        label = "nav_icon_color_$tagKey"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) LuxuryGold else LuxuryGoldMuted.copy(alpha = 0.85f),
        animationSpec = tween(200),
        label = "nav_label_color_$tagKey"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.07f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_scale_$tagKey"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 5.dp, horizontal = 2.dp)
            .testTag("nav_$tagKey"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center
        ) {
            icon(isSelected, iconColor)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(if (isSelected) 18.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (isSelected) LuxuryGold else Color.Transparent)
        )
    }
}

// Custom Crisp Film Clapperboard Icon for Movies
@Composable
fun MovieCustomIcon(color: Color, isSelected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()

        // Main clapper body
        drawRoundRect(
            color = color,
            topLeft = Offset(2.dp.toPx(), 7.5.dp.toPx()),
            size = Size(w - 4.dp.toPx(), h - 9.5.dp.toPx()),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Fill
        )

        // Top clapper bar with diagonal cinema stripes
        drawRoundRect(
            color = color,
            topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
            size = Size(w - 4.dp.toPx(), 3.5.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
            style = Fill
        )

        // Crisp black diagonal cutouts on top bar
        val cutColor = OledBlack
        for (i in 0..2) {
            val x = 5.5.dp.toPx() + i * 4.5.dp.toPx()
            drawLine(
                color = cutColor,
                start = Offset(x, 3.dp.toPx()),
                end = Offset(x + 2.dp.toPx(), 6.5.dp.toPx()),
                strokeWidth = stroke
            )
        }
    }
}

// Custom Series Play Icon
@Composable
fun SeriesCustomIcon(color: Color, isSelected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val playPath = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        drawPath(playPath, color = color, style = if (isSelected) Fill else Fill)
    }
}

// Custom Sleek Flat-Screen TV Monitor Icon for Live TV
@Composable
fun LiveTvCustomIcon(color: Color, isSelected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(23.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.7.dp.toPx()

        // Screen bezel
        drawRoundRect(
            color = color,
            topLeft = Offset(2.dp.toPx(), 3.5.dp.toPx()),
            size = Size(w - 4.dp.toPx(), h - 9.5.dp.toPx()),
            cornerRadius = CornerRadius(2.8.dp.toPx()),
            style = if (isSelected) Fill else Stroke(width = stroke)
        )

        // Stand neck
        drawLine(
            color = color,
            start = Offset(w / 2f, h - 6.dp.toPx()),
            end = Offset(w / 2f, h - 3.dp.toPx()),
            strokeWidth = stroke
        )

        // Stand base
        drawLine(
            color = color,
            start = Offset(w * 0.30f, h - 3.dp.toPx()),
            end = Offset(w * 0.70f, h - 3.dp.toPx()),
            strokeWidth = stroke
        )
    }
}
