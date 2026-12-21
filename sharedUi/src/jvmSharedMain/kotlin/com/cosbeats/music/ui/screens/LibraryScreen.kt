package com.cosbeats.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.CARD_ART_PX
import com.cosbeats.music.data.model.HomeShelf
import com.cosbeats.music.data.model.LibraryPage
import com.cosbeats.music.data.model.ShelfItem
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.model.UiState
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.settings.LibrarySort
import com.cosbeats.music.sharedui.resources.Res
import com.cosbeats.music.sharedui.resources.albums
import com.cosbeats.music.sharedui.resources.artists
import com.cosbeats.music.sharedui.resources.import_music
import com.cosbeats.music.sharedui.resources.library
import com.cosbeats.music.sharedui.resources.liked_songs
import com.cosbeats.music.sharedui.resources.more
import com.cosbeats.music.sharedui.resources.new_playlist
import com.cosbeats.music.sharedui.resources.on_device
import com.cosbeats.music.sharedui.resources.overview
import com.cosbeats.music.sharedui.resources.play
import com.cosbeats.music.sharedui.resources.playlists
import com.cosbeats.music.sharedui.resources.retry
import com.cosbeats.music.sharedui.resources.shuffle
import com.cosbeats.music.sharedui.resources.surprise_me
import com.cosbeats.music.sharedui.resources.surprise_me_loading
import com.cosbeats.music.sharedui.resources.surprise_me_no_artists
import com.cosbeats.music.sharedui.resources.surprise_me_subtitle
import com.cosbeats.music.ui.AppUi
import com.cosbeats.music.ui.components.LANDSCAPE_CARD_STAGE_WIDTH
import com.cosbeats.music.ui.components.LIBRARY_GRID_SPACING
import com.cosbeats.music.ui.components.LandscapeCardStage
import com.cosbeats.music.ui.components.MessageState
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.components.PullToRefresh
import com.cosbeats.music.ui.components.SHELF_CARD_WIDTH
import com.cosbeats.music.ui.components.ShelfRow
import com.cosbeats.music.ui.components.horizontalFade
import com.cosbeats.music.ui.components.libraryGrid
import com.cosbeats.music.ui.components.librarySkeleton
import com.cosbeats.music.ui.components.thumbnailBorder
import com.cosbeats.music.ui.theme.cardArtist
import com.cosbeats.music.ui.theme.cardTitle
import com.cosbeats.music.ui.theme.heroTitle
import com.cosbeats.music.ui.theme.pageTitle
import com.cosbeats.music.ui.theme.rowArtist
import com.cosbeats.music.ui.theme.sectionTitle
import com.cosbeats.music.ui.player.MeshGradientBackground
import com.cosbeats.music.ui.player.rememberArtworkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import com.cosbeats.music.ui.icons.CosBeatsIcons

/**
 * Editorial Library Screen:
 * - Surprise Me Mesh Banner sampling the hidden pick’s artwork colors
 * - Segmented Tab Switcher (Overview, Playlists, Albums, Artists, Downloaded)
 * - Spotlight Cards in the Explore hero's artwork mesh: 2×2 mosaics,
 *   alternating sleeve sides for playlist rows, play and shuffle pills
 * - Circular Artist Avatars
 * - 2-Column Albums Grid
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onShowAll: (HomeShelf) -> Unit,
    surpriseArtworkUrl: String? = null,
    surpriseLoading: Boolean = false,
    surpriseEnabled: Boolean = true,
    onSurpriseMe: () -> Unit = {},
    onRetry: () -> Unit = {},
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    pullState: PullToRefreshState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    localMusicSongs: List<Song> = emptyList(),
    downloadsItem: ShelfItem? = null,
    cachedSongsItem: ShelfItem? = null,
    onPlaySong: ((Song) -> Unit)? = null,
    onPlaySongs: ((List<Song>, Int) -> Unit)? = null,
    /**
     * Resolves a playlist card's tracks for the quick Play/Shuffle pills.
     * Local and on-device playlists answer from memory; a YouTube playlist
     * needs its queue fetched first. Null hides the pills on playlist cards.
     */
    loadPlaylistSongs: (suspend (ShelfItem) -> List<Song>)? = null,
    /** Plays the tracks [loadPlaylistSongs] returned, attributed to the card. */
    onPlayPlaylistSongs: ((ShelfItem, List<Song>, Int) -> Unit)? = null,
    /** A playlist card's quick play found nothing playable. */
    onPlaylistUnavailable: ((ShelfItem) -> Unit)? = null,
    onImportMusic: (() -> Unit)? = null,
    showTitle: Boolean = true,
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    var selectedFilter by rememberSaveable { mutableStateOf("Overview") }
    val likedSongs = (state as? UiState.Success)?.data?.likedSongs.orEmpty()
    val likedItem = remember(state, likedSongs) {
        (state as? UiState.Success)?.data?.let { page ->
            page.shelves.flatMap { it.items }.find {
                it.browseId == YtMusicRepository.LIKED_MUSIC ||
                it.browseId == "LM" ||
                it.browseId == "cosbeats:liked" ||
                it.title.equals("Liked Music", ignoreCase = true) ||
                it.title.equals("Liked Songs", ignoreCase = true)
            } ?: ShelfItem(
                title = "Liked Songs",
                subtitle = "${likedSongs.size} songs",
                thumbnailUrl = likedSongs.firstOrNull()?.thumbnailUrl,
                videoId = null,
                browseId = "cosbeats:liked",
            )
        }
    }

    val onDeviceTitle = stringResource(Res.string.on_device)
    val localMusicArtwork = remember(localMusicSongs) {
        localMusicSongs.firstNotNullOfOrNull { it.thumbnailUrl }
    }
    val localMusicBrowseItem = remember(onDeviceTitle, localMusicSongs.size, localMusicArtwork) {
        ShelfItem(
            title = onDeviceTitle,
            subtitle = "${localMusicSongs.size} tracks • Device audio",
            thumbnailUrl = localMusicArtwork,
            videoId = null,
            browseId = "local:all",
        )
    }
    val allDeviceItems = remember(localMusicBrowseItem, downloadsItem, cachedSongsItem) {
        buildList {
            add(localMusicBrowseItem)
            if (downloadsItem != null) {
                add(downloadsItem)
            }
            if (cachedSongsItem != null) {
                add(cachedSongsItem)
            }
        }
    }
    // Quick-play lives above the list so a playlist that scrolls out while
    // its tracks are being fetched still starts when they arrive.
    val quickPlayScope = rememberCoroutineScope()

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val gridColumns = libraryGrid(maxWidth - PAGE_GUTTER * 2).columns
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            // 1. Page Title: "Library"
            if (showTitle) {
                item(key = "title") {
                    Text(
                        text = stringResource(Res.string.library),
                        style = MaterialTheme.typography.pageTitle,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    )
                }
            }

            // 2. Surprise Me — the same mesh language as the old Replay
            // banner, but now a one-tap hidden pick rather than a link.
            item(key = "surprise_me") {
                SurpriseMeCard(
                    artworkUrl = surpriseArtworkUrl,
                    loading = surpriseLoading,
                    enabled = surpriseEnabled,
                    onClick = onSurpriseMe,
                )
            }

            // 3. Segmented Tab Switcher (Overview, Playlists, Albums, Artists, Downloaded)
            item(key = "tab_switcher") {
                LibraryTabSwitcher(
                    selected = selectedFilter,
                    onSelect = { selectedFilter = it },
                )
            }
            item(key = "tab_switcher_gap") {
                Spacer(Modifier.height(6.dp))
            }

            // 4. Liked Songs Spotlight Card (Overview & Playlists)
            if (selectedFilter in listOf("Overview", "Playlists")) {
                item(key = "liked_spotlight") {
                    LibrarySpotlightCard(
                        title = stringResource(Res.string.liked_songs),
                        subtitle = "${likedSongs.size} tracks • Favorites",
                        modifier = Modifier.padding(bottom = 10.dp),
                        artworks = likedSongs.mapNotNull { it.thumbnailUrl },
                        emptyIcon = CosBeatsIcons.HeartFill,
                        onCardClick = { likedItem?.let(onShelfItemClick) },
                        onPlayClick = if (likedSongs.isNotEmpty()) {
                            {
                                if (onPlaySongs != null) onPlaySongs(likedSongs, 0)
                                else onPlaySong?.invoke(likedSongs.first())
                            }
                        } else null,
                        onShuffleClick = if (likedSongs.isNotEmpty()) {
                            {
                                val shuffled = likedSongs.shuffled()
                                if (onPlaySongs != null) onPlaySongs(shuffled, 0)
                                else onPlaySong?.invoke(shuffled.first())
                            }
                        } else null,
                    )
                }
            }

            // 5. On-device folders
            if (selectedFilter == "On Device") {
                item(key = "downloaded_grid_header") {
                    SectionHeader(
                        title = onDeviceTitle,
                        subtitle = "${allDeviceItems.size} items",
                    )
                }
                val pairs = allDeviceItems.chunked(gridColumns)
                items(pairs, key = { it.first().browseId ?: it.first().title }) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        pair.forEach { item ->
                            ShelfCard(
                                item = item,
                                onClick = { onShelfItemClick(item) },
                                onLongPress = { onShelfItemLongPress(item) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(gridColumns - pair.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            when (state) {
                is UiState.Loading -> librarySkeleton()
                is UiState.Error -> item(key = "error") {
                    MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                }
                is UiState.Success -> {
                    val shelves = state.data.shelves
                    val showPlaylists = selectedFilter in listOf("Overview", "Playlists")
                    if (showPlaylists && shelves.none { it.title == PLAYLISTS }) {
                        item(key = "shelf:$PLAYLISTS") {
                            val emptyPlaylists = HomeShelf(PLAYLISTS, emptyList())
                            PlaylistShelf(
                                shelf = emptyPlaylists,
                                onItemClick = onShelfItemClick,
                                onItemLongPress = onShelfItemLongPress,
                                onNewPlaylist = onNewPlaylist,
                                onShowAll = { onShowAll(emptyPlaylists) },
                            )
                        }
                    }

                    shelves.forEach { shelf ->
                        val shouldShowShelf = when (selectedFilter) {
                            "Overview" -> true
                            "Playlists" -> shelf.title == PLAYLISTS
                            "Albums" -> shelf.title.equals("Albums", ignoreCase = true)
                            "Artists" -> shelf.title.equals("Artists", ignoreCase = true)
                            "On Device" -> false
                            else -> true
                        }

                        if (shouldShowShelf) {
                            when {
                                shelf.title == PLAYLISTS -> {
                                    val nonLikedItems = shelf.items.filterNot {
                                        it.browseId == YtMusicRepository.LIKED_MUSIC ||
                                        it.browseId == "LM" ||
                                        it.browseId == "cosbeats:liked" ||
                                        it.title.equals("Liked Music", ignoreCase = true) ||
                                        it.title.equals("Liked Songs", ignoreCase = true)
                                    }
                                    val pinnedFirst = shelf.copy(items = nonLikedItems).pinnedFirst(pinnedPlaylists)
                                    if (selectedFilter == "Playlists") {
                                        item(key = "playlists_header_bar") {
                                            LandscapeCardStage(
                                                artworkUrl = null,
                                                maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                                                bleed = false,
                                                verticalPadding = 0.dp,
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = stringResource(Res.string.playlists),
                                                        style = MaterialTheme.typography.sectionTitle,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        onImportMusic?.let { importMusic ->
                                                            OutlinedButton(
                                                                onClick = importMusic,
                                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                            ) {
                                                                Text(
                                                                    stringResource(Res.string.import_music),
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                )
                                                            }
                                                        }
                                                        OutlinedButton(
                                                            onClick = onNewPlaylist,
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                        ) {
                                                            Text(stringResource(Res.string.new_playlist), style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (pinnedFirst.items.isEmpty()) {
                                            item(key = "empty_playlists") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = PAGE_GUTTER, vertical = 32.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Icon(
                                                            imageVector = CosBeatsIcons.LibraryMusic,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                            modifier = Modifier.size(48.dp),
                                                        )
                                                        Spacer(Modifier.height(8.dp))
                                                        Text(
                                                            text = "No playlists created yet",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            itemsIndexed(
                                                pinnedFirst.items,
                                                key = { _, playlist -> playlist.browseId ?: playlist.title },
                                            ) { index, playlist ->
                                                PlaylistSpotlightCard(
                                                    playlist = playlist,
                                                    artworkLeading = index % 2 == 1,
                                                    loadSongs = loadPlaylistSongs,
                                                    onPlaySongs = onPlayPlaylistSongs,
                                                    onUnavailable = onPlaylistUnavailable,
                                                    onCardClick = onShelfItemClick,
                                                    onCardLongClick = onShelfItemLongPress,
                                                    scope = quickPlayScope,
                                                )
                                            }
                                        }
                                    } else {
                                        // Overview tab: Spotlight cards for playlists.
                                        // The import action is the one way into the
                                        // importer from a fresh library with no
                                        // playlists yet, so the header stays even empty.
                                        if (pinnedFirst.items.isNotEmpty() || onImportMusic != null) {
                                            item(key = "overview_playlists_header") {
                                                LandscapeCardStage(
                                                    artworkUrl = null,
                                                    maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                                                    bleed = false,
                                                    verticalPadding = 0.dp,
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(
                                                                start = PAGE_GUTTER,
                                                                end = PAGE_GUTTER,
                                                                top = 14.dp,
                                                                bottom = 8.dp,
                                                            ),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = stringResource(Res.string.playlists),
                                                            style = MaterialTheme.typography.sectionTitle,
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                        )
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            onImportMusic?.let { importMusic ->
                                                                OutlinedButton(
                                                                    onClick = importMusic,
                                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                                ) {
                                                                    Text(
                                                                        stringResource(Res.string.import_music),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                    )
                                                                }
                                                            }
                                                            if (pinnedFirst.items.size > 5) {
                                                                OutlinedButton(
                                                                    onClick = { onShowAll(pinnedFirst) },
                                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                                ) {
                                                                    Text(stringResource(Res.string.more), style = MaterialTheme.typography.labelMedium)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            itemsIndexed(
                                                pinnedFirst.items.take(5),
                                                key = { _, playlist -> "overview_${playlist.browseId ?: playlist.title}" },
                                            ) { index, playlist ->
                                                PlaylistSpotlightCard(
                                                    playlist = playlist,
                                                    artworkLeading = index % 2 == 1,
                                                    loadSongs = loadPlaylistSongs,
                                                    onPlaySongs = onPlayPlaylistSongs,
                                                    onUnavailable = onPlaylistUnavailable,
                                                    onCardClick = onShelfItemClick,
                                                    onCardLongClick = onShelfItemLongPress,
                                                    scope = quickPlayScope,
                                                )
                                            }
                                            // Playlist cards carry only their own
                                            // 4dp outer inset; without this the
                                            // next shelf heading crowds them.
                                            item(key = "overview_playlists_gap") {
                                                Spacer(Modifier.height(18.dp))
                                            }
                                        }
                                    }
                                }
                                shelf.title.equals("Artists", ignoreCase = true) -> {
                                    if (shelf.items.isEmpty()) {
                                        if (selectedFilter == "Artists") {
                                            item(key = "empty_artists") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = PAGE_GUTTER, vertical = 32.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "No artists yet",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        item(key = "shelf:${shelf.title}") {
                                            ArtistGridShelf(
                                                shelf = shelf,
                                                onItemClick = onShelfItemClick,
                                                onShowAll = { onShowAll(shelf) },
                                            )
                                        }
                                    }
                                }
                                shelf.title.equals("Albums", ignoreCase = true) && selectedFilter == "Albums" -> {
                                    if (shelf.items.isEmpty()) {
                                        item(key = "empty_albums") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = PAGE_GUTTER, vertical = 32.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "No albums yet",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    } else {
                                        item(key = "albums_grid_header") {
                                            SectionHeader(
                                                title = shelf.title,
                                                subtitle = "${shelf.items.size} albums",
                                            )
                                        }
                                        val pairs = shelf.items.chunked(gridColumns)
                                        items(pairs, key = { it.first().browseId ?: it.first().title }) { pair ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            ) {
                                                pair.forEach { album ->
                                                    ShelfCard(
                                                        item = album,
                                                        onClick = { onShelfItemClick(album) },
                                                        onLongPress = { onShelfItemLongPress(album) },
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                                repeat(gridColumns - pair.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    item(key = "shelf:${shelf.title}") {
                                        LibraryGridShelf(
                                            shelf = shelf,
                                            onItemClick = onShelfItemClick,
                                            onItemLongPress = onShelfItemLongPress,
                                            onShowAll = { onShowAll(shelf) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. On Device Shelf (at bottom of Overview)
            if (selectedFilter == "Overview") {
                item(key = "overview_on_device_shelf") {
                    Column(Modifier.padding(bottom = 26.dp)) {
                        SectionHeader(
                            title = onDeviceTitle,
                        )
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
                        ) {
                            items(allDeviceItems, key = { it.browseId ?: it.title }) { item ->
                                ShelfCard(
                                    item = item,
                                    onClick = { onShelfItemClick(item) },
                                    onLongPress = { onShelfItemLongPress(item) },
                                )
                            }
                        }
                    }
                }
            }

        }
        }
    }
}

/**
 * The Library's Surprise Me card.
 *
 * Deliberately does not name the song or artist: the mesh is sampled from the
 * hidden pick's sleeve, so the card hints at the next track without giving the
 * surprise away. Tapping starts that pick; the store prepares the next one
 * immediately afterwards.
 */
@Composable
private fun SurpriseMeCard(
    artworkUrl: String?,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberArtworkColors(artworkUrl)
    val interactive = enabled && !loading
    LandscapeCardStage(
        artworkUrl = artworkUrl,
        maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
        verticalPadding = 2.dp,
    ) {
    Box(
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = interactive, onClick = onClick),
    ) {
        if (artworkUrl != null) {
            MeshGradientBackground(
                palette = palette,
                trackKey = artworkUrl,
                continuous = true,
                blurRadius = 28.dp,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2B2E3B), Color(0xFF121318)),
                        ),
                    ),
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.surprise_me),
                    style = MaterialTheme.typography.heroTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        loading -> stringResource(Res.string.surprise_me_loading)
                        !enabled -> stringResource(Res.string.surprise_me_no_artists)
                        else -> stringResource(Res.string.surprise_me_subtitle)
                    },
                    style = MaterialTheme.typography.rowArtist,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Icon(
                        imageVector = CosBeatsIcons.Shuffle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
    }
}

/**
 * Segmented Tab Switcher: Overview, Playlists, Albums, Artists, Downloaded.
 */
@Composable
private fun LibraryTabSwitcher(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        "Overview" to stringResource(Res.string.overview),
        "Playlists" to stringResource(Res.string.playlists),
        "Albums" to stringResource(Res.string.albums),
        "Artists" to stringResource(Res.string.artists),
        "On Device" to stringResource(Res.string.on_device),
    )
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tabs) { (key, label) ->
            val isSelected = selected == key
            val containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(containerColor)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = contentColor,
                )
            }
        }
    }
}

/** What rememberArtworkColors() returns until a sleeve has been sampled. */
private val SpotlightArtworkFallback = listOf(
    Color(0xFF3A1C71),
    Color(0xFFD76D77),
    Color(0xFF2B5876),
    Color(0xFFFFAF7B),
)

/**
 * Library Spotlight Card (Liked Songs and playlist cards):
 * a 45% text rail beside a 55% artwork panel, alternating sides down the
 * playlist list. The text rail stays clear of the artwork; the overflow sits
 * at its inner top corner, where it cannot land on a cover.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibrarySpotlightCard(
    title: String,
    subtitle: String,
    artworks: List<String>,
    emptyIcon: ImageVector = CosBeatsIcons.LibraryMusic,
    onCardClick: () -> Unit,
    onCardLongClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onPlayClick: (() -> Unit)? = null,
    onShuffleClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** Put the sleeve on the leading edge; playlist rows alternate this. */
    artworkLeading: Boolean = false,
    /** A playlist resolving its tracks; the play pill shows a spinner. */
    actionsBusy: Boolean = false,
) {
    val uniqueArtworks = remember(artworks) { artworks.distinct() }
    val leadArtwork = uniqueArtworks.firstOrNull()
    val palette = rememberArtworkColors(leadArtwork)
    // rememberArtworkColors starts on the stock fallback while the sleeve is
    // sampled. Draw the neutral card until the cover's own colours arrive, so
    // a column of these never flashes purple, and a card with no sleeve never
    // invents one.
    val hasArtworkPalette = leadArtwork != null && palette.colors != SpotlightArtworkFallback
    val shape = RoundedCornerShape(20.dp)
    val detailsAlignment = if (artworkLeading) Alignment.CenterEnd else Alignment.CenterStart
    val sleeveAlignment = if (artworkLeading) Alignment.CenterStart else Alignment.CenterEnd
    val detailsHorizontal = if (artworkLeading) Alignment.End else Alignment.Start
    val textAlign = if (artworkLeading) TextAlign.End else TextAlign.Start

    LandscapeCardStage(
        artworkUrl = leadArtwork,
        maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
        verticalPadding = 2.dp,
    ) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp)
            .clip(shape)
            .background(Color(0xFF141419))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .combinedClickable(
                onClick = onCardClick,
                onLongClick = onCardLongClick,
            ),
    ) {
        if (hasArtworkPalette) {
            MeshGradientBackground(
                palette = palette,
                trackKey = leadArtwork,
                continuous = false,
                animated = false,
                blurRadius = 24.dp,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2B2E3B), Color(0xFF121318)),
                        ),
                    ),
            )
        }

        // The hero's tight fade, not a wash into a flat card colour: the
        // text rail keeps its floor while the sleeve stays vivid.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    horizontalFade(
                        start = Color.Black.copy(alpha = .66f),
                        middle = Color.Black.copy(alpha = .34f),
                        middleStop = .46f,
                        endStop = 1f,
                        mirrored = artworkLeading,
                    ),
                ),
        )

        // The sleeve panel, flush to the card's outer edge.
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.55f)
                .align(sleeveAlignment),
        ) {
            SpotlightArtworkPanel(
                artworks = uniqueArtworks,
                emptyIcon = emptyIcon,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        horizontalFade(
                            start = Color.Black.copy(alpha = .78f),
                            middle = Color.Black.copy(alpha = .44f),
                            middleStop = .12f,
                            endStop = .38f,
                            mirrored = artworkLeading,
                        ),
                    ),
            )
        }

        // The text rail, opposite the sleeve.
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.45f)
                .align(detailsAlignment),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = if (onMoreClick != null) 42.dp else 12.dp,
                        bottom = 12.dp,
                    ),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = detailsHorizontal,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.heroTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.rowArtist,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                )

                if (onPlayClick != null || onShuffleClick != null) {
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (artworkLeading) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onPlayClick != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                                    .clickable(enabled = !actionsBusy, onClick = onPlayClick)
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (actionsBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.Black,
                                    )
                                } else {
                                    Icon(
                                        imageVector = CosBeatsIcons.Play,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(Res.string.play),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.Black,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (onShuffleClick != null) {
                            Spacer(Modifier.width(6.dp))
                            SpotlightCircleButton(
                                icon = CosBeatsIcons.Shuffle,
                                contentDescription = stringResource(Res.string.shuffle),
                                onClick = onShuffleClick,
                                size = 28.dp,
                                iconSize = 15.dp,
                                enabled = !actionsBusy,
                            )
                        }
                    }
                }
            }

            if (onMoreClick != null) {
                SpotlightCircleButton(
                    icon = CosBeatsIcons.MoreVert,
                    contentDescription = stringResource(Res.string.more),
                    onClick = onMoreClick,
                    size = 30.dp,
                    iconSize = 16.dp,
                    modifier = Modifier
                        .align(if (artworkLeading) Alignment.TopStart else Alignment.TopEnd)
                        .padding(8.dp),
                )
            }
        }
    }
    }
}

/** The artwork side of a spotlight card: one cover, a row, or a 2x2 mosaic. */
@Composable
private fun SpotlightArtworkPanel(
    artworks: List<String>,
    emptyIcon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        when {
            artworks.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = emptyIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.size(54.dp),
                )
            }

            artworks.size == 1 -> AsyncImage(
                model = artworks.first().artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            artworks.size in 2..3 -> Row(modifier = Modifier.fillMaxSize()) {
                artworks.forEach { art ->
                    SpotlightMosaicImage(art, Modifier.weight(1f).fillMaxHeight())
                }
            }

            else -> Column(modifier = Modifier.fillMaxSize()) {
                artworks.take(4).chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        row.forEach { art ->
                            SpotlightMosaicImage(art, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightMosaicImage(art: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = art.artworkAt(CARD_ART_PX),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun SpotlightCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 16.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * A playlist card's quick actions resolve the tracks first. Local and
 * on-device playlists answer from memory; a YouTube playlist needs its watch
 * queue. The play pill shows a spinner while that request is in flight.
 */
@Composable
private fun PlaylistSpotlightCard(
    playlist: ShelfItem,
    artworkLeading: Boolean,
    loadSongs: (suspend (ShelfItem) -> List<Song>)?,
    onPlaySongs: ((ShelfItem, List<Song>, Int) -> Unit)?,
    onUnavailable: ((ShelfItem) -> Unit)?,
    onCardClick: (ShelfItem) -> Unit,
    onCardLongClick: (ShelfItem) -> Unit,
    scope: CoroutineScope,
) {
    var busy by remember(playlist.browseId, playlist.title) { mutableStateOf(false) }
    val canPlay = loadSongs != null && onPlaySongs != null && !playlist.browseId.isNullOrBlank()

    fun play(shuffle: Boolean) {
        val loader = loadSongs ?: return
        val player = onPlaySongs ?: return
        if (busy) return
        scope.launch {
            busy = true
            val songs = try {
                loader(playlist)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            } finally {
                busy = false
            }
            if (songs.isEmpty()) {
                onUnavailable?.invoke(playlist)
            } else {
                player(playlist, if (shuffle) songs.shuffled() else songs, 0)
            }
        }
    }

    LibrarySpotlightCard(
        title = playlist.title,
        subtitle = playlist.subtitle.ifBlank { "Playlist" },
        artworks = listOfNotNull(playlist.thumbnailUrl),
        emptyIcon = CosBeatsIcons.LibraryMusic,
        artworkLeading = artworkLeading,
        actionsBusy = busy,
        onCardClick = { onCardClick(playlist) },
        onCardLongClick = { onCardLongClick(playlist) },
        onMoreClick = { onCardLongClick(playlist) },
        onPlayClick = if (canPlay) ({ play(shuffle = false) }) else null,
        onShuffleClick = if (canPlay) ({ play(shuffle = true) }) else null,
    )
}

/**
 * Circular Artist Avatar Card:
 */
@Composable
internal fun ArtistShelfCard(
    item: ShelfItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(108.dp),
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .thumbnailBorder(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = CosBeatsIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.cardTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!item.subtitle.isNullOrBlank()) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.cardArtist,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Artist Grid Shelf:
 */
@Composable
internal fun ArtistGridShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onShowAll: () -> Unit,
) {
    val visibleItems = shelf.items.take(LIBRARY_ROW_MAX_ITEMS)
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(
            title = shelf.title,
            subtitle = shelf.subtitle,
            onShowAll = onShowAll.takeIf { shelf.items.size > LIBRARY_ROW_MAX_ITEMS },
        )
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(visibleItems) { item ->
                ArtistShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

/**
 * Playlists Shelf leading with "+ New playlist":
 */
@Composable
private fun PlaylistShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onShowAll: () -> Unit,
    pinnedPlaylists: List<String> = emptyList(),
) {
    LibraryGridShelf(
        shelf = shelf,
        onItemClick = onItemClick,
        onItemLongPress = onItemLongPress,
        onShowAll = onShowAll,
        pinnedPlaylists = pinnedPlaylists,
        leadingCard = {
            NewShelfCard(
                icon = CosBeatsIcons.Add,
                label = stringResource(Res.string.new_playlist),
                subtitle = "Create playlist",
                onClick = onNewPlaylist,
            )
        },
    )
}

private const val LIBRARY_ROW_MAX_ITEMS = 5

@Composable
internal fun LibraryGridShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onShowAll: () -> Unit,
    leadingCard: (@Composable () -> Unit)? = null,
    pinnedPlaylists: List<String> = emptyList(),
) {
    val leadingCount = if (leadingCard != null) 1 else 0
    val visibleItems = shelf.items.take((LIBRARY_ROW_MAX_ITEMS - leadingCount).coerceAtLeast(0))
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(
            title = shelf.title,
            subtitle = shelf.subtitle,
            onShowAll = onShowAll.takeIf { shelf.items.size + leadingCount > LIBRARY_ROW_MAX_ITEMS },
        )
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
        ) {
            leadingCard?.let { card -> item(key = "leading") { card() } }
            items(visibleItems) { item ->
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
        }
    }
}

@Composable
fun LibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNewPlaylist: (() -> Unit)? = null,
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    val sortedShelf = shelf.pinnedFirst(pinnedPlaylists).sortedForLibrary(librarySort)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = PAGE_GUTTER),
        ) {
            if (onNewPlaylist != null) {
                item(key = "leading") {
                    NewShelfCard(
                        icon = CosBeatsIcons.Add,
                        label = stringResource(Res.string.new_playlist),
                        subtitle = "Create playlist",
                        onClick = onNewPlaylist,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            items(sortedShelf.items, key = { it.browseId ?: it.title }) { item ->
                if (shelf.title.equals("Artists", ignoreCase = true)) {
                    ArtistShelfCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    ShelfCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongPress = { onItemLongPress(item) },
                        modifier = Modifier.fillMaxWidth(),
                        isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                    )
                }
            }
        }
    }
}

private fun HomeShelf.pinnedFirst(pinned: List<String>): HomeShelf {
    if (pinned.isEmpty()) return this
    val byId = items.filter { it.browseId != null }.associateBy { it.browseId }
    val pinnedItems = pinned.mapNotNull { byId[it] }
    if (pinnedItems.isEmpty()) return this
    val pinnedSet = pinnedItems.toSet()
    return copy(items = pinnedItems + items.filter { it !in pinnedSet })
}

private fun HomeShelf.sortedForLibrary(sort: LibrarySort): HomeShelf = when (sort) {
    LibrarySort.DEFAULT -> this
    LibrarySort.TITLE_ASC -> copy(items = items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }))
    LibrarySort.TITLE_DESC -> copy(
        items = items.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }),
    )
}

private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF
