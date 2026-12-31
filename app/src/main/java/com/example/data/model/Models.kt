package com.example.data.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class MediaType {
    LIVE, MOVIE, SERIES
}

enum class CardStyle {
    POSTER, WIDE, COMPACT, BILLBOARD
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class FullscreenOrientation(val label: String, val shortLabel: String) {
    LANDSCAPE("Landscape – Horizontal Fullscreen", "Landscape"),
    PORTRAIT("Portrait – Vertical Fullscreen", "Portrait")
}

enum class DownloadStatus {
    QUEUED, DOWNLOADING, COMPLETED, FAILED
}

enum class LiveChannelOrder(val label: String) {
    SMART("Smart (group similar channels, numeric order)"),
    SERVER("Server order"),
    A_TO_Z("A to Z")
}

enum class MediaSortOrder(val label: String, val shortLabel: String) {
    RECENTLY_ADDED("Recently Added – Newest First", "Recently Added"),
    YEAR_NEWEST("Release Year – Newest to Oldest", "Year: Newest"),
    YEAR_OLDEST("Release Year – Oldest to Newest", "Year: Oldest"),
    TITLE_AZ("Title – A to Z", "Title: A–Z"),
    TITLE_ZA("Title – Z to A", "Title: Z–A")
}

enum class InterfaceStyle(val label: String, val arabicLabel: String) {
    CLASSIC_ORIGINAL("Classic Original", "الواجهة الكلاسيكية الأصلية"),
    CINEMATIC_PREMIUM_2("Cinematic Premium 2.0", "الواجهة السينمائية بريميوم 2.0")
}

/**
 * Preferred language for TMDb metadata (descriptions, genres, seasons, episodes, actor bios, trailers).
 * Original movie/series titles and original actor names are always preserved.
 */
enum class TmdbMetadataLanguage(val label: String, val arabicLabel: String) {
    ARABIC("العربية", "العربية"),
    ENGLISH("English", "English"),
    FOLLOW_APP("Follow App Language", "اتباع لغة التطبيق")
}

enum class KrasPremiumTheme(
    val label: String,
    val arabicLabel: String,
    val tagline: String,
    val arabicTagline: String
) {
    MIDNIGHT_BLACK(
        label = "Midnight Black",
        arabicLabel = "أسود منتصف الليل",
        tagline = "Obsidian cinema glass & crimson glow",
        arabicTagline = "زجاج سينمائي داكن وتوهج قرمزي"
    ),
    NETFLIX_RED(
        label = "Netflix Red",
        arabicLabel = "أحمر نتفليكس",
        tagline = "Iconic studio red & theater contrast",
        arabicTagline = "أحمر سينمائي أيقوني وتباين مسرحي"
    ),
    ROYAL_GOLD(
        label = "Royal Gold",
        arabicLabel = "الذهبي الملكي",
        tagline = "24K champagne gold & obsidian luxury",
        arabicTagline = "ذهب فاخر مع خلفية أوبسيديان داكنة"
    ),
    TITANIUM_SILVER(
        label = "Titanium Silver",
        arabicLabel = "فضي تيتانيوم",
        tagline = "Brushed titanium & platinum sheen",
        arabicTagline = "تيتانيوم مصقول وبريق بلاتيني"
    ),
    AMOLED_BLACK(
        label = "AMOLED Black",
        arabicLabel = "أسود AMOLED",
        tagline = "True #000000 pure OLED contrast",
        arabicTagline = "أسود نقي حقيقي لشاشات AMOLED"
    )
}

enum class AmbientCinemaIntensity(
    val label: String,
    val arabicLabel: String,
    val alphaMultiplier: Float
) {
    LOW("Low", "منخفض", 0.36f),
    MEDIUM("Medium", "متوسط", 0.62f),
    HIGH("High", "مرتفع", 0.90f)
}

enum class StartupAnimationMode(
    val label: String,
    val arabicLabel: String
) {
    CLASSIC_ORIGINAL("Classic Original", "الكلاسيكية الأصلية"),
    CINEMATIC_K_ZOOM_THROUGH("Cinematic K Zoom-Through", "العبور السينمائي عبر K"),
    DISABLED("Disabled", "معطّل")
}


@Immutable
data class Account(
    val id: String,
    val name: String,
    val serverUrl: String,
    val username: String,
    val password: String,
    val isActive: Boolean = false,
    val status: String = "Active",
    val expDate: String = "",
    val maxConnections: String = "1",
    val isDemo: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val activationDate: String = ""
)

@Immutable
data class MediaItem(
    val id: String,
    val streamId: Int,
    val name: String,
    val title: String = name,
    val type: MediaType,
    val streamIcon: String = "",
    val backdrop: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val rating: Double = 0.0,
    val year: String = "",
    val resolution: String = "",
    val quality: String = "",
    val plot: String = "",
    val genre: String = "",
    val duration: String = "",
    val streamUrl: String = "",
    val containerExtension: String = "mp4",
    val addedTimestamp: Long = System.currentTimeMillis(),
    val groupKey: String = "",
    val seq: Int = 0,
    val groupOrder: Int = 0,
    val serverOrder: Int = 0,
    val cast: String = "",
    val director: String = "",
    val tmdbId: Int = 0
)

@Immutable
data class Category(
    val categoryId: String,
    val categoryName: String,
    val parentId: Int = 0,
    val type: MediaType = MediaType.MOVIE
)

@Immutable
data class Season(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val episodes: List<Episode> = emptyList(),
    val overview: String = ""
)

@Immutable
data class Episode(
    val id: String,
    val episodeNum: Int,
    val title: String,
    val containerExtension: String = "mp4",
    val plot: String = "",
    val durationSec: Int = 0,
    val rating: Double = 0.0,
    val coverUrl: String = "",
    val streamUrl: String = "",
    val seriesId: Int = 0,
    val seasonNumber: Int = 1,
    val quality: String = ""
)

@Immutable
data class SeriesDetails(
    val seriesId: Int,
    val name: String,
    val cover: String = "",
    val backdrop: String = "",
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val rating: Double = 0.0,
    val seasons: List<Season> = emptyList(),
    val quality: String = "",
    val youtubeTrailer: String = "",
    val tmdbId: Int = 0
)

@Immutable
data class WatchProgress(
    val id: String,
    val mediaId: String,
    val title: String,
    val type: MediaType,
    val posterUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val seasonNum: Int? = null,
    val episodeNum: Int? = null,
    val streamUrl: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class FavoriteItem(
    val id: String,
    val mediaId: String,
    val type: MediaType,
    val title: String,
    val posterUrl: String,
    val rating: Double,
    val year: String,
    val categoryName: String,
    val streamUrl: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val groupKey: String = "",
    val seq: Int = 0,
    val groupOrder: Int = 0,
    val serverOrder: Int = 0,
    val quality: String = "",
    val tmdbId: Int = 0
)

@Immutable
data class DownloadItem(
    val id: String,
    val mediaId: String,
    val title: String,
    val type: MediaType,
    val posterUrl: String,
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val fileSizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val streamUrl: String = ""
)

@Immutable
data class UserSettings(
    val accentColorIndex: Int = 0, // 0: Red, 1: Cyan, 2: Gold, 3: Emerald, 4: Purple
    val blurIntensity: String = "Medium", // Off, Low, Medium, High
    val cardStyle: CardStyle = CardStyle.POSTER,
    val defaultQuality: String = "Auto", // Auto, 4K, 1080p, 720p
    val bufferSize: String = "Large", // Standard (15s), Large (30s), Aggressive (60s)
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val language: String = "Arabic", // Arabic, English
    val parentalPin: String = "",
    val parentalEnabled: Boolean = false,
    val playIntroSound: Boolean = true,
    val silenceNotificationsWhileWatching: Boolean = false,
    val liveChannelOrder: LiveChannelOrder = LiveChannelOrder.SMART,
    val autoCheckUpdates: Boolean = true,
    val backgroundPlayback: Boolean = true,
    val liveSwipeGesturesEnabled: Boolean = true,
    val tmdbProxyUrl: String = "https://kras-tmdb-proxy.asdking01.workers.dev",
    val tmdbAutoEnrichEnabled: Boolean = true,
    val tmdbAutoSyncEnabled: Boolean = true,
    val tmdbMetadataLanguage: TmdbMetadataLanguage = TmdbMetadataLanguage.ARABIC,
    // KRAS TV — Cinematic Premium 2.0 (Classic Original remains the default)
    val interfaceStyle: InterfaceStyle = InterfaceStyle.CLASSIC_ORIGINAL,
    val premiumTheme: KrasPremiumTheme = KrasPremiumTheme.MIDNIGHT_BLACK,
    val cinematicBackgroundsEnabled: Boolean = true,
    val liquidGlassNavigationEnabled: Boolean = true,
    val movieReelsEnabled: Boolean = true,
    val ambientCinemaModeEnabled: Boolean = false,
    val ambientCinemaIntensity: AmbientCinemaIntensity = AmbientCinemaIntensity.MEDIUM,
    val premiumAnimationsEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val batterySavingMode: Boolean = false,
    val reelsAutoplayEnabled: Boolean = true,
    val reelsWifiOnlyAutoplay: Boolean = true,
    // KRAS TV — 3D Logo & Cinematic K Zoom-Through Intro (fully reversible)
    val startupAnimationMode: StartupAnimationMode = StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH,
    val usePremium3DLogo: Boolean = true,
    val playZoomThroughBassSound: Boolean = false,
    // KRAS TV — Global Smart Sync Engine settings (persistent, user-configurable)
    val smartAutoSyncEnabled: Boolean = true,
    val syncWifiOnly: Boolean = false,
    val batterySavingSyncMode: Boolean = false,
    val syncIntervalMoviesHours: Int = 6,
    val syncIntervalSeriesHours: Int = 6,
    val syncIntervalLiveHours: Int = 12,
    val syncIntervalCategoriesHours: Int = 24,
    val syncIntervalEpgHours: Int = 3,
    val syncIntervalTmdbHours: Int = 24,
    val syncIntervalAccountHours: Int = 24
) {
    /**
     * Resolves whether TMDb metadata (synopses, genres, season/episode overviews, actor bios, trailers)
     * should be requested in Arabic (`ar-SA`) with automatic English (`en-US`) fallback.
     */
    fun resolvePreferArabicMetadata(): Boolean = when (tmdbMetadataLanguage) {
        TmdbMetadataLanguage.ARABIC -> true
        TmdbMetadataLanguage.ENGLISH -> false
        TmdbMetadataLanguage.FOLLOW_APP -> language.trim().lowercase().startsWith("ar")
    }

    /**
     * Returns the exact BCP-47 TMDb API language tag (`ar-SA` or `en-US`).
     */
    fun resolveTmdbLanguageTag(): String = if (resolvePreferArabicMetadata()) "ar-SA" else "en-US"
    /**
     * Restores the original Classic KRAS TV logo while strictly preserving all user data,
     * accounts, playlists, favorites, watch history, theme, and playback settings.
     */
    fun restoreOriginalLogo(): UserSettings = copy(
        usePremium3DLogo = false
    )

    /**
     * Restores the exact Classic Original appearance and disables all Premium 2.0 visual effects,
     * while strictly preserving accounts, playlists, favorites, watch history, language, parental PIN,
     * Live TV settings, and TMDb sync settings.
     */
    fun restoreOriginalAppearance(): UserSettings = copy(
        interfaceStyle = InterfaceStyle.CLASSIC_ORIGINAL,
        accentColorIndex = 0,
        premiumTheme = KrasPremiumTheme.MIDNIGHT_BLACK,
        cinematicBackgroundsEnabled = false,
        liquidGlassNavigationEnabled = false,
        movieReelsEnabled = false,
        ambientCinemaModeEnabled = false,
        ambientCinemaIntensity = AmbientCinemaIntensity.MEDIUM,
        premiumAnimationsEnabled = false,
        hapticFeedbackEnabled = false,
        batterySavingMode = false
    )
}

// Xtream Codes API DTOs
@JsonClass(generateAdapter = true)
data class XtreamAuthResponse(
    @Json(name = "user_info") val userInfo: XtreamUserInfo? = null,
    @Json(name = "server_info") val serverInfo: XtreamServerInfo? = null
)

@JsonClass(generateAdapter = true)
data class XtreamUserInfo(
    @Json(name = "username") val username: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "exp_date") val expDate: String? = null,
    @Json(name = "is_trial") val isTrial: String? = null,
    @Json(name = "active_cons") val activeCons: String? = null,
    @Json(name = "max_connections") val maxConnections: String? = null,
    @Json(name = "allowed_output_formats") val allowedFormats: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class XtreamServerInfo(
    @Json(name = "url") val url: String? = null,
    @Json(name = "port") val port: String? = null,
    @Json(name = "https_port") val httpsPort: String? = null,
    @Json(name = "server_protocol") val serverProtocol: String? = null,
    @Json(name = "timezone") val timezone: String? = null
)

@JsonClass(generateAdapter = true)
data class XtreamCategoryDto(
    @Json(name = "category_id") val categoryId: String? = null,
    @Json(name = "category_name") val categoryName: String? = null,
    @Json(name = "parent_id") val parentId: Int? = null
)

@JsonClass(generateAdapter = true)
data class XtreamLiveStreamDto(
    @Json(name = "stream_id") val streamId: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "stream_type") val streamType: String? = null,
    @Json(name = "stream_icon") val streamIcon: String? = null,
    @Json(name = "category_id") val categoryId: String? = null,
    @Json(name = "epg_channel_id") val epgChannelId: String? = null,
    @Json(name = "added") val added: String? = null
)

@JsonClass(generateAdapter = true)
data class XtreamVodStreamDto(
    @Json(name = "stream_id") val streamId: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "stream_icon") val streamIcon: String? = null,
    @Json(name = "category_id") val categoryId: String? = null,
    @Json(name = "container_extension") val containerExtension: String? = null,
    @Json(name = "rating") val rating: Any? = null, // String or Double in different servers
    @Json(name = "year") val year: String? = null,
    @Json(name = "added") val added: String? = null
)

@JsonClass(generateAdapter = true)
data class XtreamSeriesDto(
    @Json(name = "series_id") val seriesId: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "cover") val cover: String? = null,
    @Json(name = "plot") val plot: String? = null,
    @Json(name = "cast") val cast: String? = null,
    @Json(name = "director") val director: String? = null,
    @Json(name = "genre") val genre: String? = null,
    @Json(name = "releaseDate") val releaseDate: String? = null,
    @Json(name = "rating") val rating: Any? = null,
    @Json(name = "category_id") val categoryId: String? = null,
    @Json(name = "backdrop_path") val backdropPath: List<String>? = null
)
