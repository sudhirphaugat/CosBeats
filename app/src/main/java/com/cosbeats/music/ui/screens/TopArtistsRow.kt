package com.cosbeats.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.cosbeats.music.ui.components.thumbnailBorder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cosbeats.music.R
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.BrowseType
import com.cosbeats.music.data.model.HEADER_ART_PX
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.remote.artist.ArtistInfo
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.components.SongSuggestionRow
import com.cosbeats.music.ui.theme.cardArtist
import com.cosbeats.music.ui.theme.heroTitle
import com.cosbeats.music.ui.theme.rowTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.cosbeats.music.ui.icons.CosBeatsIcons

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TopArtistsRow(
    artists: List<String>,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    onAddArtist: (name: String) -> Unit,
    onDeleteArtist: (name: String) -> Unit,
    onPlayArtist: ((browseId: String?, name: String, shuffle: Boolean) -> Unit)? = null,
    onPlaySong: ((Song) -> Unit)? = null,
    onSongLongPress: ((Song) -> Unit)? = null,
) {
    var sheetOpen by remember { mutableStateOf(false) }

    Column {
        SectionHeader(
            title = stringResource(R.string.top_artists),
            trailing = {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { sheetOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Add,
                        contentDescription = stringResource(R.string.add_artist),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )

        if (artists.isNotEmpty()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cardWidth = minOf(maxWidth * 0.85f, 335.dp)
                val pagerState = rememberPagerState(pageCount = { artists.size })
                val snapPosition = remember {
                    object : SnapPosition {
                        override fun position(
                            layoutSize: Int,
                            itemSize: Int,
                            beforeContentPadding: Int,
                            afterContentPadding: Int,
                            itemIndex: Int,
                            itemCount: Int,
                        ): Int {
                            return if (itemIndex == 0) {
                                0
                            } else {
                                (layoutSize - itemSize) / 2 - beforeContentPadding
                            }
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    pageSize = PageSize.Fixed(cardWidth),
                    contentPadding = PaddingValues(
                        start = PAGE_GUTTER,
                        end = (maxWidth - cardWidth) / 2,
                    ),
                    pageSpacing = 12.dp,
                    snapPosition = snapPosition,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val artistName = artists[page]
                    AppleStyleArtistPage(
                        artistName = artistName,
                        onOpenArtist = onOpenArtist,
                        onPlaySong = onPlaySong,
                        onSongLongPress = onSongLongPress,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .clickable { sheetOpen = true }
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CosBeatsIcons.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.home_top_artists_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (sheetOpen) {
        AddArtistBottomSheet(
            onDismiss = { sheetOpen = false },
            onSelectArtist = { name ->
                sheetOpen = false
                onAddArtist(name)
            }
        )
    }
}

@Composable
fun AppleStyleArtistPage(
    artistName: String,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    onPlaySong: ((Song) -> Unit)? = null,
    onSongLongPress: ((Song) -> Unit)? = null,
) {
    var artistInfo by remember(artistName) { mutableStateOf(ArtistInfoCache.get(artistName)) }
    var displaySongs by remember(artistName) { mutableStateOf(ArtistTopSongsCache.getDisplaySongs(artistName)) }
    var isLoading by remember(artistName) { mutableStateOf(displaySongs.isEmpty()) }

    LaunchedEffect(artistName) {
        val info = ArtistInfoCache.resolve(artistName)
        artistInfo = info
        val songs = ArtistTopSongsCache.getOrFetch(artistName, info.browseId)
        if (displaySongs.isEmpty() && songs.isNotEmpty()) {
            displaySongs = ArtistTopSongsCache.getDisplaySongs(artistName)
        }
        isLoading = false
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Banner Card — sleek 16:10 ratio
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onOpenArtist(artistInfo?.browseId, artistName) }
        ) {
            if (artistInfo?.thumbnailUrl != null) {
                AsyncImage(
                    model = artistInfo!!.thumbnailUrl!!.artworkAt(HEADER_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Gradient Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.40f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )

            Text(
                text = artistName,
                style = MaterialTheme.typography.heroTitle,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Top Songs List
        if (isLoading && displaySongs.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    )
                    if (it < 3) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 56.dp)
                        )
                    }
                }
            }
        } else if (displaySongs.isNotEmpty()) {
            Column {
                displaySongs.forEachIndexed { idx, song ->
                    SongSuggestionRow(
                        song = song,
                        onClick = { onPlaySong?.invoke(song) },
                        onLongClick = onSongLongPress?.let { longPress -> { longPress(song) } },
                        showDivider = idx < displaySongs.lastIndex,
                        showDuration = false,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddArtistBottomSheet(
    onDismiss: () -> Unit,
    onSelectArtist: (name: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchResult.Browse>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(300) // Debounce typing
        val res = YtMusicRepository.search(trimmed, SearchFilter.ARTISTS).getOrNull()
        results = res?.filterIsInstance<SearchResult.Browse>()
            ?.filter { it.item.type == BrowseType.ARTIST }
            .orEmpty()
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAGE_GUTTER)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.add_artist),
                style = MaterialTheme.typography.heroTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            // Search input
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_artists_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = CosBeatsIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = CosBeatsIcons.Close,
                                contentDescription = stringResource(R.string.clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            } else if (results.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results, key = { it.item.browseId }) { hit ->
                        val artistItem = hit.item
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch {
                                        ArtistInfoCache.resolve(artistItem.title)
                                    }
                                    onSelectArtist(artistItem.title)
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!artistItem.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = artistItem.thumbnailUrl.artworkAt(HEADER_ART_PX),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = CosBeatsIcons.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artistItem.title,
                                    style = MaterialTheme.typography.rowTitle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (artistItem.subtitle.isNotBlank()) {
                                    Text(
                                        text = artistItem.subtitle,
                                        style = MaterialTheme.typography.cardArtist,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (query.trim().length >= 2) {
                // Option to add directly by custom name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectArtist(query.trim()) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Add \"${query.trim()}\"",
                        style = MaterialTheme.typography.rowTitle.copy(
                            color = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        }
    }
}
