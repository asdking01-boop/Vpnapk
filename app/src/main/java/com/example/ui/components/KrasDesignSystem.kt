package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Reusable KRAS TV Global Design System components (Pure Black #000000 + Luxury Gold #FFD000 / #E5A900).
 * Used consistently across Home, Live TV, Movies, Series, Details, Search, Settings, Downloads, Login, and Dialogs.
 */

@Composable
fun KrasCountBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
            .clip(CircleShape)
            .background(LuxuryGoldBadgeBg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            color = LuxuryGold,
            fontSize = 12.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Unified top screen header matching the reference screenshot:
 * bold white RTL/LTR title, optional gold circular count badge, subtle trailing action buttons,
 * and crisp 0.8.dp hairline divider below.
 */
@Composable
fun KrasTopScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    subtitle: String? = null,
    showDivider: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OledBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (leadingContent != null) {
                    leadingContent()
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (count != null && count > 0) {
                            KrasCountBadge(count = count)
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = LuxuryGoldText,
                            fontSize = 12.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(thickness = 0.8.dp, color = OledHairline)
        }
    }
}

/**
 * Large premium Gold Gradient CTA Button (#FFD000 -> #E5A900) with crisp black text & icon.
 */
@Composable
fun KrasGoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    cornerRadius: Dp = 26.dp,
    enabled: Boolean = true
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep))
    } else {
        Brush.horizontalGradient(listOf(OledSurfaceElevated, OledSurfaceElevated))
    }
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
            .liquidPressClickable(pressedScale = 0.97f, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) KrasOnGold else TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (enabled) KrasOnGold else TextMuted,
            fontSize = 15.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Dark OLED Surface Action Bar / Secondary Button matching Screenshot #2's Download/Save bar.
 */
@Composable
fun KrasDarkSurfaceButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingLabel: String? = null,
    height: Dp = 52.dp,
    cornerRadius: Dp = 16.dp
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(OledSurface)
            .border(0.8.dp, OledHairline, RoundedCornerShape(cornerRadius))
            .liquidPressClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (trailingLabel != null) Arrangement.SpaceBetween else Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingLabel != null) {
            Text(
                text = trailingLabel,
                color = LuxuryGold,
                fontSize = 13.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Unified Black & Gold Filter / Category Pill Chip.
 * Selected: #FFD000 fill with bold black text.
 * Unselected: #121216 dark gray card with #222228 border and crisp light text.
 */
@Composable
fun KrasGoldChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) LuxuryGold else OledSurface)
            .border(
                width = 0.8.dp,
                color = if (selected) LuxuryGold else OledHairline,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) KrasOnGold else LuxuryGoldMuted,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            color = if (selected) KrasOnGold else Color.White.copy(alpha = 0.88f),
            fontSize = 12.5.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Unified Rounded OLED Search Input with Luxury Gold icon & active border.
 */
@Composable
fun KrasGoldSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = TextMuted,
                fontSize = 13.sp,
                fontFamily = OutfitFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = placeholder,
                tint = LuxuryGold,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onClear?.invoke() ?: onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = LuxuryGoldMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LuxuryGold,
            unfocusedBorderColor = OledHairline,
            focusedContainerColor = OledSurface,
            unfocusedContainerColor = OledSurface,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = LuxuryGold
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
    )
}

/**
 * Unified Luxury Gold Switch colors for Settings and Player controls.
 */
@Composable
fun krasGoldSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = KrasOnGold,
    checkedTrackColor = LuxuryGold,
    checkedBorderColor = LuxuryGold,
    uncheckedThumbColor = TextSecondary,
    uncheckedTrackColor = OledSurfaceElevated,
    uncheckedBorderColor = OledHairline
)

/**
 * Dark OLED Surface Card container with subtle hairline border.
 */
@Composable
fun KrasSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color = OledHairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(OledSurface)
            .border(0.8.dp, borderColor, RoundedCornerShape(cornerRadius))
            .padding(16.dp),
        content = content
    )
}
