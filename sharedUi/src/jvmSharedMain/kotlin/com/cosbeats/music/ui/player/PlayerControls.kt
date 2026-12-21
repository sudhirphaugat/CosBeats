package com.cosbeats.music.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import com.cosbeats.music.data.model.ArtistCredit
import com.cosbeats.music.data.model.CreditSegment
import com.cosbeats.music.data.model.creditSegments
import com.cosbeats.music.sharedui.resources.*

import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosbeats.music.ui.components.FancyWaveformSeekbar
import com.cosbeats.music.ui.components.LINE_FADE
import com.cosbeats.music.ui.graphics.fadingEdges
import com.cosbeats.music.ui.haptics.Haptic
import com.cosbeats.music.ui.haptics.rememberHaptics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosbeats.music.data.model.Song
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.cosbeats.music.ui.icons.CosBeatsIcons

/**
 * How long the shuffle glyph ignores further taps after one lands.
 *
 * Toggling shuffle replaces the upcoming stretch of the live queue. A second
 * tap while that command is crossing the session boundary could otherwise ask
 * to undo work that has not landed yet. One tap is all a toggle can usefully
 * mean in that window, so the rest are dropped rather than queued behind it.
 */
private const val SHUFFLE_TAP_WINDOW_MS = 400L

/**
 * "Playing from …" or the radio station — what the player is playing *out of*,
 * in the words the caption uses.
 */
@Composable
internal fun playbackOriginText(song: Song): String =
    song.radioName?.let {
        stringResource(Res.string.playing_radio, it)
    } ?: stringResource(
        Res.string.playing_from,
        song.playbackSource ?: song.albumName ?: stringResource(Res.string.queue),
    )

/**
 * The small caption naming what the player is playing out of — see
 * [playbackOriginText]. Tappable, back to that place.
 */
@Composable
internal fun PlaybackOriginCaption(
    text: String,
    onClick: () -> Unit,
    textAlign: TextAlign,
    /** Inside the touch target, so it widens what a finger can hit. */
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalPlayerChrome.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 4f,
            ),
        ),
        color = Color.White.copy(alpha = if (chrome) CHROME_FULL_ALPHA else 1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier
            .additiveChrome(chrome)
            .clickable(onClick = onClick)
            .padding(contentPadding),
    )
}

/** How far [PlayerScrubber] draws its times above the slot they are laid out in. */
internal val SCRUBBER_LABEL_LIFT = 2.dp

/**
 * The seek bar, with elapsed and remaining either side under it.
 */
@Composable
internal fun PlayerScrubber(
    /**
     * Where the handle is, read in here so the playhead's tick recomposes the
     * bar and its two times rather than the player the bar sits in.
     */
    shown: () -> Float,
    durationMs: Long,
    /** A version switch's wait, drawn along the bar — see [FancyWaveformSeekbar.loading]. */
    loading: Boolean,
    isPlaying: Boolean,
    /** Seeds the waveform's shape so it matches the one on the Listen card. */
    songKey: Int,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val shownValue = shown()
    Column(Modifier.fillMaxWidth()) {
        FancyWaveformSeekbar(
            progress = shown,
            isPlaying = isPlaying,
            songKey = songKey,
            onScrubFinished = { onScrubFinished() },
            onScrub = onScrub,
            loading = loading,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The waveform's touch target is a couple of dp taller than
                // its bars, so pull the labels back up into that space.
                .offset(y = -SCRUBBER_LABEL_LIFT),
        ) {
            // Drawn like the artist line: the same white, added the same way.
            val timeColor = chromeWhite(0.55f)
            Row(
                modifier = Modifier.fillMaxWidth().additiveChrome(LocalPlayerChrome.current),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTime((shownValue * durationMs).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = timeColor,
                )
                Text(
                    text = "-" + formatTime(durationMs - (shownValue * durationMs).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = timeColor,
                )
            }
        }
    }
}

/**
 * Previous, play/pause, next, with shuffle and repeat on the outer ends.
 *
 * [compact] is the landscape player on a phone, where the portrait player's
 * 100dp play target is a third of the window's height on its own. A very
 * narrow window tightens the row again: five targets at the portrait sizes
 * would not fit a 320dp phone.
 */
@Composable
internal fun TransportRow(
    isPlaying: Boolean,
    /** While the stream resolves and buffers, the play glyph would be a lie. */
    isLoading: Boolean,
    /**
     * Lit whenever back has something to do — a track to step to, or enough
     * elapsed to restart this one.
     */
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    compact: Boolean = false,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth < 300.dp
        val playSize = when {
            compact -> 58.dp
            narrow -> 64.dp
            else -> 74.dp
        }
        val playTouch = when {
            compact -> 76.dp
            narrow -> 82.dp
            else -> 92.dp
        }
        val skipSize = when {
            compact -> 44.dp
            narrow -> 40.dp
            else -> PLAYER_SKIP_ICON_SIZE
        }
        val skipTouch = if (narrow) 48.dp else PLAYER_SKIP_TOUCH_SIZE
        val modeTouch = if (narrow) 30.dp else 40.dp
        val modeSize = if (narrow) 21.dp else 24.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            // SpaceAround, not SpaceEvenly: the outer margins take half a gap, so
            // the five buttons spread a little further apart from each other.
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeGlyph(
                icon = CosBeatsIcons.Shuffle,
                contentDescription = stringResource(
                    if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off,
                ),
                active = shuffleEnabled,
                onClick = onToggleShuffle,
                haptic = if (shuffleEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                tapWindowMs = SHUFFLE_TAP_WINDOW_MS,
                touchSize = modeTouch,
                iconSize = modeSize,
            )
            TransportGlyph(
                icon = Res.drawable.ic_player_previous,
                contentDescription = stringResource(Res.string.widget_previous),
                size = skipSize,
                touchSize = skipTouch,
                heightScale = PLAYER_SKIP_HEIGHT_SCALE,
                onClick = onPrevious,
                enabled = previousEnabled,
                haptic = Haptic.SkipPrevious,
            )
            if (isLoading) {
                // Same footprint as the play/pause target — a smaller box here
                // would shunt everything below it on every load.
                Box(Modifier.size(playTouch), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(playSize / 2),
                    )
                }
            } else {
                TransportGlyph(
                    icon = if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                    contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                    size = playSize,
                    touchSize = playTouch,
                    onClick = onPlayPause,
                    haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                )
            }
            TransportGlyph(
                icon = Res.drawable.ic_player_next,
                contentDescription = stringResource(Res.string.widget_next),
                size = skipSize,
                touchSize = skipTouch,
                heightScale = PLAYER_SKIP_HEIGHT_SCALE,
                onClick = onNext,
                enabled = nextEnabled,
                haptic = Haptic.SkipNext,
            )
            ModeGlyph(
                icon = if (repeatMode == RepeatModes.ONE) CosBeatsIcons.RepeatOnce else CosBeatsIcons.Repeat,
                contentDescription = when (repeatMode) {
                    RepeatModes.ONE -> stringResource(Res.string.repeat_one)
                    RepeatModes.ALL -> stringResource(Res.string.repeat_all)
                    else -> stringResource(Res.string.repeat_off)
                },
                active = repeatMode != RepeatModes.OFF,
                onClick = onCycleRepeat,
                // Three states, so the buzz tracks the edges of the cycle:
                // leaving off rises, returning to off falls, and the step
                // between the two repeat modes is just a selection.
                haptic = when (repeatMode) {
                    RepeatModes.OFF -> Haptic.ToggleOn
                    RepeatModes.ONE -> Haptic.ToggleOff
                    else -> Haptic.Select
                },
                touchSize = modeTouch,
                iconSize = modeSize,
            )
        }
    }
}

/**
 * Shuffle or repeat beside the transport: a glyph that lights rather than a
 * segment in a capsule. The mode is always on screen now, so it does not need
 * a selected background to say it is there; only its brightness carries off
 * and on.
 */
@Composable
private fun ModeGlyph(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    haptic: Haptic,
    touchSize: Dp,
    iconSize: Dp,
    /** See [BottomGlyph], where the same window means the same thing. */
    tapWindowMs: Long = 0L,
) {
    val haptics = rememberHaptics()
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.55f,
        label = "modeGlyphAlpha",
    )
    Box(
        modifier = Modifier
            .size(touchSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(iconSize),
        )
    }
}

/** The volume capsule's overall size: the old three-up playback pill's footprint. */
internal val VOLUME_CAPSULE_WIDTH = 194.dp
internal val VOLUME_CAPSULE_HEIGHT = 44.dp

/** The capsule's fill, raised from the selected-segment 14% so a level reads at 44dp. */
private const val VOLUME_FILL_ALPHA = 0.30f
private const val VOLUME_TRACK_ALPHA = 0.12f

/**
 * The volume bar, in the shape the playback modes used to share: one short,
 * thick capsule with the speaker glyphs inside its corners and a fill that
 * grows from the left. Dragging anywhere on it works exactly as the old
 * full-width bar did — this is the same system-volume control, reshaped.
 */
@Composable
internal fun VolumeCapsule(
    /**
     * Read inside the row, so the level's tween recomposes the row alone rather
     * than the whole player around it.
     */
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val chrome = LocalPlayerChrome.current
    Box(
        modifier = Modifier
            .width(VOLUME_CAPSULE_WIDTH)
            .height(VOLUME_CAPSULE_HEIGHT)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = VOLUME_TRACK_ALPHA))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onValueChange((down.position.x / size.width).coerceIn(0f, 1f))

                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed) {
                            pointer.consume()
                            break
                        }
                        if (pointer.positionChanged()) {
                            onValueChange((pointer.position.x / size.width).coerceIn(0f, 1f))
                            pointer.consume()
                        }
                    }

                    onValueChangeFinished()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val fraction = value().coerceIn(0f, 1f)
            val radius = CornerRadius(size.height / 2f)
            val filled = size.width * fraction
            if (filled > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = VOLUME_FILL_ALPHA),
                    size = Size(filled, size.height),
                    cornerRadius = radius,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                CosBeatsIcons.VolumeDown,
                contentDescription = null,
                tint = if (chrome) VibrantChromeInk else chromeWhite(0.55f),
                modifier = Modifier.size(18.dp).vibrantChrome(chrome),
            )
            Icon(
                CosBeatsIcons.VolumeUp,
                contentDescription = null,
                tint = if (chrome) VibrantChromeInk else chromeWhite(0.55f),
                modifier = Modifier.size(18.dp).vibrantChrome(chrome),
            )
        }
    }
}

/**
 * The lyrics and queue glyphs, in their own slim row above the seekbar.
 *
 * Kept out of the slider's own band: the scrubber's invisible touch target
 * runs its whole width, and glyphs laid over the bar would lose their taps to
 * it.
 */
@Composable
internal fun PlayerScrubberActions(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomGlyph(
            icon = CosBeatsIcons.LyricsQuote,
            contentDescription = stringResource(if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics),
            onClick = onToggleLyrics,
            highlighted = lyricsOpen,
            vibrant = true,
        )
        BottomGlyph(
            icon = CosBeatsIcons.Queue,
            contentDescription = stringResource(Res.string.up_next),
            onClick = onToggleQueue,
            highlighted = queueOpen,
            haptic = if (queueOpen) Haptic.Tap else Haptic.Expand,
            vibrant = true,
        )
    }
}

/**
 * Where the sound leaves by, in the player's top corner: the output glyph,
 * and the device's name only when it is not the phone itself.
 *
 * The name is the part that would stop being subtle if it always said "This
 * phone"; the glyph alone answers where the music is going for the common case.
 */
@Composable
internal fun PlayerOutputChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxNameWidth: Dp = 88.dp,
) {
    val haptics = rememberHaptics()
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val outputs = rememberAudioOutputs()
    val active = outputs.firstOrNull { it.isActive }
    val showName = cast.connectedName != null ||
        (active != null && active.kind != AudioOutputKind.PHONE)
    val outputName = rememberAudioOutputName()
    val name = cast.connectedName ?: outputName.takeIf { showName }
    val glyph = rememberOutputGlyph()
    // Headphones, buds, a TV — each keeps the optical size it was drawn for.
    val iconSize = 16.dp * (glyph.size.value / PILL_OUTPUT_SIZE.value)
    val chrome = LocalPlayerChrome.current
    Row(
        modifier = modifier
            .height(30.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(Haptic.Select)
                onClick()
            }
            .padding(horizontal = 9.dp)
            .additiveChrome(chrome),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = glyph.icon,
            contentDescription = stringResource(Res.string.audio_output),
            tint = chromeWhite(0.75f),
            modifier = Modifier.size(iconSize),
        )
        if (name != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = chromeWhite(0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = maxNameWidth),
            )
        }
    }
}

/**
 * A small dark tooltip with the full title and artist, shown by a long press on
 * the player's credits. Normal taps still reach the album and artist links
 * underneath; only the long press is claimed here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerCreditsTooltip(
    title: String,
    artist: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tooltipState = rememberTooltipState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = Color(0xFF1C1C1E).copy(alpha = 0.96f),
                contentColor = Color.White,
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                    if (artist.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        },
        state = tooltipState,
        modifier = modifier,
    ) {
        content()
    }
}

/** How much more of the ink [CircleGlyph]'s disc takes than its plain white — 0.45 at rest, 0.85 lit. */
private const val CIRCLE_DISC_DODGE_GAIN = 2.5f

/**
 * Translucent circular button used for the track menu and the like control.
 *
 * [active] brightens the disc rather than only the glyph: this sits on album
 * artwork of any colour, and a white icon on a white-ish sleeve has no tint
 * change left to make. The filled star carries the state as a shape too —
 * see [CosBeatsIcons.StarFill].
 */
@Composable
internal fun CircleGlyph(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val discAlpha by animateFloatAsState(
        targetValue = if (active) 0.34f else 0.18f,
        label = "glyphDisc",
    )
    val chrome = LocalPlayerChrome.current
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        // The disc carries the blend, dodged as the player's glyphs are, and
        // the glyph sits on it in plain white. The ink is mixed in at a few times
        // the plain disc's strength: a dodge laid on this thinly is next to nothing.
        Box(
            Modifier
                .matchParentSize()
                .vibrantChrome(chrome)
                .background(
                    if (chrome) {
                        VibrantChromeInk.copy(alpha = (discAlpha * CIRCLE_DISC_DODGE_GAIN).coerceAtMost(1f))
                    } else {
                        Color.White.copy(alpha = discAlpha)
                    },
                ),
        )
        Crossfade(
            targetState = icon,
            animationSpec = tween(durationMillis = 180),
            label = "playerMenuGlyph",
        ) { glyph ->
            Icon(
                imageVector = glyph,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/**
 * Transport / bottom glyphs. The circular clip belongs on the touch target,
 * never on the [Icon] — clipping the icon itself shaves the corners off wide
 * glyphs like fast-forward and the queue list.
 */
@Composable
private fun TransportGlyph(
    icon: DrawableResource,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    touchSize: androidx.compose.ui.unit.Dp = size,
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
    /** Vertical squash of the glyph alone; its width and touch box are untouched. */
    heightScale: Float = 1f,
) {
    val haptics = rememberHaptics()
    // Faded rather than hidden: the row keeps its shape at the ends of a queue.
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.3f,
        label = "transportAlpha",
    )
    Box(
        modifier = Modifier
            .size(touchSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
            ) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier
                .size(size)
                .then(if (heightScale != 1f) Modifier.graphicsLayer { scaleY = heightScale } else Modifier),
        )
    }
}

/** The skip glyphs' width, and their touch box, beside the larger play button. */
private val PLAYER_SKIP_ICON_SIZE = 44.dp
private val PLAYER_SKIP_TOUCH_SIZE = 53.dp

/** Solar skip-next / skip-previous are 1:1 square so no vertical squash is needed. */
private const val PLAYER_SKIP_HEIGHT_SCALE = 1.0f

private val BOTTOM_ACTION_SIZE = 44.dp

/** What the lyrics and queue glyphs are drawn at inside [BOTTOM_ACTION_SIZE]. */
private val BOTTOM_ICON_SIZE = 26.dp

/**
 * The lit lyrics/queue tile, measured off Apple Music's: the glyph fills about
 * three quarters of it, its corners about a fifth, and it is the tint at a
 * little over half strength so the artwork still colours it.
 */
private val BOTTOM_ACTIVE_TILE_SIZE = 35.dp
private val BOTTOM_ACTIVE_TILE_CORNER = 7.dp
private const val BOTTOM_ACTIVE_TILE_ALPHA = 0.62f

/**
 * Optical sizes, not equal ones.
 *
 * Every output glyph is fitted to the box Headphones fills at this size — 75%
 * of it tall, at most 85% wide — either in its own drawable or by
 * [PILL_OUTPUT_WIDE_SIZE] for the Material ones.
 */
private val PILL_OUTPUT_SIZE = 23.dp

/** Cast and Tv run 92% of their box wide; at 23dp they read bigger than the rest. */
private val PILL_OUTPUT_WIDE_SIZE = 21.dp

/** Solar airbuds-linear sits near square (24x24), matching Headphones optical height. */
private val PILL_OUTPUT_BUDS_SIZE = 23.dp

/**
 * What the output segment shows: the thing the music is coming out of, the way
 * Apple Music's AirPlay button does — the phone, buds, a speaker — rather than
 * headphones whatever is actually playing it.
 *
 * Off-device first: while casting, the phone's own route is
 * not where anybody is listening.
 */
@Composable
private fun rememberOutputGlyph(): OutputGlyph {
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val active = rememberAudioOutputs().firstOrNull { it.isActive }
    return when {
        cast.connectedName != null -> OutputGlyph(CosBeatsIcons.CastConnected, PILL_OUTPUT_WIDE_SIZE)
        else -> when (active?.kind) {
            // No active row is the phone too — the output chip says nothing
            // in the same case. Cast rather than a phone: on the phone itself
            // the button's job is to send it elsewhere.
            null, AudioOutputKind.PHONE -> OutputGlyph(CosBeatsIcons.Cast, PILL_OUTPUT_WIDE_SIZE)
            AudioOutputKind.BLUETOOTH -> when (active.form) {
                BluetoothForm.BUDS -> OutputGlyph(vectorResource(Res.drawable.ic_output_buds), PILL_OUTPUT_BUDS_SIZE)
                BluetoothForm.SPEAKER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
                BluetoothForm.CAR -> OutputGlyph(CosBeatsIcons.Car)
                // Headphones doubles as the neutral "some audio device" glyph:
                // a device that won't say what it is gets that, not a guess.
                BluetoothForm.HEADPHONES, BluetoothForm.UNKNOWN -> OutputGlyph(CosBeatsIcons.Headphones)
            }
            AudioOutputKind.WIRED, AudioOutputKind.USB -> OutputGlyph(CosBeatsIcons.Headphones)
            AudioOutputKind.HDMI -> OutputGlyph(CosBeatsIcons.Tv, PILL_OUTPUT_WIDE_SIZE)
            AudioOutputKind.OTHER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
        }
    }
}

/** An output glyph and the size that makes it match the others — see [PILL_OUTPUT_SIZE]. */
private data class OutputGlyph(val icon: ImageVector, val size: Dp = PILL_OUTPUT_SIZE)

@Composable
private fun BottomGlyph(
    icon: ImageVector?,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    label: String? = null,
    iconSize: Dp = BOTTOM_ICON_SIZE,
    /**
     * Shortest gap between taps that both reach [onClick]. A tap inside the
     * window of the last one is dropped whole — haptic included, so a swallowed
     * tap doesn't buzz as though something happened. The default lets every tap
     * through: only the glyphs whose work is too heavy to repeat at finger speed
     * ask for a window.
     */
    tapWindowMs: Long = 0L,
    /** Dodged rather than added, for the player's glyphs — see [vibrantChrome]. */
    vibrant: Boolean = false,
) {
    val haptics = rememberHaptics()
    // Read only from the click handler, never during composition, so writing it
    // costs no recomposition. Starts a full window in the past so the first tap
    // is never the one that gets swallowed.
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val tileColor = chromeWhite(BOTTOM_ACTIVE_TILE_ALPHA)
    val tileChrome = LocalPlayerChrome.current
    Box(
        modifier = Modifier
            .size(BOTTOM_ACTION_SIZE)
            // Lit, Apple's way: a rounded tile with the glyph cut out of it, the
            // artwork showing through. The glyph is drawn first and the tile over
            // it with SrcOut, which keeps the tile only where the glyph is not.
            // Offscreen only while lit, so an unlit glyph costs no extra layer.
            // The blend's own layer serves as that offscreen when it is on.
            .then(
                if (highlighted) {
                    (
                        if (tileChrome) {
                            Modifier.additiveChrome(true)
                        } else {
                            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        }
                    )
                        .drawWithContent {
                            drawContent()
                            val side = BOTTOM_ACTIVE_TILE_SIZE.toPx()
                            val corner = BOTTOM_ACTIVE_TILE_CORNER.toPx()
                            drawRoundRect(
                                color = tileColor,
                                topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                                size = Size(side, side),
                                cornerRadius = CornerRadius(corner, corner),
                                blendMode = BlendMode.SrcOut,
                            )
                        }
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        // Not while lit: the tile's cut-out needs the glyph drawn plainly in the
        // layer above, which is blended as a whole.
        val chrome = LocalPlayerChrome.current && !highlighted
        val tint = if (vibrant && chrome) {
            VibrantChromeInk
        } else {
            if (highlighted) Color.White else chromeWhite(0.75f)
        }
        val glyphChrome = if (vibrant) Modifier.vibrantChrome(chrome) else Modifier.additiveChrome(chrome)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize).then(glyphChrome),
            )
        } else if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = glyphChrome,
            )
        }
    }
}

/** A credit that links somewhere, when [browseId] is known. */
internal fun Modifier.opensPage(browseId: String?, onOpen: (String) -> Unit): Modifier =
    if (browseId == null) {
        this
    } else {
        clip(LinkPressShape).clickable { onOpen(browseId) }
    }

/**
 * The press shape of anything in the player that links somewhere.
 *
 * Shared with [opensPage] so a credited name inside the artist line and a whole
 * title row above it answer a finger the same way, rather than one drawing a
 * rounded ripple and the other a square one.
 */
private val LinkPressShape = RoundedCornerShape(6.dp)

/** How fast the title/artist marquee crawls — unhurried, not a ticker. */
private const val MARQUEE_DP_PER_SEC = 26f

/** Clear air between the tail of the line and the copy chasing it round. */
private val MARQUEE_GAP = 48.dp

/** How long a line sits back at its start before the next pass — the "5 seconds" rest. */
private const val MARQUEE_REST_MS = 5_000L

/**
 * A single line of text that scrolls in place, only when it is too long for
 * [modifier]'s width to show in full.
 *
 * Idle text never animates — the scroll only kicks in once measurement proves
 * an ellipsis would otherwise be needed. When it does, the line is drawn twice
 * with [MARQUEE_GAP] between the copies and the pair is crawled leftwards by
 * exactly one copy-plus-gap: the trailing copy chases the leading one in from
 * the right and lands precisely where it started, so the offset reset at the
 * end of the pass falls under a copy already in position and cannot be seen.
 * The line therefore only ever travels one way — right to left, round and back
 * to its resting place — rather than bouncing back the way it came.
 *
 * A pass is: wait [startDelayMillis] (used to stagger the artist line behind
 * the title), crawl one full loop, then rest [MARQUEE_REST_MS] at the start
 * before going again. [onOverflowChange] reports whether this line is scrolling
 * at all, so a sibling line can decide whether it needs to stagger behind it.
 *
 * A line too long for its width fades out at its end rather than stopping at
 * a hard edge, as Apple's does, and once it is crawling at its start too — see
 * [marqueeFade]. [leading] and [trailing] sit either side of the line,
 * outside the crawl — the explicit badge goes before the title.
 *
 * With [enabled] false the line holds still at its start — no copies, no
 * animation, nothing left running off screen — and only fades at its end.
 */
@Composable
internal fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onOverflowChange: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            LaunchedEffect(crawls) { onOverflowChange(crawls) }

            // One whole copy plus the gap behind it: that is the distance at
            // which the second copy is sitting exactly where the first was.
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible: the trailing copy has arrived at the leading
                    // one's starting mark, so the line is already back where
                    // this puts it.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                // Measured unbounded so the copies actually lay out at their
                // full width, wider than the clipped box around them — bounded,
                // the text is truncated during its own measurement and sliding
                // it sideways just moves an already-cut string.
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarqueeLine(text = text, style = style, color = color)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    MarqueeLine(text = text, style = style, color = color)
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/**
 * A marquee line's fades, where it [overflows] its box: out at its end always,
 * and at its start while it is away from its resting place — in over the first
 * fade's width of a pass of [travelPx] and back out over the last, by when the
 * copy chasing it has arrived where it started. [offset] is read as it draws.
 */
private fun Modifier.marqueeFade(overflows: Boolean, travelPx: Int, offset: () -> Float): Modifier =
    if (!overflows) {
        this
    } else {
        composed {
            val fadePx = with(LocalDensity.current) { LINE_FADE.toPx() }
            fadingEdges(
                LINE_FADE,
                start = {
                    val moved = -offset()
                    minOf(moved, travelPx - moved) / fadePx
                },
                end = { 1f },
            )
        }
    }

/** One copy of a marquee's line, laid out at its full width rather than clipped. */
@Composable
private fun MarqueeLine(text: String, style: TextStyle, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

/**
 * The artist line: [MarqueeText] again, with every credited name in it tappable.
 *
 * ## Why not a scrolling row of links
 *
 * It was tried, and it is the obvious thing to reach for. It cannot be made to
 * work: a scroll state has to mutate to move the text, and every mutation
 * cancels whatever the finger was doing. With the crawl advancing the row every
 * frame, a tap that landed was a tap on whatever name the crawl had moved a name
 * into the finger's place — tapping "Blacha 2115" opened "Bedoes 2115". The
 * crawl also ran a scroll mutation per frame, which is what stopped a drag from
 * ever holding the row still.
 *
 * [MarqueeText] has neither problem, because it never scrolls anything. It
 * measures the string, draws it twice, and slides the pair with an
 * `Animatable` — no scroll state, no pointer interaction, and a tap lands on the
 * name that is under it. So this is that component, unchanged in every respect
 * that can be seen: same measurement, same clip, same two copies with the same
 * gap, same travel, same pace, same rest, same stagger, same ellipsis-free
 * clipping.
 *
 * The only difference is inside the copies, where the single line of text is now
 * the stretches [creditSegments] cut it into. The stretches are laid out back to
 * back with no gap of their own, so the line measures and draws the same; only
 * the stretches that are credited carry a tap target, and a credit with no
 * channel behind it carries none.
 */
@Composable
internal fun ArtistCreditsMarquee(
    /** The credit line as the source spelled it — this is what gets drawn. */
    text: String,
    credits: List<ArtistCredit>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val segments = remember(text, credits) { creditSegments(text, credits) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth
            // Measured as one string, exactly as the single-line version measured
            // it, so the line starts crawling at the same moment and travels the
            // same distance.
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible, for the reason the single-line version's is: the
                    // trailing copy has arrived where the leading one started.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                }
            }
        }
    }
}

/**
 * One copy of the credit line: its stretches laid end to end, each credited one
 * tappable.
 *
 * No padding and no gap around a name, because any air of the project's own
 * would be air the single-line version never had — a name's tap target is its
 * glyphs, which is what the title above it does too.
 */
@Composable
private fun CreditLine(
    segments: List<CreditSegment>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
) {
    segments.forEach { segment ->
        val credit = segment.credit
        Text(
            text = segment.text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = if (credit == null) {
                Modifier
            } else {
                Modifier
                    // The same shape a whole linked row presses with, so a name
                    // answers a finger the way the title above it does.
                    .clip(LinkPressShape)
                    // Tappable even with no channel behind it. YouTube links the
                    // credited artists inconsistently — the same album leaves
                    // one name linked and another not — so a name without an id
                    // is a name the reader still expects to be able to open, and
                    // the host resolves it by asking for that exact name and
                    // opening only what answers to it exactly.
                    .clickable { onOpenArtist(credit.browseId, credit.name) }
            },
        )
    }
}

/**
 * Measure a child wider than its slot by [gutter] on each side and place it back
 * over that margin, still reporting the original width to the parent.
 *
 * The lists are the only things in the player you can scroll, and the side
 * padding left a strip of bare sheet down each edge. A finger that drifted into
 * one scrolled nothing and closed the player instead. Matching content padding
 * puts every row back exactly where it was drawn, so this is invisible.
 */
internal fun Modifier.bleedHorizontally(gutter: Dp): Modifier = layout { measurable, constraints ->
    val extra = gutter.roundToPx() * 2
    val widened = if (constraints.hasBoundedWidth) {
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = constraints.maxWidth + extra,
        )
    } else {
        constraints
    }
    val placeable = measurable.measure(widened)
    val width = (placeable.width - extra).coerceAtLeast(0)
    layout(width, placeable.height) {
        placeable.place(-(placeable.width - width) / 2, 0)
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%d:%02d".format(Locale.ROOT, minutes, seconds)
}
