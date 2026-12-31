package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CloudinaryUploadResult(
    val secureUrl: String,
    val publicId: String,
    val resourceType: String,
    val posterUrl: String = "",
    val durationMs: Long = 0L,
    val bytes: Long = 0L
)

data class CloudinaryAssetRef(
    val publicId: String,
    val resourceType: String
)

/**
 * Handles unsigned HTTPS uploads to Cloudinary using CLOUDINARY_CLOUD_NAME and
 * CLOUDINARY_UPLOAD_PRESET injected via BuildConfig from AI Studio Secrets.
 * Never embeds CLOUDINARY_API_SECRET in the Android client.
 */
object CloudinaryUploader {
    const val MAX_VIDEO_UPLOAD_BYTES = 100_000_000L // 100 MB (Cloudinary free plan video limit)
    const val MAX_CHAT_UPLOAD_BYTES = 10_000_000L // 10 MB (matches firestore.rules attachmentSizeBytes)

    // Public unsigned upload config fallback (never put CLOUDINARY_API_KEY or CLOUDINARY_API_SECRET here).
    // Values supplied through AI Studio Secrets (BuildConfig) always take priority.
    private const val DEFAULT_CLOUD_NAME = "v3eba25t"
    private const val DEFAULT_UPLOAD_PRESET = "tb_db1"

    private val cloudNameRegex = Regex("^[a-zA-Z0-9_-]{2,80}$")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val imageClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun configuredCloudName(): String {
        val fromBuildConfig = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
        return if (fromBuildConfig.isNotBlank() && !fromBuildConfig.startsWith("YOUR_", ignoreCase = true)) {
            fromBuildConfig
        } else {
            DEFAULT_CLOUD_NAME
        }
    }

    private fun configuredUploadPreset(): String {
        val fromBuildConfig = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
        return if (fromBuildConfig.isNotBlank() && !fromBuildConfig.startsWith("YOUR_", ignoreCase = true)) {
            fromBuildConfig
        } else {
            DEFAULT_UPLOAD_PRESET
        }
    }

    val isConfigured: Boolean
        get() {
            val cloud = configuredCloudName()
            val preset = configuredUploadPreset()
            return cloudNameRegex.matches(cloud) &&
                preset.isNotBlank() &&
                !cloud.startsWith("YOUR_", ignoreCase = true) &&
                !preset.startsWith("YOUR_", ignoreCase = true)
        }

    fun isHttpsUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) && value.length <= 2048

    suspend fun uploadVideoFile(
        file: File,
        folder: String = "turaburane/videos"
    ): Result<CloudinaryUploadResult> = uploadFile(
        file = file,
        fileName = file.name.ifBlank { "video_${UUID.randomUUID()}.mp4" },
        mimeType = "video/mp4",
        resourceType = "video",
        folder = folder,
        maxBytes = MAX_VIDEO_UPLOAD_BYTES
    )

    suspend fun uploadImageFile(
        file: File,
        mimeType: String = "image/jpeg",
        folder: String = "turaburane/images"
    ): Result<CloudinaryUploadResult> = uploadFile(
        file = file,
        fileName = file.name.ifBlank { "image_${UUID.randomUUID()}.jpg" },
        mimeType = mimeType.ifBlank { "image/jpeg" },
        resourceType = "image",
        folder = folder,
        maxBytes = MAX_CHAT_UPLOAD_BYTES
    )

    suspend fun uploadUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        resourceType: String,
        folder: String = "turaburane/chat",
        maxBytes: Long = MAX_CHAT_UPLOAD_BYTES
    ): Result<CloudinaryUploadResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloudinary is not configured yet."))
        }
        val safeExt = fileName.substringAfterLast('.', "").take(10).ifBlank {
            when (resourceType) {
                "video" -> "mp4"
                "image" -> "jpg"
                else -> "bin"
            }
        }
        val tempFile = File(context.cacheDir, "cld_${UUID.randomUUID()}.$safeExt")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    val buf = ByteArray(16_384)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds ${MediaUtils.formatBytesCompact(maxBytes)} upload limit.")
                            )
                        }
                        output.write(buf, 0, read)
                    }
                    total
                }
            } ?: 0L

            if (copied <= 0L) {
                return@withContext Result.failure(IllegalStateException("Could not read selected file."))
            }

            uploadFile(
                file = tempFile,
                fileName = fileName.ifBlank { tempFile.name },
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                resourceType = resourceType,
                folder = folder,
                maxBytes = maxBytes
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun uploadFile(
        file: File,
        fileName: String,
        mimeType: String,
        resourceType: String,
        folder: String,
        maxBytes: Long
    ): Result<CloudinaryUploadResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloudinary is not configured yet."))
        }
        if (!file.exists() || file.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Selected file is empty or missing."))
        }
        if (file.length() > maxBytes) {
            return@withContext Result.failure(
                IllegalArgumentException("File exceeds ${MediaUtils.formatBytesCompact(maxBytes)} limit.")
            )
        }

        val cloud = configuredCloudName()
        val preset = configuredUploadPreset()
        val safeResourceType = when (resourceType) {
            "image", "video", "raw", "auto" -> resourceType
            else -> "auto"
        }
        val endpoint = "https://api.cloudinary.com/v1_1/$cloud/$safeResourceType/upload"
        val mediaType = mimeType.toMediaTypeOrNull()

        val activeClient = if (safeResourceType == "image") imageClient else client

        fun executeUpload(includeFolder: Boolean): Result<CloudinaryUploadResult> {
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", preset)
            if (includeFolder && folder.isNotBlank()) {
                multipartBuilder.addFormDataPart("folder", folder.take(80))
            }
            multipartBuilder.addFormDataPart(
                "file",
                fileName.take(120),
                file.asRequestBody(mediaType)
            )
            val request = Request.Builder()
                .url(endpoint)
                .post(multipartBuilder.build())
                .build()

            activeClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    val message = serverMsg.ifBlank { "Cloudinary upload failed (HTTP ${response.code})." }
                    Log.w("CloudinaryUploader", "Upload ($safeResourceType) failed: HTTP ${response.code} - $message")
                    return Result.failure(IllegalStateException(message))
                }

                val json = JSONObject(rawBody)
                val secureUrl = json.optString("secure_url").trim()
                if (!isHttpsUrl(secureUrl)) {
                    return Result.failure(
                        IllegalStateException("Cloudinary did not return a valid HTTPS URL.")
                    )
                }
                val publicId = json.optString("public_id").trim()
                val actualType = json.optString("resource_type", safeResourceType)
                val durationSec = json.optDouble("duration", 0.0)
                val durationMs = if (durationSec > 0.0 && !durationSec.isNaN()) {
                    (durationSec * 1000.0).toLong()
                } else {
                    0L
                }
                val bytes = json.optLong("bytes", file.length())
                val posterUrl = if (actualType == "video") buildVideoPosterUrl(secureUrl) else ""

                return Result.success(
                    CloudinaryUploadResult(
                        secureUrl = secureUrl,
                        publicId = publicId,
                        resourceType = actualType,
                        posterUrl = posterUrl,
                        durationMs = durationMs,
                        bytes = bytes
                    )
                )
            }
        }

        try {
            val first = executeUpload(includeFolder = folder.isNotBlank())
            if (first.isSuccess) return@withContext first
            val errMsg = first.exceptionOrNull()?.message.orEmpty()
            if (folder.isNotBlank() && errMsg.contains("folder", ignoreCase = true)) {
                return@withContext executeUpload(includeFolder = false)
            }
            first
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CloudinaryUploader", "Upload ($safeResourceType) exception: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Extracts the Cloudinary public_id and resource_type from a Cloudinary delivery URL.
     */
    fun parseAssetFromUrl(url: String): CloudinaryAssetRef? {
        val trimmed = url.trim()
        if (!trimmed.contains("res.cloudinary.com/", ignoreCase = true)) return null
        val resourceType = when {
            trimmed.contains("/video/upload/") -> "video"
            trimmed.contains("/raw/upload/") -> "raw"
            trimmed.contains("/image/upload/") -> "image"
            else -> return null
        }
        val marker = "/$resourceType/upload/"
        val afterUpload = trimmed.substringAfter(marker, "")
            .substringBefore("?")
            .trimStart('/')
        if (afterUpload.isBlank()) return null

        // Strip optional transformation segments and version prefix (e.g. v1712345678/)
        val segments = afterUpload.split('/').filter { it.isNotBlank() }
        val versionIndex = segments.indexOfFirst { it.length > 1 && it[0] == 'v' && it.substring(1).all(Char::isDigit) }
        val pathSegments = when {
            versionIndex >= 0 && versionIndex + 1 < segments.size -> segments.subList(versionIndex + 1, segments.size)
            else -> segments.dropWhile { it.contains(',') || it.startsWith("so_") || it.startsWith("f_") || it.startsWith("q_") || it.startsWith("w_") || it.startsWith("h_") || it.startsWith("c_") }
        }
        if (pathSegments.isEmpty()) return null
        val joined = pathSegments.joinToString("/")
        val publicId = if (resourceType == "raw") joined else joined.substringBeforeLast('.', joined)
        return publicId.takeIf { it.isNotBlank() }?.let { CloudinaryAssetRef(it, resourceType) }
    }

    /**
     * Generates a lightweight JPEG cover frame URL directly from a Cloudinary video URL.
     */
    fun buildVideoPosterUrl(videoSecureUrl: String): String {
        val marker = "/video/upload/"
        val idx = videoSecureUrl.indexOf(marker)
        if (idx < 0) return ""
        val prefix = videoSecureUrl.substring(0, idx + marker.length)
        val remainder = videoSecureUrl.substring(idx + marker.length)
        val baseWithoutExt = remainder.substringBeforeLast('.', remainder)
        if (baseWithoutExt.isBlank()) return ""
        return "${prefix}so_0,f_jpg,q_auto,w_720/$baseWithoutExt.jpg"
    }

    /**
     * Downloads an HTTPS media/file asset atomically to [destFile] so chat attachments can be
     * opened or shared with external apps.
     */
    suspend fun downloadToFile(url: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        if (!isHttpsUrl(url)) return@withContext false
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        try {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                val body = response.body ?: return@withContext false
                tempFile.outputStream().use { output ->
                    body.byteStream().use { input ->
                        input.copyTo(output)
                    }
                    output.flush()
                }
            }
            if (tempFile.length() <= 0L) {
                tempFile.delete()
                return@withContext false
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }
            destFile.exists() && destFile.length() > 0L
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (_: Exception) {
            tempFile.delete()
            false
        }
    }
}
