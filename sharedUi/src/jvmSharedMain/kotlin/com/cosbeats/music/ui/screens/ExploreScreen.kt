package com.cosbeats.music.ui.screens

import com.cosbeats.music.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cosbeats.music.data.model.CARD_ART_PX
import com.cosbeats.music.data.model.HomeShelf
import com.cosbeats.music.data.model.MoodGenre
import com.cosbeats.music.data.model.MoodGenreSection
import com.cosbeats.music.data.model.ShelfItem
import com.cosbeats.music.data.model.UiState
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.ui.components.LANDSCAPE_CARD_STAGE_WIDTH
import com.cosbeats.music.ui.components.LIBRARY_GRID_SPACING
import com.cosbeats.music.ui.components.LandscapeCardStage
import com.cosbeats.music.ui.components.LocalIsLandscapeLayout
import com.cosbeats.music.ui.components.MessageState
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.components.PullToRefresh
import com.cosbeats.music.ui.components.ShimmerBox
import com.cosbeats.music.ui.components.feedSkeleton
import com.cosbeats.music.ui.components.horizontalFade
import com.cosbeats.music.ui.components.libraryGrid
import com.cosbeats.music.ui.components.thumbnailBorder
import com.cosbeats.music.ui.icons.CosBeatsIcons
import com.cosbeats.music.ui.player.MeshGradientBackground
import com.cosbeats.music.ui.player.rememberArtworkColors
import com.cosbeats.music.ui.theme.cardTitle
import com.cosbeats.music.ui.theme.pageTitle
import java.time.LocalDate
import java.time.LocalTime

/**
 * Explore leads with one contextual spotlight, then the YouTube shelves and a
 * sectioned cover grid of everything else.
 *
 * The artwork is the point: a mood's real cover lives in a large right-hand
 * panel, while its title sits on a calm colour field derived from that mood.
 * The hero is removed from Browse All so the same category is not shown twice
 * on the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: UiState<List<MoodGenreSection>>,
    shelvesState: UiState<List<HomeShelf>> = UiState.Loading,
    listState: LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onShelfItemClick: ((ShelfItem, String) -> Unit)? = null,
    onShelfItemLongPress: ((ShelfItem) -> Unit)? = null,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** The big "Explore" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
) {
    // Sections are kept intact for Browse All, but an item repeated across two
    // server sections is shown once — under the first section that offered it.
    val sections = remember(state) { state.sectionsWithUniqueItems() }
    val hero = remember(sections) { sections.pickForRightNow() }
    val browseSections = remember(sections, hero) {
        val shown = buildSet { hero?.let { add(it.key) } }
        sections.mapNotNull { section ->
            val remaining = section.items.filterNot { it.key() in shown }
            section.copy(items = remaining).takeIf { remaining.isNotEmpty() }
        }
    }

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
            val browseRows = remember(browseSections, grid.columns) {
                browseSections.map { section -> section to section.items.chunked(grid.columns) }
            }
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showTitle) {
                    item(key = "explore_title") {
                        Text(
                            text = stringResource(Res.string.explore),
                            style = MaterialTheme.typography.pageTitle,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = 8.dp,
                                bottom = 14.dp,
                            ),
                        )
                    }
                }

                when (state) {
                    UiState.Loading -> item(key = "explore_skeleton") { ExploreSkeleton(grid.columns) }
                    is UiState.Error -> item(key = "explore_error") {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    is UiState.Success -> {
                        hero?.let { pick ->
                            item(key = "explore_mood_hero") {
                                val landscape = LocalIsLandscapeLayout.current
                                LandscapeCardStage(
                                    artworkUrl = pick.item.thumbnailUrl,
                                    accentColor = pick.item.stripeColor?.let { Color(it.toInt()) },
                                    maxWidth = LANDSCAPE_CARD_STAGE_WIDTH,
                                ) {
                                    MoodHeroCard(
                                        pick = pick,
                                        onClick = { onCategoryClick(pick.item) },
                                        modifier = if (landscape) {
                                            Modifier.padding(horizontal = PAGE_GUTTER)
                                        } else {
                                            // Match the gap a shelf leaves before the
                                            // next section heading; 4dp read as the
                                            // hero and the first shelf being one block.
                                            Modifier
                                                .padding(horizontal = PAGE_GUTTER)
                                                .padding(bottom = 26.dp)
                                        },
                                    )
                                }
                                if (landscape) {
                                    Spacer(Modifier.height(26.dp))
                                }
                            }
                        }

                        if (shelvesState is UiState.Success) {
                            items(shelvesState.data, key = { "explore_shelf_${it.title}" }) { shelf ->
                                Shelf(
                                    shelf = shelf,
                                    onItemClick = { item -> onShelfItemClick?.invoke(item, shelf.title) },
                                    onItemLongPress = onShelfItemLongPress,
                                )
                            }
                        }

                        if (browseRows.isNotEmpty()) {
                            item(key = "browse_all_header") {
                                SectionHeader(
                                    title = stringResource(Res.string.explore_browse_all),
                                )
                            }
                            browseRows.forEachIndexed { sectionIndex, (section, rows) ->
                                item(key = "browse_section_${sectionIndex}_${section.title}") {
                                    SectionHeader(title = section.title)
                                }
                                items(
                                    rows,
                                    key = { row ->
                                        "browse_row_${sectionIndex}_${row.first().browseId}|${row.first().params}"
                                    },
                                ) { row ->
                                    BrowseGridRow(
                                        row = row,
                                        columns = grid.columns,
                                        onCategoryClick = onCategoryClick,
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
 * One mood/genre alongside the server section it came from. The section title
 * is the hero's secondary line and keeps a genre from pretending to be a mood.
 */
private data class ExplorePick(
    val sectionTitle: String,
    val item: MoodGenre,
) {
    val key: Pair<String, String?> get() = item.browseId to item.params
}

private fun MoodGenre.key(): Pair<String, String?> = browseId to params

private fun UiState<List<MoodGenreSection>>.sectionsWithUniqueItems(): List<MoodGenreSection> {
    val success = this as? UiState.Success ?: return emptyList()
    val seen = HashSet<Pair<String, String?>>()
    return success.data.mapNotNull { section ->
        val items = section.items.filter { seen.add(it.key()) }
        section.copy(items = items).takeIf { items.isNotEmpty() }
    }
}

/**
 * The one card above Browse All: a mood from the first section (normally
 * "Moods & moments"), rotating across the day and the calendar so a listener
 * gets a different starting point without the screen rearranging itself every
 * minute.
 */
private fun List<MoodGenreSection>.pickForRightNow(): ExplorePick? {
    val moodSection = firstOrNull {
        it.title.contains("mood", ignoreCase = true) ||
            it.title.contains("moment", ignoreCase = true)
    }
    val pool = (moodSection ?: firstOrNull())?.let { section ->
        section.items.map { ExplorePick(section.title, it) }
    }.orEmpty()
    if (pool.isEmpty()) return null

    // A small candidate pool keeps the hero's artwork in the first batch of
    // category covers the Explore loader fetches — see loadMoodGenreArtwork.
    val candidates = pool.take(6)
    val period = when (LocalTime.now().hour) {
        in 5..11 -> 0
        in 12..16 -> 1
        in 17..21 -> 2
        else -> 3
    }
    val day = LocalDate.now().toEpochDay()
    val index = Math.floorMod(day + period * 7L, candidates.size.toLong()).toInt()
    return candidates[index]
}

/**
 * The large hero: an extracted-colour mesh on the left, the category's actual
 * artwork on the right. The card keeps the rotation and size the old banner
 * had; only the representation changed.
 */
@Composable
private fun MoodHeroCard(
    pick: ExplorePick,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = pick.item
    val tone = remember(item.stripeColor, item.title) { moodTone(item) }
    val palette = rememberArtworkColors(item.thumbnailUrl)
    val shape = RoundedCornerShape(26.dp)
    val initial = item.title.trim().take(1).uppercase()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = .12f), shape)
            .clickable(onClick = onClick),
    ) {
        if (item.thumbnailUrl != null) {
            MeshGradientBackground(
                palette = palette,
                trackKey = item.thumbnailUrl,
                continuous = false,
                blurRadius = 28.dp,
                animated = false,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(listOf(tone.stripe, tone.placeholder))),
            )
        }

        // Left-side scrim: the mesh is colour, not a place to read white text.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    horizontalFade(
                        start = Color.Black.copy(alpha = .66f),
                        middle = Color.Black.copy(alpha = .34f),
                        middleStop = .46f,
                        endStop = 1f,
                    ),
                ),
        )

        // The actual sleeve, not a duotone. Its left edge dissolves into the
        // colour field so the title and the artwork never fight.
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(.56f)
                .align(Alignment.CenterEnd),
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(tone.placeholder),
                contentAlignment = Alignment.Center,
            ) {
                if (initial.isNotEmpty()) {
                    Text(
                        text = initial,
                        fontSize = 150.sp,
                        lineHeight = 150.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = .16f),
                    )
                }
            }
            item.thumbnailUrl?.let { artwork ->
                AsyncImage(
                    model = artwork.artworkAt(CARD_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        horizontalFade(
                            start = Color.Black.copy(alpha = .78f),
                            middle = Color.Black.copy(alpha = .44f),
                            middleStop = .12f,
                            endStop = .38f,
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(.50f)
                .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 18.dp),
        ) {
            Text(
                text = stringResource(Res.string.explore_for_right_now).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White.copy(alpha = .76f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            if (pick.sectionTitle.isNotBlank()) {
                Text(
                    text = pick.sectionTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = .72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.explore),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.size(4.dp))
                Icon(
                    imageVector = CosBeatsIcons.ChevronRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun BrowseGridRow(
    row: List<MoodGenre>,
    columns: Int,
    onCategoryClick: (MoodGenre) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER)
            .padding(bottom = 16.dp),
    ) {
        row.forEach { item ->
            MoodArtworkCard(
                item = item,
                onClick = { onCategoryClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * The folder grid's anatomy, reused for moods: square cover, title underneath.
 * A designed colour field takes its place when the cover hasn't arrived (or
 * doesn't exist), so a missing thumbnail never leaves a blank hole.
 */
@Composable
private fun MoodArtworkCard(
    item: MoodGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = remember(item.stripeColor, item.title) { moodTone(item) }
    val initial = item.title.trim().take(1).uppercase()
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(tone.placeholder),
            contentAlignment = Alignment.Center,
        ) {
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    fontSize = 64.sp,
                    lineHeight = 64.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = .22f),
                )
            }
            item.thumbnailUrl?.let { artwork ->
                AsyncImage(
                    model = artwork.artworkAt(CARD_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.cardTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExploreSkeleton(columns: Int) {
    Column {
        ShimmerBox(
            modifier = Modifier
                .padding(horizontal = PAGE_GUTTER)
                .fillMaxWidth()
                .height(240.dp),
            shape = RoundedCornerShape(26.dp),
        )
        Spacer(Modifier.height(24.dp))
        ShimmerBox(
            modifier = Modifier
                .padding(horizontal = PAGE_GUTTER)
                .fillMaxWidth(.30f)
                .height(18.dp),
            shape = RoundedCornerShape(8.dp),
        )
        Spacer(Modifier.height(12.dp))
        repeat(3) { row ->
            if (row > 0) Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
                modifier = Modifier.padding(horizontal = PAGE_GUTTER),
            ) {
                repeat(columns) {
                    ShimmerBox(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
        }
    }
}

/**
 * A solid stripe down the left and the category's cover filling the rest,
 * redrawn as a duotone of the stripe's colour so every card reads as one
 * tinted sleeve rather than a photo pasted onto a swatch.
 *
 * Used by TvKit and TV explore screen.
 */
@Composable
fun MoodGenreSleeve(
    item: MoodGenre,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val tone = remember(item.stripeColor, item.title) { moodTone(item) }
    Box(modifier = modifier.background(tone.stripe)) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(1f - MOOD_STRIPE_FRACTION)
                .background(tone.placeholder),
        ) {
            item.thumbnailUrl?.let { artwork ->
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = tone.duotone,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .24f), .62f to Color.Transparent)),
        )
        Text(
            text = item.title,
            style = titleStyle.copy(
                shadow = Shadow(Color.Black.copy(alpha = .35f), offset = Offset(0f, 1f), blurRadius = 6f),
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

private class MoodTone(val stripe: Color, val placeholder: Color, val duotone: ColorFilter)

private fun moodTone(item: MoodGenre): MoodTone {
    val base = item.stripeColor?.let { Color(it.toInt()) } ?: fallbackMoodColor(item.title)
    val stripe = lerp(base, Color.Black, .08f)
    val shadow = lerp(base, Color.Black, .68f)
    val highlight = lerp(base, Color.White, .32f)
    return MoodTone(
        stripe = stripe,
        placeholder = lerp(shadow, highlight, .45f),
        duotone = duotone(shadow, highlight),
    )
}

private fun duotone(shadow: Color, highlight: Color): ColorFilter {
    fun channel(from: Float, to: Float): FloatArray {
        val span = to - from
        return floatArrayOf(span * .299f, span * .587f, span * .114f, 0f, from * 255f)
    }
    return ColorFilter.colorMatrix(
        ColorMatrix(
            channel(shadow.red, highlight.red) +
                channel(shadow.green, highlight.green) +
                channel(shadow.blue, highlight.blue) +
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
        ),
    )
}

private fun fallbackMoodColor(title: String): Color = when ((title.hashCode() and Int.MAX_VALUE) % 8) {
    0 -> Color(0xFFE64A19)
    1 -> Color(0xFFEC0B65)
    2 -> Color(0xFF8664AC)
    3 -> Color(0xFF6B4EFF)
    4 -> Color(0xFFBE6100)
    5 -> Color(0xFF233C78)
    6 -> Color(0xFF4D97E5)
    else -> Color(0xFFAA267E)
}

private val MOOD_STRIPE_FRACTION = .28f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodGenrePlaylistsScreen(
    title: String,
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text(
                text = title,
                style = MaterialTheme.typography.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
            )
        }
        when (state) {
            UiState.Loading -> feedSkeleton()
            is UiState.Error -> item {
                MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
            }
            is UiState.Success -> items(state.data, key = { it.title }) { shelf ->
                Shelf(shelf = shelf, onItemClick = onItemClick)
            }
        }
    }
}
