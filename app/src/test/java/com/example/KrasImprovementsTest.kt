package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.api.M3uPlaylistParser
import com.example.player.ExoPlayerWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KrasImprovementsTest {

    @Test
    fun `m3u parser preserves distinct Arabic categories and ignores numeric tvg-id for tmdbId`() {
        val arabicM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="101" tvg-logo="http://img/sport.png" group-title="قنوات رياضية",beIN Sports 1 FHD
            http://iptv.example.com/live/u/p/101.m3u8
            #EXTINF:-1 tvg-id="202" tvg-logo="http://img/news.png" group-title="قنوات إخبارية",Al Jazeera HD
            http://iptv.example.com/live/u/p/202.m3u8
            #EXTINF:-1 tvg-id="303" tmdb-id="27205" group-title="أفلام أجنبية",Inception (2010) 4K
            http://iptv.example.com/movie/u/p/5001.mp4
            #EXTINF:-1 tvg-id="404" group-title="أفلام عربية",الفيل الأزرق (2014) FHD
            http://iptv.example.com/movie/u/p/5002.mp4
        """.trimIndent()

        val parsed = M3uPlaylistParser.parse(arabicM3u, "acc_arabic")

        assertEquals(2, parsed.liveCategories.size)
        assertNotEquals(parsed.liveCategories[0].categoryId, parsed.liveCategories[1].categoryId)

        assertEquals(2, parsed.movieCategories.size)
        assertNotEquals(parsed.movieCategories[0].categoryId, parsed.movieCategories[1].categoryId)

        // Numeric tvg-id="101" must NOT be mistaken for a TMDb ID
        assertEquals(0, parsed.liveStreams[0].tmdbId)
        assertEquals(0, parsed.movies.first { it.name.contains("الفيل") }.tmdbId)

        // Explicit tmdb-id="27205" MUST be parsed
        assertEquals(27205, parsed.movies.first { it.name.contains("Inception") }.tmdbId)
    }

    @Test
    fun `exoPlayerWrapper tracks playback speed and resets to 1x on stop`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val wrapper = ExoPlayerWrapper(context)

        assertEquals(1.0f, wrapper.playbackSpeed.value, 0.001f)
        wrapper.setPlaybackSpeed(1.5f)
        assertEquals(1.5f, wrapper.playbackSpeed.value, 0.001f)

        // Clamps out-of-range speeds safely
        wrapper.setPlaybackSpeed(10.0f)
        assertEquals(3.0f, wrapper.playbackSpeed.value, 0.001f)

        wrapper.stop()
        assertEquals(1.0f, wrapper.playbackSpeed.value, 0.001f)
        assertTrue(wrapper.errorMessage.value == null)
    }

    @Test
    fun `exoPlayerWrapper computes staggered reconnect backoff and clamps subtitle settings`() {
        assertEquals(800L, ExoPlayerWrapper.computeReconnectDelayMs(1))
        assertEquals(1_800L, ExoPlayerWrapper.computeReconnectDelayMs(2))
        assertEquals(3_200L, ExoPlayerWrapper.computeReconnectDelayMs(3))

        assertEquals(-5_000L, ExoPlayerWrapper.clampSubtitleSyncOffsetMs(-9_000L))
        assertEquals(5_000L, ExoPlayerWrapper.clampSubtitleSyncOffsetMs(9_000L))
        assertEquals(250L, ExoPlayerWrapper.clampSubtitleSyncOffsetMs(250L))

        assertEquals(0.75f, ExoPlayerWrapper.clampSubtitleFontScale(0.2f), 0.001f)
        assertEquals(1.50f, ExoPlayerWrapper.clampSubtitleFontScale(3.0f), 0.001f)

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val wrapper = ExoPlayerWrapper(context)
        wrapper.adjustSubtitleSyncOffset(250L)
        wrapper.adjustSubtitleSyncOffset(250L)
        assertEquals(500L, wrapper.subtitleStyle.value.syncOffsetMs)
        wrapper.resetSubtitleSyncOffset()
        assertEquals(0L, wrapper.subtitleStyle.value.syncOffsetMs)
    }

    @Test
    fun `episode watch status resolves unwatched in-progress and watched thresholds`() {
        assertEquals(
            com.example.ui.screens.EpisodeWatchStatus.UNWATCHED,
            com.example.ui.screens.resolveEpisodeWatchStatus(0.0f)
        )
        assertEquals(
            com.example.ui.screens.EpisodeWatchStatus.IN_PROGRESS,
            com.example.ui.screens.resolveEpisodeWatchStatus(0.45f)
        )
        assertEquals(
            com.example.ui.screens.EpisodeWatchStatus.WATCHED,
            com.example.ui.screens.resolveEpisodeWatchStatus(0.92f)
        )
    }
}
