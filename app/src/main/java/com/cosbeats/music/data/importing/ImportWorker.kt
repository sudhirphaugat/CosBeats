/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.cosbeats.music.MainActivity
import com.cosbeats.music.R
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reads a link or exported file, resolves every track, and leaves the job in
 * [ImportJobState.READY] for the review screen. Long collections keep running
 * in a `dataSync` foreground worker after the app leaves the foreground.
 */
class ImportWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        ImportManager.init(applicationContext)
        val initial = ImportJobStore.get(jobId) ?: return Result.failure()
        if (initial.state == ImportJobState.READY || initial.state == ImportJobState.IMPORTED ||
            initial.state == ImportJobState.CANCELLED
        ) {
            return Result.success()
        }

        val notificationId = NOTIFICATION_BASE + (jobId.hashCode() and 0x0fff)
        runCatching {
            setForeground(foregroundInfo(notificationId, "Preparing import…", 0, 0))
        }
        ImportJobStore.update(jobId) {
            it.copy(state = ImportJobState.READING, message = "Reading the collection…", error = null, progressDone = 0)
        }

        return try {
            val collections = readCollections(initial)
            val total = collections.sumOf { it.tracks.size }
            ImportJobStore.update(jobId) {
                it.copy(
                    state = ImportJobState.MATCHING,
                    collections = collections,
                    results = emptyList(),
                    progressDone = 0,
                    progressTotal = total,
                    message = "Matching tracks…",
                )
            }
            notifyProgress(notificationId, "Matching ${collections.sumOf { it.tracks.size }} tracks…", 0, total)

            val matcher = ImportMatcher(cache = ImportMatchCacheStore)
            val semaphore = Semaphore(MATCH_CONCURRENCY)
            val progress = AtomicInteger(0)
            val finished = mutableListOf<ImportCollectionResult>()

            for (collection in collections) {
                val results = coroutineScope {
                    collection.tracks.map { original ->
                        async {
                            semaphore.withPermit {
                                val track = resolveYouTubeMetadata(original)
                                matcher.match(track).also {
                                    val done = progress.incrementAndGet()
                                    if (done % 4 == 0 || done == total) {
                                        ImportJobStore.update(jobId, persist = done % 8 == 0 || done == total) { job ->
                                            job.copy(
                                                progressDone = done,
                                                message = "Matching ${collection.title}… $done/$total",
                                            )
                                        }
                                        notifyProgress(notificationId, "Matching tracks… $done/$total", done, total)
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
                finished += ImportCollectionResult(collection = collection, tracks = results)
                ImportJobStore.update(jobId) {
                    it.copy(
                        results = finished.toList(),
                        progressDone = progress.get(),
                    )
                }
            }

            ImportMatchCacheStore.flush()
            ImportJobStore.update(jobId) {
                it.copy(
                    state = ImportJobState.READY,
                    progressDone = total,
                    progressTotal = total,
                    message = "Ready to review",
                    completedAt = System.currentTimeMillis(),
                )
            }
            // Use a separate id: WorkManager removes its foreground notification
            // (the one with [notificationId]) as soon as the worker returns.
            notifyDone(
                notificationId + DONE_NOTIFICATION_OFFSET,
                "Import ready to review",
                "Tap to review and add it to your library",
            )
            Result.success()
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val message = t.message?.takeIf { it.isNotBlank() } ?: "Import failed"
            ImportJobStore.update(jobId) {
                it.copy(
                    state = ImportJobState.FAILED,
                    error = message,
                    message = message,
                    completedAt = System.currentTimeMillis(),
                )
            }
            notifyDone(notificationId + DONE_NOTIFICATION_OFFSET, "Import failed", message)
            Result.failure()
        }
    }

    private suspend fun readCollections(job: ImportJob): List<ImportCollection> {
        val text = job.inputText
        if (text != null) {
            val link = ImportLinkParser.parse(text)
                ?: error("That doesn't look like a public Spotify or YouTube playlist/album link.")
            return when (link) {
                is ImportLink.Spotify -> listOf(SpotifyEmbedReader.read(link))
                is ImportLink.YouTube -> listOf(readYouTube(link))
            }
        }
        val name = job.inputFileName ?: "import"
        val uri = job.inputUri
        if (!uri.isNullOrBlank()) {
            val stream = runCatching {
                applicationContext.contentResolver.openInputStream(android.net.Uri.parse(uri))
            }.getOrNull() ?: error("The selected file is no longer available. Choose it again.")
            return stream.use { input -> ImportFileParser.read(name, input) }
        }
        val input = ImportJobStore.inputFile(applicationContext, job.id)
        require(input.isFile) { "The selected file is no longer available. Choose it again." }
        return input.inputStream().use { stream -> ImportFileParser.read(job.inputFileName ?: input.name, stream) }
    }

    private suspend fun readYouTube(link: ImportLink.YouTube): ImportCollection {
        val page = YtMusicRepository.importCollection(link.browseId, link.kind == ImportCollectionKind.ALBUM)
            .getOrThrow()
        val tracks = page.songs.map { song: Song ->
            ImportTrack(
                title = song.title,
                artist = song.artist,
                album = song.albumName,
                durationSec = TrackMatcher.secondsOf(song.durationText),
                providerTrackId = song.videoId,
                videoId = song.videoId,
                artworkUrl = song.thumbnailUrl,
                isVideo = song.isVideo,
            )
        }
        val path = if (link.kind == ImportCollectionKind.ALBUM) "album" else "playlist"
        return ImportCollection(
            sourceKey = "youtube:$path:${link.browseId}",
            title = page.title,
            kind = link.kind,
            provider = ImportProvider.YOUTUBE,
            sourceUrl = link.sourceUrl,
            artworkUrl = page.artworkUrl,
            tracks = tracks,
            partialReason = page.partialReason,
        )
    }

    /** Takeout playlist CSVs carry only video ids; resolve a missing title lazily. */
    private suspend fun resolveYouTubeMetadata(track: ImportTrack): ImportTrack {
        val videoId = track.videoId
        if (videoId.isNullOrBlank() || track.title.isNotBlank()) return track
        val metadata = YouTubeVideoMetadata.fetch(videoId) ?: return track
        return track.copy(
            title = metadata.title,
            artist = track.artist.ifBlank { metadata.artist },
            artworkUrl = track.artworkUrl ?: metadata.artworkUrl,
        )
    }

    private fun foregroundInfo(id: Int, text: String, done: Int, total: Int): ForegroundInfo {
        ensureChannel()
        val notification = notification(id, text, "CosBeats is importing music", ongoing = true, done, total)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun notifyProgress(id: Int, text: String, done: Int, total: Int) {
        if (!canPostNotifications()) return
        try {
            NotificationManagerCompat.from(applicationContext)
                .notify(id, notification(id, text, "CosBeats is importing music", ongoing = true, done, total))
        } catch (_: SecurityException) {
            // The foreground service itself is still running; only its
            // progress update was refused because notifications are disabled.
        }
    }

    private fun notifyDone(id: Int, title: String, text: String) {
        // The in-app import list is always updated; a disabled notification
        // permission simply means there is no system banner to post.
        if (!canPostNotifications()) return
        try {
            NotificationManagerCompat.from(applicationContext)
                .notify(id, notification(id, title, text, ongoing = false, done = 0, total = 0))
        } catch (_: SecurityException) {
        }
    }

    private fun notification(
        id: Int,
        title: String,
        text: String,
        ongoing: Boolean,
        done: Int,
        total: Int,
    ) = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_logo)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openAppIntent())
        .setOngoing(ongoing)
        .setOnlyAlertOnce(ongoing)
        .setAutoCancel(!ongoing)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .apply {
            if (ongoing) {
                if (total > 0) {
                    setProgress(100, ((done.toFloat() / total) * 100).toInt().coerceIn(0, 100), false)
                } else {
                    setProgress(0, 0, true)
                }
            }
        }
        .build()

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ImportOpenRequest.markIntent(this)
        }
        return PendingIntent.getActivity(
            applicationContext,
            7100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Music imports",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Progress for Spotify and YouTube imports" },
        )
    }

    companion object {
        const val KEY_JOB_ID = "jobId"
        private const val CHANNEL_ID = "music_imports"
        private const val MATCH_CONCURRENCY = 3
        private const val NOTIFICATION_BASE = 7101
        private const val DONE_NOTIFICATION_OFFSET = 10_000
    }
}
