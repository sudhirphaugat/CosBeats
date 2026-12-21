/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cosbeats.music.R
import com.cosbeats.music.data.importing.ImportCollectionKind
import com.cosbeats.music.data.importing.ImportCollectionResult
import com.cosbeats.music.data.importing.ImportJob
import com.cosbeats.music.data.importing.ImportJobState
import com.cosbeats.music.data.importing.ImportJobStore
import com.cosbeats.music.data.importing.ImportLinkParser
import com.cosbeats.music.data.importing.ImportManager
import com.cosbeats.music.data.importing.ImportMatchState
import com.cosbeats.music.data.importing.ImportProvider
import com.cosbeats.music.data.importing.ImportTrackResult
import com.cosbeats.music.data.library.LocalLibrary
import com.cosbeats.music.data.library.LocalPlaylist
import com.cosbeats.music.ui.icons.CosBeatsIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The one import surface, reached from Library, Settings → Your Data and the
 * share sheet. It talks to [ImportJobStore] and [ImportManager]; the long work
 * happens in the background worker, so leaving and returning finds the same
 * job and the same review choices.
 */
@Composable
fun ImportScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    initialText: String? = null,
    onOpenPlaylist: (LocalPlaylist) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val jobs by ImportJobStore.jobs.collectAsStateWithLifecycle()
    val localPlaylists by LocalLibrary.playlists.collectAsStateWithLifecycle()

    var selectedJobId by rememberSaveable { mutableStateOf<String?>(null) }
    var autoOpened by rememberSaveable { mutableStateOf(false) }
    var linkText by rememberSaveable { mutableStateOf(initialText.orEmpty()) }
    var linkError by rememberSaveable { mutableStateOf<String?>(null) }
    var startError by rememberSaveable { mutableStateOf<String?>(null) }
    var autoStarted by rememberSaveable { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }

    fun startLink(text: String) {
        val parsed = ImportLinkParser.parse(text)
        if (parsed == null) {
            linkError = "invalid"
            return
        }
        linkError = null
        startError = null
        starting = true
        scope.launch {
            ImportManager.startLink(context, text).fold(
                onSuccess = { job ->
                    selectedJobId = job.id
                    linkText = ""
                    starting = false
                },
                onFailure = { error ->
                    startError = error.message ?: "Import failed"
                    starting = false
                },
            )
        }
    }

    LaunchedEffect(initialText) {
        val text = initialText?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (!autoStarted) {
            autoStarted = true
            linkText = text
            startLink(text)
        }
    }

    // Coming back to the importer with a running or reviewable job open should
    // land on that job rather than making the user find it in the list again.
    // Runs once per visit; pressing "All imports" sets a null selection and
    // stays on the list because the jobs list itself does not change.
    LaunchedEffect(Unit) {
        if (selectedJobId == null && !autoOpened) {
            autoOpened = true
            jobs.firstOrNull { it.isRunning || it.state == ImportJobState.READY || it.state == ImportJobState.IMPORTED }
                ?.let { selectedJobId = it.id }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        startError = null
        starting = true
        scope.launch {
            ImportManager.startFile(context, uri).fold(
                onSuccess = { job ->
                    selectedJobId = job.id
                    starting = false
                },
                onFailure = { error ->
                    startError = error.message ?: "Couldn't open that file"
                    starting = false
                },
            )
        }
    }

    val selected = selectedJobId?.let { id -> jobs.firstOrNull { it.id == id } }

    if (selected != null) {
        ImportJobDetail(
            job = selected,
            localPlaylists = localPlaylists,
            contentPadding = contentPadding,
            modifier = modifier,
            onBack = { selectedJobId = null },
            onOpenPlaylist = onOpenPlaylist,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { SettingsPageTitle(stringResource(R.string.import_music_title)) }

        item(key = "link") {
            ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = stringResource(R.string.import_link_section),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.import_link_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = linkText,
                    onValueChange = {
                        linkText = it
                        linkError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.import_link_placeholder)) },
                    singleLine = true,
                    isError = linkError != null,
                    leadingIcon = { Icon(CosBeatsIcons.Link, contentDescription = null) },
                )
                if (linkError != null) {
                    Text(
                        text = stringResource(R.string.import_link_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { startLink(linkText) },
                    enabled = linkText.isNotBlank() && !starting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (starting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.import_link_button))
                }
            }
        }

        item(key = "file") {
            ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = stringResource(R.string.import_file_section),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.import_file_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        // Export files arrive with wildly different MIME types
                        // depending on the browser and file manager (ZIP, CSV,
                        // JSON, sometimes octet-stream). Show every document and
                        // let the parser identify the contents instead.
                        filePicker.launch(arrayOf("*/*"))
                    },
                    enabled = !starting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(CosBeatsIcons.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.import_choose_file))
                }
            }
        }

        if (startError != null) {
            item(key = "start-error") {
                Text(
                    text = stringResource(R.string.import_start_failed, startError.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        item(key = "help") {
            ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        CosBeatsIcons.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.import_help_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                HelpLine(stringResource(R.string.import_help_spotify))
                HelpLine(stringResource(R.string.import_help_youtube))
                HelpLine(stringResource(R.string.import_help_files))
            }
        }

        if (jobs.isNotEmpty()) {
            val running = jobs.filter {
                it.isRunning || it.state == ImportJobState.READY || it.state == ImportJobState.FAILED
            }
            val recent = jobs.filterNot { it in running }
            if (running.isNotEmpty()) {
                item(key = "running-header") { ImportGroupHeader(stringResource(R.string.import_in_progress)) }
                items(running, key = { "run-${it.id}" }) { job ->
                    ImportJobCard(
                        job = job,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onClick = {
                            if (job.state == ImportJobState.FAILED) {
                                // A failed job opens its detail, where the error
                                // and retry button live.
                                selectedJobId = job.id
                            } else {
                                selectedJobId = job.id
                            }
                        },
                        onCancel = {
                            scope.launch(Dispatchers.IO) { ImportManager.cancel(context, job.id) }
                        },
                        onRemove = {
                            scope.launch(Dispatchers.IO) { ImportManager.forget(context, job.id) }
                        },
                    )
                }
            }
            if (recent.isNotEmpty()) {
                item(key = "recent-header") { ImportGroupHeader(stringResource(R.string.import_recent)) }
                items(recent, key = { "recent-${it.id}" }) { job ->
                    ImportJobCard(
                        job = job,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onClick = { selectedJobId = job.id },
                        onCancel = null,
                        onRemove = {
                            scope.launch(Dispatchers.IO) { ImportManager.forget(context, job.id) }
                        },
                    )
                }
            }
        } else {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.import_no_jobs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "bottom-space") { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ImportJobDetail(
    job: ImportJob,
    localPlaylists: List<LocalPlaylist>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenPlaylist: (LocalPlaylist) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickerTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var confirmExisting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    fun commit(updateExisting: Boolean) {
        saving = true
        saveError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ImportManager.confirm(context, job.id, updateExisting)
            }
            result.onFailure { error ->
                saveError = error.message ?: "Couldn't save import"
                saving = false
            }.onSuccess {
                saving = false
                confirmExisting = false
            }
        }
    }

    val existingKeys = remember(localPlaylists) {
        localPlaylists.mapNotNullTo(HashSet()) { it.sourceKey }
    }
    val existingSource = job.results.any { result ->
        result.included && result.collection.sourceKey in existingKeys
    }
    val includedCollections = job.results.filter { it.included }
    val includedTracks = includedCollections.sumOf { result ->
        result.tracks.count { it.included && it.selected != null }
    }
    val allTracks = job.results.flatMap { it.tracks }
    val matched = allTracks.count { it.state == ImportMatchState.MATCHED }
    val review = allTracks.count { it.state == ImportMatchState.REVIEW }
    val notFound = allTracks.count { it.state == ImportMatchState.NOT_FOUND }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "back") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 8.dp, top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(CosBeatsIcons.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.import_review_back), style = MaterialTheme.typography.labelLarge)
            }
        }
        item(key = "heading") {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = if (job.state == ImportJobState.IMPORTED) {
                        stringResource(R.string.import_added_title)
                    } else {
                        stringResource(R.string.import_review_heading)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = job.results.firstOrNull()?.collection?.title
                        ?: job.inputFileName
                        ?: stringResource(R.string.import_music_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (job.state) {
            ImportJobState.QUEUED, ImportJobState.READING, ImportJobState.MATCHING -> item(key = "progress") {
                ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = job.message.ifBlank { stringResource(R.string.import_queued) },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (job.progressTotal > 0) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { job.progressFraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) { ImportManager.cancel(context, job.id) }
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.import_cancel_import))
                    }
                }
            }

            ImportJobState.FAILED -> item(key = "failed") {
                ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            CosBeatsIcons.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = job.error ?: job.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                        TextButton(onClick = {
                            scope.launch(Dispatchers.IO) { ImportManager.forget(context, job.id) }
                            onBack()
                        }) {
                            Text(stringResource(R.string.import_remove))
                        }
                        Button(onClick = {
                            scope.launch(Dispatchers.IO) { ImportManager.retry(context, job.id) }
                        }) {
                            Text(stringResource(R.string.import_retry))
                        }
                    }
                }
            }

            ImportJobState.CANCELLED -> item(key = "cancelled") {
                ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = stringResource(R.string.import_cancelled),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                        TextButton(onClick = {
                            scope.launch(Dispatchers.IO) { ImportManager.forget(context, job.id) }
                            onBack()
                        }) {
                            Text(stringResource(R.string.import_remove))
                        }
                        OutlinedButton(onClick = {
                            scope.launch(Dispatchers.IO) { ImportManager.retry(context, job.id) }
                        }) {
                            Text(stringResource(R.string.import_retry))
                        }
                    }
                }
            }

            ImportJobState.READY -> {
                item(key = "summary") {
                    ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        if (job.state == ImportJobState.READY) {
                            Text(
                                text = stringResource(R.string.import_job_ready_summary, matched, review, notFound),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.import_review_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            job.results.forEach { result ->
                                result.collection.partialReason?.let { reason ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.import_partial_warning, reason),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                            if (notFound > 0) {
                                Spacer(Modifier.height(4.dp))
                                TextButton(
                                    onClick = {
                                        scope.launch(Dispatchers.IO) { ImportManager.retry(context, job.id) }
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Text(stringResource(R.string.import_retry))
                                }
                            }
                        }
                    }
                }
                job.results.forEachIndexed { collectionIndex, result ->
                    item(key = "collection-$collectionIndex") {
                        CollectionHeader(
                            result = result,
                            collectionIndex = collectionIndex,
                            onToggle = { included ->
                                scope.launch(Dispatchers.IO) {
                                    ImportManager.setCollectionIncluded(job.id, collectionIndex, included)
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    itemsIndexed(
                        result.tracks,
                        key = { trackIndex, track -> "track-$collectionIndex-$trackIndex-${track.track.videoId ?: track.track.title}" },
                    ) { trackIndex, track ->
                        TrackReviewRow(
                            result = result,
                            track = track,
                            collectionIndex = collectionIndex,
                            trackIndex = trackIndex,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onToggle = { included ->
                                scope.launch(Dispatchers.IO) {
                                    ImportManager.setTrackIncluded(job.id, collectionIndex, trackIndex, included)
                                }
                            },
                            onPick = { pickerTarget = collectionIndex to trackIndex },
                        )
                    }
                }
                if (saveError != null) {
                    item(key = "save-error") {
                        Text(
                            text = stringResource(R.string.import_save_failed, saveError.orEmpty()),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
                item(key = "save") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(
                            text = stringResource(R.string.import_job_tracks, includedTracks, allTracks.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        Button(
                            onClick = {
                                if (existingSource) confirmExisting = true else commit(updateExisting = true)
                            },
                            enabled = includedTracks > 0 && !saving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.import_add_to_library))
                        }
                    }
                }
            }

            ImportJobState.IMPORTED -> {
                item(key = "imported") {
                    ImportCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        val saved = job.savedPlaylistIds.mapNotNull { id ->
                            localPlaylists.firstOrNull { it.id == id }
                        }
                        Text(
                            text = stringResource(
                                R.string.import_added_summary,
                                saved.sumOf { it.songs.size },
                                saved.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        saved.forEach { playlist ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenPlaylist(playlist) }
                                    .padding(vertical = 8.dp),
                            ) {
                                Icon(
                                    if (playlist.kind == com.cosbeats.music.data.library.LibraryCollectionKind.ALBUM) {
                                        CosBeatsIcons.Album
                                    } else {
                                        CosBeatsIcons.LibraryMusic
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = playlist.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.import_open_collection),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                            TextButton(onClick = {
                                scope.launch(Dispatchers.IO) { ImportManager.forget(context, job.id) }
                                onBack()
                            }) {
                                Text(stringResource(R.string.import_remove))
                            }
                            Button(onClick = onBack) { Text(stringResource(R.string.import_done)) }
                        }
                    }
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
    }

    // Per-track alternatives. The renderer is stateless; the picker edits the
    // job copy in the shared store, which the screen collects again.
    val picker = pickerTarget?.let { (ci, ti) ->
        val result = job.results.getOrNull(ci)
        val track = result?.tracks?.getOrNull(ti)
        if (result != null && track != null) Triple(ci, ti, track) else null
    }
    if (picker != null) {
        val (ci, ti, track) = picker
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            title = { Text(stringResource(R.string.import_choose_candidate_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(R.string.import_choose_candidate_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    if (track.candidates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.import_no_candidates),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    track.candidates.forEachIndexed { index, candidate ->
                        val chosen = index == 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (chosen) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch(Dispatchers.IO) {
                                        ImportManager.chooseCandidate(job.id, ci, ti, index)
                                    }
                                    pickerTarget = null
                                },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(candidate.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = listOfNotNull(
                                            candidate.artist.takeIf { it.isNotBlank() },
                                            candidate.durationText,
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (chosen) {
                                    Icon(
                                        CosBeatsIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerTarget = null }) {
                    Text(stringResource(R.string.import_done))
                }
            },
        )
    }

    if (confirmExisting) {
        AlertDialog(
            onDismissRequest = { confirmExisting = false },
            title = { Text(stringResource(R.string.import_update_title)) },
            text = { Text(stringResource(R.string.import_update_message)) },
            confirmButton = {
                TextButton(onClick = { commit(updateExisting = true) }) {
                    Text(stringResource(R.string.import_update_existing))
                }
            },
            dismissButton = {
                TextButton(onClick = { commit(updateExisting = false) }) {
                    Text(stringResource(R.string.import_import_as_new))
                }
            },
        )
    }
}

@Composable
private fun CollectionHeader(
    result: ImportCollectionResult,
    collectionIndex: Int,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val collection = result.collection
    ImportCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = result.included,
                onCheckedChange = onToggle,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = collection.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val provider = when (collection.provider) {
                    ImportProvider.SPOTIFY -> stringResource(R.string.import_source_spotify)
                    ImportProvider.YOUTUBE -> stringResource(R.string.import_source_youtube)
                }
                val kind = when (collection.kind) {
                    ImportCollectionKind.ALBUM -> stringResource(R.string.import_kind_album)
                    ImportCollectionKind.PLAYLIST -> stringResource(R.string.import_kind_playlist)
                }
                val counts = stringResource(
                    R.string.import_job_ready_summary,
                    result.matchedCount,
                    result.reviewCount,
                    result.notFoundCount,
                )
                Text(
                    text = "$provider · $kind · $counts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrackReviewRow(
    result: ImportCollectionResult,
    track: ImportTrackResult,
    collectionIndex: Int,
    trackIndex: Int,
    modifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit,
    onPick: () -> Unit,
) {
    val selected = track.selected
    val enabled = result.included
    val canInclude = selected != null
    val status = when {
        selected == null -> stringResource(R.string.import_not_found)
        !result.included || !track.included -> stringResource(R.string.import_skipped)
        track.state == ImportMatchState.MATCHED -> stringResource(R.string.import_matched)
        track.state == ImportMatchState.REVIEW -> stringResource(R.string.import_review)
        else -> stringResource(R.string.import_not_found)
    }
    val statusColor = when {
        selected == null -> MaterialTheme.colorScheme.error
        !result.included || !track.included -> MaterialTheme.colorScheme.onSurfaceVariant
        track.state == ImportMatchState.MATCHED -> MaterialTheme.colorScheme.primary
        track.state == ImportMatchState.REVIEW -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.28f else 0.12f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled && track.candidates.isNotEmpty(), onClick = onPick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
            Checkbox(
                checked = track.included && canInclude,
                onCheckedChange = onToggle,
                enabled = enabled && canInclude,
                modifier = Modifier.size(38.dp),
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (selected?.thumbnailUrl != null) {
                    AsyncImage(
                        model = selected.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        CosBeatsIcons.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.track.title.ifBlank { selected?.title.orEmpty() },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sourceLine = listOfNotNull(
                    track.track.artist.takeIf { it.isNotBlank() },
                    track.track.album?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sourceLine.isNotBlank()) {
                    Text(
                        text = sourceLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (selected != null && (track.state != ImportMatchState.MATCHED ||
                        !selected.title.equals(track.track.title, ignoreCase = true) ||
                        !selected.artist.equals(track.track.artist, ignoreCase = true))
                ) {
                    Text(
                        text = "${selected.title} · ${selected.artist}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                track.note?.takeIf { track.state == ImportMatchState.REVIEW }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
            )
        }
    }
}

@Composable
private fun ImportJobCard(
    job: ImportJob,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCancel: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    val title = job.results.firstOrNull()?.collection?.title
        ?: job.collections.firstOrNull()?.title
        ?: job.inputFileName
        ?: stringResource(R.string.import_music_title)
    val status = jobStatusLine(job)
    ImportCard(modifier = modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when {
                        job.isRunning -> CosBeatsIcons.DownloadSimple
                        job.state == ImportJobState.FAILED -> CosBeatsIcons.ErrorOutline
                        job.state == ImportJobState.READY -> CosBeatsIcons.CheckCircle
                        else -> CosBeatsIcons.LibraryMusic
                    },
                    contentDescription = null,
                    tint = if (job.state == ImportJobState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (job.state == ImportJobState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (job.isRunning && job.progressTotal > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { job.progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (job.isRunning && onCancel != null) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.import_cancel)) }
            } else if (!job.isRunning && onRemove != null) {
                TextButton(onClick = onRemove) { Text(stringResource(R.string.import_remove)) }
            }
        }
    }
}

@Composable
private fun jobStatusLine(job: ImportJob): String = when (job.state) {
    ImportJobState.QUEUED -> stringResource(R.string.import_queued)
    ImportJobState.READING, ImportJobState.MATCHING -> if (job.progressTotal > 0) {
        "${job.message.ifBlank { stringResource(R.string.import_in_progress) }} (${job.progressDone}/${job.progressTotal})"
    } else {
        job.message.ifBlank { stringResource(R.string.import_queued) }
    }
    ImportJobState.READY -> {
        val tracks = job.results.flatMap { it.tracks }
        stringResource(
            R.string.import_job_ready_summary,
            tracks.count { it.state == ImportMatchState.MATCHED },
            tracks.count { it.state == ImportMatchState.REVIEW },
            tracks.count { it.state == ImportMatchState.NOT_FOUND },
        )
    }
    ImportJobState.IMPORTED -> stringResource(R.string.import_added_title)
    ImportJobState.FAILED -> job.error ?: job.message
    ImportJobState.CANCELLED -> stringResource(R.string.import_cancelled)
}

@Composable
private fun ImportCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun ImportGroupHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
    )
}

@Composable
private fun HelpLine(text: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
