package com.music.nikamp

import com.music.nikamp.data.innertube.InnertubeParser
import com.music.nikamp.data.model.Song
import com.music.nikamp.data.stats.AccountReplay
import com.music.nikamp.data.stats.RankedEntry
import com.music.nikamp.data.stats.RankedSong
import com.music.nikamp.data.stats.ReplayPeriod
import com.music.nikamp.data.stats.ReplaySummary
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountReplayTest {

    @Test
    fun mergeForTest_combinesAppListeningStatsAndYouTubeAccountDataWithoutDoubleCountingOverlap() {
        val today = LocalDate.of(2026, 12, 4)
        val appOnlySong = Song("app_song_01", "App Exclusive", "Arijit Singh", null, fromAutoplay = false)
        val sharedSong = Song("shared_0001", "Shared Track", "Daft Punk", null, durationText = "3:20", fromAutoplay = false)
        val ytOnlySong = Song("yt_song_001", "YouTube Exclusive", "Miles Davis", null, durationText = "4:00", fromAutoplay = false)

        val local = ReplaySummary(
            period = ReplayPeriod.THIS_YEAR,
            label = "2026",
            totalMs = 900_000L,
            totalPlays = 5,
            songs = listOf(
                RankedSong(appOnlySong, ms = 600_000L, plays = 3),
                RankedSong(sharedSong, ms = 300_000L, plays = 2),
            ),
            artists = listOf(
                RankedEntry("Arijit Singh", null, null, null, 600_000L, 3),
                RankedEntry("Daft Punk", null, null, null, 300_000L, 2),
            ),
            albums = emptyList(),
            genres = emptyList(),
            hourOfDay = List(24) { if (it == 21) 900_000L else 0L },
            busiestDay = "2026-12-01",
            busiestDayMs = 600_000L,
            distinctSongs = 2,
            distinctArtists = 2,
            distinctAlbums = 0,
            since = "2026-03",
        )

        val merged = AccountReplay.mergeForTest(
            period = ReplayPeriod.THIS_YEAR,
            today = today,
            historySections = listOf(
                InnertubeParser.HistorySection("Today", listOf(sharedSong, ytOnlySong)),
            ),
            recapSongs = emptyList(),
            listenAgainSongs = emptyList(),
            local = local,
        )

        val ids = merged.songs.map { it.song.videoId }.toSet()
        assertEquals(setOf("app_song_01", "shared_0001", "yt_song_001"), ids)
        // Shared song takes max(local=300s, yt=200s) rather than summing overlapping plays twice
        assertEquals(300_000L, merged.songs.first { it.song.videoId == "shared_0001" }.ms)
        // Total includes appOnly (600s) + shared (300s) + ytOnly (240s)
        assertEquals(600_000L + 300_000L + 240_000L, merged.totalMs)
        // Genres inferred across merged App + YT artists (Desi, Electronic, Jazz)
        val genreNames = merged.genres.map { it.title }.toSet()
        assertTrue("Desi" in genreNames)
        assertTrue("Electronic" in genreNames)
        assertTrue("Jazz" in genreNames)
    }

    @Test
    fun parseSectionDate_parsesTodayYesterdayAndMonthHeadings() {
        val today = LocalDate.of(2026, 12, 4)
        assertEquals(today, AccountReplay.parseSectionDate("Today", 0, today))
        assertEquals(today.minusDays(1), AccountReplay.parseSectionDate("Yesterday", 1, today))
        assertEquals(LocalDate.of(2026, 10, 15), AccountReplay.parseSectionDate("October", 3, today))
    }
}
