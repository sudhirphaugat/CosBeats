package com.cosbeats.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cosbeats.music.R
import com.cosbeats.music.data.discovery.CuratedArtistCluster
import com.cosbeats.music.data.model.CARD_ART_PX
import com.cosbeats.music.data.model.HEADER_ART_PX
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.stats.ReplayPeriod
import com.cosbeats.music.ui.replay.localizedTab
import com.cosbeats.music.playback.PlaybackPosition
import com.cosbeats.music.ui.components.GreetingHeader
import com.cosbeats.music.ui.components.LANDSCAPE_CARD_STAGE_WIDTH
import com.cosbeats.music.ui.components.LandscapeCardStage
import com.cosbeats.music.ui.components.LocalIsLandscapeLayout
import com.cosbeats.music.ui.components.PillSegmentedControl
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.components.PullToRefresh
import com.cosbeats.music.ui.components.SHELF_CARD_WIDTH
import com.cosbeats.music.ui.components.SongSuggestionRow
import com.cosbeats.music.ui.components.thumbnailBorder
import com.cosbeats.music.ui.haptics.Haptic
import com.cosbeats.music.ui.haptics.rememberHaptics
import com.cosbeats.music.ui.replay.InsightsCapsuleCard
import com.cosbeats.music.ui.replay.ReplayState
import com.cosbeats.music.ui.theme.AccentRed
import com.cosbeats.music.ui.theme.actionLabel
import com.cosbeats.music.ui.theme.cardArtist
import com.cosbeats.music.ui.theme.cardTitle
import com.cosbeats.music.ui.theme.featureTitle
import com.cosbeats.music.ui.theme.rememberArtworkAccent
import com.cosbeats.music.ui.theme.microText
import com.cosbeats.music.ui.theme.rowArtist
import com.cosbeats.music.ui.theme.rowTitle
import com.cosbeats.music.ui.theme.sectionSubtitle
import com.cosbeats.music.ui.theme.sectionTitle
import com.cosbeats.music.ui.icons.CosBeatsIcons
import kotlin.random.Random

/** The gap between the greeting and the first section, preserving the old 22dp. */
private val HOME_FIRST_SECTION_GAP = 10.dp

/** One rhythm for the rest of the feed: content, then 42dp, then the next heading. */
private val HOME_SECTION_GAP = 42.dp

/**
 * One shuffle per cold start. Home's Liked row is a display order, not the
 * library's real order; the full Liked Songs page keeps the songs' own order.
 */
private val HOME_LIKED_SHUFFLE_SEED = Random.nextInt()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    listState: LazyListState,
    pullState: PullToRefreshState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    // Top Artists
    topArtists: List<String>,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    onAddArtist: (name: String) -> Unit,
    onDeleteArtist: (name: String) -> Unit,
    onPlayArtist: ((browseId: String?, name: String, shuffle: Boolean) -> Unit)? = null,
    // Active Track & Player
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    isPlaybackLoading: Boolean = false,
    position: PlaybackPosition? = null,
    durationMs: Long = 0L,
    onSeek: ((Float) -> Unit)? = null,
    onOpenPlayer: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onSeekToPrevious: (() -> Unit)? = null,
    onSeekToNext: (() -> Unit)? = null,
    dynamicAccent: Color = AccentRed,
    // Playback Queue & Horizon
    queue: List<Song> = emptyList(),
    queueIndex: Int = 0,
    hasNext: Boolean = false,
    onPlayQueueIndex: ((Int) -> Unit)? = null,
    // Recently Played
    recentlyPlayed: List<Song>,
    onPlaySong: (Song) -> Unit,
    onPlayListenNowSong: ((Song) -> Unit)? = null,
    onSongLongPress: (Song) -> Unit,
    // Curated for You & Moods
    curatedSongs: List<Song> = emptyList(),
    curatedClusters: List<CuratedArtistCluster> = emptyList(),
    isCuratedLoading: Boolean = false,
    stageSeedSong: Song? = null,
    stageUpNext: List<Song> = emptyList(),
    onPlayStageAt: ((Int) -> Unit)? = null,
    moodSongsByMood: Map<String, List<Song>> = emptyMap(),
    isMoodsLoading: Boolean = false,
    onMoodClick: (String) -> Unit = {},
    onMoodShuffle: ((String) -> Unit)? = null,
    onExploreClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    // Insights
    replayState: ReplayState,
    onPeriodChange: (ReplayPeriod) -> Unit = {},
    onOpenAlbum: (browseId: String?, title: String, artist: String?, art: String?) -> Unit = { _, _, _, _ -> },
    // Liked Songs
    likedSongs: List<Song> = emptyList(),
    onOpenLikedSongs: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val summary = replayState.summary
    val homeLikedSongs = remember(likedSongs) {
        likedSongs.shuffled(Random(HOME_LIKED_SHUFFLE_SEED))
    }

    val activeStageSong = currentSong ?: recentlyPlayed.firstOrNull() ?: summary?.songs?.firstOrNull()?.song
    val filteredRecentlyPlayed = remember(recentlyPlayed, activeStageSong) {
        if (activeStageSong != null) {
            recentlyPlayed.filter { it.videoId != activeStageSong.videoId }
        } else {
            recentlyPlayed
        }
    }

    val curatedTracks = remember(curatedSongs, curatedClusters) {
        if (curatedSongs.isNotEmpty()) {
            curatedSongs
        } else {
            curatedClusters.flatMap { it.songs }
        }
    }

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            // Main page title: Poetic time-of-day greeting with micro-animation icon
            item(key = "home_title") {
                GreetingHeader(
                    refreshKey = refreshing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = 12.dp),
                )
            }

            // 1. Listen Now Card (Replaces Spotlight & Queue Shelf)
            item(key = "home_listen_now") {
                val isFreshIdleStage = currentSong == null &&
                    recentlyPlayed.isEmpty() &&
                    (summary == null || summary.isEmpty) &&
                    stageSeedSong != null
                HomeSectionBlock(first = true) {
                    SectionHeader(
                        title = "Listen Now",
                        titleColor = dynamicAccent,
                    )
                    Box {
                        ListenNowCard(
                            currentSong = currentSong,
                            fallbackSong = if (isFreshIdleStage) {
                                stageSeedSong
                            } else {
                                recentlyPlayed.firstOrNull()
                                    ?: summary?.songs?.firstOrNull()?.song
                                    ?: stageSeedSong
                                    ?: curatedTracks.firstOrNull()
                            },
                            isPlaying = isPlaying,
                            isPlaybackLoading = isPlaybackLoading,
                            position = position,
                            durationMs = durationMs,
                            onSeek = onSeek,
                            queue = queue,
                            queueIndex = queueIndex,
                            hasNext = hasNext,
                            fallbackQueue = if (isFreshIdleStage) stageUpNext else curatedTracks,
                            onPlayFallbackAt = if (isFreshIdleStage) onPlayStageAt else null,
                            onPlaySong = onPlayListenNowSong ?: onPlaySong,
                            onOpenPlayer = onOpenPlayer,
                            onTogglePlayPause = onTogglePlayPause,
                            onPrevious = onSeekToPrevious,
                            onNext = onSeekToNext,
                            dynamicAccent = dynamicAccent,
                            isLoadingCurated = isCuratedLoading,
                            onExploreClick = onExploreClick,
                            onPlayQueueIndex = onPlayQueueIndex,
                            onSongLongPress = onSongLongPress,
                        )
                    }
                }
            }

            // 2. Recently Played (active song excluded until finished; empty placeholder otherwise)
            item(key = "home_recent_section") {
                HomeSectionBlock {
                    SectionHeader(title = stringResource(R.string.recently_played))
                    if (filteredRecentlyPlayed.isNotEmpty()) {
                        RecentlyPlayedTrackRow(
                            songs = filteredRecentlyPlayed,
                            onPlaySong = onPlaySong,
                            onSongLongPress = onSongLongPress,
                            onOpenAlbum = onOpenAlbum,
                        )
                    } else {
                        HomeSectionEmptyCard(
                            icon = CosBeatsIcons.History,
                            message = stringResource(R.string.home_recent_empty),
                            onClick = onSearchClick,
                        )
                    }
                }
            }

            // 3. Top Artists Carousel
            item(key = "home_top_artists") {
                HomeSectionBlock {
                    TopArtistsRow(
                        artists = topArtists,
                        onOpenArtist = onOpenArtist,
                        onAddArtist = onAddArtist,
                        onDeleteArtist = onDeleteArtist,
                        onPlayArtist = onPlayArtist,
                        onPlaySong = onPlaySong,
                        onSongLongPress = onSongLongPress,
                    )
                }
            }

            // 4. Curated for You
            item(key = "home_curated_section") {
                val curatedAccent = rememberArtworkAccent(curatedTracks.firstOrNull()?.thumbnailUrl)
                HomeSectionBlock {
                    CuratedSectionHeader(accentColor = curatedAccent)
                    when {
                        curatedTracks.isNotEmpty() -> {
                            CuratedPosterRow(
                                songs = curatedTracks,
                                onPlaySong = onPlaySong,
                                onSongLongPress = onSongLongPress,
                            )
                        }
                        isCuratedLoading -> {
                            CuratedPosterSkeletonRow()
                        }
                        else -> {
                            HomeSectionEmptyCard(
                                icon = CosBeatsIcons.AutoAwesome,
                                message = stringResource(R.string.home_curated_empty),
                                onClick = onExploreClick,
                            )
                        }
                    }
                }
            }

            // 5. Mood Stations (Atmospheric Bento Capsules)
            item(key = "home_mood_section") {
                HomeSectionBlock {
                    SectionHeader(
                        title = "Mood Stations",
                    )
                    MoodBentoShelf(
                        moodSongsByMood = moodSongsByMood,
                        isLoading = isMoodsLoading,
                        onMoodClick = onMoodClick,
                        onMoodShuffle = onMoodShuffle,
                        onPlaySong = onPlaySong,
                        onSongLongPress = onSongLongPress,
                    )
                }
            }

            // 6. Songs You Love — a shuffled display of the same liked songs.
            item(key = "home_liked_section") {
                val likedAccent = rememberArtworkAccent(
                    imageUrl = homeLikedSongs.firstOrNull()?.thumbnailUrl,
                    fallback = AccentRed,
                )
                HomeSectionBlock {
                    SongsYouLoveHeader(
                        accentColor = likedAccent,
                        onShowAll = onOpenLikedSongs.takeIf { likedSongs.size > 5 },
                    )
                    if (homeLikedSongs.isNotEmpty()) {
                        SongPosterRow(
                            songs = homeLikedSongs,
                            onPlaySong = onPlaySong,
                            onSongLongPress = onSongLongPress,
                        )
                    } else {
                        HomeSectionEmptyCard(
                            icon = CosBeatsIcons.Star,
                            message = stringResource(R.string.home_liked_empty),
                            onClick = onSearchClick,
                        )
                    }
                }
            }

            // 7. Insights — a visual summary only, with its own period picker.
            when {
                summary != null && !summary.isEmpty -> {
                    item(key = "home_insights_capsule") {
                        val insightsArtwork = remember(summary) {
                            summary.songs.firstOrNull()?.song?.thumbnailUrl
                                ?: summary.artists.firstOrNull()?.artworkUrl
                        }
                        HomeSectionBlock {
                            LandscapeCardStage(
                                artworkUrl = insightsArtwork,
                                maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                            ) {
                                SectionHeader(title = stringResource(R.string.insights))
                                InsightsPeriodPicker(
                                    period = replayState.period,
                                    onSelect = onPeriodChange,
                                )
                                Spacer(Modifier.height(10.dp))
                                InsightsCapsuleCard(
                                    summary = summary,
                                    period = replayState.period,
                                )
                            }
                        }
                    }
                }
                replayState.loading && summary == null -> {
                    item(key = "home_insights_loading") {
                        HomeSectionBlock {
                            LandscapeCardStage(
                                artworkUrl = null,
                                maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                                bleed = false,
                            ) {
                                SectionHeader(title = stringResource(R.string.insights))
                                InsightsPeriodPicker(
                                    period = replayState.period,
                                    onSelect = onPeriodChange,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    item(key = "home_insights_empty") {
                        HomeSectionBlock {
                            LandscapeCardStage(
                                artworkUrl = null,
                                maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                                bleed = false,
                            ) {
                                SectionHeader(title = stringResource(R.string.insights))
                                InsightsPeriodPicker(
                                    period = replayState.period,
                                    onSelect = onPeriodChange,
                                )
                                Spacer(Modifier.height(10.dp))
                                HomeSectionEmptyCard(
                                    icon = CosBeatsIcons.BarChart,
                                    message = "Listen to your favorite music to build personalized insights.",
                                )
                            }
                        }
                    }
                }
            }

            item(key = "home_bottom_gap") {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/** Tight label padding so the five short period names fit a phone width without scrolling. */
private val INSIGHTS_PICKER_LABEL_PADDING = 8.dp

@Composable
private fun InsightsPeriodPicker(
    period: ReplayPeriod,
    onSelect: (ReplayPeriod) -> Unit,
) {
    val context = LocalContext.current
    PillSegmentedControl(
        options = ReplayPeriod.entries.map { it.localizedTab(context) },
        selectedIndex = ReplayPeriod.entries.indexOf(period),
        onSelect = { index -> onSelect(ReplayPeriod.entries[index]) },
        labelPadding = INSIGHTS_PICKER_LABEL_PADDING,
        modifier = Modifier.padding(horizontal = PAGE_GUTTER),
    )
}

/**
 * Wraps one feed section so every gap above a heading is the same. The first
 * section keeps the greeting-to-Listen-Now gap that was already tuned.
 */
@Composable
private fun HomeSectionBlock(
    first: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.padding(
            top = if (first) HOME_FIRST_SECTION_GAP else HOME_SECTION_GAP,
        ),
    ) {
        content()
    }
}

@Composable
internal fun SectionHeader(
    title: String,
    subtitle: String = "",
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    onShowAll: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 10.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.sectionTitle,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.sectionSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onShowAll != null) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.actionLabel,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onShowAll)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
        trailing?.let {
            Spacer(Modifier.width(4.dp))
            it()
        }
    }
}

@Composable
private fun SongsYouLoveHeader(
    accentColor: Color,
    onShowAll: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 10.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val title = remember(accentColor) {
                buildAnnotatedString {
                    append("Songs ")
                    withStyle(SpanStyle(color = accentColor)) { append("You") }
                    append(" Love")
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onShowAll != null) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.actionLabel,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onShowAll)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
internal fun CuratedSectionHeader(
    subtitle: String = "",
    accentColor: Color = AccentRed,
    onShowAll: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 10.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val annotatedTitle = remember(accentColor) {
                buildAnnotatedString {
                    append("Curated for ")
                    withStyle(SpanStyle(color = accentColor)) {
                        append("You")
                    }
                }
            }
            Text(
                text = annotatedTitle,
                style = MaterialTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.sectionSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onShowAll != null) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.actionLabel,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onShowAll)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
        trailing?.let {
            Spacer(Modifier.width(4.dp))
            it()
        }
    }
}

@Composable
private fun CuratedPosterRow(
    songs: List<Song>,
    onPlaySong: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState)

    LazyRow(
        state = rowState,
        flingBehavior = flingBehavior,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(songs, key = { it.videoId }) { song ->
            CuratedPosterCard(
                song = song,
                onPlaySong = onPlaySong,
                onSongLongPress = onSongLongPress,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CuratedPosterCard(
    song: Song,
    onPlaySong: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(265.dp)
            .height(380.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.40f),
                spotColor = Color.Black.copy(alpha = 0.50f),
            )
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF161616))
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.04f),
                    ),
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .combinedClickable(
                onClick = { onPlaySong(song) },
                onLongClick = { onSongLongPress(song) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = song.artworkAt(HEADER_ART_PX) ?: song.thumbnailUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.45f to Color.Transparent,
                        0.66f to Color.Black.copy(alpha = 0.40f),
                        0.82f to Color.Black.copy(alpha = 0.82f),
                        1.00f to Color.Black.copy(alpha = 0.96f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.featureTitle,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!song.artist.isBlank()) {
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.rowArtist,
                    color = Color.White.copy(alpha = 0.70f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeSectionEmptyCard(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp),
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CuratedPosterSkeletonRow() {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(2) {
            Box(
                modifier = Modifier
                    .width(265.dp)
                    .height(380.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(22.dp),
                    ),
            )
        }
    }
}

private data class MoodStationData(
    val title: String,
    val subtitle: String,
    val previewSongs: List<Song>,
)

@Composable
private fun MoodBentoShelf(
    moodSongsByMood: Map<String, List<Song>>,
    isLoading: Boolean,
    onMoodClick: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onMoodShuffle: ((String) -> Unit)? = null,
    onSongLongPress: ((Song) -> Unit)? = null,
) {
    val moods = remember(moodSongsByMood) {
        listOf(
            MoodStationData("Energize", "High-Tempo Beats", moodSongsByMood["Energize"].orEmpty()),
            MoodStationData("Chill", "Lo-Fi & Downtempo", moodSongsByMood["Chill"].orEmpty()),
            MoodStationData("Focus", "Deep Flow State", moodSongsByMood["Focus"].orEmpty()),
            MoodStationData("Workout", "Push The Limit", moodSongsByMood["Workout"].orEmpty()),
            MoodStationData("Feel Good", "Pure Positive Energy", moodSongsByMood["Feel Good"].orEmpty()),
            MoodStationData("Night Vibes", "Late Night Atmosphere", moodSongsByMood["Night Vibes"].orEmpty()),
            MoodStationData("Romance", "Intimate & Acoustic", moodSongsByMood["Romance"].orEmpty()),
            MoodStationData("Commute", "The Open Road", moodSongsByMood["Commute"].orEmpty()),
        )
    }

    if (LocalIsLandscapeLayout.current) {
        // Landscape shows the same fixed-width cards as the feed's other
        // shelves: several fit across the window instead of one stretched page.
        LazyRow(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(moods, key = { it.title }) { mood ->
                MoodBentoCard(
                    mood = mood,
                    isLoading = isLoading,
                    onMoodClick = { onMoodClick(mood.title) },
                    onMoodShuffle = {
                        if (onMoodShuffle != null) {
                            onMoodShuffle(mood.title)
                        } else {
                            onMoodClick(mood.title)
                        }
                    },
                    onPlaySong = onPlaySong,
                    onSongMenu = onSongLongPress,
                    modifier = Modifier.width(MOOD_STATION_LANDSCAPE_WIDTH),
                )
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cardWidth = maxWidth * 0.85f
        val pagerState = rememberPagerState(pageCount = { moods.size })
        // Start snapping keeps every page's left edge on the gutter, so the
        // previous card never lingers under the next one after a swipe.
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(cardWidth),
            contentPadding = PaddingValues(
                start = PAGE_GUTTER,
                end = maxWidth - cardWidth - PAGE_GUTTER,
            ),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val mood = moods[page]
            MoodBentoCard(
                mood = mood,
                isLoading = isLoading,
                onMoodClick = { onMoodClick(mood.title) },
                onMoodShuffle = {
                    if (onMoodShuffle != null) {
                        onMoodShuffle(mood.title)
                    } else {
                        onMoodClick(mood.title)
                    }
                },
                onPlaySong = onPlaySong,
                onSongMenu = onSongLongPress,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val MOOD_STATION_LANDSCAPE_WIDTH = 335.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodBentoCard(
    mood: MoodStationData,
    isLoading: Boolean,
    onMoodClick: () -> Unit,
    onMoodShuffle: () -> Unit,
    onPlaySong: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onSongMenu: ((Song) -> Unit)? = null,
) {
    val haptics = rememberHaptics()

    Column(
        modifier = modifier.padding(vertical = 4.dp),
    ) {
        // Header: shuffle, centred station identity, play — one centred row.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // The two action buttons and their gaps take 84dp; the identity
            // gets the rest, so the title stays centred between equal buttons.
            val maxTextWidth = (maxWidth - 84.dp).coerceAtLeast(80.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MoodActionButton(
                    icon = CosBeatsIcons.Shuffle,
                    contentDescription = stringResource(R.string.shuffle),
                    onClick = {
                        haptics.play(Haptic.Tap)
                        onMoodShuffle()
                    },
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.widthIn(max = maxTextWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = mood.title,
                        style = MaterialTheme.typography.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = mood.subtitle,
                        style = MaterialTheme.typography.cardArtist,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                MoodActionButton(
                    icon = CosBeatsIcons.Play,
                    contentDescription = stringResource(R.string.play),
                    onClick = {
                        haptics.play(Haptic.Tap)
                        onMoodClick()
                    },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (mood.previewSongs.isEmpty()) {
            repeat(4) { index ->
                if (index > 0) Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isLoading) 0.45f else 0.25f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.38f)
                                .height(9.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
                        )
                    }
                }
            }
            return@Column
        }

        val previewSongs = mood.previewSongs.take(4)
        previewSongs.forEachIndexed { index, song ->
            SongSuggestionRow(
                song = song,
                onClick = {
                    haptics.play(Haptic.Tap)
                    onPlaySong(song)
                },
                onLongClick = onSongMenu?.let { sm -> { sm(song) } },
                showDivider = index < previewSongs.lastIndex,
                showDuration = false,
            )
        }
    }
}

@Composable
private fun MoodActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SongPosterRow(
    songs: List<Song>,
    onPlaySong: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(songs, key = { it.videoId }) { song ->
            RecentPosterCard(
                song = song,
                onClick = { onPlaySong(song) },
                onLongPress = { onSongLongPress(song) },
            )
        }
    }
}

internal sealed interface RecentEntry {
    data class Track(val song: Song) : RecentEntry
    data class Album(
        val albumName: String,
        val albumId: String?,
        val artist: String,
        val artworkUrl: String?,
        val songs: List<Song>,
    ) : RecentEntry
}

private fun areSameAlbum(a: Song, b: Song): Boolean {
    val aId = a.albumId
    val bId = b.albumId
    if (!aId.isNullOrBlank() && !bId.isNullOrBlank()) {
        return aId == bId
    }
    val aName = a.albumName
    val bName = b.albumName
    if (!aName.isNullOrBlank() && !bName.isNullOrBlank()) {
        val sameAlbum = aName.trim().equals(bName.trim(), ignoreCase = true)
        val sameArtist = a.artist.trim().equals(b.artist.trim(), ignoreCase = true) ||
            a.artist.isBlank() || b.artist.isBlank()
        if (sameAlbum && sameArtist) return true
    }
    val hasAlbumInfo = !aId.isNullOrBlank() || !bId.isNullOrBlank() ||
        !aName.isNullOrBlank() || !bName.isNullOrBlank()
    if (hasAlbumInfo && !a.thumbnailUrl.isNullOrBlank() && a.thumbnailUrl == b.thumbnailUrl) {
        val sameArtist = a.artist.isNotBlank() && a.artist.trim().equals(b.artist.trim(), ignoreCase = true)
        if (sameArtist) return true
    }
    return false
}

internal fun groupConsecutiveRecentSongs(songs: List<Song>): List<RecentEntry> {
    if (songs.isEmpty()) return emptyList()

    val result = mutableListOf<RecentEntry>()
    var currentGroup = mutableListOf<Song>()

    for (song in songs) {
        if (currentGroup.isEmpty()) {
            currentGroup.add(song)
        } else {
            val last = currentGroup.last()
            if (areSameAlbum(last, song)) {
                currentGroup.add(song)
            } else {
                if (currentGroup.size >= 2) {
                    val albumName = currentGroup.firstNotNullOfOrNull { it.albumName?.takeIf { n -> n.isNotBlank() } }
                        ?: currentGroup.first().title
                    val albumId = currentGroup.firstNotNullOfOrNull { it.albumId?.takeIf { id -> id.isNotBlank() } }
                    val artist = currentGroup.first().artist
                    val artwork = currentGroup.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf { url -> url.isNotBlank() } }
                    result.add(
                        RecentEntry.Album(
                            albumName = albumName,
                            albumId = albumId,
                            artist = artist,
                            artworkUrl = artwork,
                            songs = currentGroup.toList(),
                        )
                    )
                } else {
                    result.add(RecentEntry.Track(currentGroup.first()))
                }
                currentGroup = mutableListOf(song)
            }
        }
    }

    if (currentGroup.size >= 2) {
        val albumName = currentGroup.firstNotNullOfOrNull { it.albumName?.takeIf { n -> n.isNotBlank() } }
            ?: currentGroup.first().title
        val albumId = currentGroup.firstNotNullOfOrNull { it.albumId?.takeIf { id -> id.isNotBlank() } }
        val artist = currentGroup.first().artist
        val artwork = currentGroup.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf { url -> url.isNotBlank() } }
        result.add(
            RecentEntry.Album(
                albumName = albumName,
                albumId = albumId,
                artist = artist,
                artworkUrl = artwork,
                songs = currentGroup.toList(),
            )
        )
    } else if (currentGroup.isNotEmpty()) {
        result.add(RecentEntry.Track(currentGroup.first()))
    }

    return result
}

@Composable
internal fun RecentlyPlayedTrackRow(
    songs: List<Song>,
    onPlaySong: (Song) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onOpenAlbum: (browseId: String?, title: String, artist: String?, art: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = remember(songs) { groupConsecutiveRecentSongs(songs) }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(
            items = entries,
            key = { index, entry ->
                when (entry) {
                    is RecentEntry.Track -> "track_${entry.song.videoId}_$index"
                    is RecentEntry.Album -> "album_${entry.albumId ?: entry.albumName}_$index"
                }
            },
        ) { _, entry ->
            when (entry) {
                is RecentEntry.Track -> {
                    RecentPosterCard(
                        song = entry.song,
                        onClick = { onPlaySong(entry.song) },
                        onLongPress = { onSongLongPress(entry.song) },
                    )
                }
                is RecentEntry.Album -> {
                    RecentAlbumPosterCard(
                        album = entry,
                        onClick = {
                            onOpenAlbum(entry.albumId, entry.albumName, entry.artist, entry.artworkUrl)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentAlbumPosterCard(
    album: RecentEntry.Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extraCount = album.songs.size - 1

    Column(
        modifier = modifier
            .width(SHELF_CARD_WIDTH)
            .combinedClickable(onClick = onClick, onLongClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = album.artworkUrl.artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 7.dp, vertical = 3.5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Album,
                        contentDescription = null,
                        tint = AccentRed,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "+$extraCount",
                        style = MaterialTheme.typography.microText,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = album.albumName,
            style = MaterialTheme.typography.cardTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentPosterCard(
    song: Song,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(SHELF_CARD_WIDTH)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = song.title,
            style = MaterialTheme.typography.cardTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (!song.artist.isBlank()) {
            Text(
                text = song.artist,
                style = MaterialTheme.typography.cardArtist,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
