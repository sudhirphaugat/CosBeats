package com.cosbeats.music.data.profile

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The locally stored personalisation shown on Home and in Settings. */
data class UserProfileState(
    val name: String = "",
    /** Square JPEG in app-private storage; null until a photo is chosen. */
    val avatarFile: File? = null,
    /** Whether the Home top bar shows "Name's Cosbeats" beside the profile button. */
    val showNameOnHome: Boolean = true,
)

/**
 * A purely local display name and photo. Kept in a preference file of its own
 * rather than [com.cosbeats.music.data.settings.AppSettings], so a CosBeats
 * JSON settings backup neither exports nor overwrites it. Android's own
 * backup/device-transfer still carries it like any other app file.
 */
object UserProfile {
    const val MAX_NAME_LENGTH = 24

    private const val PREFS_NAME = "cosbeats_profile"
    private const val KEY_NAME = "profile_name"
    private const val KEY_AVATAR = "profile_avatar"
    private const val KEY_SHOW_NAME_ON_HOME = "profile_show_name_home"
    private const val AVATAR_DIR = "profile"
    private const val MAX_AVATAR_PX = 512
    private const val MAX_DECODE_PX = 1024
    private const val JPEG_QUALITY = 88

    private lateinit var prefs: SharedPreferences
    private lateinit var avatarDir: File

    private val _profile = MutableStateFlow(UserProfileState())
    val profile: StateFlow<UserProfileState> = _profile.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        avatarDir = File(app.filesDir, AVATAR_DIR)
        val storedAvatar = prefs.getString(KEY_AVATAR, null)
            ?.let(::File)
            ?.takeIf { it.isFile && it.length() > 0L }
        _profile.value = UserProfileState(
            name = prefs.getString(KEY_NAME, null).orEmpty().trim().take(MAX_NAME_LENGTH),
            avatarFile = storedAvatar,
            showNameOnHome = prefs.getBoolean(KEY_SHOW_NAME_ON_HOME, true),
        )
    }

    fun setName(raw: String) {
        val name = raw.trim().take(MAX_NAME_LENGTH)
        if (name == _profile.value.name) return
        prefs.edit { putString(KEY_NAME, name) }
        _profile.value = _profile.value.copy(name = name)
    }

    fun setShowNameOnHome(show: Boolean) {
        if (show == _profile.value.showNameOnHome) return
        prefs.edit { putBoolean(KEY_SHOW_NAME_ON_HOME, show) }
        _profile.value = _profile.value.copy(showNameOnHome = show)
    }

    /**
     * Decodes [uri] into a centre-cropped square JPEG in app-private storage,
     * replaces any previous avatar, and publishes the new file. The source
     * document is only read while its picker grant lasts; nothing leaves the
     * device.
     */
    suspend fun setAvatarFromUri(context: Context, uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Couldn't open that image")
            val bitmap = decodeAvatar(bytes) ?: error("That file isn't an image")
            avatarDir.mkdirs()
            val target = File(avatarDir, "avatar_${System.currentTimeMillis()}.jpg")
            try {
                FileOutputStream(target).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                        error("Couldn't save that image")
                    }
                }
            } catch (e: Throwable) {
                target.delete()
                throw e
            } finally {
                bitmap.recycle()
            }
            val previous = _profile.value.avatarFile
            prefs.edit { putString(KEY_AVATAR, target.absolutePath) }
            _profile.value = _profile.value.copy(avatarFile = target)
            if (previous != null && previous.absolutePath != target.absolutePath) {
                previous.delete()
            }
            target
        }
    }

    fun removeAvatar() {
        val previous = _profile.value.avatarFile ?: return
        prefs.edit { remove(KEY_AVATAR) }
        _profile.value = _profile.value.copy(avatarFile = null)
        previous.delete()
    }

    private fun decodeAvatar(bytes: ByteArray): Bitmap? {
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val longest = max(width, height)
                    if (longest > MAX_DECODE_PX) {
                        val scale = MAX_DECODE_PX.toFloat() / longest
                        decoder.setTargetSize(
                            max(1, (width * scale).roundToInt()),
                            max(1, (height * scale).roundToInt()),
                        )
                    }
                }
            }.getOrNull()
        } else {
            decodeWithBitmapFactory(bytes)
        }
        return decoded?.let(::squareAvatar)
    }

    /** API 26–27 path: ImageDecoder arrived in Android 9. */
    private fun decodeWithBitmapFactory(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DECODE_PX) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        return rotateForExif(bitmap, bytes)
    }

    private fun rotateForExif(bitmap: Bitmap, bytes: ByteArray): Bitmap {
        val degrees = runCatching {
            val exif = ExifInterface(bytes.inputStream())
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun squareAvatar(decoded: Bitmap): Bitmap {
        val side = min(decoded.width, decoded.height)
        val square = if (side == decoded.width && side == decoded.height) {
            decoded
        } else {
            Bitmap.createBitmap(
                decoded,
                (decoded.width - side) / 2,
                (decoded.height - side) / 2,
                side,
                side,
            ).also { decoded.recycle() }
        }
        if (square.width == MAX_AVATAR_PX) return square
        val scaled = Bitmap.createScaledBitmap(square, MAX_AVATAR_PX, MAX_AVATAR_PX, true)
        if (scaled !== square) square.recycle()
        return scaled
    }
}
