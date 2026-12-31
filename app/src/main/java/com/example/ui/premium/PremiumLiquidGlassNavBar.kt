package com.example.ui.premium

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.components.BottomNavBar
import com.example.ui.components.NavScreen

/**
 * Unified Pure Black & Luxury Gold Bottom Navigation wrapper.
 * Ensures the mandatory 5-item navigation bar (Home, Live TV, Movies, Series, More)
 * remains 100% consistent across Classic and Premium interface styles with optional haptic feedback.
 */
@Composable
fun PremiumLiquidGlassNavBar(
    currentScreen: NavScreen,
    onScreenSelected: (NavScreen) -> Unit,
    showReelsTab: Boolean,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val experience = LocalPremiumExperienceState.current
    val view = LocalView.current

    BottomNavBar(
        currentScreen = currentScreen,
        onScreenSelected = { target ->
            if (experience.hapticsEnabled && target != currentScreen) {
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CLOCK_TICK
                    } else {
                        HapticFeedbackConstants.KEYBOARD_TAP
                    }
                )
            }
            onScreenSelected(target)
        },
        isArabic = isArabic,
        modifier = modifier.testTag("premium_liquid_glass_nav_bar")
    )
}
