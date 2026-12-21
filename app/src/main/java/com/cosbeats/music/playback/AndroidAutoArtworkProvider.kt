package com.cosbeats.music.playback

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.cosbeats.music.R
import com.cosbeats.music.data.Http
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Serves browse artwork to Android Auto as a local `content://` URI.
 *
 * Auto does not fetch a remote `https://` artwork URI for browse rows; the
 * platform asks the media app for a local URI and reads it in its own process.
 * This provider turns the URL already carried by a [Song] into a cached file
 * and exposes only the image bytes. Fetching is restricted to the image hosts
 * the app already uses, so the exported provider cannot be turned into an
 * open HTTP proxy.
 */
class AndroidAutoArtworkProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        cacheDir(context ?: return false)
        return true
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val app = context ?: throw IllegalStateException("No context")
        val file = fileFor(app, uri.getQueryParameter(URL_PARAM))
            ?: placeholderFile(app)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "image/*"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only artwork provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only artwork provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("Read-only artwork provider")

    private fun fileFor(context: Context, rawUrl: String?): File? {
        val url = rawUrl?.trim().orEmpty()
        if (!url.isAllowedArtworkUrl()) return placeholderFile(context)
        val target = cacheFile(context, url)
        if (target.isFile && target.length() > 0L) return target

        val temp = File(target.parentFile, "${target.name}.tmp")
        val ok = runCatching {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use false
                val body = response.body
                if (body.contentLength() > MAX_ARTWORK_BYTES) return@use false
                body.byteStream().use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                temp.length() in 1..MAX_ARTWORK_BYTES
            }
        }.getOrDefault(false)

        if (!ok) {
            temp.delete()
            return placeholderFile(context)
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        trimCache(context)
        return target.takeIf { it.isFile && it.length() > 0L } ?: placeholderFile(context)
    }

    private fun placeholderFile(context: Context): File {
        val file = File(cacheDir(context), "placeholder.png")
        if (file.isFile && file.length() > 0L) return file
        runCatching {
            val bitmap = createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
        return file
    }

    private fun cacheFile(context: Context, url: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir(context), "$digest.img")
    }

    private fun trimCache(context: Context) {
        val files = cacheDir(context).listFiles()?.filter { it.name.endsWith(".img") } ?: return
        if (files.size <= MAX_CACHE_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHE_FILES)
            .forEach { it.delete() }
    }

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, "auto_art").apply { mkdirs() }

    companion object {
        private const val URL_PARAM = "u"
        private const val MAX_ARTWORK_BYTES = 4L * 1024L * 1024L
        private const val MAX_CACHE_FILES = 300

        private val client by lazy {
            Http.client.newBuilder()
                .callTimeout(6, TimeUnit.SECONDS)
                .build()
        }

        private val exactHosts = setOf(
            "i.ytimg.com",
            "img.youtube.com",
            "yt3.ggpht.com",
            "yt3.googleusercontent.com",
            "lh3.googleusercontent.com",
        )

        private val suffixHosts = listOf(
            ".ytimg.com",
            ".googleusercontent.com",
            ".saavncdn.com",
            ".jiosaavn.com",
        )

        /**
         * A content URI for [remoteUrl], or the packaged placeholder when the
         * URL is missing or not one of the hosts the app already trusts.
         */
        fun uriFor(context: Context, remoteUrl: String?): Uri {
            val clean = remoteUrl?.trim().orEmpty()
            if (!clean.isAllowedArtworkUrl()) return placeholderUri(context)
            return Uri.Builder()
                .scheme("content")
                .authority("${context.packageName}.autoart")
                .appendPath("art")
                .appendQueryParameter(URL_PARAM, clean)
                .build()
        }

        private fun placeholderUri(context: Context): Uri =
            "android.resource://${context.packageName}/${R.drawable.ic_logo_mark}".toUri()

        private fun String.isAllowedArtworkUrl(): Boolean {
            val parsed = runCatching { this.toUri() }.getOrNull() ?: return false
            if (parsed.scheme != "https") return false
            val host = parsed.host?.lowercase() ?: return false
            return host in exactHosts || suffixHosts.any { host.endsWith(it) }
        }
    }
}
