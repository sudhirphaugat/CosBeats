/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import android.content.Context
import android.util.Log
import com.cosbeats.music.data.library.LocalLibrary
import com.cosbeats.music.data.library.LocalPlaylist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Serializable
enum class ImportJobState { QUEUED, READING, MATCHING, READY, FAILED, IMPORTED, CANCELLED }

/**
 * One import from the moment a link or file is chosen through the review
 * screen and final save. Large enough (a few thousand tracks) to live in its
 * own JSON file under `files/imports/jobs`, never in SharedPreferences.
 */
@Serializable
data class ImportJob(
    val id: String,
    val createdAt: Long,
    val state: ImportJobState = ImportJobState.QUEUED,
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    val message: String = "",
    val error: String? = null,
    /// The pasted/share text for a link job, or null when [inputFileName] is set.
    val inputText: String? = null,
    /// Display name of the chosen export file.
    val inputFileName: String? = null,
    /// Persisted document URI for a chosen file, so large Takeout ZIPs stream without copying.
    val inputUri: String? = null,
    val collections: List<ImportCollection> = emptyList(),
    val results: List<ImportCollectionResult> = emptyList(),
    val savedPlaylistIds: List<String> = emptyList(),
    val completedAt: Long? = null,
) {
    val isRunning: Boolean get() = state == ImportJobState.QUEUED ||
        state == ImportJobState.READING || state == ImportJobState.MATCHING
    val isReviewable: Boolean get() = state == ImportJobState.READY || state == ImportJobState.IMPORTED

    val progressFraction: Float
        get() = if (progressTotal <= 0) 0f else (progressDone.toFloat() / progressTotal).coerceIn(0f, 1f)
}

/**
 * File-backed store for import jobs. Every mutation publishes to [jobs], which
 * both the import screen and Settings observe; disk writes are serialized and
 * atomic (write a sibling then rename).
 */
object ImportJobStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private lateinit var root: File
    private var appContext: Context? = null
    private val counter = AtomicInteger(0)
    private val _jobs = MutableStateFlow<List<ImportJob>>(emptyList())
    val jobs: StateFlow<List<ImportJob>> = _jobs.asStateFlow()

    fun init(context: Context) {
        if (this::root.isInitialized) return
        appContext = context.applicationContext
        root = File(context.applicationContext.filesDir, "imports")
        File(root, "jobs").mkdirs()
        File(root, "input").mkdirs()
        _jobs.value = loadAll()
    }

    fun get(id: String): ImportJob? = _jobs.value.firstOrNull { it.id == id }

    fun createLink(text: String): ImportJob = create(
        ImportJob(
            id = nextId(),
            createdAt = System.currentTimeMillis(),
            inputText = text,
            message = "Waiting to read the link",
        ),
    )

    fun createFile(displayName: String, uri: String? = null): ImportJob = create(
        ImportJob(
            id = nextId(),
            createdAt = System.currentTimeMillis(),
            inputFileName = displayName,
            inputUri = uri,
            message = "Waiting to read the file",
        ),
    )

    fun inputFile(context: Context, id: String): File =
        File(File(context.applicationContext.filesDir, "imports/input"), id)

    private fun create(job: ImportJob): ImportJob {
        synchronized(lock) {
            ensureInit()
            _jobs.value = (listOf(job) + _jobs.value).sortedByDescending { it.createdAt }
            writeLocked(job)
            pruneLocked()
        }
        return job
    }

    /**
     * Applies [change] to one job. [persist] can be false for intermediate
     * progress updates that the worker will follow with a persisted one.
     */
    fun update(id: String, persist: Boolean = true, change: (ImportJob) -> ImportJob): ImportJob? {
        synchronized(lock) {
            ensureInit()
            val current = _jobs.value.firstOrNull { it.id == id } ?: return null
            val updated = change(current)
            _jobs.value = _jobs.value.map { if (it.id == id) updated else it }
                .sortedByDescending { it.createdAt }
            if (persist) writeLocked(updated)
            return updated
        }
    }

    fun remove(context: Context, id: String) {
        synchronized(lock) {
            ensureInit()
            val job = _jobs.value.firstOrNull { it.id == id }
            _jobs.value = _jobs.value.filterNot { it.id == id }
            jobFile(id).delete()
            inputFile(context, id).delete()
            releaseUri(context, job?.inputUri)
        }
    }

    fun clearInput(context: Context, id: String) {
        val job = _jobs.value.firstOrNull { it.id == id }
        inputFile(context, id).delete()
        releaseUri(context, job?.inputUri)
    }

    private fun releaseUri(context: Context, uri: String?) {
        if (uri.isNullOrBlank()) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                android.net.Uri.parse(uri),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    private fun ensureInit() {
        check(this::root.isInitialized) { "ImportJobStore.init was not called" }
    }

    private fun nextId(): String {
        val base = "imp" + System.currentTimeMillis().toString(36) + "-" + counter.incrementAndGet().toString(36)
        var candidate = base
        while (_jobs.value.any { it.id == candidate } || File(root, "jobs/$candidate.json").exists()) {
            candidate = "imp" + System.currentTimeMillis().toString(36) + "-" + counter.incrementAndGet().toString(36)
        }
        return candidate
    }

    private fun loadAll(): List<ImportJob> {
        val dir = File(root, "jobs")
        return dir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.mapNotNull { file ->
                runCatching { json.decodeFromString<ImportJob>(file.readText()) }
                    .onFailure { Log.w("CosBeats", "Ignoring unreadable import job ${file.name}: ${it.message}") }
                    .getOrNull()
            }
            ?.sortedByDescending { it.createdAt }
            .orEmpty()
    }

    private fun jobFile(id: String) = File(File(root, "jobs"), "$id.json")

    private fun writeLocked(job: ImportJob) {
        runCatching {
            val target = jobFile(job.id)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(json.encodeToString(job))
            if (!tmp.renameTo(target)) {
                target.writeText(tmp.readText())
                tmp.delete()
            }
        }.onFailure { Log.w("CosBeats", "Could not persist import job ${job.id}: ${it.message}") }
    }

    private fun pruneLocked() {
        val terminal = _jobs.value.filter { it.state == ImportJobState.IMPORTED || it.state == ImportJobState.FAILED || it.state == ImportJobState.CANCELLED }
        terminal.drop(20).forEach { old ->
            _jobs.value = _jobs.value.filterNot { it.id == old.id }
            jobFile(old.id).delete()
            File(File(root, "input"), old.id).delete()
            appContext?.let { releaseUri(it, old.inputUri) }
        }
    }
}

/**
 * Persistent recording-match cache. A repeated song across playlists or a later
 * re-import gets the previous catalogue candidates without another search.
 */
object ImportMatchCacheStore : ImportMatchCache {

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private var file: File? = null
    private val entries = ConcurrentHashMap<String, List<ImportCandidate>>()

    fun init(context: Context) {
        if (file != null) return
        val target = File(File(context.applicationContext.filesDir, "imports"), "match-cache.json")
        synchronized(lock) {
            file = target
            runCatching {
                if (target.isFile) {
                    val decoded = json.decodeFromString<Map<String, List<ImportCandidate>>>(target.readText())
                    entries.putAll(decoded)
                }
            }.onFailure { Log.w("CosBeats", "Ignoring unreadable import match cache: ${it.message}") }
        }
    }

    override fun get(key: String): List<ImportCandidate>? = entries[key]

    override fun put(key: String, candidates: List<ImportCandidate>) {
        if (candidates.isEmpty()) return
        entries[key] = candidates
    }

    fun flush() {
        val target = file ?: return
        synchronized(lock) {
            runCatching {
                val snapshot = entries.entries.toList().takeLast(20_000).associate { it.key to it.value }
                val tmp = File(target.parentFile, "${target.name}.tmp")
                tmp.writeText(json.encodeToString(snapshot))
                if (!tmp.renameTo(target)) {
                    target.writeText(tmp.readText())
                    tmp.delete()
                }
            }.onFailure { Log.w("CosBeats", "Could not save import match cache: ${it.message}") }
        }
    }
}

/** Result of committing a reviewed job into the local library. */
data class SavedImport(
    val playlists: List<LocalPlaylist>,
    val updatedExisting: Boolean,
) {
    val trackCount: Int get() = playlists.sumOf { it.songs.size }
}
