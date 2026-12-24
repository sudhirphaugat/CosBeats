package com.cosbeats.music.ui.screens

import android.content.Context
import androidx.annotation.StringRes
import android.content.Intent
import android.media.AudioFormat
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.cosbeats.music.data.lyrics.translationLanguageName
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.cosbeats.music.ui.components.IosSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import com.cosbeats.music.AppIcon
import com.cosbeats.music.AppLinks
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.cosbeats.music.ui.components.PillSegmentedControl
import com.cosbeats.music.ui.components.ProfileAvatar
import com.cosbeats.music.ui.components.isGlassSupported
import com.cosbeats.music.ui.components.languageDisplayNameRes
import com.cosbeats.music.ui.components.MessageState
import com.cosbeats.music.ui.components.SearchField
import com.cosbeats.music.ui.components.thumbnailBorder
import com.cosbeats.music.ui.performance.resolvePerformanceRefreshRate
import com.cosbeats.music.ui.performance.supportedPerformanceRefreshRates
import com.cosbeats.music.data.LocalMediaRepository
import com.cosbeats.music.data.profile.UserProfile
import com.cosbeats.music.data.profile.UserProfileState
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.data.settings.OutputPcmMode
import com.cosbeats.music.data.settings.BitPerfectMode
import com.cosbeats.music.playback.AudioOutputStatus
import com.cosbeats.music.playback.audio.bitperfect.BitPerfectOutput
import com.cosbeats.music.R
import com.cosbeats.music.data.settings.AudioQuality
import com.cosbeats.music.data.settings.ThemeMode
import com.cosbeats.music.data.settings.AppFont
import com.cosbeats.music.data.settings.PlayerTheme
import com.cosbeats.music.data.stats.Backup
import com.cosbeats.music.playback.AudioCache
import com.cosbeats.music.playback.Downloads
import com.cosbeats.music.ui.player.fullBleedArtworkAvailable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.util.Locale
import com.cosbeats.music.ui.icons.CosBeatsIcons

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 *
 * The main page leads with the everyday listening controls, then lists the
 * pages a listener needs. Audio-output surgery lives behind one clearly marked
 * [SettingsCategory.ADVANCED_AUDIO] page rather than mixed into Playback, and
 * the customisation controls are collected under Appearance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    onEqualizer: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onListenBrainz: () -> Unit,
    onAppLanguage: () -> Unit,
    /** Opens the WebDAV server editor for the row under Library & downloads. */
    onEditWebDav: () -> Unit,
    /** Opens the SMB share editor for the row under Library & downloads. */
    onEditSmb: () -> Unit,
    /** Opens the Spotify/YouTube import screen from Your Data. */
    onImportMusic: () -> Unit = {},
    /** Progress or review status for the import row, when a job needs attention. */
    importMusicStatus: String? = null,
    /** Opens the local profile editor from the card at the top of the main page. */
    onEditProfile: () -> Unit = {},
    /**
     * Asks before [mode] is turned on: it hands volume to the DAC at full
     * scale. Shown in the app's frosted alert, which needs the app's blur.
     */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /**
     * The category this page is, or null for the main page — which shows the
     * everyday listening controls and the categories, and lays out every
     * matching row when something is typed into its search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val equalizerEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val downloadedIds by Downloads.downloadedIds.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }


    // Filters the rows below — see [SettingsSearch]. Blank shows everything,
    // exactly as if the field weren't there.
    // Saveable so a search survives a trip into one of the pages it found.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var confirmDeleteDownloads by remember { mutableStateOf(false) }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val profile by UserProfile.profile.collectAsStateWithLifecycle()
    val backupScope = rememberCoroutineScope()

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }
    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        AppSettings.setLocalMusicFolderUri(folder.toString())
    }

    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it — Drive, Files, a folder they already back up — and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            exportStatus = Backup.exportTo(context, target).fold(
                onSuccess = { months ->
                    appContext.getString(R.string.export_succeeded, context.countOfMonths(months))
                },
                onFailure = {
                    appContext.getString(R.string.export_failed, it.message ?: appContext.getString(R.string.unknown_error))
                },
            )
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            importStatus = Backup.importFrom(context, source).fold(
                onSuccess = {
                    appContext.getString(R.string.import_succeeded, context.countOfMonths(it.months), it.from)
                },
                onFailure = {
                    appContext.getString(R.string.import_failed, it.message ?: appContext.getString(R.string.unknown_error))
                },
            )
        }
    }

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    // Made fresh on every pass rather than remembered: it tallies the rows
    // that answered to the query, and that tally has to start from zero each
    // time the query changes.
    //
    // A category page shows all of its rows, so it searches for nothing. The
    // main page searches every category at once: typed into, it lays out the
    // rows that answer from all of them, as the single page Settings once was.
    val search = SettingsSearch(if (section == null) searchQuery else "", inPage = section != null)
    val searching = section == null && searchQuery.isNotBlank()
    fun shows(category: SettingsCategory) = section == category || searching

    // What is left after a keystroke is a different list, and the offset the
    // last one was scrolled to means nothing in it.
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            // Skip the initial composition — on Activity recreation, and on
            // coming back from a page opened here: rememberSaveable already
            // restored the scroll position and the query it belongs to.
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings))
        if (section == null) {
            if (searchQuery.isBlank()) {
                ProfileCard(profile = profile, onClick = onEditProfile)
                Spacer(Modifier.height(16.dp))
            }
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = {},
                placeholder = stringResource(R.string.settings_search_hint),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )

            // The basic path first: the two quality ceilings, the equaliser, and
            // then the two pages a listener reaches for. Category rows are left
            // out of search results — the pages' own rows answer there instead —
            // so every setting appears once when searching.
            SearchableSettingsGroup(search, header = stringResource(R.string.listening)) {
                val onWifiTitle = stringResource(R.string.on_wifi)
                row(onWifiTitle, "wi-fi", "streaming quality") {
                    SettingsRow(
                        icon = CosBeatsIcons.Wifi,
                        title = onWifiTitle,
                        badge = stringResource(R.string.in_use).takeIf { metered == false },
                        value = wifiQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_WIFI) },
                    )
                }
                val onMobileDataTitle = stringResource(R.string.on_mobile_data)
                row(onMobileDataTitle, "cellular", "streaming quality") {
                    SettingsRow(
                        icon = CosBeatsIcons.SignalCellularAlt,
                        title = onMobileDataTitle,
                        badge = stringResource(R.string.in_use).takeIf { metered == true },
                        value = cellularQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_CELLULAR) },
                    )
                }
                val equalizerTitle = stringResource(R.string.equalizer)
                row(equalizerTitle, "eq", "bass", "treble") {
                    SettingsRow(
                        icon = CosBeatsIcons.Equalizer,
                        title = equalizerTitle,
                        subtitle = stringResource(R.string.equalizer_subtitle),
                        value = stringResource(if (equalizerEnabled) R.string.on else R.string.off),
                        onClick = onEqualizer,
                    )
                }
                if (!searching) {
                    val playbackTitle = stringResource(R.string.playback)
                    row(playbackTitle, "crossfade", "queue", "lyrics", "videos") {
                        SettingsRow(
                            icon = SettingsCategory.PLAYBACK.icon,
                            title = playbackTitle,
                            subtitle = stringResource(SettingsCategory.PLAYBACK.subtitle),
                            onClick = { onOpenSection(SettingsCategory.PLAYBACK) },
                        )
                    }
                    val advancedAudioTitle = stringResource(R.string.advanced_audio)
                    row(advancedAudioTitle, "dac", "usb", "bit-perfect", "hi-res", "pcm", "output") {
                        SettingsRow(
                            icon = SettingsCategory.ADVANCED_AUDIO.icon,
                            title = advancedAudioTitle,
                            subtitle = stringResource(SettingsCategory.ADVANCED_AUDIO.subtitle),
                            badge = stringResource(R.string.advanced),
                            onClick = { onOpenSection(SettingsCategory.ADVANCED_AUDIO) },
                        )
                    }
                }
            }

            SearchableSettingsGroup(search, header = stringResource(R.string.app_and_library)) {
                if (!searching) {
                    val appearanceTitle = stringResource(R.string.appearance)
                    row(appearanceTitle, "theme", "dark mode", "font", "icon", "player") {
                        SettingsRow(
                            icon = SettingsCategory.APPEARANCE.icon,
                            title = appearanceTitle,
                            subtitle = stringResource(SettingsCategory.APPEARANCE.subtitle),
                            value = theme.localizedLabel(),
                            onClick = { onOpenSection(SettingsCategory.APPEARANCE) },
                        )
                    }
                    val libraryTitle = stringResource(R.string.library_and_downloads)
                    row(libraryTitle, "local music", "folder", "webdav", "smb", "cache", "downloads") {
                        SettingsRow(
                            icon = SettingsCategory.LIBRARY_AND_DOWNLOADS.icon,
                            title = libraryTitle,
                            subtitle = stringResource(SettingsCategory.LIBRARY_AND_DOWNLOADS.subtitle),
                            onClick = { onOpenSection(SettingsCategory.LIBRARY_AND_DOWNLOADS) },
                        )
                    }
                    val yourDataTitle = stringResource(R.string.your_data)
                    row(yourDataTitle, "listenbrainz", "backup", "export", "import") {
                        SettingsRow(
                            icon = SettingsCategory.YOUR_DATA.icon,
                            title = yourDataTitle,
                            subtitle = stringResource(SettingsCategory.YOUR_DATA.subtitle),
                            onClick = { onOpenSection(SettingsCategory.YOUR_DATA) },
                        )
                    }
                }
                val appLanguageTitle = stringResource(R.string.language)
                val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                    ?: Locale.getDefault().toLanguageTag()
                row(appLanguageTitle, "locale", "translate", "app language") {
                    SettingsRow(
                        icon = CosBeatsIcons.Language,
                        title = appLanguageTitle,
                        value = stringResource(languageDisplayNameRes(selectedLanguage)),
                        onClick = onAppLanguage,
                    )
                }
            }

            if (!searching) {
                SearchableSettingsGroup(search) {
                    val aboutTitle = stringResource(SettingsCategory.ABOUT_COSBEATS.title)
                    row(aboutTitle, "about", "source", "github", "gpl", "license", "licence", "credits", "bitchord", "privacy") {
                        SettingsRow(
                            icon = SettingsCategory.ABOUT_COSBEATS.icon,
                            title = aboutTitle,
                            subtitle = stringResource(SettingsCategory.ABOUT_COSBEATS.subtitle),
                            onClick = { onOpenSection(SettingsCategory.ABOUT_COSBEATS) },
                        )
                    }
                }
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) {
            SearchableSettingsGroup(search, header = stringResource(R.string.playback)) {
                val crossfadeTitle = stringResource(R.string.crossfade)
                row(crossfadeTitle, "fade", "gapless") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SliderRow(
                            icon = CosBeatsIcons.Waves,
                            title = crossfadeTitle,
                            subtitle = stringResource(R.string.crossfade_subtitle),
                            value = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                            sliderValue = crossfade.toFloat(),
                            onSliderValue = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                        )
                    }
                }
                val skipSilenceTitle = stringResource(R.string.skip_silence)
                row(skipSilenceTitle, "silence") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            icon = CosBeatsIcons.VolumeOff,
                            title = skipSilenceTitle,
                            // Silence skipping is Media3's own processor, and
                            // `DefaultAudioSink.configure` appends that processor list
                            // only on its 16-bit branch — the float branch gets the
                            // format converter and nothing else. So on a float track
                            // this switch really does nothing, and the row says so
                            // rather than letting someone toggle it and wonder. The
                            // equaliser is unaffected: it runs upstream of that sink.
                            subtitle = if (outputStatus.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                stringResource(R.string.skip_silence_float_subtitle)
                            } else {
                                stringResource(R.string.skip_silence_subtitle)
                            },
                            trailing = {
                                IosSwitch(
                                    checked = skipSilence,
                                    onCheckedChange = AppSettings::setSkipSilence,
                                )
                            },
                            onClick = { AppSettings.setSkipSilence(!skipSilence) },
                        )
                    }
                }
                val stopMusicOnCloseTitle = stringResource(R.string.stop_music_on_close)
                row(stopMusicOnCloseTitle, "notification", "background") {
                    SettingsRow(
                        icon = CosBeatsIcons.MusicOff,
                        title = stopMusicOnCloseTitle,
                        subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = stopOnTaskRemoved,
                                onCheckedChange = AppSettings::setStopOnTaskRemoved,
                            )
                        },
                        onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
                    )
                }
                val smartAlignmentTitle = stringResource(R.string.smart_version_alignment)
                row(smartAlignmentTitle, "alignment", "sync", "waveform", "video", "audio", "skit", "intro") {
                    SettingsRow(
                        icon = CosBeatsIcons.GraphicEq,
                        title = smartAlignmentTitle,
                        subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = smartVersionAlignment,
                                onCheckedChange = AppSettings::setSmartVersionAlignment,
                            )
                        },
                        onClick = { AppSettings.setSmartVersionAlignment(!smartVersionAlignment) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.queue),
                showHeaderInPage = true,
            ) {
                val autoplayTitle = stringResource(R.string.autoplay)
                row(autoplayTitle, "radio", "suggestions", "similar") {
                    SettingsRow(
                        icon = CosBeatsIcons.Infinity,
                        title = autoplayTitle,
                        subtitle = stringResource(R.string.autoplay_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = autoplay,
                                onCheckedChange = AppSettings::setAutoplay,
                            )
                        },
                        onClick = { AppSettings.setAutoplay(!autoplay) },
                    )
                }
                val dontRepeatSongsTitle = stringResource(R.string.dont_repeat_songs)
                row(dontRepeatSongsTitle, "radio", "suggestions") {
                    SettingsRow(
                        icon = CosBeatsIcons.History,
                        title = dontRepeatSongsTitle,
                        subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = dontRepeatSuggestions,
                                onCheckedChange = AppSettings::setDontRepeatSuggestions,
                            )
                        },
                        onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
                    )
                }
                val playNextOnSwipeTitle = stringResource(R.string.play_next_on_swipe)
                row(playNextOnSwipeTitle, "swipe", "queue") {
                    SettingsRow(
                        icon = CosBeatsIcons.PlaylistPlay,
                        title = playNextOnSwipeTitle,
                        subtitle = if (swipeToPlayNext) {
                            stringResource(R.string.swipe_plays_next)
                        } else {
                            stringResource(R.string.swipe_adds_to_queue)
                        },
                        trailing = {
                            IosSwitch(
                                checked = swipeToPlayNext,
                                onCheckedChange = AppSettings::setSwipeToPlayNext,
                            )
                        },
                        onClick = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
                    )
                }
                val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
                row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
                    SettingsRow(
                        icon = CosBeatsIcons.History,
                        title = showQueueHistoryTitle,
                        subtitle = stringResource(R.string.show_queue_history_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = showQueueHistory,
                                onCheckedChange = AppSettings::setShowQueueHistory,
                            )
                        },
                        onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.music_videos),
                showHeaderInPage = true,
            ) {
                val preferMusicOnlyTitle = stringResource(R.string.prefer_music_only)
                row(preferMusicOnlyTitle, "video", "audio", "music video", "convert", "song") {
                    SettingsRow(
                        icon = CosBeatsIcons.Video,
                        title = preferMusicOnlyTitle,
                        subtitle = stringResource(R.string.prefer_music_only_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = preferMusicOnly,
                                onCheckedChange = AppSettings::setPreferMusicOnly,
                            )
                        },
                        onClick = { AppSettings.setPreferMusicOnly(!preferMusicOnly) },
                    )
                }
                val hideHomeVideosTitle = stringResource(R.string.hide_home_videos)
                row(hideHomeVideosTitle, "video", "music video", "feed", "home") {
                    SettingsRow(
                        icon = CosBeatsIcons.VisibilityOff,
                        title = hideHomeVideosTitle,
                        subtitle = stringResource(R.string.hide_home_videos_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = hideHomeVideos,
                                onCheckedChange = AppSettings::setHideHomeVideos,
                            )
                        },
                        onClick = { AppSettings.setHideHomeVideos(!hideHomeVideos) },
                    )
                }
                val squareVideoThumbnailsTitle = stringResource(R.string.square_video_thumbnails)
                row(squareVideoThumbnailsTitle, "video", "thumbnail", "cover", "artwork", "player") {
                    SettingsRow(
                        icon = CosBeatsIcons.Apps,
                        title = squareVideoThumbnailsTitle,
                        subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = squareVideoThumbnails,
                                onCheckedChange = AppSettings::setSquareVideoThumbnails,
                            )
                        },
                        onClick = { AppSettings.setSquareVideoThumbnails(!squareVideoThumbnails) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.lyrics),
                showHeaderInPage = true,
            ) {
                val syncedLyricsTitle = stringResource(R.string.synced_lyrics)
                row(syncedLyricsTitle, "lyrics", "translation", "lrclib", "musixmatch") {
                    SettingsRow(
                        icon = CosBeatsIcons.Notes,
                        title = syncedLyricsTitle,
                        subtitle = stringResource(R.string.synced_lyrics_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = syncedLyrics,
                                onCheckedChange = AppSettings::setSyncedLyrics,
                            )
                        },
                        onClick = { AppSettings.setSyncedLyrics(!syncedLyrics) },
                    )
                }
                // The source list is deliberately not exposed here: CosBeats
                // chooses the lyric providers itself. The toggle and the
                // display choices are all the listener needs.
                if (syncedLyrics) {
                    val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
                    row(lyricsBlurTitle, "lyrics", "blur") {
                        SettingsRow(
                            icon = CosBeatsIcons.BlurOn,
                            title = lyricsBlurTitle,
                            subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                            trailing = {
                                IosSwitch(
                                    checked = lyricsBlur,
                                    onCheckedChange = AppSettings::setLyricsBlur,
                                )
                            },
                            onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                        )
                    }
                    val translationLanguageTitle = stringResource(R.string.translation_language)
                    row(translationLanguageTitle, "lyrics", "translate") {
                        SettingsRow(
                            icon = CosBeatsIcons.Translate,
                            title = translationLanguageTitle,
                            subtitle = if (translationLanguage.isBlank()) {
                                stringResource(R.string.translation_language_subtitle)
                            } else {
                                translationLanguageName(
                                    translationLanguage,
                                    AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                                )
                            },
                            trailing = { Chevron() },
                            onClick = onTranslationLanguage,
                        )
                    }
                }
            }
        }

        if (shows(SettingsCategory.ADVANCED_AUDIO)) {
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.output),
                showHeaderInPage = true,
                footer = stringResource(R.string.advanced_audio_intro),
            ) {
                val outputPrecisionTitle = stringResource(R.string.output_precision)
                row(outputPrecisionTitle, "pcm", "bit depth", "sample rate", "dac", "advanced", "advanced audio") {
                    SettingsRow(
                        icon = CosBeatsIcons.GraphicEq,
                        title = outputPrecisionTitle,
                        subtitle = buildString {
                            append(outputStatus.sink)
                            append(" · ")
                            append(outputStatus.deviceName)
                            (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                                ?.let { append(" · ${it / 1000.0} kHz") }
                            append(" · ")
                            append(AudioOutputStatus.encodingLabel(outputStatus))
                        },
                    )
                    SegmentedControl(
                        options = OutputPcmMode.entries.map(OutputPcmMode::label),
                        selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                        onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                val preferUsbDacTitle = stringResource(R.string.prefer_usb_dac)
                row(preferUsbDacTitle, "headphone", "output") {
                    SettingsSubRow(
                        title = preferUsbDacTitle,
                        checked = preferUsbDac,
                        onCheckedChange = AppSettings::setPreferUsbDac,
                        badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.bit_perfect_section),
                showHeaderInPage = true,
                footer = stringResource(R.string.bit_perfect_bypassed_footer).takeIf { bitPerfectReady },
            ) {
                val bitPerfectTitle = stringResource(R.string.bit_perfect_output)
                row(bitPerfectTitle, "usb", "dac", "exclusive", "hi-res", "bitperfect") {
                    // The mode and the device it names can both be long, so they
                    // go under the title rather than beside it, where they left
                    // the title and status no room.
                    SettingsRow(
                        icon = CosBeatsIcons.Usb,
                        title = bitPerfectTitle,
                        subtitleContent = {
                            Column {
                                Text(
                                    text = bitPerfectSubtitle(bitPerfectMode, bitPerfectStatus),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = bitPerfectMode.localizedLabel(),
                                    modifier = Modifier.padding(top = 2.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        onClick = { onOpenChoice(SettingsChoiceKind.BIT_PERFECT) },
                    )
                }
                // The DAC's own attenuator: the only volume direct USB has, since
                // nothing upstream may scale a sample. It and the row after it
                // belong to Bit-perfect output, so neither is divided from it.
                dacVolume?.let { volume ->
                    val dacVolumeTitle = stringResource(R.string.dac_volume)
                    row(dacVolumeTitle, "volume", "usb", "dac", divided = false) {
                        SliderRow(
                            icon = CosBeatsIcons.VolumeUp,
                            title = dacVolumeTitle,
                            subtitle = stringResource(R.string.dac_volume_subtitle),
                            value = "%.1f dB".format(volume.currentDb),
                            sliderValue = volume.currentDb.toFloat(),
                            onSliderValue = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                            valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                            steps = 0,
                        )
                    }
                }
                if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                    val fixedVolumeTitle = stringResource(R.string.usb_allow_fixed_volume)
                    row(fixedVolumeTitle, "volume", "usb", "dac", divided = false) {
                        SettingsSubRow(
                            title = fixedVolumeTitle,
                            subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                            checked = usbAllowFixedVolume,
                            onCheckedChange = { on ->
                                if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                            },
                        )
                    }
                }
                if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupported) {
                    val convertTitle = stringResource(R.string.convert_for_limited_dac)
                    row(convertTitle, "convert", "resample", "usb", "dac", "bitperfect", divided = false) {
                        SettingsSubRow(
                            title = convertTitle,
                            subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                            checked = convertForLimitedDac,
                            onCheckedChange = AppSettings::setConvertForLimitedDac,
                        )
                    }
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.processing),
                showHeaderInPage = true,
            ) {
                val loudnessTitle = stringResource(R.string.loudness_normalization)
                row(loudnessTitle, "loudness", "volume", "normalize", "replaygain", "lufs") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            icon = CosBeatsIcons.VolumeUp,
                            title = loudnessTitle,
                            subtitle = stringResource(R.string.loudness_normalization_subtitle),
                            trailing = {
                                IosSwitch(
                                    checked = loudnessNormalization,
                                    onCheckedChange = AppSettings::setLoudnessNormalization,
                                )
                            },
                            onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
                        )
                    }
                }
                val loudnessSpeakerTitle = stringResource(R.string.loudness_off_on_speaker)
                row(loudnessSpeakerTitle, "loudness", "speaker", "normalize") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsSubRow(
                            title = loudnessSpeakerTitle,
                            checked = loudnessOffOnSpeaker,
                            onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                        )
                    }
                }
                val spatialAudioTitle = stringResource(R.string.spatial_audio)
                row(spatialAudioTitle, "surround", "3d") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            icon = CosBeatsIcons.SurroundSound,
                            title = spatialAudioTitle,
                            subtitle = stringResource(R.string.spatial_audio_subtitle),
                            trailing = {
                                IosSwitch(
                                    checked = spatialAudio,
                                    onCheckedChange = AppSettings::setSpatialAudio,
                                )
                            },
                            onClick = { AppSettings.setSpatialAudio(!spatialAudio) },
                        )
                    }
                }
            }

        }

        if (shows(SettingsCategory.APPEARANCE)) {
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.app),
                showHeaderInPage = true,
            ) {
                val themeTitle = stringResource(R.string.theme)
                row(themeTitle, "dark mode", "light mode", "appearance", "look") {
                    SettingsRow(icon = CosBeatsIcons.Gradient, title = themeTitle)
                    SegmentedControl(
                        options = ThemeMode.entries.map { it.localizedLabel() },
                        selectedIndex = ThemeMode.entries.indexOf(theme),
                        onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                val fontTitle = stringResource(R.string.font)
                row(fontTitle, "typeface", "geist", "manrope") {
                    SettingsRow(
                        icon = CosBeatsIcons.Font,
                        title = fontTitle,
                    )
                    SegmentedControl(
                        options = AppFont.entries.map { it.localizedLabel() },
                        selectedIndex = AppFont.entries.indexOf(appFont),
                        onSelect = { AppSettings.setAppFont(AppFont.entries[it]) },
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                val appIconTitle = stringResource(R.string.app_icon)
                row(appIconTitle, "icon", "launcher", "logo") {
                    SettingsRow(
                        icon = CosBeatsIcons.Apps,
                        title = appIconTitle,
                        value = stringResource(AppIcon.current(context).labelRes),
                        onClick = { onOpenChoice(SettingsChoiceKind.APP_ICON) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.player),
                showHeaderInPage = true,
            ) {
                val playerThemeTitle = stringResource(R.string.player_theme)
                row(playerThemeTitle, "background", "player", "mesh", "gradient", "legacy", "simple", "blur") {
                    SettingsRow(
                        icon = CosBeatsIcons.Gradient,
                        title = playerThemeTitle,
                    )
                    SegmentedControl(
                        options = PlayerTheme.entries.map { it.localizedLabel() },
                        selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
                        onSelect = { AppSettings.setPlayerTheme(PlayerTheme.entries[it]) },
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                // Left out where the player won't honour it: a window too wide for
                // the player to fill and too narrow to stand a page beside it keeps
                // the sleeve either way. A docked pane is a phone's width, so it does
                // honour it — see [fullBleedArtworkAvailable].
                if (fullBleedArtworkAvailable(windowWidth)) {
                    val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
                    row(fullScreenCoverArtTitle, "artwork", "player") {
                        SettingsRow(
                            icon = CosBeatsIcons.Fullscreen,
                            title = fullScreenCoverArtTitle,
                            subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                            trailing = {
                                IosSwitch(
                                    checked = fullBleedArtwork,
                                    onCheckedChange = AppSettings::setFullBleedArtwork,
                                )
                            },
                            onClick = { AppSettings.setFullBleedArtwork(!fullBleedArtwork) },
                        )
                    }
                }
                // Listed at every width: the page itself keeps the framed sleeve
                // wherever a square the window's width wouldn't fit — see
                // [ReleaseHeader].
                val fullScreenDetailCoverTitle = stringResource(R.string.full_screen_detail_cover)
                row(fullScreenDetailCoverTitle, "artwork", "album", "playlist", "cover") {
                    SettingsRow(
                        icon = CosBeatsIcons.Fullscreen,
                        title = fullScreenDetailCoverTitle,
                        subtitle = stringResource(R.string.full_screen_detail_cover_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = fullBleedDetailArtwork,
                                onCheckedChange = AppSettings::setFullBleedDetailArtwork,
                            )
                        },
                        onClick = { AppSettings.setFullBleedDetailArtwork(!fullBleedDetailArtwork) },
                    )
                }
                val hideVolumeBarTitle = stringResource(R.string.hide_volume_bar)
                row(hideVolumeBarTitle, "volume", "player") {
                    SettingsRow(
                        icon = CosBeatsIcons.VolumeOff,
                        title = hideVolumeBarTitle,
                        subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = hideVolumeBar,
                                onCheckedChange = AppSettings::setHideVolumeBar,
                            )
                        },
                        onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
                    )
                }
                val hideStatusBarTitle = stringResource(R.string.hide_status_bar_in_player)
                row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
                    SettingsRow(
                        icon = CosBeatsIcons.WebAssetOff,
                        title = hideStatusBarTitle,
                        subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = hideStatusBarInPlayer,
                                onCheckedChange = AppSettings::setHideStatusBarInPlayer,
                            )
                        },
                        onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
                    )
                }
                val hideSongStatusTitle = stringResource(R.string.hide_song_status)
                row(hideSongStatusTitle, "player", "playing from", "played by") {
                    SettingsRow(
                        icon = CosBeatsIcons.VisibilityOff,
                        title = hideSongStatusTitle,
                        subtitle = stringResource(R.string.hide_song_status_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = hideSongStatus,
                                onCheckedChange = AppSettings::setHideSongStatus,
                            )
                        },
                        onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.motion_and_effects),
                showHeaderInPage = true,
            ) {
                val reduceAnimationTitle = stringResource(R.string.reduce_animation)
                row(reduceAnimationTitle, "motion") {
                    SettingsRow(
                        icon = CosBeatsIcons.MotionPhotosOff,
                        title = reduceAnimationTitle,
                        subtitle = stringResource(R.string.reduce_animation_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = reduceAnimation,
                                onCheckedChange = AppSettings::setReduceAnimation,
                            )
                        },
                        onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
                    )
                }
                val reduceDynamicBlurTitle = stringResource(R.string.reduce_dynamic_blur)
                row(reduceDynamicBlurTitle, "blur", "performance") {
                    SettingsRow(
                        icon = CosBeatsIcons.BlurOff,
                        title = reduceDynamicBlurTitle,
                        subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = reduceDynamicBlur,
                                onCheckedChange = AppSettings::setReduceDynamicBlur,
                            )
                        },
                        onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
                    )
                }
                val disableBlendEffectsTitle = stringResource(R.string.disable_blend_effects)
                row(disableBlendEffectsTitle, "blend", "blending", "colour", "color", "tint", "player", "menu") {
                    SettingsRow(
                        icon = CosBeatsIcons.Gradient,
                        title = disableBlendEffectsTitle,
                        subtitle = stringResource(R.string.disable_blend_effects_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = disableBlendEffects,
                                onCheckedChange = AppSettings::setDisableBlendEffects,
                            )
                        },
                        onClick = { AppSettings.setDisableBlendEffects(!disableBlendEffects) },
                    )
                }
                val liquidGlassTitle = stringResource(R.string.liquid_glass)
                row(liquidGlassTitle, "glass", "blur") {
                    SettingsRow(
                        icon = CosBeatsIcons.AutoAwesome,
                        title = liquidGlassTitle,
                        subtitle = stringResource(
                            if (liquidGlassSupported) {
                                R.string.liquid_glass_subtitle
                            } else {
                                R.string.liquid_glass_unavailable
                            },
                        ),
                        enabled = liquidGlassSupported,
                        trailing = {
                            IosSwitch(
                                checked = liquidGlass,
                                onCheckedChange = AppSettings::setLiquidGlass,
                                enabled = liquidGlassSupported,
                            )
                        },
                        onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
                    )
                }
                // One line each, and only while Liquid Glass is on: they qualify
                // the glass rather than standing on their own. Progressive Blur
                // has its own switch because it costs frames of its own. Reduce
                // dynamic blur turns it off.
                if (liquidGlass && liquidGlassSupported) {
                    val glassPerformanceTitle = stringResource(R.string.glass_performance)
                    row(glassPerformanceTitle, "glass", "performance", "refraction", "frosted", "lag", divided = false) {
                        SettingsSubRow(
                            title = glassPerformanceTitle,
                            checked = glassPerformance,
                            onCheckedChange = AppSettings::setGlassPerformance,
                        )
                    }
                    val progressiveBlurTitle = stringResource(R.string.progressive_blur)
                    row(progressiveBlurTitle, "blur", "status bar", "top", divided = false) {
                        SettingsSubRow(
                            title = progressiveBlurTitle,
                            checked = progressiveBlur,
                            onCheckedChange = AppSettings::setProgressiveBlur,
                        )
                    }
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.performance),
                showHeaderInPage = true,
            ) {
                val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
                row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
                    SettingsRow(
                        icon = CosBeatsIcons.Performance,
                        title = highPerformanceModeTitle,
                        subtitle = if (highPerformanceMode) {
                            stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                        } else {
                            stringResource(R.string.high_performance_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = highPerformanceMode,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        showPerformanceWarning = true
                                    } else {
                                        AppSettings.setHighPerformanceMode(false)
                                    }
                                },
                            )
                        },
                        onClick = {
                            if (highPerformanceMode) {
                                AppSettings.setHighPerformanceMode(false)
                            } else {
                                showPerformanceWarning = true
                            }
                        },
                    )
                }
                if (highPerformanceMode) {
                    val refreshRateTitle = stringResource(R.string.refresh_rate)
                    row(refreshRateTitle, "hz", "frame rate") {
                        SettingsRow(
                            icon = CosBeatsIcons.FrameRate,
                            title = refreshRateTitle,
                        )
                        SegmentedControl(
                            options = supportedRefreshRates.map { "$it Hz" },
                            selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                            onSelect = { index ->
                                AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                            },
                            modifier = Modifier.padding(
                                start = TEXT_INSET,
                                end = ROW_INSET,
                                bottom = 14.dp,
                            ),
                        )
                    }
                }
            }
        }

        if (shows(SettingsCategory.LIBRARY_AND_DOWNLOADS)) {
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.on_device),
                showHeaderInPage = true,
            ) {
                val localMusicFolderTitle = stringResource(R.string.local_music_folder)
                row(localMusicFolderTitle, "folder", "offline", "files", "library") {
                    SettingsRow(
                        icon = CosBeatsIcons.Folder,
                        title = localMusicFolderTitle,
                        subtitle = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                            ?: stringResource(R.string.all_audio_folders),
                        onClick = { localMusicFolderPicker.launch(null) },
                    )
                }
                if (localMusicFolderUri.isNotBlank()) {
                    val useAllAudioFoldersTitle = stringResource(R.string.use_all_audio_folders)
                    row(useAllAudioFoldersTitle, "folder") {
                        SettingsRow(
                            icon = CosBeatsIcons.LibraryMusic,
                            title = useAllAudioFoldersTitle,
                            subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                            onClick = { AppSettings.setLocalMusicFolderUri("") },
                        )
                    }
                }
                val filterNonMusicAudioTitle = stringResource(R.string.filter_non_music_audio)
                row(filterNonMusicAudioTitle, "podcast", "recording") {
                    SettingsRow(
                        icon = CosBeatsIcons.FilterAlt,
                        title = filterNonMusicAudioTitle,
                        subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = filterNonMusicAudio,
                                onCheckedChange = AppSettings::setFilterNonMusicAudio,
                            )
                        },
                        onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.network_folders),
                showHeaderInPage = true,
            ) {
                val webdavTitle = stringResource(R.string.webdav)
                row(webdavTitle, "server", "sources", "network", "nas", "nextcloud") {
                    SettingsRow(
                        icon = CosBeatsIcons.Cloud,
                        title = webdavTitle,
                        subtitle = webdavUrl.ifBlank { stringResource(R.string.webdav_not_configured) },
                        onClick = onEditWebDav,
                    )
                }
                val smbTitle = stringResource(R.string.smb)
                row(smbTitle, "server", "sources", "network", "nas", "windows") {
                    SettingsRow(
                        icon = CosBeatsIcons.Dns,
                        title = smbTitle,
                        subtitle = if (smbHost.isBlank() || smbShare.isBlank()) {
                            stringResource(R.string.smb_not_configured)
                        } else {
                            "$smbHost/$smbShare"
                        },
                        onClick = onEditSmb,
                    )
                }
            }

            val cacheUnlimited = cacheLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
            // The slider's last stop, one step past the largest fixed size, is
            // "Unlimited" — see [AppSettings.setAudioCacheLimitBytes].
            val cacheLimitMb = if (cacheUnlimited) CACHE_UNLIMITED_STOP_MB else (cacheLimitBytes / (1024 * 1024)).toInt()
            val unlimitedLabel = stringResource(R.string.song_cache_unlimited)
            val cacheLimitLabel = if (cacheUnlimited) unlimitedLabel else formatCacheSize(cacheLimitMb)
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.downloads_and_storage),
                showHeaderInPage = true,
            ) {
                val showCacheFolderTitle = stringResource(R.string.show_cache_folder)
                row(showCacheFolderTitle, "cache", "cached songs", "library", "folder") {
                    SettingsRow(
                        icon = CosBeatsIcons.Cached,
                        title = showCacheFolderTitle,
                        subtitle = stringResource(R.string.show_cache_folder_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = showCacheFolder,
                                onCheckedChange = AppSettings::setShowCacheFolder,
                            )
                        },
                        onClick = { AppSettings.setShowCacheFolder(!showCacheFolder) },
                    )
                }
                val songCacheLimitTitle = stringResource(R.string.song_cache_limit)
                row(songCacheLimitTitle, "cache", "space", "unlimited") {
                    SliderRow(
                        icon = CosBeatsIcons.Storage,
                        title = songCacheLimitTitle,
                        subtitle = when {
                            cacheUnlimited -> stringResource(R.string.song_cache_unlimited_subtitle)
                            cacheLimitMb > CACHE_WARNING_MB ->
                                stringResource(R.string.song_cache_large_subtitle, cacheLimitLabel)
                            else -> stringResource(R.string.song_cache_limit_subtitle)
                        },
                        value = cacheLimitLabel,
                        sliderValue = cacheLimitMb.toFloat(),
                        onSliderValue = {
                            AppSettings.setAudioCacheLimitBytes(it.roundToInt().toLong() * 1024 * 1024)
                        },
                        valueRange = (AppSettings.DEFAULT_CACHE_LIMIT_BYTES / (1024 * 1024)).toFloat()..
                            CACHE_UNLIMITED_STOP_MB.toFloat(),
                        steps = 19,
                    )
                }
                val clearSongCacheTitle = stringResource(R.string.clear_song_cache)
                row(clearSongCacheTitle, "cache", "free space") {
                    SettingsRow(
                        icon = CosBeatsIcons.DeleteSweep,
                        title = clearSongCacheTitle,
                        subtitle = stringResource(R.string.clear_song_cache_subtitle),
                        onClick = { confirmClearSongCache = true },
                    )
                }
                val deleteDownloadsTitle = stringResource(R.string.delete_downloads)
                row(deleteDownloadsTitle, "cache", "downloads", "free space") {
                    SettingsRow(
                        icon = CosBeatsIcons.Trash,
                        title = deleteDownloadsTitle,
                        subtitle = stringResource(R.string.delete_downloads_subtitle),
                        enabled = downloadedIds.isNotEmpty(),
                        onClick = { if (downloadedIds.isNotEmpty()) confirmDeleteDownloads = true },
                    )
                }
                val clearImageCacheTitle = stringResource(R.string.clear_image_cache)
                row(clearImageCacheTitle, "cache", "artwork", "free space") {
                    SettingsRow(
                        icon = CosBeatsIcons.DeleteSweep,
                        title = clearImageCacheTitle,
                        subtitle = stringResource(R.string.clear_image_cache_subtitle),
                        onClick = {
                            val loader = SingletonImageLoader.get(context)
                            loader.memoryCache?.clear()
                            loader.diskCache?.clear()
                            Toast.makeText(context, appContext.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        }

        if (shows(SettingsCategory.YOUR_DATA)) {
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.listening_history),
                showHeaderInPage = true,
            ) {
                row("ListenBrainz", "scrobbling", "listenbrainz", "account") {
                    SettingsRow(
                        icon = CosBeatsIcons.Cloud,
                        title = "ListenBrainz",
                        subtitle = "Optional scrobbling with your own user token",
                        onClick = onListenBrainz,
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.import_music_group),
                showHeaderInPage = true,
            ) {
                val importMusicTitle = stringResource(R.string.import_music_row)
                row(
                    importMusicTitle,
                    "spotify",
                    "youtube",
                    "playlist",
                    "album",
                    "liked songs",
                    "import music",
                    "library",
                ) {
                    SettingsRow(
                        icon = CosBeatsIcons.LibraryMusic,
                        title = importMusicTitle,
                        subtitle = importMusicStatus ?: stringResource(R.string.import_music_row_subtitle),
                        onClick = onImportMusic,
                    )
                }
            }

            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.backup),
                showHeaderInPage = true,
            ) {
                val exportDataTitle = stringResource(R.string.export_data)
                row(exportDataTitle, "backup", "data", "your data") {
                    SettingsRow(
                        icon = CosBeatsIcons.FileUpload,
                        title = exportDataTitle,
                        subtitle = exportStatus ?: stringResource(R.string.export_data_subtitle),
                        onClick = { exportPicker.launch(Backup.suggestedName()) },
                    )
                }
                val importDataTitle = stringResource(R.string.import_data)
                row(importDataTitle, "backup", "restore", "data", "your data") {
                    SettingsRow(
                        icon = CosBeatsIcons.FileDownload,
                        title = importDataTitle,
                        subtitle = importStatus ?: stringResource(R.string.import_data_subtitle),
                        onClick = { confirmImport = true },
                    )
                }
            }
        }

        if (shows(SettingsCategory.ABOUT_COSBEATS)) {
            // GPL-3.0's Appropriate Legal Notices and the public source offer:
            // the credit, the licence and where the corresponding source
            // lives, reachable from the About CosBeats row or via search.
            SearchableSettingsGroup(search, header = stringResource(R.string.about_cosbeats)) {
                val aboutSourceTitle = stringResource(R.string.about_source_code)
                row(aboutSourceTitle, "github", "repository", "source", "gpl", "open source") {
                    SettingsRow(
                        icon = CosBeatsIcons.Open,
                        title = aboutSourceTitle,
                        subtitle = stringResource(R.string.about_source_code_subtitle),
                        onClick = { openExternalLink(context, AppLinks.SOURCE) },
                    )
                }
                val aboutLicenseTitle = stringResource(R.string.about_license)
                row(
                    aboutLicenseTitle,
                    "gnu",
                    "gpl",
                    "license",
                    "licence",
                    "copyright",
                    "credit",
                    "credits",
                    "bitchord",
                    "third-party",
                    "notices",
                ) {
                    SettingsRow(
                        icon = CosBeatsIcons.File,
                        title = aboutLicenseTitle,
                        subtitle = stringResource(R.string.about_license_subtitle),
                        onClick = { showAbout = true },
                    )
                }
                val aboutPrivacyTitle = stringResource(R.string.about_privacy)
                row(aboutPrivacyTitle, "privacy", "policy", "data", "tracking") {
                    SettingsRow(
                        icon = CosBeatsIcons.YourData,
                        title = aboutPrivacyTitle,
                        subtitle = stringResource(R.string.about_privacy_subtitle),
                        onClick = { openExternalLink(context, AppLinks.PRIVACY) },
                    )
                }
            }
        }

        // Read after every group above has had its turn at the query, which is
        // what makes this an accurate "nothing here" rather than a guess.
        if (searching && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
        }

        // The version line is the main page's colophon; licence and credits
        // live on the About CosBeats sub-page and in its offline dialog.
        if (section == null && searchQuery.isBlank()) {
            Text(
                text = "CosBeats $version",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 8.dp),
            )
        } else if (section == SettingsCategory.ABOUT_COSBEATS) {
            val originCredit = stringResource(R.string.based_on_bitchord)
            val iconCredit = stringResource(R.string.solar_icons_credit)
            Text(
                text = buildAnnotatedString {
                    append("CosBeats $version · GPL-3.0\n")
                    append(originCredit)
                    append("\n")
                    append(iconCredit)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 8.dp),
            )
        }
    }

    // GPL-3.0's Appropriate Legal Notices, reachable from the License & credits
    // row: copyright, origin, licence terms and the warranty disclaimer. Shown
    // in the dialog itself so the legal text stays readable offline.
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text(stringResource(R.string.about_version, version)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.about_copyright),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.about_origin),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.about_gpl_notice),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.about_gpl_warranty),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.about_view_gpl_license),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable { openExternalLink(context, AppLinks.LICENSE) }
                            .padding(vertical = 2.dp),
                    )
                    Text(
                        text = stringResource(R.string.solar_icons_credit),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.close))
                }
            },
            dismissButton = {
                TextButton(onClick = { openExternalLink(context, AppLinks.NOTICES) }) {
                    Text(stringResource(R.string.about_third_party_notices))
                }
            },
        )
    }

    // Everything in the Cached songs folder goes with it, so say so first.
    if (confirmClearSongCache) {
        AlertDialog(
            onDismissRequest = { confirmClearSongCache = false },
            title = { Text(stringResource(R.string.clear_song_cache_title)) },
            text = { Text(stringResource(R.string.clear_song_cache_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearSongCache = false
                    AudioCache.clear {
                        Toast.makeText(context, appContext.getString(R.string.song_cache_cleared), Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearSongCache = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmDeleteDownloads) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDownloads = false },
            title = { Text(stringResource(R.string.delete_downloads_confirm_title)) },
            text = { Text(stringResource(R.string.delete_downloads_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteDownloads = false
                    backupScope.launch {
                        Downloads.removeAll()
                        Toast.makeText(
                            context,
                            appContext.getString(R.string.downloads_deleted),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDownloads = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Asked before the picker opens rather than after a file is chosen: the
    // thing being confirmed is that this device's own history is about to be
    // thrown away, and that is true whichever file gets picked.
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.import_backup_title)) },
            text = {
                Text(stringResource(R.string.import_backup_warning))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                }) {
                    Text(stringResource(R.string.choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceWarning) {
        AlertDialog(
            onDismissRequest = { showPerformanceWarning = false },
            title = { Text(stringResource(R.string.high_performance_before_enabling)) },
            text = { Text(stringResource(R.string.high_performance_battery_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceWarning = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        val settingsIntent = intent.takeIf {
                            it.resolveActivity(context.packageManager) != null
                        } ?: Intent(Settings.ACTION_SETTINGS)
                        batterySettingsLauncher.launch(settingsIntent)
                    },
                ) {
                    Text(stringResource(R.string.open_battery_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceWarning = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceConfirmation) {
        AlertDialog(
            onDismissRequest = { showPerformanceConfirmation = false },
            title = { Text(stringResource(R.string.enable_high_performance_title)) },
            text = { Text(stringResource(R.string.enable_high_performance_confirmation)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceConfirmation = false
                        AppSettings.setHighPerformanceMode(true)
                    },
                ) {
                    Text(stringResource(R.string.enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceConfirmation = false }) {
                    Text(stringResource(R.string.not_yet))
                }
            },
        )
    }
}

/** "3 months of listening" — the unit a backup is actually measured in. */
private fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
private fun PlayerTheme.localizedLabel(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default
        PlayerTheme.LEGACY -> R.string.player_theme_legacy
        PlayerTheme.SIMPLE -> R.string.player_theme_simple
    },
)

@Composable
private fun AppFont.localizedLabel(): String = stringResource(
    when (this) {
        AppFont.MANROPE -> R.string.font_manrope
        AppFont.GEIST -> R.string.font_geist
    },
)

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/**
 * Opens a web address outside the app. Used by the About rows (source code,
 * privacy policy) and the third-party notices button; a device without a
 * browser gets a toast rather than a crash.
 */
internal fun openExternalLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.about_link_failed), Toast.LENGTH_SHORT).show()
    }
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
private const val CACHE_WARNING_MB = 2048

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
private const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" — whichever reads more naturally at that size. */
private fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 *
 * Only the touches that would change something are taken, so the page still
 * scrolls when a swipe starts on one of these rows: the press and the
 * release (no ripple, no click, no switch flip) and a sideways drag (no
 * slider). A vertical drag is left alone, and the list's scrolling still
 * starts from a press that was taken, so it scrolls as from any other row.
 */
@Composable
private fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (bypassed) 0.38f else 1f, label = "bypassed")
    // A Column, not a Box: a row can be several stacked pieces (a title row
    // and its control), and a Box would draw them over one another.
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
private val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
private fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
private fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

// ---- Building blocks --------------------------------------------------------

internal val GroupShape = RoundedCornerShape(14.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_GAP = 14.dp

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * What is typed into the field under the Settings title, and whether anything
 * on the screen has answered to it.
 *
 * A blank query matches everything, so the screen with the field untouched is
 * the screen as it was before there was a field. Rows ask [matches] as they
 * are composed; the empty state at the foot of the list reads [anyMatch] after
 * every group has had its turn, which is why this is made fresh on each pass
 * rather than remembered.
 */
private class SettingsSearch(
    query: String,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
) {
    // Trimmed, because a trailing space is a typo rather than a search for
    // something ending in one — and on a phone keyboard it is one keystroke
    // away from every word typed.
    private val needle = query.trim()

    var anyMatch = false
        private set

    fun matches(vararg keywords: String?): Boolean {
        val hit = needle.isEmpty() ||
            keywords.any { it?.contains(needle, ignoreCase = true) == true }
        if (hit) anyMatch = true
        return hit
    }
}

/** Collects the rows of one group that survived the search. */
private class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
) {
    class Entry(val divided: Boolean, val content: @Composable () -> Unit)

    val entries = mutableListOf<Entry>()

    /**
     * One searchable setting. [keywords] is everything somebody might type
     * looking for it: its title at least, plus whatever its subtitle or the
     * controls under it say that the title doesn't — "Spotify", say, for the
     * canvas link that lives under Animated cover art.
     *
     * [divided] is false for the rows drawn as part of the row above them
     * rather than as settings in their own right, so they keep hugging their
     * parent when both survive the filter.
     */
    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        // The header counts for every row beneath it: searching "playback"
        // should turn up the playback group entire, not nothing at all.
        if (search.matches(header, *keywords)) entries += Entry(divided, content)
    }
}

/**
 * A [SettingsGroup] whose rows are filtered by the search field, and which
 * takes itself off the screen when none of them are left. Dividers fall
 * between the rows that survived rather than around the gaps left by the ones
 * that didn't, so a filtered card is indistinguishable from a hand-written one.
 *
 * Inline so [content] is not a restartable lambda of its own. It only collects
 * rows into [SettingsGroupScope.entries], and drawing them happens here: as its
 * own recompose scope, a setting it reads — Automix hiding the crossfade
 * slider, say — re-ran it alone, filling a list nothing redrew, and the row
 * only came or went whenever something else recomposed the screen.
 */
@Composable
private inline fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 26.dp,
    /** Keep the card header on a category page instead of letting the page title stand in for it. */
    showHeaderInPage: Boolean = false,
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val scope = SettingsGroupScope(search, header)
    scope.content()
    if (scope.entries.isEmpty()) return
    // A category's page is titled by its large heading; the header over its
    // first card would only say the same word again. Later cards keep their
    // own headers — see [showHeaderInPage].
    val inPageHeader = header != null && search.inPage && !showHeaderInPage
    SettingsGroup(
        header = header.takeUnless { inPageHeader },
        footer = footer,
        topSpacing = if (inPageHeader) 0.dp else topSpacing,
    ) {
        scope.entries.forEachIndexed { index, entry ->
            when {
                index > 0 && entry.divided -> RowDivider()
                // An undivided row is drawn tight to the top because something
                // it belongs to is usually above it. Filtered down to itself it
                // has nothing to sit under, so it is given that room back.
                index == 0 && !entry.divided -> Spacer(Modifier.height(10.dp))
            }
            entry.content()
        }
    }
}

/**
 * The main Settings page's local profile card. It only displays the profile;
 * tapping it hands off to the editor alert hosted at the activity root.
 */
@Composable
private fun ProfileCard(
    profile: UserProfileState,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(
            model = profile.avatarFile,
            name = profile.name,
            size = 52.dp,
        )
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Text(
                text = profile.name.ifBlank { stringResource(R.string.profile_add_name) },
                style = MaterialTheme.typography.bodyLarge,
                color = if (profile.name.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.profile_settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Spacer(Modifier.width(12.dp))
        Chevron()
    }
}

/**
 * The large heading a Settings page leads with, under the bar's own small one —
 * the main page's "Settings", and every page opened from it.
 */
@Composable
internal fun SettingsPageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
    )
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon. Exactly one of it and [icon] is expected; the painter
 * wins where both are given.
 *
 * [iconContent] takes the glyph's place outright — a row's own artwork —
 * and wins over both.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(start = ROW_INSET, end = ROW_INSET, top = 0.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        CosBeatsIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
    )
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            colors = colors,
            // Bare track: the step ticks and the end-stop dot are noise when the
            // value is already spelled out on the line above.
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** A centered, accent-coloured destructive action with no glyph. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states —
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PillSegmentedControl(options, selectedIndex, onSelect, modifier, enabled)
}

// ---- Pages ------------------------------------------------------------------

/**
 * The pages Settings is divided into. The home page lists them in two groups:
 * Listening first, then App & library.
 */
enum class SettingsCategory(@param:StringRes val title: Int, @param:StringRes val subtitle: Int) {
    PLAYBACK(R.string.playback, R.string.playback_home_subtitle),
    ADVANCED_AUDIO(R.string.advanced_audio, R.string.advanced_audio_subtitle),
    APPEARANCE(R.string.appearance, R.string.appearance_home_subtitle),
    LIBRARY_AND_DOWNLOADS(R.string.library_and_downloads, R.string.library_and_downloads_subtitle),
    YOUR_DATA(R.string.your_data, R.string.your_data_subtitle),
    ABOUT_COSBEATS(R.string.about_cosbeats, R.string.about_cosbeats_subtitle),
    ;

    val icon: ImageVector
        get() = when (this) {
            PLAYBACK -> CosBeatsIcons.PlayCircle
            ADVANCED_AUDIO -> CosBeatsIcons.Usb
            APPEARANCE -> CosBeatsIcons.Appearance
            LIBRARY_AND_DOWNLOADS -> CosBeatsIcons.LibraryMusic
            YOUR_DATA -> CosBeatsIcons.YourData
            ABOUT_COSBEATS -> CosBeatsIcons.Info
        }
}

/** The settings whose options are a page of their own — see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    BIT_PERFECT(R.string.bit_perfect_output),
    APP_ICON(R.string.app_icon),
}

/**
 * One of [SettingsChoiceKind]'s settings as a page: its options in a card,
 * the one in force ticked, and what the choice is about in the footer. A pick
 * is saved at once and [onChosen] then leaves the page, as the drawer this
 * replaces closed on one.
 */
@Composable
fun SettingsChoicePage(
    choice: SettingsChoiceKind,
    onChosen: () -> Unit,
    /** Asks before a bit-perfect mode is turned on — see [SettingsScreen]. */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(choice.title))
        when (choice) {
            SettingsChoiceKind.AUDIO_QUALITY_WIFI, SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> {
                val wifi = choice == SettingsChoiceKind.AUDIO_QUALITY_WIFI
                val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
                val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
                ChoiceGroup(
                    // Best first — the option most people want shouldn't be last.
                    options = listOf(AudioQuality.HIGH, AudioQuality.MEDIUM, AudioQuality.LOW),
                    selected = if (wifi) wifiQuality else cellularQuality,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_hourly, it.detail, it.hourly) },
                    footer = buildString {
                        append(
                            stringResource(
                                R.string.audio_quality_connection,
                                stringResource(if (wifi) R.string.wifi else R.string.mobile_data).lowercase(Locale.getDefault()),
                            ),
                        )
                    },
                ) { quality ->
                    // Writes the one ceiling being edited and nothing else —
                    // which sources a rung consults is read per stream off the
                    // connection in force; see [AudioQuality.permits].
                    if (wifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.BIT_PERFECT -> {
                val selected by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = BitPerfectMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.bit_perfect_sheet_warning),
                    enabled = { it.isSupported },
                ) { mode ->
                    onChosen()
                    // Leaving the mode needs no warning; entering it hands
                    // volume to the DAC, at full scale.
                    if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode) else onConfirmBitPerfect(mode)
                }
            }

            SettingsChoiceKind.APP_ICON -> {
                val context = LocalContext.current
                val haptics = LocalHapticFeedback.current
                val selectedIcon = AppIcon.current(context)
                SettingsGroup(topSpacing = 0.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppIcon.entries.chunked(3).forEach { rowOptions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowOptions.forEach { option ->
                                    val selected = option == selectedIcon
                                    val ring = if (selected) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        Color.Transparent
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                AppIcon.apply(context, option)
                                                onChosen()
                                            }
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(RoundedCornerShape(24.dp))
                                                .border(2.dp, ring, RoundedCornerShape(24.dp))
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    android.widget.ImageView(ctx).apply {
                                                        setImageResource(option.iconRes)
                                                        contentDescription = ctx.getString(option.labelRes)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(20.dp)),
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = stringResource(option.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onBackground
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                repeat(3 - rowOptions.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * A card of options, one of them ticked: the body of every choice page. A
 * label and a dimmer line under it per option; [enabled] greys out the ones
 * this device can't take.
 */
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    footer: String?,
    detail: (@Composable (T) -> String)? = null,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Every page it is the body of leads with its large heading — see
    // [SettingsPageTitle], whose own bottom padding is all the room it needs.
    SettingsGroup(footer = footer, topSpacing = 0.dp) {
        options.forEachIndexed { index, option ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = ROW_INSET),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            val available = enabled(option)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = available) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                    .alpha(if (available) 1f else 0.45f)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = ROW_INSET, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    detail?.let {
                        Text(
                            text = it(option),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (option == selected) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        CosBeatsIcons.Check,
                        contentDescription = stringResource(R.string.selected_label),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
