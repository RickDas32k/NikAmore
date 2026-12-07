package com.music.nikamp

import com.music.nikamp.data.model.Song
import com.music.nikamp.data.stats.ArtistFacts
import com.music.nikamp.data.stats.RankedEntry
import com.music.nikamp.data.stats.RankedSong
import com.music.nikamp.data.stats.ReplayMonthTop
import com.music.nikamp.data.stats.ReplayPeriod
import com.music.nikamp.data.stats.ReplaySummary
import com.music.nikamp.data.stats.ReplayYearData
import com.music.nikamp.ui.replay.year.ListeningEra
import com.music.nikamp.ui.replay.year.ListeningPersonality
import com.music.nikamp.ui.replay.year.ReplayYear
import com.music.nikamp.ui.replay.year.YearSlide
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayYearModelTest {

    @Test
    fun bannerSchedule_showsRecapLandingImmediatelyInDecemberAndJanuary() {
        assertNull(ReplayYear.yearShown(LocalDate.of(2026, 11, 30)))
        assertEquals(2026, ReplayYear.yearShown(LocalDate.of(2026, 12, 4)))
        assertEquals(2026, ReplayYear.yearShown(LocalDate.of(2026, 12, 20)))
        assertEquals(2026, ReplayYear.yearShown(LocalDate.of(2026, 12, 31)))
        assertEquals(2026, ReplayYear.yearShown(LocalDate.of(2027, 1, 5)))
        assertNull(ReplayYear.yearShown(LocalDate.of(2027, 2, 1)))

        assertFalse(ReplayYear.isAutoRecapDate(LocalDate.of(2026, 11, 30)))
        assertTrue(ReplayYear.isAutoRecapDate(LocalDate.of(2026, 12, 4)))
        assertTrue(ReplayYear.isAutoRecapDate(LocalDate.of(2026, 12, 20)))
        assertTrue(ReplayYear.isAutoRecapDate(LocalDate.of(2026, 12, 25)))
        assertTrue(ReplayYear.isAutoRecapDate(LocalDate.of(2027, 1, 5)))
        assertFalse(ReplayYear.isAutoRecapDate(LocalDate.of(2027, 2, 1)))

        assertNull(ReplayYear.comingSoonYear(LocalDate.of(2026, 12, 4)))
        assertNull(ReplayYear.comingSoonYear(LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun planClips_matchesDisplayedSlideSongsEvenWhenInTopFive() {
        fun makeSong(id: String, title: String, artist: String, album: String) = Song(
            videoId = id,
            title = title,
            artist = artist,
            thumbnailUrl = null,
            albumName = album,
            fromAutoplay = false,
        )
        val song1 = makeSong("id1aaaaaaaa", "One", "Artist A", "Album Top")
        val song2 = makeSong("id2bbbbbbbb", "Two", "Artist A", "Album Two")
        val song3 = makeSong("id3cccccccc", "Three", "Artist B", "Album Three")
        val song4 = makeSong("id4dddddddd", "Four", "Artist C", "Album Four")
        val song5 = makeSong("id5eeeeeeee", "Five", "Artist D", "Album Five")
        val song6 = makeSong("id6ffffffff", "Six", "Artist E", "Album Six")

        val rankedSongs = listOf(song1, song2, song3, song4, song5, song6).mapIndexed { i, song ->
            RankedSong(song = song, ms = (600_000L - i * 50_000L), plays = 10 - i)
        }
        val summary = ReplaySummary(
            period = ReplayPeriod.THIS_YEAR,
            label = "2026",
            totalMs = 3_000_000L,
            totalPlays = 50,
            songs = rankedSongs,
            artists = listOf(
                RankedEntry("Artist A", null, null, null, 1_150_000L, 19),
                RankedEntry("Artist B", null, null, null, 500_000L, 8),
                RankedEntry("Artist C", null, null, null, 450_000L, 7),
            ),
            albums = listOf(
                RankedEntry("Album Top", "Artist A", null, null, 600_000L, 10),
                RankedEntry("Album Two", "Artist A", null, null, 550_000L, 9),
                RankedEntry("Album Three", "Artist B", null, null, 500_000L, 8),
            ),
            genres = emptyList(),
            hourOfDay = List(24) { if (it == 21) 1_000_000L else 0L },
            busiestDay = "2026-11-12",
            busiestDayMs = 300_000L,
            distinctSongs = 6,
            distinctArtists = 5,
            distinctAlbums = 6,
            since = "2026-01",
        )
        val data = ReplayYearData(
            year = 2026,
            summary = summary,
            dayMs = mapOf("2026-11-12" to 300_000L),
            monthTops = listOf(
                ReplayMonthTop(YearMonth.of(2026, 10), rankedSongs[2]),
                ReplayMonthTop(YearMonth.of(2026, 11), rankedSongs[0]),
            ),
            busiestDaySong = song1,
        )

        val replay = ReplayYear(data)
        assertEquals(song1, replay.clips[YearSlide.SONG_REVEAL])
        assertEquals(song1, replay.clips[YearSlide.SUMMARY])
        assertEquals(song2, replay.clips[YearSlide.TOP_SONGS])
        assertEquals(song1, replay.clips[YearSlide.BUSIEST_DAY])
        assertEquals("Album Top", replay.clips[YearSlide.ALBUMS]?.albumName)
        assertTrue(replay.clips[YearSlide.MONTHS] in listOf(song1, song3))
    }

    @Test
    fun listeningAgeAndGenres_deriveDistinctAgesAndLocalGenresWithoutLastFmKey() {
        assertTrue("Electronic" in ArtistFacts.inferLocalGenres("Daft Punk"))
        assertTrue("Jazz" in ArtistFacts.inferLocalGenres("Miles Davis"))
        assertTrue("Desi" in ArtistFacts.inferLocalGenres("Arijit Singh"))
        assertTrue("Punjabi" in ArtistFacts.inferLocalGenres("Diljit Dosanjh"))

        fun summaryWith(genres: List<RankedEntry>, albumTitle: String) = ReplaySummary(
            period = ReplayPeriod.THIS_YEAR,
            label = "2026",
            totalMs = 1_200_000L,
            totalPlays = 20,
            songs = listOf(
                RankedSong(
                    Song("vid1", "Track", "Artist", null, albumName = albumTitle, fromAutoplay = false),
                    1_200_000L,
                    20,
                ),
            ),
            artists = listOf(RankedEntry("Artist", null, null, null, 1_200_000L, 20)),
            albums = listOf(RankedEntry(albumTitle, "Artist", null, null, 1_200_000L, 20)),
            genres = genres,
            hourOfDay = List(24) { if (it == 22) 1_000_000L else 0L },
            busiestDay = "2026-12-01",
            busiestDayMs = 600_000L,
            distinctSongs = 5,
            distinctArtists = 4,
            distinctAlbums = 2,
            since = "2026-01",
        )

        val modernProfile = ReplayYear.listeningAgeOf(
            summary = summaryWith(
                listOf(RankedEntry("Electronic", null, null, null, 900_000L, 15)),
                albumTitle = "Future Club (2025)",
            ),
            personality = ListeningPersonality.NIGHT_OWL,
            referenceYear = 2026,
            eraYearLookup = { 2025 },
        )!!
        assertTrue(modernProfile.age in 18..26)
        assertTrue(modernProfile.era in listOf(ListeningEra.GEN_Z_PULSE, ListeningEra.MODERN_WAVE))

        val vintageProfile = ReplayYear.listeningAgeOf(
            summary = summaryWith(
                listOf(RankedEntry("Jazz", null, null, null, 900_000L, 15)),
                albumTitle = "Blue Note Sessions 1965",
            ),
            personality = ListeningPersonality.EARLY_BIRD,
            referenceYear = 2026,
            eraYearLookup = { 1965 },
        )!!
        assertTrue(vintageProfile.age >= 55)
        assertTrue(vintageProfile.era in listOf(ListeningEra.TIMELESS_CLASSICS, ListeningEra.OLD_SOUL))
    }
}
