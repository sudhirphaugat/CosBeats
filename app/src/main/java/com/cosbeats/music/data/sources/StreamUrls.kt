package com.cosbeats.music.data.sources

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** URL checks a source's stream answer has to clear before the player sees it. */
internal object StreamUrls {

    /**
     * Whether a source's stream URL is one no server could answer, decided
     * without asking one.
     *
     * A source is somebody else's server against somebody else's backend, and
     * when either has a bad day the damage lands here as a URL that is
     * syntactically fine and semantically nonsense. The case this is written
     * for, seen on the Tidal backend of a module in August 2026 on two
     * unrelated devices:
     *
     * ```
     *   https://sp-ad-fa.audio.tidal.com/mediatracks/<blob>/
     *   https://sp-ad-fa.audio.tidal.com/mediatracks/<blob>/0.mp4?token=<exp>~<sig>
     * ```
     *
     * — its own origin pasted in twice, the second copy sitting in the path
     * of the first. Tidal answered 404 to every one. Not an expiry, which is
     * the other thing a signed URL does: the signature decodes to a single
     * copy of `/mediatracks/<blob>/` and was minted an hour before use.
     *
     * Caught here rather than downstream because here it is free: no network,
     * no playback attempt, and returning null is already how a source says
     * "I don't have this after all", so [SourceResolver] moves to the next
     * candidate, the next source, and finally to YouTube without a listener
     * hearing anything go wrong.
     *
     * Repair is possible and is deliberately not done. The duplicated prefix
     * is removable and the token proves what the answer should be, so this
     * could hand the player a working FLAC rather than leaving it on Opus.
     * It stays a rejection because reconstructing the intent behind somebody
     * else's broken output is a liability the app would then own forever.
     *
     * Deliberately narrower than "contains two schemes". A URL that passes a
     * target to a proxy — `https://cdn/get?url=https://real/f.flac`, or the
     * same thing in the path — holds two schemes and is perfectly good. What
     * is never good is a URL carrying a *second copy of its own origin*.
     *
     * ### The other half: URLs the player cannot even parse
     *
     * A separate report — a Xiaomi on Android 14, and only four lines of it —
     * failed one step earlier:
     *
     * ```
     *   HttpDataSource$HttpDataSourceException: Malformed URL
     *     at OkHttpDataSource.makeRequest
     * ```
     *
     * That message is OkHttp's for a string its own parser refused, so no
     * request was ever made. So the test is [okhttp3.HttpUrl]'s own, not a
     * hand-rolled one: the question is precisely "will the layer that opens
     * this accept it", and the only answer that can't drift from the truth is
     * that layer's parser.
     */
    fun malformed(url: String): Boolean {
        // The gate the player itself will apply, asked here where refusing is
        // free. Restricting sources to http(s) as a side effect is not
        // unwelcome: a source cannot hand the player `file:///data/data/…` and
        // have it read local storage on the source's behalf.
        if (url.toHttpUrlOrNull() == null) return true
        // Parseable, and dead anyway.
        val schemeEnd = url.indexOf("://")
        if (schemeEnd < 0) return false
        val originEnd = url.indexOf('/', schemeEnd + 3)
        if (originEnd < 0) return false
        return url.indexOf(url.substring(0, originEnd), originEnd) >= 0
    }
}
