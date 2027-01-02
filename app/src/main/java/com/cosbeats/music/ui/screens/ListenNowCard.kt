package com.cosbeats.music.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.cosbeats.music.R
import com.cosbeats.music.data.model.PLAYER_ART_PX
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.playback.MusicOnlyPlayback
import com.cosbeats.music.playback.PlaybackPosition
import com.cosbeats.music.ui.components.FancyWaveformSeekbar
import com.cosbeats.music.ui.components.LANDSCAPE_HERO_STAGE_WIDTH
import com.cosbeats.music.ui.components.LandscapeCardStage
import com.cosbeats.music.ui.components.LocalIsLandscapeLayout
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.components.SongSuggestionRow
import com.cosbeats.music.ui.components.VideoThumbnails
import com.cosbeats.music.ui.components.rememberRemoteArtworkUrl
import com.cosbeats.music.ui.components.thumbnailBorder
import com.cosbeats.music.ui.graphics.rememberArtworkSample
import com.cosbeats.music.ui.haptics.Haptic
import com.cosbeats.music.ui.haptics.rememberHaptics
import com.cosbeats.music.ui.player.AndroidMusicVideo
import com.cosbeats.music.ui.player.MusicVideoEngine
import com.cosbeats.music.ui.theme.AccentRed
import com.cosbeats.music.ui.theme.actionLabel
import com.cosbeats.music.ui.theme.cardArtist
import com.cosbeats.music.ui.theme.heroTitle
import com.cosbeats.music.ui.theme.rowArtist
import com.cosbeats.music.ui.theme.rowTitle
import kotlinx.coroutines.delay
import kotlin.math.abs
import com.cosbeats.music.ui.icons.CosBeatsIcons

private const val HERO_ART_RETRIES = 4
private const val HERO_ART_RETRY_DELAY_MS = 1_200L

private val CARD_SHAPE = RoundedCornerShape(24.dp)
private val PAGE_DOT_SIZE = 4.dp
private val PAGE_DOT_ACTIVE_WIDTH = 16.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListenNowCard(
    currentSong: Song?,
    fallbackSong: Song?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    isPlaybackLoading: Boolean = false,
    position: PlaybackPosition? = null,
    durationMs: Long = 0L,
    onSeek: ((Float) -> Unit)? = null,
    queue: List<Song> = emptyList(),
    queueIndex: Int = 0,
    hasNext: Boolean = false,
    fallbackQueue: List<Song> = emptyList(),
    onPlayFallbackAt: ((Int) -> Unit)? = null,
    onPlaySong: (Song) -> Unit,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    dynamicAccent: Color = AccentRed,
    isLoadingCurated: Boolean = false,
    onExploreClick: (() -> Unit)? = null,
    onPlayQueueIndex: ((Int) -> Unit)? = null,
    onSongLongPress: ((Song) -> Unit)? = null,
) {
    val activeSong = currentSong ?: fallbackSong
    if (activeSong == null) {
        if (LocalIsLandscapeLayout.current) {
            LandscapeCardStage(
                artworkUrl = null,
                accentColor = dynamicAccent,
                maxWidth = LANDSCAPE_HERO_STAGE_WIDTH,
                verticalPadding = 4.dp,
            ) {
                ListenNowPlaceholderCard(
                    isLoading = isLoadingCurated,
                    dynamicAccent = dynamicAccent,
                    onExploreClick = onExploreClick,
                    modifier = modifier,
                )
            }
        } else {
            ListenNowPlaceholderCard(
                isLoading = isLoadingCurated,
                dynamicAccent = dynamicAccent,
                onExploreClick = onExploreClick,
                modifier = modifier,
            )
        }
        return
    }

    val isCurrent = currentSong != null

    // A playing music video turns the card into its own rectangle and plays the
    // picture in it; audio — and anything that is not the current track — stays
    // the square cover. The audio player keeps the clock, as in the full player.
    val videoVisible = listenNowVideoVisible(
        isCurrent = isCurrent,
        songIsVideo = activeSong.isVideo,
        showsPicture = MusicOnlyPlayback.showsPicture(activeSong.videoId),
    )
    val squareVideo = videoVisible && VideoThumbnails.square
    val videoRectangle = videoVisible && !squareVideo
    val videoAspect by MusicVideoEngine.aspect.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val cardAspect by animateFloatAsState(
        targetValue = listenNowCardAspect(videoVisible, squareVideo, videoAspect),
        animationSpec = if (reduceAnimation) snap() else tween(durationMillis = 380),
        label = "listenNowCardAspect",
    )
    val scrimFraction by animateFloatAsState(
        targetValue = if (videoRectangle) 0.70f else 0.50f,
        animationSpec = if (reduceAnimation) snap() else tween(durationMillis = 380),
        label = "listenNowCardScrim",
    )
    val overlayPaddingV by animateDpAsState(
        targetValue = if (videoRectangle) 12.dp else 16.dp,
        animationSpec = if (reduceAnimation) snap() else tween(durationMillis = 380),
        label = "listenNowCardPadding",
    )

    // A tap on a fallback song hands off to the player, but the player only
    // starts reporting the new song a moment later. This flag covers that gap
    // so the button answers the tap with a spinner immediately. It is only set
    // when no song is current: pausing or resuming the current track is
    // instantaneous and should not blink a spinner.
    var playTapPending by remember(activeSong.videoId) { mutableStateOf(false) }
    val showTransportSpinner = playTapPending || (isCurrent && isPlaybackLoading)
    LaunchedEffect(isCurrent, isPlaying, isPlaybackLoading, activeSong.videoId) {
        if (playTapPending && (isPlaying || (isCurrent && isPlaybackLoading))) {
            playTapPending = false
        }
    }
    LaunchedEffect(playTapPending) {
        if (playTapPending) {
            // A failed request must not leave the button spinning forever.
            delay(6_000)
            playTapPending = false
        }
    }

    val heroRemoteArt = rememberRemoteArtworkUrl(activeSong)
    var heroArtLoaded by remember(heroRemoteArt) { mutableStateOf(false) }
    var heroArtFailed by remember(heroRemoteArt) { mutableStateOf(false) }
    var heroArtAttempt by remember(heroRemoteArt) { mutableIntStateOf(0) }

    LaunchedEffect(heroRemoteArt, heroArtFailed) {
        if (heroRemoteArt.isNullOrBlank() || !heroArtFailed || heroArtAttempt >= HERO_ART_RETRIES) {
            return@LaunchedEffect
        }
        // The fallback is the URL the source supplied, which is the one every
        // other surface and the notification already hold. The shared sample
        // is on screen meanwhile, so this does not leave a hole.
        delay(if (heroArtAttempt == 0) 250L else HERO_ART_RETRY_DELAY_MS)
        heroArtFailed = false
        heroArtAttempt++
    }

    val context = LocalContext.current
    // The player-sized URL for every large surface, matching the full player
    // and album header so Coil fetches one copy rather than one per size.
    val heroArtUrl = heroRemoteArt?.artworkAt(PLAYER_ART_PX)
    val heroImageModel = remember(heroArtUrl, heroRemoteArt, heroArtAttempt, context) {
        val resolvedUrl = when {
            heroRemoteArt == null -> null
            heroArtAttempt == 0 -> heroArtUrl ?: heroRemoteArt
            else -> heroRemoteArt
        }
        ImageRequest.Builder(context)
            .data(resolvedUrl)
            .size(PLAYER_ART_PX)
            .apply {
                if (heroArtAttempt > 0) memoryCacheKeyExtra("hero_attempt", heroArtAttempt.toString())
            }
            .build()
    }
    val heroSample = rememberArtworkSample(heroRemoteArt)

    val upcomingItems = remember(queue, queueIndex, fallbackQueue, activeSong) {
        val nextQueue = if (queue.isNotEmpty() && queueIndex in queue.indices) {
            val slice = queue.drop(queueIndex + 1)
            slice.mapIndexed { offset, song ->
                Pair(queueIndex + 1 + offset, song)
            }
        } else {
            emptyList()
        }

        if (nextQueue.isNotEmpty()) {
            nextQueue.take(24)
        } else {
            fallbackQueue
                .filter { it.videoId != activeSong.videoId }
                .distinctBy { it.videoId }
                .take(24)
                .map { song -> Pair(-1, song) }
        }
    }

    val pagedUpcoming = remember(upcomingItems) {
        upcomingItems.chunked(4)
    }

    val canSeekNextInPlayer = isCurrent &&
        (hasNext || (queueIndex in queue.indices && queueIndex < queue.lastIndex))

    val handlePlayPauseClick: () -> Unit = {
        if (isCurrent) {
            onTogglePlayPause()
        } else if (onPlayFallbackAt != null) {
            onPlayFallbackAt(0)
        } else {
            onPlaySong(activeSong)
        }
    }
    val handleNext: () -> Unit = {
        if (canSeekNextInPlayer) {
            onNext?.invoke()
        } else if (!isCurrent && onPlayFallbackAt != null && upcomingItems.isNotEmpty()) {
            onPlayFallbackAt(1)
        } else {
            upcomingItems.firstOrNull()?.second?.let(onPlaySong)
        }
    }
    val handlePrevious: () -> Unit = {
        if (isCurrent) {
            onPrevious?.invoke()
        } else if (onPlayFallbackAt != null && upcomingItems.isNotEmpty()) {
            onPlayFallbackAt(upcomingItems.size)
        } else {
            upcomingItems.lastOrNull()?.second?.let(onPlaySong)
        }
    }
    val latestHandleNext by rememberUpdatedState(handleNext)
    val latestHandlePrevious by rememberUpdatedState(handlePrevious)
    val showPreviousPage = if (isCurrent) onPrevious != null else upcomingItems.isNotEmpty()
    val showNextPage = if (isCurrent) (onNext != null || upcomingItems.isNotEmpty()) else upcomingItems.isNotEmpty()
    val nextPeekSong = if (showNextPage) upcomingItems.firstOrNull()?.second else null
    val prevPeekSong = if (showPreviousPage) {
        if (isCurrent) queue.getOrNull(queueIndex - 1) else upcomingItems.lastOrNull()?.second
    } else {
        null
    }
    // A swipe only exists when there is a real neighbouring track.
    val latestCanSwipeNext by rememberUpdatedState(nextPeekSong != null)
    val latestCanSwipePrev by rememberUpdatedState(prevPeekSong != null)
    val canGoPrevious = showPreviousPage && prevPeekSong != null
    val canGoNext = showNextPage && nextPeekSong != null

    var swipeOffset by remember { mutableFloatStateOf(0f) }
    val animatedSwipeOffset by animateFloatAsState(
        targetValue = swipeOffset,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardSwipeOffset",
    )
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 48.dp.toPx() }
    val haptics = rememberHaptics()
    var armedDirection by remember { mutableIntStateOf(0) }

    val landscape = LocalIsLandscapeLayout.current
    val heroSection: @Composable () -> Unit = {
        // 1. Hero Card: one clean artwork. The swipe affordance lives in the
        // dot pager below instead of a permanent stack of neighbouring covers.
        Box(
            modifier = Modifier
                .padding(horizontal = PAGE_GUTTER)
                .fillMaxWidth()
                .aspectRatio(cardAspect)
                // The layer is outside the clip and border, so the whole
                // card moves as one object rather than sliding inside its
                // own outline.
                .graphicsLayer {
                    val progress = (abs(animatedSwipeOffset) / swipeThreshold).coerceIn(0f, 1f)
                    translationX = animatedSwipeOffset * 0.46f
                    scaleX = 1f - progress * 0.03f
                    scaleY = 1f - progress * 0.03f
                }
                .shadow(
                    elevation = 18.dp,
                    shape = CARD_SHAPE,
                    clip = false,
                    ambientColor = dynamicAccent.copy(alpha = 0.32f),
                    spotColor = dynamicAccent.copy(alpha = 0.20f),
                )
                .clip(CARD_SHAPE)
                .thumbnailBorder(CARD_SHAPE)
                .pointerInput(activeSong.videoId) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            swipeOffset = 0f
                            armedDirection = 0
                        },
                        onDragCancel = {
                            swipeOffset = 0f
                            armedDirection = 0
                        },
                        onDragEnd = {
                            when {
                                swipeOffset <= -swipeThreshold && latestCanSwipeNext -> {
                                    haptics.play(Haptic.SkipNext)
                                    latestHandleNext()
                                }
                                swipeOffset >= swipeThreshold && latestCanSwipePrev -> {
                                    haptics.play(Haptic.SkipPrevious)
                                    latestHandlePrevious()
                                }
                            }
                            swipeOffset = 0f
                            armedDirection = 0
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            swipeOffset += dragAmount
                            // Never pull toward a side with no neighbouring track.
                            if (swipeOffset < 0f && !latestCanSwipeNext) swipeOffset = 0f
                            if (swipeOffset > 0f && !latestCanSwipePrev) swipeOffset = 0f
                            val direction = when {
                                swipeOffset <= -swipeThreshold && latestCanSwipeNext -> -1
                                swipeOffset >= swipeThreshold && latestCanSwipePrev -> 1
                                else -> 0
                            }
                            if (direction != armedDirection) {
                                if (direction != 0) haptics.play(Haptic.Tick)
                                armedDirection = direction
                            }
                        }
                    )
                }
                .clickable {
                    if (isCurrent) {
                        onOpenPlayer()
                    } else {
                        onPlayFallbackAt?.invoke(0) ?: onPlaySong(activeSong)
                        onOpenPlayer()
                    }
                }
        ) {
                if (heroSample == null && !heroArtLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        dynamicAccent.copy(alpha = 0.22f),
                                        Color(0xFF151519),
                                        Color(0xFF0E0E12),
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CosBeatsIcons.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.30f),
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }

                // The shared 128px sample is a real cover on the first frame; the
                // full copy fades over it when it arrives.
                heroSample?.let { sample ->
                    Image(
                        bitmap = sample,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Full-bleed artwork background
                AsyncImage(
                    model = heroImageModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = { state ->
                        heroArtLoaded = state is AsyncImagePainter.State.Success
                        if (state is AsyncImagePainter.State.Success) heroArtFailed = false
                        if (state is AsyncImagePainter.State.Error) heroArtFailed = true
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // The live picture, over the still cover it fades in from. Lower
                // priority than the full player so it never steals the decoder
                // while the player is open, and higher than the mini player's
                // and nav accessory's thumbnails.
                if (videoVisible) {
                    AndroidMusicVideo(
                        videoId = activeSong.videoId,
                        fit = !squareVideo,
                        onRenderedChanged = {},
                        modifier = Modifier.fillMaxSize(),
                        priority = 0,
                    )
                }

                // Softer bottom fade: more of the cover stays visible while the
                // title, seekbar and transport still sit on a readable base.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(scrimFraction)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.45f to Color(0xFF08080A).copy(alpha = 0.28f),
                                1f to Color(0xFF08080A).copy(alpha = 0.76f),
                            )
                        )
                )

                // Bottom Content Column: Seekbar + (Title/Artist + Play Button)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 18.dp, vertical = overlayPaddingV),
                ) {
                    // Fancy Acoustic Waveform Seekbar (shown when song duration is available)
                    if (durationMs > 0L && onSeek != null) {
                        FancyWaveformSeekbar(
                            progress = {
                                val currentMs = position?.positionMs ?: 0L
                                (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            },
                            isPlaying = isPlaying,
                            songKey = (activeSong.title + activeSong.videoId).hashCode(),
                            onScrubFinished = onSeek,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    // Title & Artist on Left, Play/Pause Button on Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSong.title,
                                style = MaterialTheme.typography.heroTitle,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!activeSong.artist.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = activeSong.artist,
                                    style = MaterialTheme.typography.rowArtist,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        // Play/Pause button overlay at the bottom right
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(dynamicAccent.copy(alpha = 0.90f))
                                .clickable {
                                    // Consume taps during loading so the card
                                    // behind cannot be opened by accident.
                                    if (!showTransportSpinner) {
                                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                                        if (!isCurrent) playTapPending = true
                                        handlePlayPauseClick()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (showTransportSpinner) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) CosBeatsIcons.Pause else CosBeatsIcons.Play,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
        }

        if (canGoPrevious || canGoNext) {
            Spacer(Modifier.height(6.dp))
            ListenNowPageDots(
                showPrevious = canGoPrevious,
                showNext = canGoNext,
                onPrevious = { handlePrevious() },
                onNext = { handleNext() },
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (landscape) {
            LandscapeCardStage(
                artworkUrl = heroRemoteArt,
                accentColor = dynamicAccent,
                maxWidth = LANDSCAPE_HERO_STAGE_WIDTH,
                verticalPadding = 4.dp,
            ) {
                heroSection()
            }
        } else {
            heroSection()
        }

        // 2. Playing Next Section: Clean vertical 4-track list scrolling horizontally in pages
        if (pagedUpcoming.isNotEmpty()) {
            Spacer(
                Modifier.height(
                    if (canGoPrevious || canGoNext) 12.dp else 18.dp,
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Playing Next",
                    style = MaterialTheme.typography.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${upcomingItems.size} tracks",
                    style = MaterialTheme.typography.cardArtist,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            val upcomingPage: @Composable (Int, Modifier) -> Unit = { page, pageModifier ->
                val songsInPage = pagedUpcoming[page]
                Column(modifier = pageModifier) {
                    songsInPage.forEachIndexed { idx, (qIndex, song) ->
                        val globalIdx = page * 4 + idx
                        SongSuggestionRow(
                            song = song,
                            onClick = {
                                if (qIndex >= 0 && onPlayQueueIndex != null) {
                                    onPlayQueueIndex(qIndex)
                                } else if (onPlayFallbackAt != null) {
                                    onPlayFallbackAt(globalIdx + 1)
                                } else {
                                    onPlaySong(song)
                                }
                            },
                            onLongClick = onSongLongPress?.let { lp -> { lp(song) } },
                            showDivider = idx < songsInPage.lastIndex,
                            showDuration = true,
                        )
                    }
                }
            }

            if (landscape) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(pagedUpcoming.size) { page ->
                        upcomingPage(page, Modifier.width(PLAYING_NEXT_LANDSCAPE_WIDTH))
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cardWidth = maxWidth * 0.85f
                    val pagerState = rememberPagerState(pageCount = { pagedUpcoming.size })
                    // Start snapping keeps every page's left edge on the gutter, so
                    // the previous page's duration never lingers beside the next one.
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
                        upcomingPage(page, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private val PLAYING_NEXT_LANDSCAPE_WIDTH = 340.dp

/**
 * The quiet swipe affordance: one active pill with a dot on either side,
 * shown only for directions that actually exist. Tapping either half of the
 * row moves that way; swiping the card remains the primary gesture.
 */
@Composable
private fun ListenNowPageDots(
    showPrevious: Boolean,
    showNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!showPrevious && !showNext) return
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val latestOnNext by rememberUpdatedState(onNext)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(22.dp)
                .semantics {
                    contentDescription = "Swipe or tap either side to change track"
                }
                .pointerInput(showPrevious, showNext) {
                    detectTapGestures { offset ->
                        if (offset.x < size.width / 2f) {
                            if (showPrevious) latestOnPrevious()
                        } else if (showNext) {
                            latestOnNext()
                        }
                    }
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showPrevious) PageDot(active = false)
            PageDot(active = true)
            if (showNext) PageDot(active = false)
        }
    }
}

@Composable
private fun PageDot(active: Boolean) {
    val width by animateDpAsState(
        targetValue = if (active) PAGE_DOT_ACTIVE_WIDTH else PAGE_DOT_SIZE,
        animationSpec = tween(220),
        label = "pageDotWidth",
    )
    val alpha by animateFloatAsState(
        targetValue = if (active) 0.92f else 0.30f,
        animationSpec = tween(220),
        label = "pageDotAlpha",
    )
    Box(
        Modifier
            .width(width)
            .height(PAGE_DOT_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = alpha)),
    )
}

@Composable
private fun ListenNowPlaceholderCard(
    isLoading: Boolean,
    dynamicAccent: Color,
    onExploreClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(horizontal = PAGE_GUTTER)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CARD_SHAPE)
            .thumbnailBorder(CARD_SHAPE)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        dynamicAccent.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                        Color(0xFF101014),
                    ),
                ),
            )
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = CARD_SHAPE,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(dynamicAccent.copy(alpha = 0.18f))
                    .border(1.dp, dynamicAccent.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = dynamicAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    Icon(
                        imageVector = CosBeatsIcons.MusicNote,
                        contentDescription = null,
                        tint = dynamicAccent,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isLoading) "Setting up your stage…" else stringResource(R.string.home_listen_now_empty_title),
                style = MaterialTheme.typography.heroTitle,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isLoading) {
                    "Picking tracks from your favorite artists."
                } else {
                    stringResource(R.string.home_listen_now_empty_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
            )
            if (!isLoading && onExploreClick != null) {
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(dynamicAccent.copy(alpha = 0.90f))
                        .clickable { onExploreClick() }
                        .padding(horizontal = 22.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.explore),
                        style = MaterialTheme.typography.actionLabel,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
