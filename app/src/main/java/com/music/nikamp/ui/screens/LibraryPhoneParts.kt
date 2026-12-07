package com.music.nikamp.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.nikamp.R
import com.music.nikamp.sharedui.resources.Res
import com.music.nikamp.sharedui.resources.spotify_logo
import com.music.nikamp.data.model.CARD_ART_PX
import com.music.nikamp.data.model.ShelfItem
import com.music.nikamp.data.settings.AppSettings
import com.music.nikamp.download.Downloads
import com.music.nikamp.download.SavedCollection
import com.music.nikamp.ui.components.PAGE_GUTTER
import com.music.nikamp.ui.components.ReplayCardRowSkeleton
import com.music.nikamp.ui.player.MeshGradientBackground
import com.music.nikamp.ui.player.rememberArtworkColors
import com.music.nikamp.ui.replay.Cover
import com.music.nikamp.ui.replay.ReplayCardRow
import com.music.nikamp.ui.replay.ReplayHeroCard
import com.music.nikamp.ui.replay.ReplayStoryPage
import com.music.nikamp.ui.replay.grouped
import com.music.nikamp.ui.replay.rotated
import com.music.nikamp.ui.replay.year.ReplayYear
import com.music.nikamp.ui.replay.year.YearSlide

// The phone's halves of the shared Library page: its list of folders, what
// sits on its "On device" shelf, and the way in to Replay at its head.

/**
 * The phone's folders, drawn as a list under the Replay cards: Downloads and
 * Local Music, the song cache when Settings has it shown, and the two remote
 * libraries it can reach.
 */
@Composable
fun libraryLinks(): List<LibraryLink> {
    val webdavConfigured by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val spotifyConnected by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    fun link(title: String, subtitle: String, browseId: String, icon: ImageVector = deviceFolderIcon(browseId) ?: Icons.Rounded.Cloud) = LibraryLink(
        item = ShelfItem(
            title = title,
            subtitle = subtitle,
            thumbnailUrl = null,
            videoId = null,
            browseId = browseId,
        ),
        icon = icon,
    )
    return listOfNotNull(
        link(
            stringResource(R.string.downloads),
            stringResource(R.string.downloaded_songs),
            "local:downloads",
        ),
        link(
            stringResource(R.string.local_music),
            stringResource(R.string.audio_files_on_device),
            "local:all",
        ),
        // Opt-in from Settings → Storage: what the song cache is holding from
        // YouTube and JioSaavn. See [com.music.nikamp.playback.AudioCache.cachedSongs].
        link(
            stringResource(R.string.cached_songs),
            stringResource(R.string.cached_songs_subtitle),
            CACHE_FOLDER_BROWSE_ID,
        ).takeIf { showCacheFolder },
        // Only once set up in Sources; unconfigured, they'd just be dead ends.
        link(
            stringResource(R.string.webdav),
            stringResource(R.string.webdav_subtitle),
            com.music.nikamp.data.webdav.WebDavConfig.BROWSE_ID,
        ).takeIf { webdavConfigured.isNotBlank() },
        link(
            stringResource(R.string.smb),
            stringResource(R.string.smb_subtitle),
            com.music.nikamp.data.smb.SmbConfig.BROWSE_ID,
        ).takeIf { smbHost.isNotBlank() && smbShare.isNotBlank() },
        // Only while signed in to Spotify in Settings → Accounts; it opens that
        // account's playlists rather than a browse page.
        link(
            stringResource(R.string.spotify),
            stringResource(R.string.spotify_library_subtitle),
            SPOTIFY_BROWSE_ID,
        ).takeIf { spotifyConnected.isNotBlank() }?.copy(logo = Res.drawable.spotify_logo),
    )
}

/**
 * The phone's "On device" shelf: the playlists and albums downloaded whole —
 * the same promise the folders above it make, here, now, without a network.
 * Nothing is truncated: the shelf is a row that scrolls, so "all of them"
 * costs nothing.
 */
@Composable
fun libraryDeviceItems(downloadedReleases: List<SavedCollection>): List<ShelfItem> {
    val downloadedPlaylist = stringResource(R.string.downloaded_playlist)
    return downloadedReleases.map { release ->
        ShelfItem(
            title = release.title,
            // The credit the release was downloaded with, because this is also
            // what the page it opens bills itself by — see `headerLines`, which
            // reads the kind and the owner back out of it. Saying "Downloaded
            // playlist" here instead would make that header read "Downloaded
            // playlist" over "PLAYLIST • 12 SONGS", and the shelf this card is on
            // already says where it lives.
            subtitle = release.subtitle.ifBlank { if (release.playlist) downloadedPlaylist else "" },
            thumbnailUrl = release.thumbnailUrl,
            videoId = null,
            browseId = Downloads.pageIdFor(release.id),
        )
    }
}

/**
 * The glyph a device folder is drawn with — its row on the Library page, and
 * the placeholder cover its own page opens on. Null for anything that isn't
 * one of the folders.
 */
fun deviceFolderIcon(browseId: String): ImageVector? = when (browseId) {
    "local:downloads" -> Icons.Rounded.Download
    "local:all" -> Icons.Rounded.Folder
    CACHE_FOLDER_BROWSE_ID -> Icons.Rounded.Storage
    com.music.nikamp.data.webdav.WebDavConfig.BROWSE_ID -> Icons.Rounded.Cloud
    com.music.nikamp.data.smb.SmbConfig.BROWSE_ID -> Icons.Rounded.Lan
    else -> null
}

/** The Library row that opens the connected Spotify account; handled by the app, not a browse page. */
const val SPOTIFY_BROWSE_ID = "app:spotify"

/** The Cached songs folder's page id — one of the `local:` device folders. */
const val CACHE_FOLDER_BROWSE_ID = "local:cache"

/**
 * The phone's redesigned Replay section on Library: a header with the live
 * Year Recap badge (when December's Replay is active), a mesh-gradient Year
 * Recap spotlight card launching the animated year story, and the credit-card
 * stats wallet below it.
 */
@Composable
fun LibraryReplayEntry(
    cards: List<ReplayHeroCard>,
    loading: Boolean,
    holder: String,
    memberSince: String?,
    onOpenReplay: (ReplayStoryPage) -> Unit,
    replayYear: ReplayYear? = null,
    replayYearBadge: ReplayYearBadge? = null,
    onOpenYearStory: () -> Unit = {},
    onOpenAllReplay: () -> Unit = { onOpenReplay(ReplayStoryPage.INTRO) },
) {
    if (loading && cards.isEmpty() && replayYear == null) {
        ReplayCardRowSkeleton()
        return
    }
    if (cards.isEmpty() && replayYear == null) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.nikamp_mark),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Text(
                    text = stringResource(R.string.replay),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (replayYearBadge != null) {
                    ReplayYearButton(badge = replayYearBadge, height = 28.dp)
                }
                if (cards.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.replay_library_all_charts),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = LIBRARY_REPLAY_PURPLE,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenAllReplay)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (replayYear != null) {
            Spacer(Modifier.height(6.dp))
            LibraryYearSpotlightCard(
                year = replayYear,
                onClick = onOpenYearStory,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER),
            )
            Spacer(Modifier.height(10.dp))
        }

        if (loading && cards.isEmpty()) {
            ReplayCardRowSkeleton()
        } else if (cards.isNotEmpty()) {
            ReplayCardRow(
                cards = cards,
                holder = holder,
                memberSince = memberSince,
                onCardClick = onOpenReplay,
                modifier = Modifier.padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            )
        }
    }
}

@Composable
private fun LibraryYearSpotlightCard(
    year: ReplayYear,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val leadSong = year.data.summary.songs.firstOrNull()?.song
    val extracted = rememberArtworkColors(leadSong?.thumbnailUrl)
    val palette = remember(extracted, year.year) { extracted.rotated(YearSlide.OPENER.hue) }
    val shortYear = remember(year.year) { (year.year % 100).toString().padStart(2, '0') }
    val minutes = year.data.summary.totalMs / 60_000L
    val topArtist = year.data.summary.artists.firstOrNull()?.title

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF17171C))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        MeshGradientBackground(
            palette = palette,
            trackKey = "library-replay-${year.year}",
            animated = !reduceMotion,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.62f),
                        0.65f to Color.Black.copy(alpha = 0.36f),
                        1f to Color.Black.copy(alpha = 0.24f),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(LIBRARY_REPLAY_PURPLE)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.replay_library_year_badge, shortYear),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.W900,
                        letterSpacing = 0.8.sp,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.replay_library_year_title, year.year),
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val detail = when {
                    minutes > 0 && !topArtist.isNullOrBlank() ->
                        "${grouped(minutes)} min · $topArtist"
                    minutes > 0 ->
                        stringResource(R.string.recap_landing_minutes_chip, grouped(minutes))
                    else -> stringResource(R.string.replay_library_year_subtitle)
                }
                Text(
                    text = detail,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.replay_year_play_cta, shortYear),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Cover(
                url = leadSong?.thumbnailUrl,
                fallbackText = leadSong?.title ?: year.year.toString(),
                size = 86.dp,
                shape = RoundedCornerShape(14.dp),
                px = CARD_ART_PX,
                elevated = true,
            )
        }
    }
}

private val LIBRARY_REPLAY_PURPLE = Color(0xFFA855F7)
