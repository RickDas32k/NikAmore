package com.music.nikamp.data.stats

import android.content.Context
import android.util.Log
import com.music.nikamp.data.YtMusicRepository
import com.music.nikamp.data.innertube.Innertube
import com.music.nikamp.data.model.Song
import com.music.nikamp.data.model.durationMillis
import java.io.File
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Fetches Replay/Recap data from the signed-in YouTube Music account
 * (`FEmusic_history`, `FEmusic_listening_review`, Recap playlists, and
 * `"Listen again"`) and merges it with the app's local [ListeningStats].
 *
 * When signed out, callers read exclusively from [ListeningStats] (local app data only).
 */
object AccountReplay {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private lateinit var cacheFile: File
    private val ready: Boolean get() = this::cacheFile.isInitialized

    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cached: StoredAccountReplay? = null

    @Volatile
    private var lastAttemptedKey: String? = null

    @Volatile
    private var lastAttemptAtMs: Long = 0L

    @Volatile
    private var stale: Boolean = false

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun init(context: Context) {
        cacheFile = File(context.applicationContext.filesDir, FILE_NAME)
        scope.launch {
            loadFromDisk()
            if (Innertube.cookie != null) {
                refreshIfNeeded(LocalDate.now().year)
            }
        }
    }

    fun invalidate() {
        stale = true
        lastAttemptAtMs = 0L
    }

    fun clear() {
        cached = null
        lastAttemptedKey = null
        lastAttemptAtMs = 0L
        stale = false
        if (ready) {
            scope.launch { runCatching { cacheFile.delete() } }
        }
        _revision.value++
    }

    suspend fun refreshIfNeeded(year: Int = LocalDate.now().year, force: Boolean = false) {
        val accountKey = currentAccountKey() ?: return
        loadFromDisk()
        val current = cached
        val now = System.currentTimeMillis()
        val cacheFresh = current != null &&
            current.accountKey == accountKey &&
            current.year == year &&
            !stale &&
            (now - current.fetchedAtMs) < REFRESH_TTL_MS
        if (!force && cacheFresh) return
        if (!force && lastAttemptedKey == accountKey && !stale && (now - lastAttemptAtMs) < RETRY_COOLDOWN_MS) {
            return
        }

        lock.withLock {
            val activeKey = currentAccountKey() ?: return
            val existing = cached
            val lockedNow = System.currentTimeMillis()
            val freshNow = existing != null &&
                existing.accountKey == activeKey &&
                existing.year == year &&
                !stale &&
                (lockedNow - existing.fetchedAtMs) < REFRESH_TTL_MS
            if (!force && freshNow) return
            if (!force && lastAttemptedKey == activeKey && !stale && (lockedNow - lastAttemptAtMs) < RETRY_COOLDOWN_MS) {
                return
            }

            lastAttemptedKey = activeKey
            lastAttemptAtMs = lockedNow
            val snapshot = YtMusicRepository.accountReplay(year).getOrNull() ?: return
            val stored = StoredAccountReplay(
                accountKey = activeKey,
                year = year,
                fetchedAtMs = System.currentTimeMillis(),
                sections = snapshot.historySections.map { sec ->
                    StoredHistorySection(
                        heading = sec.heading,
                        songs = sec.songs.map(::toStoredSong),
                    )
                },
                recapSongs = snapshot.recapSongs.map(::toStoredSong),
                listenAgainSongs = snapshot.listenAgainSongs.map(::toStoredSong),
            )
            cached = stored
            stale = false
            saveToDisk(stored)
            _revision.value++
        }
    }

    suspend fun summary(period: ReplayPeriod): ReplaySummary = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        if (Innertube.cookie != null) {
            refreshIfNeeded(today.year)
        }
        val local = ListeningStats.summary(period)
        val snapshot = activeSnapshot() ?: return@withContext local
        val aggregated = aggregate(
            snapshot = snapshot,
            targetYear = if (period == ReplayPeriod.ALL_TIME) null else today.year,
            range = if (period == ReplayPeriod.THIS_WEEK || period == ReplayPeriod.THIS_MONTH) {
                period.range(today)
            } else {
                null
            },
            includeRecapAndListenAgain = period == ReplayPeriod.THIS_YEAR || period == ReplayPeriod.ALL_TIME,
            today = today,
        )
        if (aggregated.tracks.isEmpty()) return@withContext local
        mergeIntoSummary(period, today, aggregated, local)
    }

    suspend fun year(year: Int): ReplayYearData = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        if (Innertube.cookie != null) {
            refreshIfNeeded(year)
        }
        val local = ListeningStats.year(year)
        val snapshot = activeSnapshot() ?: return@withContext local
        val aggregated = aggregate(
            snapshot = snapshot,
            targetYear = year,
            range = null,
            includeRecapAndListenAgain = true,
            today = today,
        )
        if (aggregated.tracks.isEmpty()) return@withContext local

        val mergedSummary = mergeIntoSummary(
            period = ReplayPeriod.THIS_YEAR,
            today = today,
            aggregated = aggregated,
            local = local.summary,
        ).copy(label = year.toString())

        val dayMs = HashMap(local.dayMs)
        aggregated.dayMs.forEach { (date, ms) ->
            dayMs[date] = maxOf(dayMs[date] ?: 0L, ms)
        }

        val monthTopsByMonth = HashMap<YearMonth, ReplayMonthTop>()
        local.monthTops.forEach { monthTopsByMonth[it.month] = it }
        aggregated.monthTops.forEach { acc ->
            val existing = monthTopsByMonth[acc.month]
            if (existing == null || acc.song.ms > existing.song.ms) {
                monthTopsByMonth[acc.month] = acc
            }
        }
        val monthTops = monthTopsByMonth.entries.sortedBy { it.key }.map { it.value }

        val busiest = dayMs.entries.maxByOrNull { it.value }
        val busiestSummary = if (busiest != null && busiest.value > mergedSummary.busiestDayMs) {
            mergedSummary.copy(busiestDay = busiest.key, busiestDayMs = busiest.value)
        } else {
            mergedSummary
        }

        val busiestDaySong = busiestSummary.busiestDay?.let { date ->
            aggregated.dayBestTrack[date]?.let { id ->
                busiestSummary.songs.firstOrNull { it.song.videoId == id }?.song
            } ?: local.busiestDaySong
                ?: busiestSummary.songs.firstOrNull()?.song
        }

        ReplayYearData(
            year = year,
            summary = busiestSummary,
            dayMs = dayMs,
            monthTops = monthTops,
            busiestDaySong = busiestDaySong,
        )
    }

    private fun activeSnapshot(): StoredAccountReplay? {
        val key = currentAccountKey() ?: return null
        return cached?.takeIf { it.accountKey == key }
    }

    private class AggregatedAccount(
        val tracks: Map<String, TrackAcc>,
        val artists: Map<String, NameAcc>,
        val albums: Map<String, NameAcc>,
        val dayMs: Map<String, Long>,
        val monthTops: List<ReplayMonthTop>,
        val dayBestTrack: Map<String, String>,
        val earliestMonth: String?,
    )

    private class TrackAcc(
        val song: Song,
        var ms: Long = 0L,
        var plays: Int = 0,
    )

    private class NameAcc(
        val title: String,
        val subtitle: String? = null,
        var art: String? = null,
        var browseId: String? = null,
        var ms: Long = 0L,
        var plays: Int = 0,
    )

    private fun aggregate(
        snapshot: StoredAccountReplay,
        targetYear: Int?,
        range: Pair<LocalDate, LocalDate>?,
        includeRecapAndListenAgain: Boolean,
        today: LocalDate,
    ): AggregatedAccount {
        val tracks = LinkedHashMap<String, TrackAcc>()
        val artists = LinkedHashMap<String, NameAcc>()
        val albums = LinkedHashMap<String, NameAcc>()
        val dayMs = HashMap<String, Long>()
        val perMonthTracks = HashMap<YearMonth, HashMap<String, TrackAcc>>()
        val perDayTracks = HashMap<String, HashMap<String, Long>>()
        var earliestMonth: String? = null

        fun addEntry(song: Song, ms: Long, plays: Int, date: LocalDate?) {
            if (song.videoId.isBlank() || ms <= 0L) return
            val track = tracks.getOrPut(song.videoId) { TrackAcc(song) }
            track.ms += ms
            track.plays += plays

            val leadArtist = ListeningStats.primaryArtist(song.artist) ?: song.artist.trim()
            if (leadArtist.isNotEmpty()) {
                ArtistFacts.noticed(leadArtist)
                val key = leadArtist.lowercase(Locale.ROOT)
                val acc = artists.getOrPut(key) {
                    NameAcc(title = leadArtist, art = song.thumbnailUrl, browseId = song.artistId)
                }
                acc.ms += ms
                acc.plays += plays
                if (acc.art == null) acc.art = song.thumbnailUrl
                if (acc.browseId == null) acc.browseId = song.artistId
            }

            song.albumName?.trim()?.takeIf { it.isNotEmpty() }?.let { albumName ->
                val albumKey = albumName.lowercase(Locale.ROOT) + "\u001F" + song.artist.lowercase(Locale.ROOT)
                val acc = albums.getOrPut(albumKey) {
                    NameAcc(
                        title = albumName,
                        subtitle = song.artist.ifBlank { null },
                        art = song.thumbnailUrl,
                        browseId = song.albumId,
                    )
                }
                acc.ms += ms
                acc.plays += plays
                if (acc.art == null) acc.art = song.thumbnailUrl
                if (acc.browseId == null) acc.browseId = song.albumId
            }

            if (date != null) {
                val dateKey = "%04d-%02d-%02d".format(Locale.ROOT, date.year, date.monthValue, date.dayOfMonth)
                dayMs[dateKey] = (dayMs[dateKey] ?: 0L) + ms
                val dayMap = perDayTracks.getOrPut(dateKey) { HashMap() }
                dayMap[song.videoId] = (dayMap[song.videoId] ?: 0L) + ms

                val ym = YearMonth.from(date)
                val ymStr = ym.toString()
                if (earliestMonth == null || ymStr < earliestMonth!!) earliestMonth = ymStr
                val monthMap = perMonthTracks.getOrPut(ym) { HashMap() }
                val mAcc = monthMap.getOrPut(song.videoId) { TrackAcc(song) }
                mAcc.ms += ms
                mAcc.plays += plays
            }
        }

        snapshot.sections.forEachIndexed { sectionIndex, section ->
            val sectionDate = parseSectionDate(section.heading, sectionIndex, today)
            if (range != null && (sectionDate < range.first || sectionDate > range.second)) return@forEachIndexed
            if (targetYear != null && sectionDate.year != targetYear) return@forEachIndexed

            section.songs.forEach { stored ->
                val song = stored.toSong()
                val ms = song.durationText.durationMillis().takeIf { it > 0L } ?: DEFAULT_TRACK_MS
                addEntry(song, ms, plays = 1, date = sectionDate)
            }
        }

        if (includeRecapAndListenAgain) {
            val recapList = snapshot.recapSongs
            val totalRecap = recapList.size.coerceAtLeast(1)
            val baseMaxPlays = tracks.values.maxOfOrNull { it.plays } ?: 0
            recapList.forEachIndexed { idx, stored ->
                val song = stored.toSong()
                val existing = tracks[song.videoId]
                val desiredPlays = ((totalRecap - idx).coerceAtLeast(1) + baseMaxPlays / 3).coerceAtLeast(2)
                val trackUnitMs = song.durationText.durationMillis().takeIf { it > 0L } ?: DEFAULT_TRACK_MS
                val desiredMs = desiredPlays * trackUnitMs
                val extraPlays = (desiredPlays - (existing?.plays ?: 0)).coerceAtLeast(0)
                val extraMs = (desiredMs - (existing?.ms ?: 0L)).coerceAtLeast(0L)
                if (extraMs > 0L || existing == null) {
                    addEntry(
                        song = song,
                        ms = extraMs.coerceAtLeast(trackUnitMs),
                        plays = extraPlays.coerceAtLeast(1),
                        date = null,
                    )
                }
            }

            if (tracks.size < SPARSE_THRESHOLD && snapshot.listenAgainSongs.isNotEmpty()) {
                val n = snapshot.listenAgainSongs.size
                snapshot.listenAgainSongs.forEachIndexed { idx, stored ->
                    val song = stored.toSong()
                    if (song.videoId !in tracks) {
                        val unitMs = song.durationText.durationMillis().takeIf { it > 0L } ?: DEFAULT_TRACK_MS
                        val weight = ((n - idx).coerceIn(1, 5))
                        addEntry(song, unitMs * weight, weight, date = null)
                    }
                }
            }
        }

        val monthTops = perMonthTracks.entries
            .sortedBy { it.key }
            .mapNotNull { (ym, map) ->
                val top = map.values.sortedWith(compareByDescending<TrackAcc> { it.ms }.thenByDescending { it.plays })
                    .firstOrNull() ?: return@mapNotNull null
                ReplayMonthTop(ym, RankedSong(top.song, top.ms, top.plays))
            }

        val dayBestTrack = perDayTracks.mapValues { (_, counts) ->
            counts.maxByOrNull { it.value }?.key.orEmpty()
        }.filterValues { it.isNotEmpty() }

        return AggregatedAccount(
            tracks = tracks,
            artists = artists,
            albums = albums,
            dayMs = dayMs,
            monthTops = monthTops,
            dayBestTrack = dayBestTrack,
            earliestMonth = earliestMonth,
        )
    }

    private fun mergeIntoSummary(
        period: ReplayPeriod,
        today: LocalDate,
        aggregated: AggregatedAccount,
        local: ReplaySummary,
    ): ReplaySummary {
        val mergedSongsMap = LinkedHashMap<String, RankedSong>()
        aggregated.tracks.forEach { (id, acc) ->
            mergedSongsMap[id] = RankedSong(acc.song, acc.ms, acc.plays)
        }
        local.songs.forEach { loc ->
            val prev = mergedSongsMap[loc.song.videoId]
            mergedSongsMap[loc.song.videoId] = if (prev == null) {
                loc
            } else {
                prev.copy(
                    song = mergeSongMetadata(prev.song, loc.song),
                    ms = maxOf(prev.ms, loc.ms),
                    plays = maxOf(prev.plays, loc.plays),
                )
            }
        }
        val rankedSongs = mergedSongsMap.values
            .sortedWith(compareByDescending<RankedSong> { it.ms }.thenByDescending { it.plays })

        val mergedArtistsMap = LinkedHashMap<String, NameAcc>()
        aggregated.artists.forEach { (k, acc) ->
            mergedArtistsMap[k] = NameAcc(acc.title, acc.subtitle, acc.art, acc.browseId, acc.ms, acc.plays)
        }
        local.artists.forEach { loc ->
            val key = loc.title.lowercase(Locale.ROOT)
            val prev = mergedArtistsMap[key]
            if (prev == null) {
                mergedArtistsMap[key] = NameAcc(loc.title, loc.subtitle, loc.artworkUrl, loc.browseId, loc.ms, loc.plays)
            } else {
                prev.ms = maxOf(prev.ms, loc.ms)
                prev.plays = maxOf(prev.plays, loc.plays)
                if (prev.art == null) prev.art = loc.artworkUrl
                if (prev.browseId == null) prev.browseId = loc.browseId
            }
        }
        val rankedArtists = mergedArtistsMap.values
            .sortedWith(compareByDescending<NameAcc> { it.ms }.thenByDescending { it.plays })
            .map { acc ->
                RankedEntry(
                    title = acc.title,
                    subtitle = acc.subtitle,
                    artworkUrl = ArtistFacts.imageFor(acc.title) ?: acc.art,
                    browseId = acc.browseId ?: ArtistFacts.browseIdFor(acc.title),
                    ms = acc.ms,
                    plays = acc.plays,
                )
            }

        rankedArtists.take(ARTISTS_TO_RESOLVE)
            .filter { it.artworkUrl == null || it.browseId == null }
            .forEach { ArtistFacts.noticed(it.title) }

        val mergedAlbumsMap = LinkedHashMap<String, NameAcc>()
        aggregated.albums.forEach { (k, acc) ->
            mergedAlbumsMap[k] = NameAcc(acc.title, acc.subtitle, acc.art, acc.browseId, acc.ms, acc.plays)
        }
        local.albums.forEach { loc ->
            val key = loc.title.lowercase(Locale.ROOT) + "\u001F" + loc.subtitle.orEmpty().lowercase(Locale.ROOT)
            val prev = mergedAlbumsMap[key]
            if (prev == null) {
                mergedAlbumsMap[key] = NameAcc(loc.title, loc.subtitle, loc.artworkUrl, loc.browseId, loc.ms, loc.plays)
            } else {
                prev.ms = maxOf(prev.ms, loc.ms)
                prev.plays = maxOf(prev.plays, loc.plays)
                if (prev.art == null) prev.art = loc.artworkUrl
                if (prev.browseId == null) prev.browseId = loc.browseId
            }
        }
        val rankedAlbums = mergedAlbumsMap.values
            .sortedWith(compareByDescending<NameAcc> { it.ms }.thenByDescending { it.plays })
            .map { RankedEntry(it.title, it.subtitle, it.art, it.browseId, it.ms, it.plays) }

        val rankedGenres = ListeningStats.deriveGenres(rankedArtists, rankedSongs)

        val combinedDayMs = HashMap(local.busiestDay?.let { mapOf(it to local.busiestDayMs) }.orEmpty())
        aggregated.dayMs.forEach { (date, ms) ->
            combinedDayMs[date] = maxOf(combinedDayMs[date] ?: 0L, ms)
        }
        val busiest = combinedDayMs.entries.maxByOrNull { it.value }

        val since = listOfNotNull(aggregated.earliestMonth, local.since).minOrNull()

        return ReplaySummary(
            period = period,
            label = period.label(today),
            totalMs = rankedSongs.sumOf { it.ms },
            totalPlays = rankedSongs.sumOf { it.plays },
            songs = rankedSongs,
            artists = rankedArtists,
            albums = rankedAlbums,
            genres = rankedGenres,
            hourOfDay = local.hourOfDay,
            busiestDay = busiest?.key ?: local.busiestDay,
            busiestDayMs = busiest?.value ?: local.busiestDayMs,
            distinctSongs = rankedSongs.size,
            distinctArtists = rankedArtists.size,
            distinctAlbums = rankedAlbums.size,
            since = since,
        )
    }

    private fun mergeSongMetadata(primary: Song, fallback: Song): Song = primary.copy(
        thumbnailUrl = primary.thumbnailUrl ?: fallback.thumbnailUrl,
        artistId = primary.artistId ?: fallback.artistId,
        albumId = primary.albumId ?: fallback.albumId,
        albumName = primary.albumName ?: fallback.albumName,
        durationText = primary.durationText ?: fallback.durationText,
    )

    internal fun mergeForTest(
        period: ReplayPeriod,
        today: LocalDate,
        historySections: List<com.music.nikamp.data.innertube.InnertubeParser.HistorySection>,
        recapSongs: List<Song>,
        listenAgainSongs: List<Song>,
        local: ReplaySummary,
    ): ReplaySummary {
        val snapshot = StoredAccountReplay(
            accountKey = "test",
            year = today.year,
            fetchedAtMs = System.currentTimeMillis(),
            sections = historySections.map { sec ->
                StoredHistorySection(sec.heading, sec.songs.map(::toStoredSong))
            },
            recapSongs = recapSongs.map(::toStoredSong),
            listenAgainSongs = listenAgainSongs.map(::toStoredSong),
        )
        val aggregated = aggregate(
            snapshot = snapshot,
            targetYear = if (period == ReplayPeriod.ALL_TIME) null else today.year,
            range = if (period == ReplayPeriod.THIS_WEEK || period == ReplayPeriod.THIS_MONTH) {
                period.range(today)
            } else {
                null
            },
            includeRecapAndListenAgain = period == ReplayPeriod.THIS_YEAR || period == ReplayPeriod.ALL_TIME,
            today = today,
        )
        if (aggregated.tracks.isEmpty()) return local
        return mergeIntoSummary(period, today, aggregated, local)
    }

    internal fun parseSectionDate(heading: String, sectionIndex: Int, today: LocalDate): LocalDate {
        val norm = heading.trim().lowercase(Locale.ROOT)
        if (norm == "today" || (norm.isBlank() && sectionIndex == 0)) return today
        if (norm == "yesterday") return today.minusDays(1)
        if ("this week" in norm || "last 7 days" in norm) {
            val monday = today.with(DayOfWeek.MONDAY)
            return today.minusDays(2).coerceAtLeast(monday)
        }
        if ("last week" in norm) return today.minusDays(7)
        if ("this month" in norm) return today.withDayOfMonth(1)
        if ("last month" in norm) return today.minusMonths(1).withDayOfMonth(15)

        val explicitYear = Regex("""\b(20\d{2})\b""").find(norm)?.groupValues?.get(1)?.toIntOrNull()
        for (month in Month.entries) {
            val enFull = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH).lowercase(Locale.ROOT)
            val enShort = month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).lowercase(Locale.ROOT)
            val locFull = month.getDisplayName(TextStyle.FULL, Locale.getDefault()).lowercase(Locale.ROOT)
            if (enFull in norm || locFull in norm || Regex("""\b$enShort\b""").containsMatchIn(norm)) {
                val y = explicitYear ?: if (month.value <= today.monthValue) today.year else today.year - 1
                val day = if (y == today.year && month == today.month) {
                    (today.dayOfMonth / 2).coerceAtLeast(1)
                } else {
                    15
                }
                return LocalDate.of(y, month, day).coerceAtMost(today)
            }
        }
        val offsetDays = ((sectionIndex.coerceAtLeast(1)) * 7L).coerceAtMost(330L)
        return today.minusDays(offsetDays)
    }

    private fun currentAccountKey(): String? {
        val cookie = Innertube.cookie?.takeIf { it.isNotBlank() } ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(cookie.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private suspend fun loadFromDisk() {
        if (!ready || cached != null) return
        val accountKey = currentAccountKey() ?: return
        withContext(Dispatchers.IO) {
            if (!cacheFile.exists()) return@withContext
            val loaded = runCatching { json.decodeFromString(StoredAccountReplay.serializer(), cacheFile.readText()) }
                .onFailure { Log.w(TAG, "Discarding unreadable account replay cache", it) }
                .getOrNull() ?: return@withContext
            if (loaded.accountKey == accountKey) {
                cached = loaded
            }
        }
    }

    private suspend fun saveToDisk(stored: StoredAccountReplay) {
        if (!ready) return
        withContext(Dispatchers.IO) {
            runCatching {
                cacheFile.writeText(json.encodeToString(StoredAccountReplay.serializer(), stored))
            }.onFailure { Log.w(TAG, "Could not save account replay cache", it) }
        }
    }

    private fun toStoredSong(song: Song) = StoredReplaySong(
        videoId = song.videoId,
        title = song.title,
        artist = song.artist,
        thumbnailUrl = song.thumbnailUrl,
        durationText = song.durationText,
        artistId = song.artistId,
        albumId = song.albumId,
        albumName = song.albumName,
    )

    @Serializable
    private data class StoredAccountReplay(
        val accountKey: String,
        val year: Int,
        val fetchedAtMs: Long,
        val sections: List<StoredHistorySection> = emptyList(),
        val recapSongs: List<StoredReplaySong> = emptyList(),
        val listenAgainSongs: List<StoredReplaySong> = emptyList(),
    )

    @Serializable
    private data class StoredHistorySection(
        val heading: String,
        val songs: List<StoredReplaySong>,
    )

    @Serializable
    private data class StoredReplaySong(
        val videoId: String,
        val title: String,
        val artist: String,
        val thumbnailUrl: String? = null,
        val durationText: String? = null,
        val artistId: String? = null,
        val albumId: String? = null,
        val albumName: String? = null,
    ) {
        fun toSong() = Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            durationText = durationText,
            artistId = artistId,
            albumId = albumId,
            albumName = albumName,
            fromAutoplay = false,
        )
    }

    private const val TAG = "AccountReplay"
    private const val FILE_NAME = "account_replay.json"
    private const val DEFAULT_TRACK_MS = 210_000L
    private const val REFRESH_TTL_MS = 5 * 60_000L
    private const val RETRY_COOLDOWN_MS = 30_000L
    private const val SPARSE_THRESHOLD = 10
    private const val ARTISTS_TO_RESOLVE = 15
}
