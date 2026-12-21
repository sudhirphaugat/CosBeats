package com.cosbeats.music.data.jiosaavn

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * The matching rules behind the server-side Jio resolver, ported verbatim.
 *
 * JioSaavn's `artistMap.artists` contains songwriting and composer credits,
 * not performers. A remix by "Remix DJ" therefore looks like Kehlani because
 * Kehlani is credited as a songwriter on the original. The identity gate below
 * uses primary performers only; featured artists can raise confidence, never
 * satisfy the gate alone.
 */
object JioSaavnMatcher {

    const val DURATION_TOLERANCE_MS = 10_000L
    const val MIN_TITLE_SCORE = 0.35

    private val STOP_WORDS = setOf(
        "the", "and", "with", "feat", "ft", "from", "song", "music", "original",
        "motion", "picture", "soundtrack", "version", "album", "single", "official",
        "records", "record", "artist", "unknown", "performed", "performs", "made",
        "popular", "by", "a", "an", "of", "in", "on", "to", "for", "radio", "edit",
        "remix", "cover", "live", "acoustic", "instrumental", "karaoke", "slowed",
        "reverb", "sped", "up", "nightcore", "bootleg", "tribute", "style", "deluxe",
        "remaster", "explicit", "ver",
    )

    private val STRONG_VERSION_PATTERNS = listOf(
        "remix" to Regex("\\bremix\\b|\\brmx\\b", RegexOption.IGNORE_CASE),
        "cover" to Regex("\\bcover\\b|\\bcovered\\s+by\\b", RegexOption.IGNORE_CASE),
        "live" to Regex("\\blive\\b", RegexOption.IGNORE_CASE),
        "acoustic" to Regex("\\bacoustic\\b", RegexOption.IGNORE_CASE),
        "instrumental" to Regex("\\binstrumental\\b", RegexOption.IGNORE_CASE),
        "karaoke" to Regex("\\bkaraoke\\b", RegexOption.IGNORE_CASE),
        "slowed" to Regex("\\bslowed\\b", RegexOption.IGNORE_CASE),
        "reverb" to Regex("\\breverb\\b", RegexOption.IGNORE_CASE),
        "sped up" to Regex("\\bsped\\s*up\\b", RegexOption.IGNORE_CASE),
        "edit" to Regex("\\bedit\\b|\\bradio\\s+edit\\b", RegexOption.IGNORE_CASE),
        "bootleg" to Regex("\\bbootleg\\b", RegexOption.IGNORE_CASE),
        "nightcore" to Regex("\\bnightcore\\b", RegexOption.IGNORE_CASE),
        "8d audio" to Regex("\\b8d\\s+audio\\b", RegexOption.IGNORE_CASE),
        "2.0" to Regex(
            "\\b2\\.0\\b|\\bpart\\s*2\\b|\\bpt\\.?\\s*2\\b|\\bvol\\.?\\s*2\\b",
            RegexOption.IGNORE_CASE,
        ),
    )

    private val REPEATED_LATIN = Regex("([a-z])\\1+")
    private val NON_NAME = Regex("[^\\p{L}\\p{N}\\s]")
    private val WHITESPACE = Regex("\\s+")
    private val THE_WORD = Regex("\\bthe\\b")
    private val PARENTHETICAL = Regex("\\(([^)]*)\\)|\\[([^\\]]*)\\]")

    fun decodeHtmlEntities(value: String?): String =
        (value ?: "")
            .replace(Regex("&quot;", RegexOption.IGNORE_CASE), "\"")
            .replace(Regex("&#0?39;", RegexOption.IGNORE_CASE), "'")
            .replace(Regex("&amp;", RegexOption.IGNORE_CASE), "&")
            .replace(Regex("&lt;", RegexOption.IGNORE_CASE), "<")
            .replace(Regex("&gt;", RegexOption.IGNORE_CASE), ">")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
            }
            .replace(Regex("&#x([0-9a-f]+);", RegexOption.IGNORE_CASE)) { match ->
                match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: match.value
            }

    fun normalizeName(value: String?): String =
        decodeHtmlEntities(value)
            .let { Normalizer.normalize(it, Normalizer.Form.NFKD) }
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace(NON_NAME, " ")
            .replace(THE_WORD, " ")
            .replace(WHITESPACE, " ")
            .trim()

    fun normalizeForMatch(value: String?): String =
        REPEATED_LATIN.replace(normalizeName(value), "$1")

    fun tokenSet(value: String?, drop: Set<String> = STOP_WORDS): Set<String> =
        normalizeForMatch(value)
            .split(WHITESPACE)
            .filter { it.isNotEmpty() && it !in drop }
            .toSet()

    fun nameOverlap(a: String?, b: String?): Boolean {
        val na = normalizeForMatch(a)
        val nb = normalizeForMatch(b)
        if (na.isEmpty() || nb.isEmpty()) return false
        if (na == nb || na.contains(nb) || nb.contains(na)) return true
        val ta = tokenSet(a)
        val tb = tokenSet(b)
        if (ta.any { it in tb }) return true
        return fuzzyNameMatch(na, nb)
    }

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        val m = a.length
        val n = b.length
        if (abs(m - n) > 2) return 99
        var previous = IntArray(n + 1) { it }
        for (i in 1..m) {
            val current = IntArray(n + 1)
            current[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(
                    previous[j] + 1,
                    current[j - 1] + 1,
                    previous[j - 1] + cost,
                )
            }
            previous = current
        }
        return previous[n]
    }

    /** Conservative typo tolerance: "Harnoor" vs Jio's "Harhnoor", not arbitrary names. */
    private fun fuzzyNameMatch(a: String, b: String): Boolean {
        val shortest = minOf(a.length, b.length)
        if (shortest < 5) return false
        val allowed = if (shortest >= 9) 2 else 1
        return editDistance(a, b) <= allowed
    }

    fun parseArtistList(artist: String?): List<String> =
        (artist ?: "")
            .split(Regex(",|&|/|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bwith\\b", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() && !Regex("^(unknown|unknown artist)$", RegexOption.IGNORE_CASE).matches(it) }

    data class ArtistGate(val pass: Boolean, val mode: String, val matchedName: String?)

    /**
     * Identity gate. [primaryNames] must be the performer identity;
     * [fallbackNames] is only used when the provider has no primary-artist
     * field at all.
     */
    fun artistNamesGate(
        queryArtist: String?,
        primaryNames: List<String>,
        fallbackNames: List<String> = emptyList(),
    ): ArtistGate {
        val queryArtists = parseArtistList(queryArtist)
        if (queryArtists.isEmpty()) return ArtistGate(true, "unknown", null)

        val primary = primaryNames.map { it.trim() }.filter { it.isNotEmpty() }
        if (primary.isNotEmpty()) {
            for (query in queryArtists) {
                for (candidate in primary) {
                    if (nameOverlap(query, candidate)) {
                        return ArtistGate(true, "primary", candidate)
                    }
                }
            }
            return ArtistGate(false, "primary", null)
        }

        val fallback = fallbackNames.map { it.trim() }.filter { it.isNotEmpty() }
        for (query in queryArtists) {
            for (candidate in fallback) {
                if (nameOverlap(query, candidate)) {
                    return ArtistGate(true, "weak", candidate)
                }
            }
        }
        return ArtistGate(false, "weak", null)
    }

    fun jioPrimaryArtistNames(track: JioTrack): List<String> = track.primaryArtists
    fun jioFeaturedArtistNames(track: JioTrack): List<String> = track.featuredArtists
    fun jioAllArtistNames(track: JioTrack): List<String> = track.creditArtists

    fun jioPerformerNames(track: JioTrack): List<String> {
        val primary = jioPrimaryArtistNames(track)
        val featured = jioFeaturedArtistNames(track)
        return if (primary.isNotEmpty() || featured.isNotEmpty()) primary + featured else jioAllArtistNames(track)
    }

    fun jioDurationMs(track: JioTrack): Long? = track.durationMs

    data class DurationGate(val pass: Boolean, val deltaMs: Long?)

    fun durationGate(
        candidateMs: Long?,
        queryMs: Long?,
        toleranceMs: Long = DURATION_TOLERANCE_MS,
    ): DurationGate {
        val requested = queryMs ?: return DurationGate(true, null)
        if (candidateMs == null || candidateMs <= 0 || requested <= 0) {
            return DurationGate(true, null)
        }
        val delta = abs(candidateMs - requested)
        return DurationGate(delta <= toleranceMs, delta)
    }

    fun coreTitle(value: String?): String =
        decodeHtmlEntities(value)
            .replace(PARENTHETICAL, " ")
            .split(Regex("\\s[-|:]\\s|\\s(?:ft|feat)\\.?\\s", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
            .orEmpty()

    fun titleScore(candidateTitle: String?, queryTitle: String?): Double {
        val candidate = normalizeForMatch(candidateTitle)
        val query = normalizeForMatch(queryTitle)
        if (candidate.isEmpty() || query.isEmpty()) return 0.0
        if (candidate == query) return 1.0

        val candidateCore = normalizeForMatch(coreTitle(candidateTitle))
        val queryCore = normalizeForMatch(coreTitle(queryTitle))
        if (candidateCore.isNotEmpty() && candidateCore == queryCore) return 0.94

        val candidateTokens = tokenSet(coreTitle(candidateTitle))
        val queryTokens = tokenSet(coreTitle(queryTitle))
        if (candidateTokens.isEmpty() || queryTokens.isEmpty()) return 0.0

        val intersection = candidateTokens.count { it in queryTokens }
        if (intersection == 0) return 0.0
        val precision = intersection.toDouble() / candidateTokens.size
        val recall = intersection.toDouble() / queryTokens.size
        return (2 * precision * recall) / (precision + recall)
    }

    fun albumMatch(candidateAlbum: String?, queryAlbum: String?): Boolean {
        val candidate = normalizeForMatch(candidateAlbum)
        val query = normalizeForMatch(queryAlbum)
        return candidate.isNotEmpty() && query.isNotEmpty() && candidate == query
    }

    fun versionMarkers(value: String?): Set<String> {
        val text = decodeHtmlEntities(value)
        return STRONG_VERSION_PATTERNS
            .filter { (_, pattern) -> pattern.containsMatchIn(text) }
            .map { it.first }
            .toSet()
    }

    private fun qualifierTokens(queryTitle: String?): Set<String> {
        var text = decodeHtmlEntities(queryTitle)
        text = text.split(Regex("\\b(?:feat|ft)\\.?\\b", RegexOption.IGNORE_CASE)).firstOrNull().orEmpty()

        val parts = mutableListOf<String>()
        PARENTHETICAL.findAll(text).forEach { match ->
            parts += match.groupValues[1].ifEmpty { match.groupValues[2] }
        }
        val dash = text.split(Regex("\\s+-\\s+"))
        if (dash.size > 1) parts += dash.drop(1).joinToString(" - ")

        val tokens = mutableSetOf<String>()
        for (token in normalizeForMatch(parts.joinToString(" ")).split(WHITESPACE)) {
            if (token.isEmpty() || token.length <= 2 || token in STOP_WORDS) continue
            val isVersionWord = STRONG_VERSION_PATTERNS.any { (name, _) ->
                token.contains(name.replace(" ", ""))
            }
            if (!isVersionWord) tokens += token
        }
        return tokens
    }

    data class VersionGate(val pass: Boolean, val reason: String?)

    fun versionGate(
        candidateTitle: String?,
        candidateAlbum: String?,
        candidatePrimaryNames: List<String>,
        queryTitle: String?,
    ): VersionGate {
        val candidateMarkers = versionMarkers(candidateTitle)
        val queryMarkers = versionMarkers(queryTitle)

        for (marker in candidateMarkers) {
            if (marker !in queryMarkers) return VersionGate(false, "extra:$marker")
        }

        for (marker in queryMarkers) {
            if (marker in candidateMarkers) continue
            val haystack = normalizeForMatch(
                "${candidateTitle.orEmpty()} ${candidateAlbum.orEmpty()} ${candidatePrimaryNames.joinToString(" ")}",
            )
            val qualifiers = qualifierTokens(queryTitle)
            if (qualifiers.none { haystack.contains(it) }) {
                return VersionGate(false, "missing:$marker")
            }
        }
        return VersionGate(true, null)
    }

    fun evaluate(track: JioTrack, query: JioQuery): JioCandidateEvaluation {
        val artist = artistNamesGate(
            query.artist,
            jioPrimaryArtistNames(track),
            jioAllArtistNames(track),
        )
        val durationMs = jioDurationMs(track)
        val duration = durationGate(durationMs, query.durationMs)
        val version = versionGate(
            track.title,
            track.album,
            jioPrimaryArtistNames(track),
            query.title,
        )
        val score = scoreJioSaavnTrack(track, query)
        val album = albumMatch(track.album, query.album)
        return JioCandidateEvaluation(
            track = track,
            score = score,
            artistPass = artist.pass,
            artistMode = artist.mode,
            artistMatchedName = artist.matchedName,
            durationMs = durationMs,
            durationDeltaMs = duration.deltaMs,
            durationPass = duration.pass,
            versionPass = version.pass,
            versionReason = version.reason,
            albumMatch = album,
            valid = artist.pass && duration.pass && version.pass && score >= MIN_TITLE_SCORE,
        )
    }

    fun selectBest(candidates: List<JioTrack>, query: JioQuery): List<JioCandidateEvaluation> =
        candidates
            .map { evaluate(it, query) }
            .filter { it.valid }
            .sortedWith(::compareRankableCandidates)

    fun scoreJioSaavnTrack(track: JioTrack, query: JioQuery): Double {
        val cleanTrackTitle = decodeHtmlEntities(track.title)
        val rawTrackTitle = cleanTrackTitle.lowercase(Locale.ROOT).trim()
        val rawQueryTitle = query.title.lowercase(Locale.ROOT).trim()
        val trackArtistStr = jioPerformerNames(track).joinToString(" ").lowercase(Locale.ROOT)
        val queryArtistStr = query.artist.lowercase(Locale.ROOT)
        val trackPoolStr = poolOf(rawTrackTitle)
        val queryPoolStr = poolOf("$rawQueryTitle $queryArtistStr")
        val trackTokens = trackPoolStr.split(WHITESPACE).filter { it.isNotEmpty() }.toSet()
        val queryTokens = queryPoolStr.split(WHITESPACE).filter { it.isNotEmpty() }.toSet()
        if (trackTokens.isEmpty()) return 0.0

        var matchCount = 0
        for (token in trackTokens) {
            if (token in queryTokens) matchCount++
            else if (token.length >= 5 && queryPoolStr.contains(token)) matchCount++
        }
        val precision = matchCount.toDouble() / trackTokens.size

        val queryTitlePoolStr = poolOf(rawQueryTitle)
        val queryTitleTokens = queryTitlePoolStr.split(WHITESPACE).filter { it.isNotEmpty() }.toSet()
        var titleMatchCount = 0
        for (token in queryTitleTokens) {
            if (token in trackTokens) titleMatchCount++
            else if (token.length >= 5 && trackPoolStr.contains(token)) titleMatchCount++
        }
        val recall = if (queryTitleTokens.isEmpty()) 1.0 else titleMatchCount.toDouble() / queryTitleTokens.size
        val f1 = if (precision + recall > 0.0) 2 * precision * recall / (precision + recall) else 0.0
        val baseScore = maxOf(precision, f1)

        val trackArtistPoolStr = poolOf(trackArtistStr)
        val trackArtistTokens = trackArtistPoolStr.split(WHITESPACE).filter { it.isNotEmpty() }.toSet()
        var extraneousArtistCount = 0
        if (queryArtistStr != "unknown" && trackArtistTokens.isNotEmpty()) {
            for (token in trackArtistTokens) {
                if (token !in queryTokens && !(token.length >= 5 && queryPoolStr.contains(token))) {
                    extraneousArtistCount++
                }
            }
        }

        if (baseScore < 0.55) return 0.0
        var penalty = 0.0
        var bonus = 0.0
        if (normalizeTitle(rawTrackTitle) == normalizeTitle(rawQueryTitle)) bonus += 0.2
        val avoidKeywords = listOf(
            "remix", "cover", "live", "edit", "mix", "acoustic", "instrumental", "karaoke",
            "slowed", "reverb", "sped up", "version",
        )
        for (keyword in avoidKeywords) {
            if (rawTrackTitle.contains(keyword) && !rawQueryTitle.contains(keyword)) penalty += 0.4
        }
        if (trackTokens.size > queryTokens.size + 2) {
            penalty += (trackTokens.size - queryTokens.size) * 0.05
        }
        penalty += extraneousArtistCount * 0.01
        return (baseScore + bonus - penalty).coerceIn(0.0, 1.0)
    }

    fun compareRankableCandidates(
        a: JioCandidateEvaluation,
        b: JioCandidateEvaluation,
    ): Int {
        if (b.score != a.score) return b.score.compareTo(a.score)
        val ad = a.durationDeltaMs ?: Long.MAX_VALUE
        val bd = b.durationDeltaMs ?: Long.MAX_VALUE
        if (ad != bd) return ad.compareTo(bd)
        if (a.albumMatch != b.albumMatch) return if (a.albumMatch) -1 else 1
        return 0
    }

    private fun normalizeTitle(title: String?): String =
        WHITESPACE.replace(PARENTHETICAL.replace(title.orEmpty(), ""), " ").trim()

    private fun poolOf(text: String): String =
        REPEATED_LATIN.replace(NON_NAME.replace(text, " "), "$1")
}
