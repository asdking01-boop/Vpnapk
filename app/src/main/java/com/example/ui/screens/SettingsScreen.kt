package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.Account
import com.example.data.model.AspectRatioMode
import com.example.data.model.CardStyle
import com.example.data.model.LiveChannelOrder
import com.example.data.model.SubscriptionInfo
import com.example.data.model.SubscriptionInfoHelper
import com.example.data.model.SubscriptionStatus
import com.example.data.api.TmdbDiagnosticsReport
import com.example.data.model.TmdbAccountUiState
import com.example.data.model.TmdbAuthStatus
import com.example.data.model.TmdbMetadataLanguage
import com.example.data.model.TmdbSyncStatus
import com.example.data.model.UserSettings
import com.example.player.PlayerImmersiveHelper
import com.example.data.model.FavoriteItem
import com.example.data.model.MediaItem
import com.example.data.model.WatchProgress
import com.example.sync.SmartSyncUiState
import com.example.sync.SyncContentType
import com.example.ui.components.KrasCountBadge
import com.example.ui.components.KrasGoldPrimaryButton
import com.example.ui.components.KrasLogo
import com.example.ui.components.KrasTopScreenHeader
import com.example.ui.components.SynchronizationSettingsCard
import com.example.ui.components.TmdbDiagnosticsCard
import com.example.ui.components.TmdbMetadataLanguageCard
import com.example.ui.components.krasGoldSwitchColors
import com.example.ui.components.liquidGlassPanel
import com.example.ui.premium.AppearanceExperienceSettingsCard
import com.example.ui.premium.PlayerAmbientCinemaSettingsBlock
import com.example.ui.theme.*
import com.example.updater.AppUpdateUiState
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    userSettings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit,
    activeAccount: Account?,
    accounts: List<Account>,
    onSwitchAccount: (String) -> Unit,
    onAddAccountClick: () -> Unit,
    onRemoveAccount: (String) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckForUpdatesClick: () -> Unit = {},
    onRefreshSubscriptionClick: () -> Unit = {},
    tmdbAccountState: TmdbAccountUiState = TmdbAccountUiState(),
    onLoginTmdbAccountClick: (apiKey: String, username: String, password: CharSequence) -> Unit = { _, _, _ -> },
    onConnectTmdbAccountClick: () -> Unit = {},
    onCompleteTmdbAuthClick: () -> Unit = {},
    onCancelTmdbAuthClick: () -> Unit = {},
    onSyncTmdbNowClick: () -> Unit = {},
    onToggleTmdbAutoSync: (Boolean) -> Unit = {},
    onDisconnectTmdbAccountClick: () -> Unit = {},
    smartSyncState: SmartSyncUiState = SmartSyncUiState(),
    onSyncNowClick: () -> Unit = {},
    onFullRefreshClick: () -> Unit = {},
    onSyncSingleTypeClick: (SyncContentType) -> Unit = {},
    tmdbDiagnosticsReport: TmdbDiagnosticsReport = TmdbDiagnosticsReport(),
    onTestTmdbConnectionClick: () -> Unit = {},
    onRefreshTmdbMetadataClick: () -> Unit = {},
    favorites: List<FavoriteItem> = emptyList(),
    watchHistory: List<WatchProgress> = emptyList(),
    onOpenMediaItem: ((MediaItem) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPinDialog by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showDndPermissionDialog by remember { mutableStateOf(false) }
    var showFavoritesSheet by remember { mutableStateOf(false) }
    var showContinueSheet by remember { mutableStateOf(false) }
    var showDownloadsDialog by remember { mutableStateOf(false) }
    var cacheClearedFeedback by remember { mutableStateOf(false) }

    // Live clock state for real-time countdown (days, hours, minutes) — local calculation only, zero network calls
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeAccount?.id, activeAccount?.expDate) {
        while (true) {
            currentTimeMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val isArabic = remember(userSettings.language) {
        SubscriptionInfoHelper.isArabicLanguage(userSettings.language)
    }

    val subscriptionInfo = remember(activeAccount, currentTimeMs) {
        SubscriptionInfoHelper.calculate(activeAccount, currentTimeMs)
    }

    // Re-check DND permission when returning from system settings screen (NO network sync on ON_RESUME!)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentTimeMs = System.currentTimeMillis()
                if (PlayerImmersiveHelper.isDndPermissionGranted(context)) {
                    if (showDndPermissionDialog) {
                        showDndPermissionDialog = false
                        onUpdateSettings(userSettings.copy(silenceNotificationsWhileWatching = true))
                    }
                } else if (userSettings.silenceNotificationsWhileWatching) {
                    onUpdateSettings(userSettings.copy(silenceNotificationsWhileWatching = false))
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isSyncBusy = smartSyncState.isManualSyncRunning || smartSyncState.isBackgroundSyncRunning

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("settings_screen")
    ) {
        // World-class minimal top bar: Title + unified yellow KRAS TV logo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isArabic) "المزيد" else "More",
                color = Color.White,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp
            )
            KrasLogo(height = 19.dp)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. PROFILE & SUBSCRIPTION HERO CARD (Unified Account + Status + Multi-Account Switcher)
            item(key = "profile_subscription_card") {
                val statusColor = when (subscriptionInfo.status) {
                    SubscriptionStatus.ACTIVE -> AccentEmerald
                    SubscriptionStatus.EXPIRING_SOON -> LuxuryGold
                    SubscriptionStatus.EXPIRED -> KrasErrorRed
                    else -> TextSecondary
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(OledSurface)
                        .border(0.9.dp, LuxuryGold.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(GoldGradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Profile",
                                    tint = KrasOnGold,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = activeAccount?.name ?: (if (isArabic) "بدون حساب" else "No Account"),
                                    color = Color.White,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = buildString {
                                            append(subscriptionInfo.statusLabel(isArabic = isArabic))
                                            val rem = subscriptionInfo.remainingDaysText(isArabic = isArabic)
                                            if (rem.isNotBlank() && rem != "—") {
                                                append(" • ")
                                                append(rem)
                                            }
                                        },
                                        color = statusColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    currentTimeMs = System.currentTimeMillis()
                                    onRefreshSubscriptionClick()
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(OledSurfaceElevated)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh subscription",
                                    tint = LuxuryGold,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(LuxuryGold)
                                    .clickable(onClick = onAddAccountClick)
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "+ حساب" else "+ Account",
                                    color = KrasOnGold,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Compact expiry metadata strip
                    val expiryText = subscriptionInfo.expirationDateText(isArabic = isArabic)
                    if (expiryText.isNotBlank() && expiryText != "—") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OledSurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "تاريخ انتهاء الاشتراك" else "Subscription Expires",
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = expiryText,
                                color = LuxuryGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Multi-account switcher (shown only when >1 saved accounts exist)
                    if (accounts.size > 1) {
                        HorizontalDivider(color = OledHairline)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isArabic) "الحسابات المحفوظة" else "Saved Accounts",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            accounts.forEach { acc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (acc.isActive) LuxuryGoldBadgeBg else Color.Transparent)
                                        .clickable { onSwitchAccount(acc.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = acc.name,
                                        color = if (acc.isActive) LuxuryGold else Color.White,
                                        fontWeight = if (acc.isActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (acc.isActive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(LuxuryGold)
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isArabic) "نشط" else "ACTIVE",
                                                color = KrasOnGold,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onRemoveAccount(acc.id) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. QUICK ACCESS HUB (Favorites, Continue Watching, Downloads, About)
            item(key = "quick_access_hub") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MoreQuickTile(
                            title = if (isArabic) "المفضلة" else "Favorites",
                            icon = Icons.Default.Star,
                            count = favorites.size,
                            onClick = { showFavoritesSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        MoreQuickTile(
                            title = if (isArabic) "متابعة المشاهدة" else "Continue",
                            icon = Icons.Default.History,
                            count = watchHistory.size,
                            onClick = { showContinueSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MoreQuickTile(
                            title = if (isArabic) "التنزيلات" else "Downloads",
                            icon = Icons.Default.FileDownload,
                            count = null,
                            onClick = { showDownloadsDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        MoreQuickTile(
                            title = if (isArabic) "حول التطبيق" else "About App",
                            icon = Icons.Default.Info,
                            count = null,
                            onClick = { showAboutDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. PLAYBACK & LIVE TV (Clean unified streaming settings)
            item(key = "playback_live_section") {
                MoreSettingsSectionCard(
                    title = if (isArabic) "المشغّل والبث المباشر" else "Playback & Live TV",
                    icon = Icons.Default.PlayCircleOutline,
                    modifier = Modifier.testTag("settings_live_tv_card")
                ) {
                    // Default Aspect Ratio
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "نسبة عرض الشاشة" else "Default Aspect Ratio",
                        options = listOf(
                            AspectRatioMode.FIT to (if (isArabic) "احتواء" else "Fit"),
                            AspectRatioMode.FILL to (if (isArabic) "ملء" else "Fill"),
                            AspectRatioMode.ZOOM to (if (isArabic) "تكبير" else "Zoom")
                        ),
                        selected = userSettings.defaultAspectRatio,
                        onSelect = { onUpdateSettings(userSettings.copy(defaultAspectRatio = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Smart Buffer Size
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "حجم التخزين المؤقت" else "Smart Buffer",
                        options = listOf(
                            "Standard" to (if (isArabic) "قياسي" else "Standard"),
                            "Large" to (if (isArabic) "كبير" else "Large"),
                            "Aggressive" to (if (isArabic) "أقصى" else "Max")
                        ),
                        selected = userSettings.bufferSize,
                        onSelect = { onUpdateSettings(userSettings.copy(bufferSize = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Live Channel Order
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "ترتيب قنوات البث المباشر" else "Live Channel Order",
                        options = listOf(
                            LiveChannelOrder.SMART to (if (isArabic) "ذكي" else "Smart"),
                            LiveChannelOrder.SERVER to (if (isArabic) "السيرفر" else "Server"),
                            LiveChannelOrder.A_TO_Z to "A–Z"
                        ),
                        selected = userSettings.liveChannelOrder,
                        onSelect = { onUpdateSettings(userSettings.copy(liveChannelOrder = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Background Playback (single clean Switch)
                    MoreToggleRow(
                        title = if (isArabic) "التشغيل في الخلفية" else "Background Playback",
                        subtitle = if (isArabic) "استمرار صوت البث المباشر عند الخروج أو قفل الشاشة"
                        else "Keep Live TV audio playing in background & lock screen controls",
                        checked = userSettings.backgroundPlayback,
                        onCheckedChange = { onUpdateSettings(userSettings.copy(backgroundPlayback = it)) },
                        switchTestTag = "background_playback_switch"
                    )

                    HorizontalDivider(color = OledHairline)

                    // Silence Notifications (DND)
                    MoreToggleRow(
                        title = if (isArabic) "كتم الإشعارات أثناء المشاهدة" else "Do Not Disturb While Watching",
                        subtitle = if (isArabic) "كتم المكالمات والإشعارات تلقائياً داخل المشغّل"
                        else "Automatically silence notifications during video playback",
                        checked = userSettings.silenceNotificationsWhileWatching,
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (PlayerImmersiveHelper.isDndPermissionGranted(context)) {
                                    onUpdateSettings(userSettings.copy(silenceNotificationsWhileWatching = true))
                                } else {
                                    showDndPermissionDialog = true
                                }
                            } else {
                                onUpdateSettings(userSettings.copy(silenceNotificationsWhileWatching = false))
                            }
                        }
                    )
                }
            }

            // 4. DISPLAY & LANGUAGE (App Color Theme, App language, Movie info language, Card layout, Intro sound)
            item(key = "display_language_section") {
                MoreSettingsSectionCard(
                    title = if (isArabic) "العرض واللغة" else "Display & Language",
                    icon = Icons.Default.Palette
                ) {
                    // Live App Color Theme Picker (instant app-wide accent + launcher icon switch)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isArabic) "لون التطبيق والأيقونة" else "App Color & Icon Theme",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isArabic) "يغيّر لون التطبيق بالكامل وأيقونة حرف K تلقائياً"
                                else "Updates the entire app accent and K launcher icon automatically",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        // Featured Top Row: Luxury Gold & Cinema Red (#E50914)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                KrasAccentPalettes.LuxuryGoldPalette,
                                KrasAccentPalettes.CinemaRedPalette
                            ).forEach { palette ->
                                val isSelected = userSettings.accentColorIndex == palette.index
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSelected) palette.badgeBg else OledSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.4.dp else 0.8.dp,
                                            color = if (isSelected) palette.accent else OledHairline,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            KrasThemePaletteState.selectByIndex(palette.index)
                                            onUpdateSettings(userSettings.copy(accentColorIndex = palette.index))
                                            AppIconManager.syncLauncherIcon(context, palette.index)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                        .testTag("theme_color_${palette.index}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.dp,
                                                color = if (isSelected) Color.White else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = palette.onAccent,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isArabic) palette.nameAr else palette.nameEn,
                                        color = if (isSelected) Color.White else TextSecondary,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Secondary Curated Row: Crimson Velvet, Electric Cyan, Royal Violet
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                KrasAccentPalettes.CrimsonVelvetPalette,
                                KrasAccentPalettes.ElectricCyanPalette,
                                KrasAccentPalettes.RoyalVioletPalette
                            ).forEach { palette ->
                                val isSelected = userSettings.accentColorIndex == palette.index
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.badgeBg else OledSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.3.dp else 0.8.dp,
                                            color = if (isSelected) palette.accent else OledHairline,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            KrasThemePaletteState.selectByIndex(palette.index)
                                            onUpdateSettings(userSettings.copy(accentColorIndex = palette.index))
                                            AppIconManager.syncLauncherIcon(context, palette.index)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 9.dp)
                                        .testTag("theme_color_${palette.index}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = palette.onAccent,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when (palette.index) {
                                            2 -> if (isArabic) "ياقوتي" else "Crimson"
                                            3 -> if (isArabic) "سماوي" else "Cyan"
                                            else -> if (isArabic) "بنفسجي" else "Violet"
                                        },
                                        color = if (isSelected) Color.White else TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = OledHairline)

                    // App Interface Language
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "لغة التطبيق" else "App Language",
                        options = listOf(
                            "العربية" to "العربية",
                            "English" to "English"
                        ),
                        selected = if (isArabic) "العربية" else "English",
                        onSelect = { onUpdateSettings(userSettings.copy(language = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // TMDb Movie & Series Metadata Language
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "لغة معلومات الأفلام والمسلسلات" else "Movie & Series Info Language",
                        options = listOf(
                            TmdbMetadataLanguage.ARABIC to "العربية",
                            TmdbMetadataLanguage.ENGLISH to "English",
                            TmdbMetadataLanguage.FOLLOW_APP to (if (isArabic) "تلقائي" else "Auto")
                        ),
                        selected = userSettings.tmdbMetadataLanguage,
                        onSelect = { onUpdateSettings(userSettings.copy(tmdbMetadataLanguage = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Card Layout Style
                    MoreSegmentedSettingRow(
                        label = if (isArabic) "نمط بطاقات العرض" else "Card Layout",
                        options = listOf(
                            CardStyle.POSTER to (if (isArabic) "بوستر" else "Poster"),
                            CardStyle.WIDE to (if (isArabic) "عريض" else "Wide"),
                            CardStyle.COMPACT to (if (isArabic) "مدمج" else "Compact")
                        ),
                        selected = userSettings.cardStyle,
                        onSelect = { onUpdateSettings(userSettings.copy(cardStyle = it)) }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Intro Sound
                    MoreToggleRow(
                        title = if (isArabic) "صوت شاشة البداية" else "Launch Intro Sound",
                        subtitle = if (isArabic) "تشغيل المؤثر الصوتي السينمائي عند فتح التطبيق"
                        else "Play cinematic intro sound when launching the app",
                        checked = userSettings.playIntroSound,
                        onCheckedChange = { onUpdateSettings(userSettings.copy(playIntroSound = it)) }
                    )
                }
            }

            // 5. LIBRARY & SYNC (Clean, compact Smart Sync & Full Refresh)
            item(key = "library_sync_section") {
                MoreSettingsSectionCard(
                    title = if (isArabic) "المكتبة والمزامنة" else "Library & Sync",
                    icon = Icons.Default.Sync
                ) {
                    MoreToggleRow(
                        title = if (isArabic) "المزامنة الذكية التلقائية" else "Automatic Smart Sync",
                        subtitle = smartSyncState.activeManualMessage
                            ?: if (isArabic) "تحديث القنوات والأفلام والمسلسلات تلقائياً في الخلفية"
                            else "Keep channels, movies, and series updated automatically",
                        checked = userSettings.smartAutoSyncEnabled,
                        onCheckedChange = { onUpdateSettings(userSettings.copy(smartAutoSyncEnabled = it)) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(LuxuryGold)
                                .clickable(enabled = !isSyncBusy) { onSyncNowClick() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSyncBusy) {
                                CircularProgressIndicator(
                                    color = KrasOnGold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = if (isArabic) "مزامنة الآن" else "Sync Now",
                                    color = KrasOnGold,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledSurfaceElevated)
                                .border(0.8.dp, LuxuryGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !isSyncBusy) { onFullRefreshClick() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "تحديث كامل" else "Full Refresh",
                                color = LuxuryGold,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 6. SECURITY, UPDATES & STORAGE (Parental PIN, Updates, Clear Cache)
            item(key = "security_updates_section") {
                MoreSettingsSectionCard(
                    title = if (isArabic) "الأمان والتحديثات" else "Security & Updates",
                    icon = Icons.Default.Shield
                ) {
                    // Parental Control
                    MoreToggleRow(
                        title = if (isArabic) "الرقابة الأبوية" else "Parental Control",
                        subtitle = if (userSettings.parentalEnabled) {
                            if (isArabic) "محتوى البالغين مقفل برمز PIN" else "Adult content locked with 4-digit PIN"
                        } else {
                            if (isArabic) "قفل محتوى البالغين برمز PIN" else "Lock adult content with a 4-digit PIN"
                        },
                        checked = userSettings.parentalEnabled,
                        onCheckedChange = { showPinDialog = true }
                    )

                    HorizontalDivider(color = OledHairline)

                    // Auto-Check Updates
                    MoreToggleRow(
                        title = if (isArabic) "فحص التحديثات تلقائياً" else "Auto-Check for Updates",
                        subtitle = if (isArabic) "التحقق من الإصدارات الجديدة كل 15 دقيقة"
                        else "Checks for new releases automatically every 15 minutes",
                        checked = userSettings.autoCheckUpdates,
                        onCheckedChange = { onUpdateSettings(userSettings.copy(autoCheckUpdates = it)) },
                        switchTestTag = "settings_auto_check_updates_switch"
                    )

                    // Manual Check for Updates button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(OledSurfaceElevated)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(14.dp))
                            .clickable(enabled = !updateState.isChecking) {
                                onCheckForUpdatesClick()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("settings_check_updates_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "التحقق من التحديثات" else "Check for Updates",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isArabic) "الإصدار الحالي: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                                else "Current version: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        if (updateState.isChecking) {
                            CircularProgressIndicator(
                                color = LuxuryGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = "Check for updates",
                                    tint = LuxuryGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isArabic) "فحص" else "Check",
                                    color = LuxuryGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (!updateState.statusMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_update_status_message"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = updateState.statusMessage,
                                color = if (updateState.isStatusError) Color(0xFFFF8A80) else AccentEmerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (updateState.isStatusError && !updateState.isChecking) {
                                Text(
                                    text = if (isArabic) "إعادة المحاولة" else "Retry",
                                    color = LuxuryGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onCheckForUpdatesClick() }
                                        .padding(start = 8.dp)
                                        .testTag("settings_update_retry_button")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = OledHairline)

                    // Clear Cache & Watch History
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onClearCache()
                                cacheClearedFeedback = true
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "مسح الذاكرة المؤقتة وسجل المشاهدة" else "Clear Cache & Watch History",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isArabic) "تحرير المساحة المؤقتة وتنظيف السجل" else "Free temporary storage and reset history",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = if (cacheClearedFeedback) (if (isArabic) "تم المسح!" else "Cleared!") else (if (isArabic) "مسح" else "Clear"),
                            color = if (cacheClearedFeedback) AccentEmerald else LuxuryGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 7. CLEAN LUXURY BRAND FOOTER
            item(key = "brand_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KrasLogo(height = 17.dp)
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    } // Close outer Column

    // Favorites & Watchlist Dialog
    if (showFavoritesSheet) {
        AlertDialog(
            onDismissRequest = { showFavoritesSheet = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(22.dp))
                    Text(if (isArabic) "المفضلة وقائمتي" else "Favorites & Watchlist", color = Color.White, fontWeight = FontWeight.ExtraBold)
                    KrasCountBadge(count = favorites.size)
                }
            },
            text = {
                if (favorites.isEmpty()) {
                    Text(
                        if (isArabic) "قائمة المفضلة فارغة حالياً. اضغط على أيقونة النجمة لإضافة الأفلام أو المسلسلات أو القنوات."
                        else "Your watchlist is empty. Tap the star icon on any movie, series, or channel to save it.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        favorites.take(12).forEach { fav ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OledSurface)
                                    .border(0.8.dp, OledHairline, RoundedCornerShape(12.dp))
                                    .clickable {
                                        showFavoritesSheet = false
                                        onOpenMediaItem?.invoke(
                                            MediaItem(
                                                id = fav.mediaId,
                                                streamId = fav.mediaId.substringAfterLast("_").toIntOrNull() ?: 0,
                                                name = fav.title,
                                                type = fav.type,
                                                streamIcon = fav.posterUrl,
                                                rating = fav.rating,
                                                year = fav.year,
                                                categoryName = fav.categoryName,
                                                streamUrl = fav.streamUrl,
                                                quality = fav.quality,
                                                tmdbId = fav.tmdbId
                                            )
                                        )
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = fav.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "إغلاق" else "Close",
                    onClick = { showFavoritesSheet = false },
                    height = 40.dp
                )
            },
            containerColor = OledSurfaceElevated
        )
    }

    // Continue Watching Dialog
    if (showContinueSheet) {
        AlertDialog(
            onDismissRequest = { showContinueSheet = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.History, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(22.dp))
                    Text(if (isArabic) "متابعة المشاهدة" else "Continue Watching", color = Color.White, fontWeight = FontWeight.ExtraBold)
                    KrasCountBadge(count = watchHistory.size)
                }
            },
            text = {
                if (watchHistory.isEmpty()) {
                    Text(
                        if (isArabic) "لا يوجد سجل مشاهدة بعد." else "No watch history recorded yet.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        watchHistory.take(12).forEach { wp ->
                            val ratio = wp.progressFraction
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OledSurface)
                                    .border(0.8.dp, OledHairline, RoundedCornerShape(12.dp))
                                    .clickable {
                                        showContinueSheet = false
                                        onOpenMediaItem?.invoke(
                                            MediaItem(
                                                id = wp.mediaId,
                                                streamId = wp.mediaId.substringAfterLast("_").toIntOrNull() ?: 0,
                                                name = wp.title,
                                                type = wp.type,
                                                streamIcon = wp.posterUrl,
                                                streamUrl = wp.streamUrl
                                            )
                                        )
                                    }
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = wp.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ratio > 0f) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(OledHairline)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(ratio)
                                                .fillMaxHeight()
                                                .background(LuxuryGold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "إغلاق" else "Close",
                    onClick = { showContinueSheet = false },
                    height = 40.dp
                )
            },
            containerColor = OledSurfaceElevated
        )
    }

    // Downloads Info Dialog
    if (showDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showDownloadsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(22.dp))
                    Text(if (isArabic) "التنزيلات" else "Downloads", color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Text(
                    if (isArabic) "يتم حفظ جميع الأفلام والحلقات المنزّلة عبر مدير تنزيلات Android داخل مجلد Movies/KrasTV على جهازك لتشغيلها في أي وقت."
                    else "All downloaded movies and episodes are saved via Android Download Manager in your device's Movies/KrasTV folder for offline playback.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "حسناً" else "Got It",
                    onClick = { showDownloadsDialog = false },
                    height = 40.dp
                )
            },
            containerColor = OledSurfaceElevated
        )
    }

    // Parental PIN Dialog
    if (showPinDialog) {
        var pinError by remember { mutableStateOf<String?>(null) }
        val isDisabling = userSettings.parentalEnabled && userSettings.parentalPin.length == 4
        AlertDialog(
            onDismissRequest = {
                showPinDialog = false
                enteredPin = ""
                pinError = null
            },
            title = {
                Text(
                    text = if (isDisabling) {
                        if (isArabic) "التحقق من رمز الرقابة الأبوية" else "Verify Parental PIN"
                    } else {
                        if (isArabic) "تعيين رمز الرقابة الأبوية" else "Set Parental PIN"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = if (isDisabling) {
                            if (isArabic) "أدخل الرمز المكون من 4 أرقام لتعطيل الرقابة الأبوية:"
                            else "Enter your current 4-digit PIN to disable Parental Controls:"
                        } else {
                            if (isArabic) "أدخل رمز أمان من 4 أرقام:" else "Enter a 4-digit security PIN:"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { value ->
                            if (value.length <= 4 && value.all { it.isDigit() }) {
                                enteredPin = value
                                pinError = null
                            }
                        },
                        isError = pinError != null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold,
                            unfocusedBorderColor = OledHairline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = LuxuryGold
                        ),
                        singleLine = true
                    )
                    if (pinError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pinError!!,
                            color = KrasErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "تأكيد" else "Confirm",
                    onClick = {
                        if (enteredPin.length != 4) {
                            pinError = if (isArabic) "يجب أن يتكون الرمز من 4 أرقام بالضبط." else "PIN must be exactly 4 digits."
                            return@KrasGoldPrimaryButton
                        }
                        if (isDisabling && enteredPin != userSettings.parentalPin) {
                            pinError = if (isArabic) "الرمز غير صحيح. حاول مرة أخرى." else "Incorrect PIN. Please try again."
                            return@KrasGoldPrimaryButton
                        }
                        onUpdateSettings(
                            userSettings.copy(
                                parentalEnabled = !userSettings.parentalEnabled,
                                parentalPin = if (isDisabling) "" else enteredPin
                            )
                        )
                        showPinDialog = false
                        enteredPin = ""
                        pinError = null
                    },
                    height = 40.dp
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPinDialog = false
                        enteredPin = ""
                        pinError = null
                    }
                ) {
                    Text(if (isArabic) "إلغاء" else "Cancel", color = TextSecondary)
                }
            },
            containerColor = OledSurfaceElevated
        )
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KrasLogo(height = 24.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("v${BuildConfig.VERSION_NAME}", color = LuxuryGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isArabic) "منصة بث سينمائي وقنوات مباشرة متكاملة بتصميم فاخر."
                        else "Next-generation cinema and live IPTV streaming application.",
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "• Xtream Codes API v2.0 & M3U Engine\n• Media3 ExoPlayer with HLS & TS Adaptive Streaming\n• Native 4K UHD & TMDb Rich Metadata\n• Multi-Account Hot Switching",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "إغلاق" else "Close",
                    onClick = { showAboutDialog = false },
                    height = 40.dp
                )
            },
            containerColor = OledSurfaceElevated
        )
    }

    // Do Not Disturb Permission Dialog
    if (showDndPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showDndPermissionDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NotificationsOff,
                        contentDescription = "Do Not Disturb",
                        tint = LuxuryGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "إذن عدم الإزعاج" else "Do Not Disturb Permission",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isArabic) "لكتم المكالمات والإشعارات تلقائياً أثناء المشاهدة، يحتاج KRAS TV إلى إذن التحكم في وضع عدم الإزعاج."
                        else "To automatically silence incoming calls, notifications, and banners while watching movies, series, or live TV, Kras TV needs permission to control Do Not Disturb mode.",
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = if (isArabic) "ستتم استعادة إعداداتك السابقة فور إغلاق المشغل."
                        else "Your previous notification settings will always be restored as soon as you exit the player.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                KrasGoldPrimaryButton(
                    text = if (isArabic) "فتح الإعدادات" else "Open Settings",
                    onClick = { PlayerImmersiveHelper.openDndSettings(context) },
                    height = 40.dp
                )
            },
            dismissButton = {
                TextButton(onClick = { showDndPermissionDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel", color = TextSecondary)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(18.dp)
        )
    }
}

@Composable
private fun MoreQuickTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OledSurface)
            .border(0.8.dp, OledHairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(LuxuryGoldBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = LuxuryGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (count != null && count > 0) {
            KrasCountBadge(count = count)
        }
    }
}

@Composable
private fun SubscriptionInformationCard(
    subscriptionInfo: SubscriptionInfo,
    isArabic: Boolean,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusAccentColor = when (subscriptionInfo.status) {
        SubscriptionStatus.ACTIVE -> AccentEmerald
        SubscriptionStatus.EXPIRING_SOON -> AccentGold
        SubscriptionStatus.EXPIRED -> KrasRedBright
    }

    val statusIcon = when (subscriptionInfo.status) {
        SubscriptionStatus.ACTIVE -> Icons.Default.VerifiedUser
        SubscriptionStatus.EXPIRING_SOON -> Icons.Default.WarningAmber
        SubscriptionStatus.EXPIRED -> Icons.Default.ErrorOutline
    }

    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = modifier
                .liquidGlassPanel(
                    cornerRadius = 20.dp,
                    accentGlow = when (subscriptionInfo.status) {
                        SubscriptionStatus.ACTIVE -> KrasRed
                        SubscriptionStatus.EXPIRING_SOON -> AccentGold
                        SubscriptionStatus.EXPIRED -> KrasRedBright
                    }
                )
                .testTag("subscription_info_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Header Row: Title + Status Badge + Refresh Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(KrasRed.copy(alpha = 0.18f))
                                .border(1.dp, KrasRedBright.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardMembership,
                                contentDescription = if (isArabic) "معلومات الاشتراك" else "Subscription Information",
                                tint = KrasRedBright,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column {
                            Text(
                                text = if (isArabic) "معلومات الاشتراك" else "Subscription Information",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isArabic) "حالة الحساب والمدة المتبقية" else "Account validity & remaining duration",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Subscription Status Pill (Active / Expiring Soon / Expired)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(statusAccentColor.copy(alpha = 0.16f))
                                .border(1.dp, statusAccentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("subscription_status_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = subscriptionInfo.statusLabel(isArabic),
                                tint = statusAccentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = subscriptionInfo.statusLabel(isArabic),
                                color = statusAccentColor,
                                fontSize = 11.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        // Refresh Subscription Info Button
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, GlassBorder, CircleShape)
                                .clickable { onRefreshClick() }
                                .testTag("subscription_refresh_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = if (isArabic) "تحديث الاشتراك" else "Refresh Subscription",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 2. Warning Banner (7 days or fewer remaining) or Expired Alert Banner
                val warningText = subscriptionInfo.warningText(isArabic)
                if ((subscriptionInfo.isExpiringWarningVisible || subscriptionInfo.isExpired) && !warningText.isNullOrBlank()) {
                    val bannerColor = if (subscriptionInfo.isExpired) KrasRedBright else AccentGold
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bannerColor.copy(alpha = 0.14f))
                            .border(1.dp, bannerColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("subscription_warning_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (subscriptionInfo.isExpired) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                            contentDescription = if (isArabic) "تنبيه الاشتراك" else "Subscription Warning",
                            tint = bannerColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = warningText,
                            color = Color.White,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Activation Date & Expiration Date Side-by-Side Glass Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Activation Date Tile
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("subscription_activation_date_tile"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isArabic) "تاريخ التفعيل" else "Activation Date",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = subscriptionInfo.activationDateText(isArabic),
                            color = if (subscriptionInfo.hasActivationDate) Color.White else TextSecondary,
                            fontSize = 14.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("subscription_activation_date_value")
                        )
                    }

                    // Expiration Date Tile
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(
                                1.dp,
                                if (subscriptionInfo.isExpiringWarningVisible || subscriptionInfo.isExpired) {
                                    statusAccentColor.copy(alpha = 0.45f)
                                } else {
                                    GlassBorder
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("subscription_expiration_date_tile"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventBusy,
                                contentDescription = null,
                                tint = if (subscriptionInfo.isExpiringWarningVisible || subscriptionInfo.isExpired) statusAccentColor else TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isArabic) "تاريخ الانتهاء" else "Expiration Date",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = subscriptionInfo.expirationDateText(isArabic),
                            color = when {
                                !subscriptionInfo.hasExpirationDate -> TextSecondary
                                subscriptionInfo.isExpired -> KrasRedBright
                                subscriptionInfo.isExpiringWarningVisible -> AccentGold
                                else -> Color.White
                            },
                            fontSize = 14.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("subscription_expiration_date_value")
                        )
                    }
                }

                // 4. Days Remaining Summary Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("subscription_remaining_days_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timelapse,
                            contentDescription = null,
                            tint = KrasRedBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isArabic) "الأيام المتبقية" else "Days Remaining",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = subscriptionInfo.remainingDaysText(isArabic),
                        color = when {
                            !subscriptionInfo.hasExpirationDate -> TextSecondary
                            subscriptionInfo.isExpired -> KrasRedBright
                            subscriptionInfo.isExpiringWarningVisible -> AccentGold
                            else -> AccentEmerald
                        },
                        fontSize = 13.sp,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("subscription_remaining_days_value")
                    )
                }

                // 5. Live Countdown Section (Days, Hours, Minutes)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A0C12).copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                        .testTag("subscription_live_countdown_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusAccentColor)
                            )
                            Text(
                                text = if (isArabic) "العد التنازلي المباشر" else "Live Countdown",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Text(
                            text = subscriptionInfo.countdownText(isArabic),
                            color = if (subscriptionInfo.hasExpirationDate) Color.White else TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("subscription_live_countdown_text")
                        )
                    }

                    if (subscriptionInfo.hasExpirationDate) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CountdownUnitBox(
                                value = subscriptionInfo.countdownDays.toString(),
                                label = if (isArabic) "يوم" else "DAYS",
                                accentColor = statusAccentColor,
                                modifier = Modifier.weight(1f)
                            )
                            CountdownUnitBox(
                                value = String.format(Locale.US, "%02d", subscriptionInfo.countdownHours),
                                label = if (isArabic) "ساعة" else "HOURS",
                                accentColor = statusAccentColor,
                                modifier = Modifier.weight(1f)
                            )
                            CountdownUnitBox(
                                value = String.format(Locale.US, "%02d", subscriptionInfo.countdownMinutes),
                                label = if (isArabic) "دقيقة" else "MINUTES",
                                accentColor = statusAccentColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = subscriptionInfo.countdownText(isArabic),
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownUnitBox(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 18.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Black
        )
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 9.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun TmdbAccountSyncCard(
    tmdbAccountState: TmdbAccountUiState,
    isArabic: Boolean,
    onLoginClick: (apiKey: String, username: String, password: CharSequence) -> Unit,
    onConnectClick: () -> Unit,
    onCompleteAuthClick: () -> Unit,
    onCancelAuthClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val isConnected = tmdbAccountState.isConnected
    val isLoggingIn = tmdbAccountState.authStatus == TmdbAuthStatus.LOGGING_IN
    val isSyncing = tmdbAccountState.syncStatus == TmdbSyncStatus.SYNCING

    // In-app form state
    var apiKey by remember(tmdbAccountState.savedApiKey) {
        mutableStateOf(tmdbAccountState.savedApiKey)
    }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val badgeColor = when {
        isSyncing || isLoggingIn -> AccentGold
        isConnected -> AccentEmerald
        else -> TextSecondary
    }

    val badgeLabel = tmdbAccountState.statusBadgeLabel(isArabic)

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = modifier
                .liquidGlassPanel(
                    cornerRadius = 20.dp,
                    accentGlow = if (isConnected) AccentEmerald else KrasRed
                )
                .testTag("settings_tmdb_account_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(KrasRed.copy(alpha = 0.18f))
                                .border(1.dp, KrasRedBright.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = if (isArabic) "حساب TMDb والمزامنة" else "TMDb Account & Sync",
                                tint = KrasRedBright,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isArabic) "حساب TMDb والمزامنة" else "TMDb Account & Sync",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isArabic) {
                                    "تسجيل دخول مباشر ومزامنة للمفضلة وقائمة المشاهدة والتقييمات"
                                } else {
                                    "In-app direct login & two-way sync for Favorites, Watchlist & Ratings"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Status Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("tmdb_account_status_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Text(
                            text = badgeLabel,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (isConnected) {
                    // Connected Account Profile Row (Avatar + Username + Synced Counts)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(KrasRed.copy(alpha = 0.25f))
                                    .border(1.5.dp, AccentEmerald.copy(alpha = 0.7f), CircleShape)
                                    .testTag("tmdb_account_avatar"),
                                contentAlignment = Alignment.Center
                            ) {
                                val initial = (tmdbAccountState.displayName.firstOrNull()
                                    ?: tmdbAccountState.username.firstOrNull()
                                    ?: 'T').uppercaseChar().toString()
                                Text(
                                    text = initial,
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (tmdbAccountState.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = tmdbAccountState.avatarUrl,
                                        contentDescription = "TMDb Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tmdbAccountState.displayName.ifBlank { tmdbAccountState.username },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${tmdbAccountState.username}",
                                    color = AccentEmerald,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("tmdb_account_username")
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isArabic) {
                                        "آخر مزامنة: ${tmdbAccountState.lastSyncFormatted(true)}"
                                    } else {
                                        "Last Synced: ${tmdbAccountState.lastSyncFormatted(false)}"
                                    },
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.testTag("tmdb_last_sync_text")
                                )
                            }
                        }
                    }

                    // Synced Stats Mini-Pills (Favorites, Watchlist, Ratings)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TmdbSyncCountPill(
                            label = if (isArabic) "المفضلة" else "Favorites",
                            count = tmdbAccountState.syncedFavoritesCount,
                            modifier = Modifier.weight(1f)
                        )
                        TmdbSyncCountPill(
                            label = if (isArabic) "قائمة المشاهدة" else "Watchlist",
                            count = tmdbAccountState.syncedWatchlistCount,
                            modifier = Modifier.weight(1f)
                        )
                        TmdbSyncCountPill(
                            label = if (isArabic) "التقييمات" else "Ratings",
                            count = tmdbAccountState.syncedRatingsCount,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (tmdbAccountState.pendingOfflineChangesCount > 0) {
                        Text(
                            text = if (isArabic) {
                                "${tmdbAccountState.pendingOfflineChangesCount} تغييرات محلية بانتظار المزامنة"
                            } else {
                                "${tmdbAccountState.pendingOfflineChangesCount} offline change(s) queued for sync"
                            },
                            color = AccentGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("tmdb_pending_offline_changes_text")
                        )
                    }

                    // Automatic Sync Toggle Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = if (isArabic) "مزامنة تلقائية (Automatic Sync)" else "Automatic Sync",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isArabic) {
                                    "مزامنة التغييرات تلقائياً في المفضلة وقائمة المشاهدة والتقييمات"
                                } else {
                                    "Automatically sync Favorites, Watchlist, and Ratings changes"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = tmdbAccountState.autoSyncEnabled,
                            onCheckedChange = onToggleAutoSync,
                            colors = krasGoldSwitchColors(),
                            modifier = Modifier.testTag("tmdb_auto_sync_switch")
                        )
                    }

                    // Sync Now & Disconnect Account Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onSyncNowClick,
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LuxuryGold,
                                contentColor = KrasOnGold
                            ),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tmdb_sync_now_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = KrasOnGold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "جارٍ المزامنة..." else "Syncing...",
                                    color = KrasOnGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sync Now",
                                    tint = KrasOnGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isArabic) "مزامنة الآن" else "Sync Now",
                                    color = KrasOnGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onDisconnectClick,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, LuxuryGold.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tmdb_logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                tint = LuxuryGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isArabic) "تسجيل الخروج" else "Logout",
                                color = LuxuryGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    // Disconnected View: Working In-App TMDb Login Form
                    Text(
                        text = if (isArabic) {
                            "أدخل مفتاح واجهة برمجة تطبيقات TMDb (v3) واسم المستخدم وكلمة المرور لتسجيل الدخول مباشرة من التطبيق دون مغادرته."
                        } else {
                            "Enter your TMDb API Key (v3 auth), username, and password to sign in directly within KRAS TV without leaving the app."
                        },
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(if (isArabic) "مفتاح API الخاص بـ TMDb (v3)" else "TMDb API Key (v3)") },
                        placeholder = { Text("e.g. 8f4a... (32 hex characters)") },
                        leadingIcon = {
                            Icon(Icons.Default.Key, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (apiKey.isNotBlank()) {
                                IconButton(onClick = { apiKey = "" }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold,
                            unfocusedBorderColor = OledHairline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = LuxuryGold,
                            unfocusedLabelColor = TextSecondary,
                            cursorColor = LuxuryGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tmdb_api_key_input")
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(if (isArabic) "اسم المستخدم في TMDb" else "TMDb Username") },
                        placeholder = { Text(if (isArabic) "اسم الحساب" else "Your TMDb account username") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold,
                            unfocusedBorderColor = OledHairline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = LuxuryGold,
                            unfocusedLabelColor = TextSecondary,
                            cursorColor = LuxuryGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tmdb_username_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isArabic) "كلمة المرور في TMDb" else "TMDb Password") },
                        placeholder = { Text("••••••••") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { isPasswordVisible = !isPasswordVisible },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                                    tint = LuxuryGoldMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold,
                            unfocusedBorderColor = OledHairline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = LuxuryGold,
                            unfocusedLabelColor = TextSecondary,
                            cursorColor = LuxuryGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tmdb_password_input")
                    )

                    Button(
                        onClick = {
                            onLoginClick(apiKey, username, password)
                        },
                        enabled = !isLoggingIn && apiKey.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuxuryGold,
                            contentColor = KrasOnGold,
                            disabledContainerColor = LuxuryGold.copy(alpha = 0.30f),
                            disabledContentColor = KrasOnGold.copy(alpha = 0.6f)
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tmdb_login_button")
                    ) {
                        if (isLoggingIn) {
                            CircularProgressIndicator(
                                color = KrasOnGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "جارٍ تسجيل الدخول إلى TMDb..." else "Logging in to TMDb...",
                                color = KrasOnGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = "Login",
                                tint = KrasOnGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "تسجيل الدخول إلى TMDb" else "Login to TMDb",
                                color = KrasOnGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Friendly non-technical status message (shown only when non-blank)
                val statusMsg = tmdbAccountState.statusMessage.orEmpty()
                if (statusMsg.isNotBlank()) {
                    val msgColor = when {
                        tmdbAccountState.isError || tmdbAccountState.syncStatus == TmdbSyncStatus.ERROR -> Color(0xFFFFB4AB)
                        tmdbAccountState.syncStatus == TmdbSyncStatus.SUCCESS -> AccentEmerald
                        else -> TextSecondary
                    }
                    Text(
                        text = statusMsg,
                        color = msgColor,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tmdb_account_status_message")
                    )
                }

                // Official TMDb API Attribution Notice
                Text(
                    text = if (isArabic) {
                        "يستخدم هذا التطبيق واجهة برمجة تطبيقات TMDB ولكنه غير معتمد أو مصادق عليه من قِبل TMDB."
                    } else {
                        "This product uses the TMDB API but is not endorsed or certified by TMDB."
                    },
                    color = TextSecondary.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tmdb_attribution_notice")
                )
            }
        }
    }
}

@Composable
private fun TmdbSyncCountPill(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = count.toString(),
            color = Color.White,
            fontSize = 15.sp,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoreSettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(OledSurface)
            .border(0.8.dp, OledHairline, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LuxuryGoldBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                color = LuxuryGoldText,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp
            )
        }
        content()
    }
}

@Composable
private fun <T> MoreSegmentedSettingRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OledSurfaceElevated)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, text) ->
                val isSelected = selected == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) LuxuryGold else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        color = if (isSelected) KrasOnGold else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = krasGoldSwitchColors(),
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

