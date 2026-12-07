package com.music.nikamp.ui.replay.year

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.music.nikamp.data.model.Song
import com.music.nikamp.data.stats.AccountReplay
import com.music.nikamp.data.stats.ArtistFacts
import com.music.nikamp.data.stats.ListeningStats
import com.music.nikamp.data.stats.RankedSong
import com.music.nikamp.data.stats.ReplaySummary
import com.music.nikamp.data.stats.ReplayYearData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.util.Locale
import kotlin.math.roundToInt

enum class YearSlide {
    OPENER, MINUTES, BUSIEST_DAY, CLOCK, GENRES, LISTENING_AGE, ARTIST_REVEAL, TOP_ARTISTS,
    SONG_REVEAL, TOP_SONGS, ALBUMS, MONTHS, DISCOVERY, SUMMARY;

    val revealAtMs: Long
        get() = when (this) {
            ARTIST_REVEAL -> 3_400L
            SONG_REVEAL -> 3_000L
            OPENER -> 1_200L
            else -> 1_600L
        }

    val hue: Float
        get() = HUES[ordinal]

    private companion object {
        val HUES = floatArrayOf(0f, 40f, 75f, 120f, 160f, 190f, 215f, 240f, 270f, 300f, 330f, 20f, 100f, 180f)
    }
}

enum class ListeningPersonality { NIGHT_OWL, EARLY_BIRD, GOLDEN_HOUR, DAYTIME, ALL_DAY }

enum class ListeningEra {
    GEN_Z_PULSE,
    MODERN_WAVE,
    CROSSOVER_2010S,
    RETRO_90S_2000S,
    TIMELESS_CLASSICS,
    OLD_SOUL,
}

data class ListeningAgeProfile(
    val age: Int,
    val era: ListeningEra,
    val topGenres: List<String>,
)

class ReplayYear(val data: ReplayYearData) {
    val year: Int get() = data.year
    private val summary get() = data.summary

    val personality: ListeningPersonality? = personalityOf(summary.hourOfDay)
    val listeningAge: ListeningAgeProfile? = listeningAgeOf(summary, personality, year)
    val slides: List<YearSlide> = YearSlide.entries.filter(::eligible)
    val clips: Map<YearSlide, Song?> = planClips()

    private fun eligible(slide: YearSlide): Boolean = when (slide) {
        YearSlide.BUSIEST_DAY -> summary.busiestDay != null && summary.busiestDayMs > 0
        YearSlide.CLOCK -> personality != null
        YearSlide.GENRES -> summary.genres.isNotEmpty()
        YearSlide.LISTENING_AGE -> listeningAge != null
        YearSlide.ARTIST_REVEAL -> summary.artists.isNotEmpty()
        YearSlide.TOP_ARTISTS -> summary.artists.size >= 3
        YearSlide.TOP_SONGS -> summary.songs.size >= 3
        YearSlide.ALBUMS -> summary.albums.size >= 3
        YearSlide.MONTHS -> data.monthTops.size >= 2
        else -> true
    }

    private fun planClips(): Map<YearSlide, Song?> {
        val songs = summary.songs
        val first = songs.firstOrNull()?.song
        val second = songs.getOrNull(1)?.song
        val used = mutableSetOf<String>().apply {
            first?.let { add(it.videoId) }
            second?.let { add(it.videoId) }
        }
        fun claim(song: Song?): Song? = song?.also { used += it.videoId }
        fun by(artist: String?): Song? = artist?.let {
            topSongBy(songs, it, used)
                ?: topSongBy(songs, it, setOfNotNull(first?.videoId))
                ?: topSongBy(songs, it, emptySet())
        }

        val artistReveal = claim(by(summary.artists.firstOrNull()?.title))
        val topArtists = claim(by(summary.artists.getOrNull(1)?.title) ?: by(summary.artists.firstOrNull()?.title))
        val topSongs = second ?: first

        val rest = songs.drop(TOP_RESERVED).map { it.song } +
            songs.drop(2).take(TOP_RESERVED - 2).reversed().map { it.song }
        fun next(): Song? = claim(rest.firstOrNull { it.videoId !in used })
            ?: songs.firstOrNull { it.song.videoId !in used }?.song
            ?: second
            ?: first

        val genreArtist = summary.genres.firstOrNull()?.title?.let { genre ->
            summary.artists.firstOrNull { genre in ArtistFacts.genresFor(it.title) }?.title
        }
        val topAlbum = summary.albums.firstOrNull()?.title
        val albumSong = topAlbum?.let { album ->
            songs.firstOrNull { it.song.albumName.equals(album, ignoreCase = true) && it.song.videoId !in used }?.song
                ?: songs.firstOrNull { it.song.albumName.equals(album, ignoreCase = true) }?.song
        }
        val monthSong = data.monthTops.asReversed().firstOrNull { it.song.song.videoId !in used }?.song?.song
            ?: data.monthTops.lastOrNull()?.song?.song

        val planned = HashMap<YearSlide, Song?>()
        planned[YearSlide.SONG_REVEAL] = first
        planned[YearSlide.SUMMARY] = first
        planned[YearSlide.ARTIST_REVEAL] = artistReveal
        planned[YearSlide.TOP_ARTISTS] = topArtists
        planned[YearSlide.TOP_SONGS] = topSongs
        if (YearSlide.BUSIEST_DAY in slides) planned[YearSlide.BUSIEST_DAY] = claim(data.busiestDaySong) ?: next()
        if (YearSlide.GENRES in slides) planned[YearSlide.GENRES] = claim(by(genreArtist)) ?: next()
        if (YearSlide.ALBUMS in slides) planned[YearSlide.ALBUMS] = claim(albumSong) ?: next()
        if (YearSlide.MONTHS in slides) planned[YearSlide.MONTHS] = claim(monthSong) ?: next()
        slides.filter { it !in planned }.forEach { planned[it] = next() }

        return LinkedHashMap<YearSlide, Song?>().apply { slides.forEach { put(it, planned[it]) } }
    }

    companion object {
        /**
         * Which year's story is offered on [today], or null when it isn't up:
         * December 1st through January (for the year that just ended).
         */
        fun yearShown(today: LocalDate): Int? = when {
            today.month == Month.DECEMBER -> today.year
            today.month == Month.JANUARY -> today.year - 1
            else -> null
        }

        fun isAutoRecapDate(today: LocalDate): Boolean = yearShown(today) != null

        fun comingSoonYear(today: LocalDate): Int? = null

        fun topSongBy(songs: List<RankedSong>, artist: String, avoid: Set<String>): Song? {
            val want = artist.trim().lowercase(Locale.ROOT)
            return songs.firstOrNull { ranked ->
                ranked.song.videoId !in avoid &&
                    (ListeningStats.primaryArtist(ranked.song.artist) ?: ranked.song.artist)
                        .trim().lowercase(Locale.ROOT) == want
            }?.song
        }

        fun personalityOf(hours: List<Long>): ListeningPersonality? {
            val total = hours.sum().toDouble()
            if (total <= 0) return null
            fun share(range: IntRange) = range.sumOf { hours.getOrElse(it) { 0L } } / total
            val night = share(22..23) + share(0..3)
            val morning = share(5..9)
            val evening = share(17..21)
            val daytime = share(10..16)
            return when {
                night >= 0.30 -> ListeningPersonality.NIGHT_OWL
                morning >= 0.30 -> ListeningPersonality.EARLY_BIRD
                evening >= 0.40 -> ListeningPersonality.GOLDEN_HOUR
                daytime >= 0.50 -> ListeningPersonality.DAYTIME
                else -> ListeningPersonality.ALL_DAY
            }
        }

        /**
         * Estimates the user's Listening Age (`18..82`) from release eras (cached artist
         * release years + album title years) combined with their weighted genre palette.
         */
        fun listeningAgeOf(
            summary: ReplaySummary,
            personality: ListeningPersonality?,
            referenceYear: Int,
            eraYearLookup: (String) -> Int? = ArtistFacts::eraYearFor,
        ): ListeningAgeProfile? {
            if (summary.isEmpty) return null

            var eraWeightSum = 0.0
            var eraWeightedYearSum = 0.0
            summary.artists.take(12).forEach { artist ->
                val eraYr = eraYearLookup(artist.title) ?: return@forEach
                if (eraYr in MIN_LISTENING_ERA_YEAR..referenceYear) {
                    val w = artist.ms.coerceAtLeast(1L).toDouble()
                    eraWeightedYearSum += eraYr * w
                    eraWeightSum += w
                }
            }
            summary.albums.take(10).forEach { album ->
                val yr = YEAR_IN_TITLE.find(album.title)?.groupValues?.get(1)?.toIntOrNull() ?: return@forEach
                if (yr in MIN_LISTENING_ERA_YEAR..referenceYear) {
                    val w = album.ms.coerceAtLeast(1L).toDouble()
                    eraWeightedYearSum += yr * w
                    eraWeightSum += w
                }
            }
            val eraImpliedAge = if (eraWeightSum > 0.0) {
                val avgEra = eraWeightedYearSum / eraWeightSum
                20.0 + (referenceYear - avgEra).coerceAtLeast(0.0) * 0.95
            } else {
                null
            }

            var genreWeightSum = 0.0
            var genreAgeSum = 0.0
            summary.genres.forEach { genre ->
                val tasteAge = genreTasteAge(genre.title)
                val w = genre.ms.coerceAtLeast(1L).toDouble()
                genreAgeSum += tasteAge * w
                genreWeightSum += w
            }
            val genreImpliedAge = if (genreWeightSum > 0.0) genreAgeSum / genreWeightSum else null

            val rawAge = when {
                eraImpliedAge != null && genreImpliedAge != null ->
                    eraImpliedAge * 0.62 + genreImpliedAge * 0.38
                eraImpliedAge != null -> eraImpliedAge
                genreImpliedAge != null -> genreImpliedAge
                else -> 25.0 + ((summary.distinctArtists.coerceAtMost(40)) * 0.12)
            }
            val rhythmDelta = when (personality) {
                ListeningPersonality.NIGHT_OWL -> -2.0
                ListeningPersonality.EARLY_BIRD -> 3.0
                ListeningPersonality.GOLDEN_HOUR -> 1.0
                else -> 0.0
            }
            val finalAge = (rawAge + rhythmDelta).roundToInt().coerceIn(MIN_LISTENING_AGE, MAX_LISTENING_AGE)
            val era = when {
                finalAge <= 22 -> ListeningEra.GEN_Z_PULSE
                finalAge <= 28 -> ListeningEra.MODERN_WAVE
                finalAge <= 36 -> ListeningEra.CROSSOVER_2010S
                finalAge <= 47 -> ListeningEra.RETRO_90S_2000S
                finalAge <= 59 -> ListeningEra.TIMELESS_CLASSICS
                else -> ListeningEra.OLD_SOUL
            }
            val topGenres = summary.genres.take(3).map { it.title }
            return ListeningAgeProfile(age = finalAge, era = era, topGenres = topGenres)
        }

        private fun genreTasteAge(genre: String): Double = when (genre.trim().lowercase(Locale.ROOT)) {
            "hyperpop", "phonk", "drill" -> 19.0
            "trap", "k-pop", "cloud rap", "dubstep" -> 21.0
            "edm", "house", "deep house", "techno", "trance", "drum & bass", "synthpop",
            "indie pop", "lo-fi", "afrobeats", "reggaeton", "pop" -> 24.0
            "electronic", "hip-hop", "rap", "r&b", "punjabi", "desi", "chillout",
            "downtempo", "dancehall", "j-pop" -> 27.0
            "indie", "indie rock", "alternative", "alternative rock", "bollywood",
            "post-rock", "post-punk", "emo", "metalcore", "dream pop" -> 31.0
            "rock", "hard rock", "grunge", "metal", "heavy metal", "punk", "punk rock",
            "sufi", "soundtrack", "reggae", "singer-songwriter", "acoustic", "shoegaze" -> 38.0
            "funk", "soul", "disco", "blues", "country", "folk", "ghazal", "britpop" -> 48.0
            "jazz", "bossa nova", "swing", "big band", "motown", "classical", "opera" -> 58.0
            else -> 28.0
        }

        private val YEAR_IN_TITLE = Regex("""\b(19[5-9]\d|20[0-2]\d)\b""")
    }
}

@Composable
fun rememberReplayYear(active: Boolean, signedIn: Boolean): ReplayYear? {
    var year by remember { mutableStateOf<ReplayYear?>(null) }
    LaunchedEffect(active, signedIn) {
        if (!active) return@LaunchedEffect
        val shown = ReplayYear.yearShown(LocalDate.now()) ?: run { year = null; return@LaunchedEffect }
        delay(HOME_SETTLE_MS)
        suspend fun load(): ReplayYear? {
            val data = if (signedIn) AccountReplay.year(shown) else ListeningStats.year(shown)
            return if (data.summary.isEmpty) null else ReplayYear(data)
        }
        val initial = load()
        year = initial
        if (initial != null) {
            launch {
                val topArtists = initial.data.summary.artists.take(8).map { it.title }
                ArtistFacts.warmMissing(topArtists)
            }
        }
        launch {
            AccountReplay.revision.drop(1).collectLatest {
                if (signedIn) {
                    val refreshed = load()
                    year = refreshed
                    if (refreshed != null) {
                        ArtistFacts.warmMissing(refreshed.data.summary.artists.take(8).map { it.title })
                    }
                }
            }
        }
        ArtistFacts.revision.drop(1).collectLatest {
            delay(FACT_SETTLE_MS)
            year = load()
        }
    }
    return year
}

private const val HOME_SETTLE_MS = 900L
private const val FACT_SETTLE_MS = 900L
private const val TOP_RESERVED = 5
private const val MIN_LISTENING_ERA_YEAR = 1950
private const val MIN_LISTENING_AGE = 18
private const val MAX_LISTENING_AGE = 82
