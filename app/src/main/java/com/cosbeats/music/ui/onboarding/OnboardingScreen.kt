package com.cosbeats.music.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cosbeats.music.R
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.BrowseType
import com.cosbeats.music.data.model.HEADER_ART_PX
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import com.cosbeats.music.ui.theme.AccentRed
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.cosbeats.music.ui.icons.CosBeatsIcons

/**
 * Two-step local personalization wizard:
 * 1. Music language picker
 * 2. Artist picker (>= 3 required, seeded by the chosen languages + live search)
 *
 * There is no account step: the wizard starts at the language picker and
 * finishes straight into the local library.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onCompletePersonalization: (languages: List<String>, selectedArtists: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    liveArtworks: List<String> = emptyList(),
    onExit: (() -> Unit)? = null,
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_LANGUAGES) }
    var selectedLanguages by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var selectedArtists by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = page != PAGE_LANGUAGES) {
        when (page) {
            PAGE_ARTISTS -> page = PAGE_LANGUAGES
            else -> Unit
        }
    }

    // Debounced pre-warm of top artist portraits for selected languages (avoids
    // bursting Innertube on every chip toggle and keeps sockets free for selected tracks).
    LaunchedEffect(selectedLanguages) {
        if (selectedLanguages.isEmpty()) return@LaunchedEffect
        delay(350)
        val seedArtists = OnboardingCatalog.artistsForLanguages(selectedLanguages).take(15)
        val limiter = Semaphore(4)
        coroutineScope {
            seedArtists.forEach { artistName ->
                if (ArtistInfoCache.get(artistName)?.thumbnailUrl == null) {
                    launch {
                        limiter.withPermit {
                            runCatching { ArtistInfoCache.resolve(artistName) }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        ArtworkMosaicBackground(
            artworks = liveArtworks,
            dimmed = true,
        )

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState > initialState
                val slide = tween<IntOffset>(380)
                (slideInHorizontally(slide) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(280, 80)))
                    .togetherWith(
                        slideOutHorizontally(slide) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(180)),
                    )
            },
            label = "onboardingPage",
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) { shown ->
            OnboardingPageContainer {
                when (shown) {
                    PAGE_LANGUAGES -> LanguageSelectionPage(
                        selectedCodes = selectedLanguages.toSet(),
                        onToggleLanguage = { code ->
                            selectedLanguages = if (code in selectedLanguages) {
                                selectedLanguages - code
                            } else {
                                selectedLanguages + code
                            }
                        },
                        onBack = { onExit?.invoke() },
                        showBack = true,
                        onNext = { page = PAGE_ARTISTS },
                    )
                    else -> ArtistSelectionPage(
                        selectedLanguages = selectedLanguages,
                        selectedArtists = selectedArtists,
                        onToggleArtist = { artistName ->
                            val cleanName = artistName.trim()
                            val existingIdx = selectedArtists.indexOfFirst {
                                it.equals(cleanName, ignoreCase = true)
                            }
                            selectedArtists = if (existingIdx >= 0) {
                                selectedArtists.toMutableList().apply { removeAt(existingIdx) }
                            } else {
                                // Opportunistically warm top tracks in ArtistTopSongsCache's own
                                // background scope so selection warm-up continues if the user taps Start.
                                if (cleanName.isNotEmpty()) {
                                    ArtistTopSongsCache.warmUp(listOf(cleanName))
                                }
                                selectedArtists + cleanName
                            }
                        },
                        onBack = {
                            focusManager.clearFocus()
                            page = PAGE_LANGUAGES
                        },
                        onFinish = {
                            focusManager.clearFocus()
                            onCompletePersonalization(selectedLanguages, selectedArtists)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageContainer(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp),
            content = content,
        )
    }
}

@Composable
private fun ColumnScope.LanguageSelectionPage(
    selectedCodes: Set<String>,
    onToggleLanguage: (String) -> Unit,
    onBack: () -> Unit,
    showBack: Boolean,
    onNext: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 104.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            if (showBack) {
                BackButton(onBack)
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Title(stringResource(R.string.onboarding_languages_title))
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.onboarding_languages_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = Color.White.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(26.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OnboardingCatalog.languages.forEach { lang ->
                    val isSelected = lang.code in selectedCodes
                    LanguagePillChip(
                        option = lang,
                        selected = isSelected,
                        onClick = { onToggleLanguage(lang.code) },
                    )
                }
            }
        }

        // Floating docked bottom bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFF08080A).copy(alpha = 0.92f),
                            Color(0xFF08080A),
                        ),
                    ),
                )
                .padding(top = 20.dp, bottom = 20.dp),
        ) {
            PillButton(
                label = if (selectedCodes.isEmpty()) {
                    "Pick at least 1 language"
                } else {
                    stringResource(R.string.onboarding_next)
                },
                onClick = onNext,
                enabled = selectedCodes.isNotEmpty(),
                primary = true,
            )
        }
    }
}

@Composable
private fun LanguagePillChip(
    option: MusicLanguageOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.11f),
        animationSpec = tween(180),
        label = "langBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.Black else Color.White,
        animationSpec = tween(180),
        label = "langContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
        animationSpec = tween(180),
        label = "langBorder",
    )

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = CosBeatsIcons.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = option.label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
            ),
            color = contentColor,
        )
        if (!option.scriptHint.isNullOrBlank()) {
            Text(
                text = option.scriptHint,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = contentColor.copy(alpha = if (selected) 0.65f else 0.55f),
            )
        }
    }
}

@Composable
private fun ColumnScope.ArtistSelectionPage(
    selectedLanguages: List<String>,
    selectedArtists: List<String>,
    onToggleArtist: (String) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<SearchResult.Browse>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val cachedArtistInfo by ArtistInfoCache.artistMap.collectAsStateWithLifecycle()

    val curatedArtists = remember(selectedLanguages) {
        OnboardingCatalog.artistsForLanguages(selectedLanguages)
    }

    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(280)
        val res = YtMusicRepository.search(trimmed, SearchFilter.ARTISTS).getOrNull()
        searchResults = res?.filterIsInstance<SearchResult.Browse>()
            ?.filter { it.item.type == BrowseType.ARTIST }
            .orEmpty()
        searching = false
    }

    val remaining = (3 - selectedArtists.size).coerceAtLeast(0)

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BackButton(onBack)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (remaining > 0) {
                        "Pick $remaining more artist${if (remaining == 1) "" else "s"}"
                    } else {
                        "${selectedArtists.size} selected · Ready!"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (remaining == 0) AccentRed else Color.White.copy(alpha = 0.72f),
                )
            }

            Spacer(Modifier.height(14.dp))
            Title(stringResource(R.string.onboarding_artists_title), fontSizeSp = 32)
            Spacer(Modifier.height(14.dp))

            // Search box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.onboarding_artists_search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                fontSize = 15.sp,
                                color = Color.White.copy(alpha = 0.44f),
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                color = Color.White,
                            ),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Search,
                            ),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = CosBeatsIcons.Close,
                            contentDescription = stringResource(R.string.clear_search),
                            tint = Color.White.copy(alpha = 0.70f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }
            }

            // Selected artists summary pills
            AnimatedVisibility(visible = selectedArtists.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(selectedArtists, key = { it.lowercase() }) { name ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AccentRed.copy(alpha = 0.22f))
                                .border(1.dp, AccentRed.copy(alpha = 0.75f), CircleShape)
                                .clickable { onToggleArtist(name) }
                                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                color = Color.White,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = CosBeatsIcons.Close,
                                contentDescription = "Remove $name",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val trimmedQuery = searchQuery.trim()
            val isSearchingMode = trimmedQuery.length >= 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (isSearchingMode) {
                    if (searching && searchResults.isEmpty()) {
                        item(span = { GridItemSpan(3) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    } else if (searchResults.isNotEmpty()) {
                        items(searchResults, key = { it.item.browseId ?: it.item.title }) { hit ->
                            val artist = hit.item
                            val isSelected = selectedArtists.any { it.equals(artist.title, ignoreCase = true) }
                            ArtistBubbleTile(
                                name = artist.title,
                                thumbnailUrl = artist.thumbnailUrl
                                    ?: cachedArtistInfo[artist.title.trim().lowercase()]?.thumbnailUrl,
                                selected = isSelected,
                                onClick = {
                                    if (!artist.thumbnailUrl.isNullOrBlank() || artist.browseId != null) {
                                        ArtistInfoCache.put(
                                            name = artist.title,
                                            thumbnailUrl = artist.thumbnailUrl,
                                            browseId = artist.browseId,
                                        )
                                    }
                                    onToggleArtist(artist.title)
                                },
                            )
                        }
                    } else {
                        item(span = { GridItemSpan(3) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable {
                                        onToggleArtist(trimmedQuery)
                                        searchQuery = ""
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = CosBeatsIcons.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "Add \"$trimmedQuery\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                } else {
                    items(curatedArtists, key = { it.lowercase() }) { artistName ->
                        val info = cachedArtistInfo[artistName.trim().lowercase()]
                        LaunchedEffect(artistName) {
                            if (info?.thumbnailUrl == null) {
                                runCatching { ArtistInfoCache.resolve(artistName) }
                            }
                        }
                        val isSelected = selectedArtists.any { it.equals(artistName, ignoreCase = true) }
                        ArtistBubbleTile(
                            name = artistName,
                            thumbnailUrl = info?.thumbnailUrl,
                            selected = isSelected,
                            onClick = { onToggleArtist(artistName) },
                        )
                    }
                }
            }
        }

        // Bottom gradient-backed action button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFF08080A).copy(alpha = 0.94f),
                            Color(0xFF08080A),
                        ),
                    ),
                )
                .padding(top = 24.dp, bottom = 20.dp),
        ) {
            PillButton(
                label = if (selectedArtists.size < 3) {
                    "Pick 3 artists to continue (${selectedArtists.size}/3)"
                } else {
                    stringResource(R.string.onboarding_start_listening)
                },
                onClick = onFinish,
                enabled = selectedArtists.size >= 3,
                primary = true,
            )
        }
    }
}

@Composable
private fun ArtistBubbleTile(
    name: String,
    thumbnailUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            selected -> 1.02f
            else -> 1f
        },
        animationSpec = spring(stiffness = 750f),
        label = "artistTileScale",
    )

    val fallbackBg = remember(name) {
        val palettes = listOf(
            Color(0xFF3E1F2E),
            Color(0xFF213148),
            Color(0xFF2B2340),
            Color(0xFF3A2B1D),
            Color(0xFF1F3834),
            Color(0xFF432128),
        )
        palettes[(name.hashCode() and 0x7FFFFFFF) % palettes.size]
    }
    val initial = remember(name) {
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "♪"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(fallbackBg)
                    .then(
                        if (selected) {
                            Modifier.border(2.5.dp, Color.White, CircleShape)
                        } else {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.72f),
                )
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl.artworkAt(HEADER_ART_PX),
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.24f)),
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, Color(0xFF08080A), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CosBeatsIcons.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                lineHeight = 16.sp,
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Title(text: String, fontSizeSp: Int = 40) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 4).sp,
            letterSpacing = (-1.1).sp,
        ),
        color = Color.White,
    )
}

@Composable
private fun PillButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean = true,
    subtle: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 900f), label = "pillScale")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, tween(180), label = "pillAlpha")
    val bgColor = when {
        primary -> Color.White
        subtle -> Color.White.copy(alpha = 0.11f)
        else -> Color.White.copy(alpha = 0.18f)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (!primary) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (subtle) 0.12f else 0.22f),
                        shape = CircleShape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 17.sp,
            fontWeight = FontWeight.W700,
            color = if (primary) Color.Black else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CosBeatsIcons.ChevronRight,
            contentDescription = stringResource(R.string.onboarding_back),
            tint = Color.White,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { scaleX = -1f },
        )
    }
}

private const val PAGE_LANGUAGES = 3
private const val PAGE_ARTISTS = 4
