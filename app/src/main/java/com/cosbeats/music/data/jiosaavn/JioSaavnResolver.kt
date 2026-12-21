package com.cosbeats.music.data.jiosaavn

import com.cosbeats.music.data.TrackLog
import java.util.Locale

private const val TAG = "JioSaavn"
private const val EARLY_EXIT_SCORE = 0.6
private const val MAX_DETAIL_VERIFICATIONS = 3

/**
 * The server-side Jio resolver, ported without changing its matching order or
 * gates. It searches by several passes, scores every candidate against the
 * performer/duration/version rules, and only then verifies the best few rows
 * against the details endpoint.
 */
object JioSaavnResolver {

    data class SearchPass(val query: String, val mode: String)

    suspend fun resolve(query: JioQuery): JioResolvedStream? {
        if (query.title.isBlank()) return null
        val started = System.currentTimeMillis()
        val passes = buildSearchPasses(query)
        val candidates = mutableListOf<JioTrack>()
        val seen = mutableSetOf<String>()
        var allFailed = true
        var lastError: Throwable? = null

        for (pass in passes) {
            val tracks = try {
                JioSaavnClient.search(pass.query)
            } catch (t: Throwable) {
                lastError = t
                continue
            }
            allFailed = false
            if (tracks.isEmpty()) continue
            for (track in tracks) {
                if (track.id.isBlank() || !seen.add(track.id)) continue
                candidates += track
            }
            val valid = candidates.map { JioSaavnMatcher.evaluate(it, query) }.filter { it.valid }
            if (valid.isNotEmpty() && valid.maxOf { it.score } >= EARLY_EXIT_SCORE) break
        }

        if (allFailed && lastError != null) {
            TrackLog.w(TAG, "all search passes failed: ${lastError.message}")
            return null
        }

        val ranked = JioSaavnMatcher.selectBest(candidates, query)
        if (ranked.isEmpty()) {
            TrackLog.d(TAG, "no candidate passed the gates for '${query.title}'")
            return null
        }

        for (candidate in ranked.take(MAX_DETAIL_VERIFICATIONS)) {
            val details = JioSaavnClient.details(candidate.track.id) ?: continue
            val stream = JioSaavnClient.bestStream(details) ?: continue
            if (query.durationMs != null && details.durationMs != null) {
                val delta = kotlin.math.abs(details.durationMs - query.durationMs)
                if (delta > JioSaavnMatcher.DURATION_TOLERANCE_MS) {
                    TrackLog.d(TAG, "details duration rejected ${details.id}: ${delta / 1000}s off")
                    continue
                }
            }
            TrackLog.d(
                TAG,
                "resolved '${query.title}' -> ${details.id} at ${stream.kbps ?: "?"}kbps " +
                    "in ${System.currentTimeMillis() - started}ms",
            )
            return JioResolvedStream(
                url = stream.url,
                bitrateKbps = stream.kbps ?: 320,
                durationMs = details.durationMs ?: candidate.durationMs,
                trackId = details.id,
                confidence = candidate.score,
            )
        }
        TrackLog.d(TAG, "no candidate survived details verification for '${query.title}'")
        return null
    }

    fun buildSearchPasses(query: JioQuery): List<SearchPass> {
        val clean = normalizeTitle(query.title)
        val primaryArtist = query.artist
            .split(',', '&')
            .firstOrNull()
            ?.trim()
            .orEmpty()
        val cleanArtist = normalizeTitle(primaryArtist)
        val coreTitle = query.title
            .split(Regex("[-|:(]|ft\\.|feat\\.", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.replace(Regex("[^\\p{L}\\p{N}\\s]"), "")
            ?.trim()
            .orEmpty()

        val passes = buildList {
            add(SearchPass("$cleanArtist $clean".trim(), "combined"))
            if (coreTitle.isNotBlank()) add(SearchPass(coreTitle, "core"))
            add(SearchPass(clean, "title"))
            if (cleanArtist.isNotBlank()) add(SearchPass(cleanArtist, "artist"))
        }
        val seen = mutableSetOf<String>()
        return passes.filter { pass ->
            val key = pass.query.trim().lowercase(Locale.ROOT)
            key.isNotEmpty() && seen.add(key)
        }
    }

    private fun normalizeTitle(title: String): String =
        title.replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
