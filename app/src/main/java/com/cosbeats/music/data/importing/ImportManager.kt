/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.cosbeats.music.data.library.ImportedCollectionInput
import com.cosbeats.music.data.library.LibraryCollectionKind
import com.cosbeats.music.data.library.LocalLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Relays a tap on an import notification into the composition, the same way
 * MusicLink relays shared links. The activity reads the intent; the importer
 * opens Import music once its navigator exists.
 */
object ImportOpenRequest {
    const val EXTRA_OPEN_IMPORT = "cosbeats.openImport"
    private const val EXTRA_CONSUMED = "cosbeats.openImportConsumed"
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun markIntent(intent: android.content.Intent) {
        intent.putExtra(EXTRA_OPEN_IMPORT, true)
    }

    fun consume(intent: android.content.Intent?): Boolean {
        if (intent == null || intent.getBooleanExtra(EXTRA_CONSUMED, false)) return false
        if (!intent.getBooleanExtra(EXTRA_OPEN_IMPORT, false)) return false
        intent.putExtra(EXTRA_CONSUMED, true)
        _pending.value = true
        return true
    }

    fun handled() {
        _pending.value = false
    }
}

/**
 * Starts, retries, cancels and commits import jobs. WorkManager owns the actual
 * execution; this object is the small transactional layer around it.
 */
object ImportManager {

    fun init(context: Context) {
        ImportJobStore.init(context)
        ImportMatchCacheStore.init(context)
    }

    suspend fun startLink(context: Context, text: String): Result<ImportJob> = withContext(Dispatchers.IO) {
        runCatching {
            require(ImportLinkParser.parse(text) != null) {
                "That doesn't look like a public Spotify playlist/album or YouTube playlist/album link."
            }
            val job = ImportJobStore.createLink(text)
            enqueue(context, job.id)
            job
        }
    }

    suspend fun startFile(context: Context, uri: Uri): Result<ImportJob> = withContext(Dispatchers.IO) {
        runCatching {
            val name = displayName(context, uri)
            // Prefer a persistable document grant and stream the original ZIP
            // in the worker: Takeout archives can be hundreds of megabytes and
            // should not be copied into private storage. Providers that do not
            // support persistable grants fall back to a private copy.
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.isSuccess
            if (persisted) {
                val job = ImportJobStore.createFile(name, uri = uri.toString())
                enqueue(context, job.id)
                return@runCatching job
            }
            val job = ImportJobStore.createFile(name)
            val target = ImportJobStore.inputFile(context, job.id)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Couldn't open that file")
            } catch (t: Throwable) {
                ImportJobStore.remove(context, job.id)
                throw t
            }
            enqueue(context, job.id)
            job
        }
    }

    fun enqueue(context: Context, jobId: String) {
        val request = OneTimeWorkRequestBuilder<ImportWorker>()
            .setInputData(workDataOf(ImportWorker.KEY_JOB_ID to jobId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(jobId)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(uniqueName(jobId), ExistingWorkPolicy.REPLACE, request)
    }

    fun retry(context: Context, jobId: String) {
        val job = ImportJobStore.get(jobId) ?: return
        if (job.state == ImportJobState.IMPORTED) return
        ImportJobStore.update(jobId) {
            it.copy(
                state = ImportJobState.QUEUED,
                error = null,
                message = "Waiting to try again",
                progressDone = 0,
                progressTotal = 0,
                results = emptyList(),
                completedAt = null,
            )
        }
        enqueue(context, jobId)
    }

    fun cancel(context: Context, jobId: String) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(uniqueName(jobId))
        ImportJobStore.update(jobId) {
            if (it.isRunning) {
                it.copy(state = ImportJobState.CANCELLED, message = "Import cancelled", error = null)
            } else {
                it
            }
        }
    }

    fun discard(context: Context, jobId: String) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(uniqueName(jobId))
        ImportJobStore.remove(context, jobId)
    }

    /**
     * Commits the included collections and tracks of a reviewed job. The
     * library write itself happens once inside [LocalLibrary.saveImported].
     */
    fun confirm(context: Context, jobId: String, updateExisting: Boolean): Result<SavedImport> = runCatching {
        val job = ImportJobStore.get(jobId) ?: error("That import is no longer available")
        require(job.state == ImportJobState.READY) { "This import isn't ready to save yet" }
        val inputs = job.results.filter { it.included }.mapNotNull { result ->
            val songs = result.tracks
                .filter { it.included }
                .mapNotNull { it.selected?.toSong() }
            if (songs.isEmpty()) return@mapNotNull null
            ImportedCollectionInput(
                title = result.collection.title,
                kind = when (result.collection.kind) {
                    ImportCollectionKind.ALBUM -> LibraryCollectionKind.ALBUM
                    ImportCollectionKind.PLAYLIST -> LibraryCollectionKind.PLAYLIST
                },
                songs = songs,
                provider = result.collection.provider.name.lowercase(),
                sourceKey = result.collection.sourceKey,
                sourceUrl = result.collection.sourceUrl,
            )
        }
        require(inputs.isNotEmpty()) { "Select at least one matched track to import" }
        val saved = LocalLibrary.saveImported(inputs, updateExisting)
        require(saved.isNotEmpty()) { "Nothing was saved" }
        val savedIds = saved.map { it.id }
        ImportJobStore.update(jobId) {
            it.copy(
                state = ImportJobState.IMPORTED,
                savedPlaylistIds = savedIds,
                message = "Added to your library",
                completedAt = System.currentTimeMillis(),
            )
        }
        ImportJobStore.clearInput(context, jobId)
        SavedImport(saved, updateExisting)
    }

    fun forget(context: Context, jobId: String) {
        ImportJobStore.remove(context, jobId)
    }

    fun setTrackIncluded(jobId: String, collectionIndex: Int, trackIndex: Int, included: Boolean) {
        ImportJobStore.update(jobId) { job ->
            val result = job.results.getOrNull(collectionIndex) ?: return@update job
            val track = result.tracks.getOrNull(trackIndex) ?: return@update job
            if (track.selected == null && included) return@update job
            job.copy(
                results = job.results.toMutableList().also { list ->
                    list[collectionIndex] = result.withTrack(
                        trackIndex,
                        track.copy(included = included),
                    )
                },
            )
        }
    }

    fun setCollectionIncluded(jobId: String, collectionIndex: Int, included: Boolean) {
        ImportJobStore.update(jobId) { job ->
            val result = job.results.getOrNull(collectionIndex) ?: return@update job
            job.copy(
                results = job.results.toMutableList().also { list ->
                    list[collectionIndex] = result.copy(included = included)
                },
            )
        }
    }

    /** Promotes the user's chosen candidate to the first position and marks the row accepted. */
    fun chooseCandidate(jobId: String, collectionIndex: Int, trackIndex: Int, candidateIndex: Int) {
        ImportJobStore.update(jobId) { job ->
            val result = job.results.getOrNull(collectionIndex) ?: return@update job
            val track = result.tracks.getOrNull(trackIndex) ?: return@update job
            val chosen = track.candidates.getOrNull(candidateIndex) ?: return@update job
            val reordered = listOf(chosen) + track.candidates.filterIndexed { index, _ -> index != candidateIndex }
            job.copy(
                results = job.results.toMutableList().also { list ->
                    list[collectionIndex] = result.withTrack(
                        trackIndex,
                        track.copy(
                            candidates = reordered,
                            state = com.cosbeats.music.data.importing.ImportMatchState.MATCHED,
                            included = true,
                            note = null,
                        ),
                    )
                },
            )
        }
    }

    private fun uniqueName(jobId: String) = "cosbeats-import-$jobId"

    private fun displayName(context: Context, uri: Uri): String {
        var found: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) found = cursor.getString(0)
            }
        }
        return found?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "import"
    }
}
