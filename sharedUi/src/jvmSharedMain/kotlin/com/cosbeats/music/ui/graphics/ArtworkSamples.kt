package com.cosbeats.music.ui.graphics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One small decode per cover, shared by every surface that needs to *read*
 * artwork rather than draw it at full size.
 *
 * The palette, the mesh backdrop, the top-band luminance and the full-bleed
 * blur all used to issue their own Coil requests for the same URL. Coil's
 * memory cache key includes the requested size and its engine does not
 * coalesce different requests by URL, so a cold open could put four copies of
 * one cover on the wire at once — and the full-size sleeve request, which is
 * the one the eye is waiting for, could finish last.
 *
 * This object is the single request those readers share. The bitmap is small
 * (a palette does not need more), it is kept in a small LRU, and a request
 * already in flight is joined rather than started again. Callers that only
 * draw the cover at full size still use their own request; what this removes
 * is the *extra* full-size decodes behind them.
 */
object ArtworkSamples {

    /** Longest edge of the shared sample. Enough for colour, far too small to hurt. */
    const val SIZE_PX = 128

    private const val CACHE_ENTRIES = 48

    private class Key(val url: String, val sizePx: Int) {
        override fun equals(other: Any?) =
            other is Key && other.url == url && other.sizePx == sizePx

        override fun hashCode() = 31 * url.hashCode() + sizePx
    }

    private val cache = object : LinkedHashMap<Key, ImageBitmap>(CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>) =
            size > CACHE_ENTRIES
    }

    private val inFlight = HashMap<Key, CompletableDeferred<ImageBitmap?>>()
    private val lock = Mutex()

    /**
     * Loads independently of the caller's lifecycle, so a row scrolling out of
     * the viewport does not cancel a sample the player is about to want.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** A sample already decoded for [url], or null. Cheap enough for composition. */
    fun cached(url: String?, sizePx: Int = SIZE_PX): ImageBitmap? {
        if (url.isNullOrBlank()) return null
        return synchronized(cache) { cache[Key(url, sizePx)] }
    }

    /**
     * The sample for [url], joining an in-flight request when one exists.
     * Never throws; a failure leaves no entry behind so the next ask can try
     * again.
     */
    suspend fun sample(
        context: PlatformContext,
        url: String?,
        sizePx: Int = SIZE_PX,
    ): ImageBitmap? {
        val clean = url?.takeIf { it.isNotBlank() } ?: return null
        cached(clean, sizePx)?.let { return it }

        val key = Key(clean, sizePx)
        val deferred = lock.withLock {
            cached(clean, sizePx)?.let { return@withLock CompletableDeferred(it) }
            inFlight[key] ?: CompletableDeferred<ImageBitmap?>().also { created ->
                inFlight[key] = created
                scope.launch {
                    var bitmap: ImageBitmap? = null
                    try {
                        bitmap = load(context, clean, sizePx)
                        if (bitmap != null) {
                            synchronized(cache) { cache[key] = bitmap }
                        }
                    } finally {
                        lock.withLock { inFlight.remove(key) }
                        created.complete(bitmap)
                    }
                }
            }
        }
        return deferred.await()
    }

    /** Warms [url] without a caller waiting for it. */
    suspend fun prefetch(context: PlatformContext, url: String?, sizePx: Int = SIZE_PX) {
        sample(context, url, sizePx)
    }

    private suspend fun load(
        context: PlatformContext,
        url: String,
        sizePx: Int,
    ): ImageBitmap? {
        repeat(2) { attempt ->
            if (attempt > 0) delay(350)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(sizePx)
                .forPixelAccess()
                .build()
            val result = try {
                SingletonImageLoader.get(context).execute(request)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val bitmap = (result as? SuccessResult)?.image?.toImageBitmap()
            if (bitmap != null) return bitmap
        }
        return null
    }
}

/**
 * [ArtworkSamples] for a composable that needs the picture, not just colours.
 *
 * Seeded from the cache synchronously so a cover already seen is there on the
 * first frame; otherwise the sample arrives when it arrives and the caller
 * keeps whatever it was drawing.
 */
@Composable
fun rememberArtworkSample(
    url: String?,
    sizePx: Int = ArtworkSamples.SIZE_PX,
): ImageBitmap? {
    val context = LocalPlatformContext.current
    var sample by remember(url, sizePx) {
        mutableStateOf(ArtworkSamples.cached(url, sizePx))
    }
    LaunchedEffect(url, sizePx) {
        if (url.isNullOrBlank()) {
            sample = null
            return@LaunchedEffect
        }
        ArtworkSamples.cached(url, sizePx)?.let {
            sample = it
            return@LaunchedEffect
        }
        sample = ArtworkSamples.sample(context, url, sizePx)
    }
    return sample
}
