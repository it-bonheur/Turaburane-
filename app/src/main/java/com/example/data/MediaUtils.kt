package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.example.R
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.max

data class ProcessedVideo(
    val thumbnailBase64: String,
    val videoDataBase64: String, // Cloudinary HTTPS URL or inline base64 MP4 when small
    val localVideoPath: String, // Always saved in app-private storage for smooth instant playback
    val durationMs: Long,
    val videoSizeBytes: Long = 0L,
    val isCloudSynced: Boolean = videoDataBase64.isNotBlank(),
    val uploadError: String? = null
)

object MediaUtils {
    private const val IMAGE_BASE64_PREFIX = "data:image/jpeg;base64,"
    private const val VIDEO_BASE64_PREFIX = "data:video/mp4;base64,"
    private const val MAX_IMAGE_DIMENSION = 720
    private const val MAX_IMAGE_BASE64_LENGTH = 240_000
    const val MAX_VIDEO_RAW_BYTES_FOR_CLOUD = 520_000L // ~694 KB base64, safe under 720 KB rule & 1MB doc limit!
    const val MAX_VIDEO_CLOUD_BASE64_LENGTH = 700_000

    private val bitmapCache = object : LruCache<String, Bitmap>(32) {}

    val starterMediaKeys = listOf(
        "res:img_explore_kigali" to "Rooftop Hills",
        "res:img_story_coffee" to "Morning Brew",
        "res:img_reel_sunset" to "Lake Twilight",
        "res:img_auth_hero" to "Golden Skyline"
    )

    fun resolveDrawableRes(mediaData: String): Int? = when (mediaData) {
        "res:img_explore_kigali" -> R.drawable.img_explore_kigali_1798057313454
        "res:img_story_coffee" -> R.drawable.img_story_coffee_1798057315283
        "res:img_reel_sunset" -> R.drawable.img_reel_sunset_1798057315183
        "res:img_auth_hero" -> R.drawable.img_auth_hero_1798057313743
        else -> null
    }

    fun isBase64Image(mediaData: String): Boolean =
        mediaData.startsWith("data:image/") && mediaData.contains("base64,")

    fun isVideoUri(context: Context, uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri).orEmpty()
        return mime.startsWith("video/")
    }

    fun decodeBase64Bitmap(mediaData: String): Bitmap? {
        if (!isBase64Image(mediaData)) return null
        val key = mediaData.hashCode().toString() + "_" + mediaData.length
        bitmapCache.get(key)?.let { return it }
        return try {
            val encoded = mediaData.substringAfter("base64,")
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bitmap != null) {
                bitmapCache.put(key, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun isCloudVideoData(videoData: String): Boolean =
        CloudinaryUploader.isHttpsUrl(videoData) ||
            (videoData.startsWith("data:video/") && videoData.contains("base64,"))

    fun inspectUriSizeBytes(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0L) afd.length else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun sha256Prefix(input: String, hexChars: Int = 16): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString().take(hexChars)
    }

    fun shrinkBase64Image(mediaData: String, maxLength: Int, maxDim: Int = 256): String {
        if (mediaData.length <= maxLength || !isBase64Image(mediaData)) return mediaData.take(maxLength)
        return try {
            val encoded = mediaData.substringAfter("base64,")
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return ""
            val scaled = scaleDownBitmap(raw, maxDim)
            compressImageToDataUri(scaled, maxLength).orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun formatBytesCompact(bytes: Long): String = when {
        bytes <= 0L -> "0 KB"
        bytes < 1024L * 1024L -> String.format("%d KB", ((bytes + 1023L) / 1024L).coerceAtLeast(1L))
        else -> String.format("%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
    }

    fun resolvePlayableVideoUri(context: Context, videoData: String, localVideoUri: String): Uri? {
        // 1. Prefer existing local file if present for zero-latency playback on uploader device
        if (localVideoUri.isNotBlank()) {
            if (localVideoUri.startsWith("content://") || localVideoUri.startsWith("http")) {
                return Uri.parse(localVideoUri)
            }
            val file = File(localVideoUri)
            if (file.exists() && file.length() > 0L) {
                return Uri.fromFile(file)
            }
        }
        // 2. Stream HTTPS cloud video (e.g., Cloudinary secure_url) on every device
        if (CloudinaryUploader.isHttpsUrl(videoData)) {
            return Uri.parse(videoData)
        }
        // 3. Otherwise decode inline base64 videoData atomically into a cached temp MP4 file
        if (videoData.startsWith("data:video/") && videoData.contains("base64,")) {
            return try {
                val cacheDir = File(context.cacheDir, "turaburane_videos").apply { mkdirs() }
                val cacheKey = "${sha256Prefix(videoData, 16)}_${videoData.length}"
                val outFile = File(cacheDir, "clip_${cacheKey}.mp4")
                if (!outFile.exists() || outFile.length() == 0L) {
                    val tmpFile = File(cacheDir, "clip_${cacheKey}.mp4.tmp")
                    val raw = Base64.decode(videoData.substringAfter("base64,"), Base64.DEFAULT)
                    if (raw.isEmpty()) return null
                    tmpFile.outputStream().use { out ->
                        out.write(raw)
                        out.flush()
                    }
                    if (outFile.exists()) outFile.delete()
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.copyTo(outFile, overwrite = true)
                        tmpFile.delete()
                    }
                }
                if (outFile.exists() && outFile.length() > 0L) Uri.fromFile(outFile) else null
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    fun hasPlayableVideo(context: Context, videoData: String, localVideoUri: String): Boolean {
        if (isCloudVideoData(videoData)) return true
        if (localVideoUri.isNotBlank()) {
            if (localVideoUri.startsWith("content://") || localVideoUri.startsWith("http")) return true
            val file = File(localVideoUri)
            return file.exists() && file.length() > 0L
        }
        return false
    }

    suspend fun processVideoUri(
        context: Context,
        uri: Uri,
        filter: PhotoFilter = PhotoFilter.ORIGINAL
    ): ProcessedVideo? = withContext(Dispatchers.IO) {
        val videoDir = File(context.filesDir, "turaburane_videos").apply { mkdirs() }
        val destFile = File(videoDir, "vid_${UUID.randomUUID()}.mp4")
        try {
            // Copy video to app-private directory so playback survives reboot/permission expiry
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: run {
                destFile.delete()
                return@withContext null
            }

            if (destFile.length() == 0L) {
                destFile.delete()
                return@withContext null
            }

            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var frameBitmap: Bitmap? = null
            try {
                retriever.setDataSource(destFile.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                frameBitmap = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val videoSizeBytes = destFile.length()
            val thumbBase64 = if (frameBitmap != null) {
                val scaled = scaleDownBitmap(frameBitmap, 480)
                val filtered = applyFilter(scaled, filter)
                // Keep thumbnail compact (~64 KB) so avatar + thumbnail + inline MP4 fit inside Firestore 1 MiB limit
                compressImageToDataUri(filtered, 64_000) ?: "res:img_reel_sunset"
            } else {
                "res:img_reel_sunset"
            }

            // Prefer Cloudinary when configured so full-size videos & reels stream on every device!
            if (CloudinaryUploader.isConfigured) {
                val uploadResult = CloudinaryUploader.uploadVideoFile(destFile)
                val uploaded = uploadResult.getOrNull()
                if (uploaded != null) {
                    val finalPoster = uploaded.posterUrl.ifBlank { thumbBase64 }
                    val finalDuration = if (durationMs > 0L) durationMs else uploaded.durationMs
                    return@withContext ProcessedVideo(
                        thumbnailBase64 = finalPoster,
                        videoDataBase64 = uploaded.secureUrl,
                        localVideoPath = destFile.absolutePath,
                        durationMs = finalDuration,
                        videoSizeBytes = videoSizeBytes,
                        isCloudSynced = true
                    )
                } else {
                    val errMsg = uploadResult.exceptionOrNull()?.message.orEmpty()
                        .ifBlank { "Unable to reach Cloudinary." }
                    return@withContext ProcessedVideo(
                        thumbnailBase64 = thumbBase64,
                        videoDataBase64 = "",
                        localVideoPath = destFile.absolutePath,
                        durationMs = durationMs,
                        videoSizeBytes = videoSizeBytes,
                        isCloudSynced = false,
                        uploadError = errMsg
                    )
                }
            }

            // Fallback when Cloudinary is not configured: inline small MP4 bytes into Firestore
            val candidateBase64 = if (videoSizeBytes in 1..MAX_VIDEO_RAW_BYTES_FOR_CLOUD) {
                VIDEO_BASE64_PREFIX + Base64.encodeToString(destFile.readBytes(), Base64.NO_WRAP)
            } else {
                ""
            }
            val videoBase64 = candidateBase64.takeIf { it.length <= MAX_VIDEO_CLOUD_BASE64_LENGTH }.orEmpty()

            ProcessedVideo(
                thumbnailBase64 = thumbBase64,
                videoDataBase64 = videoBase64,
                localVideoPath = destFile.absolutePath,
                durationMs = durationMs,
                videoSizeBytes = videoSizeBytes,
                isCloudSynced = videoBase64.isNotBlank()
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            destFile.delete()
            throw e
        } catch (_: Exception) {
            destFile.delete()
            null
        }
    }

    fun filterColorMatrix(filter: PhotoFilter): ColorMatrix {
        return when (filter) {
            PhotoFilter.ORIGINAL -> ColorMatrix()
            PhotoFilter.WARM -> ColorMatrix(
                floatArrayOf(
                    1.15f, 0f, 0f, 0f, 12f,
                    0f, 1.03f, 0f, 0f, 4f,
                    0f, 0f, 0.86f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilter.COOL -> ColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, -6f,
                    0f, 1.00f, 0f, 0f, 4f,
                    0f, 0f, 1.18f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilter.NOIR -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.18f, 0f, 0f, 0f, -18f,
                            0f, 1.18f, 0f, 0f, -18f,
                            0f, 0f, 1.18f, 0f, -18f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            PhotoFilter.VINTAGE -> ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 8f,
                    0.349f, 0.686f, 0.168f, 0f, 6f,
                    0.272f, 0.534f, 0.131f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilter.FADE -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, 22f,
                    0f, 0.88f, 0f, 0f, 22f,
                    0f, 0f, 0.90f, 0f, 24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, prefix: String): File? {
        val tempFile = File(context.cacheDir, "${prefix}_${UUID.randomUUID()}.tmp")
        return try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { out ->
                    input.copyTo(out)
                }
            } ?: 0L
            if (copied > 0L && tempFile.exists() && tempFile.length() > 0L) {
                tempFile
            } else {
                tempFile.delete()
                null
            }
        } catch (_: Exception) {
            tempFile.delete()
            null
        }
    }

    private fun decodeBitmapFromFile(file: File, maxDim: Int): Bitmap? {
        val decodedFromFactory = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                var sampleSize = 1
                while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.let { bmp ->
                    rotateFileIfNeeded(file, bmp)
                }
            } else {
                null
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        if (decodedFromFactory != null) return ensureSoftwareArgb(decodedFromFactory)

        // Fallback for HEIC / HEIF / AVIF / 10-bit HDR formats on Android 9+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return try {
                val source = ImageDecoder.createSource(file)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val maxSide = max(info.size.width, info.size.height)
                    if (maxSide > maxDim) {
                        val ratio = maxDim.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).toInt().coerceAtLeast(1),
                            (info.size.height * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
                ensureSoftwareArgb(decoded)
            } catch (_: OutOfMemoryError) {
                null
            } catch (e: Exception) {
                Log.w("MediaUtils", "ImageDecoder fallback failed: ${e.message}")
                null
            }
        }
        return null
    }

    private fun ensureSoftwareArgb(bitmap: Bitmap): Bitmap {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        if (!isHardware && bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        return try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        } catch (_: Exception) {
            bitmap
        }
    }

    suspend fun encodeUriToBase64(
        context: Context,
        uri: Uri,
        filter: PhotoFilter = PhotoFilter.ORIGINAL,
        maxDim: Int = MAX_IMAGE_DIMENSION,
        maxBytes: Int = MAX_IMAGE_BASE64_LENGTH
    ): String? = withContext(Dispatchers.IO) {
        val srcFile = copyUriToTempFile(context, uri, "imgsrc") ?: return@withContext null
        try {
            val decoded = decodeBitmapFromFile(srcFile, maxDim) ?: return@withContext null
            val scaled = scaleDownBitmap(decoded, maxDim)
            val filtered = applyFilter(scaled, filter)
            compressImageToDataUri(filtered, maxBytes)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.w("MediaUtils", "encodeUriToBase64 failed: ${e.message}")
            null
        } finally {
            srcFile.delete()
        }
    }

    /**
     * Uploads a filtered photo directly to Cloudinary when configured (crisp up to 1280px HTTPS URL),
     * or falls back to compressed base64 from the same local copy when upload fails or isn't configured.
     */
    suspend fun uploadOrEncodeImage(
        context: Context,
        uri: Uri,
        filter: PhotoFilter = PhotoFilter.ORIGINAL,
        maxDim: Int = MAX_IMAGE_DIMENSION,
        maxBytes: Int = MAX_IMAGE_BASE64_LENGTH
    ): String? = withContext(Dispatchers.IO) {
        val srcFile = copyUriToTempFile(context, uri, "imgsrc") ?: return@withContext null
        val uploadFile = File(context.cacheDir, "img_${UUID.randomUUID()}.jpg")
        try {
            val targetDim = if (CloudinaryUploader.isConfigured) maxOf(maxDim, 1280) else maxDim
            val decoded = decodeBitmapFromFile(srcFile, targetDim) ?: return@withContext null
            val scaled = scaleDownBitmap(decoded, targetDim)
            val filtered = applyFilter(scaled, filter)

            if (CloudinaryUploader.isConfigured) {
                try {
                    uploadFile.outputStream().use { out ->
                        filtered.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        out.flush()
                    }
                    if (uploadFile.exists() && uploadFile.length() > 0L) {
                        val result = CloudinaryUploader.uploadImageFile(uploadFile)
                        val uploaded = result.getOrNull()
                        if (uploaded != null) return@withContext uploaded.secureUrl
                        Log.w(
                            "MediaUtils",
                            "Cloudinary photo upload failed, falling back to inline JPEG: ${result.exceptionOrNull()?.message}"
                        )
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w("MediaUtils", "Cloudinary photo upload exception, falling back: ${e.message}")
                }
            }

            // Always fall back cleanly using the already-decoded bitmap (no second URI open needed)
            val compactBitmap = scaleDownBitmap(filtered, maxDim)
            compressImageToDataUri(compactBitmap, maxBytes)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.w("MediaUtils", "uploadOrEncodeImage failed: ${e.message}")
            null
        } finally {
            srcFile.delete()
            uploadFile.delete()
        }
    }

    private fun rotateFileIfNeeded(file: File, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) bitmap
            else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: Throwable) {
            bitmap
        }
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        val largest = max(width, height)
        if (largest <= maxDim) return source
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun applyFilter(source: Bitmap, filter: PhotoFilter): Bitmap {
        val safeSource = ensureSoftwareArgb(source)
        if (filter == PhotoFilter.ORIGINAL) return safeSource
        val output = Bitmap.createBitmap(safeSource.width, safeSource.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(filterColorMatrix(filter))
        }
        canvas.drawBitmap(safeSource, 0f, 0f, paint)
        return output
    }

    private fun compressImageToDataUri(bitmap: Bitmap, maxLength: Int): String? {
        val safeBitmap = ensureSoftwareArgb(bitmap)
        var quality = 74
        while (quality >= 22) {
            val stream = ByteArrayOutputStream()
            safeBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            val encoded = IMAGE_BASE64_PREFIX + Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxLength) return encoded
            quality -= 12
        }
        for (dim in listOf(480, 380, 280, 200)) {
            val small = scaleDownBitmap(safeBitmap, dim)
            for (q in listOf(50, 36, 24)) {
                val stream = ByteArrayOutputStream()
                small.compress(Bitmap.CompressFormat.JPEG, q, stream)
                val encoded = IMAGE_BASE64_PREFIX + Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxLength) return encoded
            }
        }
        return null
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format("%d:%02d", mins, secs)
    }

    fun formatRelativeTime(timestamp: Timestamp?): String {
        val ts = timestamp ?: return "now"
        val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        val weeks = days / 7L
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            hours < 24 -> "${hours}h"
            days < 7 -> "${days}d"
            else -> "${weeks}w"
        }
    }

    fun formatCount(count: Long): String = when {
        count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0).replace(".0", "")
        count >= 1_000L -> String.format("%.1fK", count / 1_000.0).replace(".0", "")
        else -> count.toString()
    }

    fun deterministicConversationId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun sanitizeUsername(rawName: String?, email: String?): String {
        val seed = rawName?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore("@")
            ?: "member"
        val cleaned = seed.lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .take(24)
        return if (cleaned.length >= 2) cleaned else "turaburane"
    }
}
