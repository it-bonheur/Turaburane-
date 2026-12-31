package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ChatAttachmentPayload(
    val type: String, // "image", "video", "document", "audio"
    val dataUri: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

sealed class ChatAttachmentResult {
    data class Ready(val payload: ChatAttachmentPayload) : ChatAttachmentResult()
    data object TooLarge : ChatAttachmentResult()
    data object Unreadable : ChatAttachmentResult()
}

object ChatFileUtils {
    const val TYPE_IMAGE = "image"
    const val TYPE_VIDEO = "video"
    const val TYPE_DOCUMENT = "document"
    const val TYPE_AUDIO = "audio"

    // Keeps base64 data URI <= ~665 KB (comfortably inside the 700 KB rule & 1 MiB Firestore doc cap)
    const val MAX_RAW_FILE_BYTES = 480_000L
    const val MAX_BASE64_DATA_URI_CHARS = 700_000

    private const val CACHE_DIR_NAME = "turaburane_chat_files"

    suspend fun prepareAttachment(
        context: Context,
        uri: Uri,
        forcedType: String? = null
    ): ChatAttachmentResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val detectedMime = resolver.getType(uri).orEmpty().ifBlank {
                val ext = MimeTypeMap.getFileExtensionFromUrl(uri.toString()).orEmpty().lowercase(Locale.ROOT)
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext).orEmpty()
            }.ifBlank { "application/octet-stream" }

            var displayName = ""
            var reportedSize = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                        displayName = c.getString(nameIdx).orEmpty()
                    }
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                        reportedSize = c.getLong(sizeIdx)
                    }
                }
            }

            val resolvedType = forcedType?.takeIf { it.isNotBlank() } ?: inferAttachmentType(detectedMime, displayName)
            val safeName = sanitizeFileName(
                raw = displayName.ifBlank { defaultNameForType(resolvedType, detectedMime) },
                fallback = defaultNameForType(resolvedType, detectedMime)
            )

            // When Cloudinary is configured, upload photos/videos/audio/documents up to 10 MB directly!
            if (CloudinaryUploader.isConfigured) {
                val maxBytes = CloudinaryUploader.MAX_CHAT_UPLOAD_BYTES
                if (reportedSize > maxBytes) {
                    return@withContext ChatAttachmentResult.TooLarge
                }
                val resourceType = when (resolvedType) {
                    TYPE_IMAGE -> "image"
                    TYPE_VIDEO, TYPE_AUDIO -> "video"
                    else -> "raw"
                }
                val uploaded = CloudinaryUploader.uploadUri(
                    context = context,
                    uri = uri,
                    fileName = safeName,
                    mimeType = detectedMime,
                    resourceType = resourceType,
                    folder = "turaburane/chat",
                    maxBytes = maxBytes
                ).getOrNull()
                if (uploaded != null) {
                    return@withContext ChatAttachmentResult.Ready(
                        ChatAttachmentPayload(
                            type = resolvedType,
                            dataUri = uploaded.secureUrl,
                            fileName = if (resolvedType == TYPE_IMAGE) ensureExtension(safeName, "jpg") else safeName.take(150),
                            mimeType = detectedMime.take(96).ifBlank { "application/octet-stream" },
                            sizeBytes = uploaded.bytes.coerceAtLeast(1L)
                        )
                    )
                }
            }

            // Photos are automatically resized & JPEG-compressed so they always fit comfortably
            if (resolvedType == TYPE_IMAGE) {
                val encoded = MediaUtils.encodeUriToBase64(context, uri)
                if (encoded.isNullOrBlank()) return@withContext ChatAttachmentResult.Unreadable
                val dataUri = if (encoded.startsWith("data:")) encoded else "data:image/jpeg;base64,$encoded"
                if (dataUri.length > MAX_BASE64_DATA_URI_CHARS) return@withContext ChatAttachmentResult.TooLarge
                val approxBytes = estimateDecodedBytes(dataUri)
                return@withContext ChatAttachmentResult.Ready(
                    ChatAttachmentPayload(
                        type = TYPE_IMAGE,
                        dataUri = dataUri,
                        fileName = ensureExtension(safeName, "jpg"),
                        mimeType = "image/jpeg",
                        sizeBytes = approxBytes
                    )
                )
            }

            if (reportedSize > MAX_RAW_FILE_BYTES) {
                return@withContext ChatAttachmentResult.TooLarge
            }

            val bytes = readBoundedBytes(resolver.openInputStream(uri), MAX_RAW_FILE_BYTES.toInt())
                ?: return@withContext ChatAttachmentResult.TooLarge
            if (bytes.isEmpty()) return@withContext ChatAttachmentResult.Unreadable

            val mimeForUri = detectedMime.take(96).ifBlank { "application/octet-stream" }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:$mimeForUri;base64,$b64"
            if (dataUri.length > MAX_BASE64_DATA_URI_CHARS) {
                return@withContext ChatAttachmentResult.TooLarge
            }

            ChatAttachmentResult.Ready(
                ChatAttachmentPayload(
                    type = resolvedType,
                    dataUri = dataUri,
                    fileName = safeName.take(150),
                    mimeType = mimeForUri,
                    sizeBytes = bytes.size.toLong()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ChatAttachmentResult.Unreadable
        }
    }

    private fun readBoundedBytes(stream: java.io.InputStream?, maxBytes: Int): ByteArray? {
        if (stream == null) return ByteArray(0)
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }

    suspend fun materializeToFile(
        context: Context,
        message: ChatMessage
    ): File? = withContext(Dispatchers.IO) {
        if (!message.hasAttachment()) return@withContext null
        try {
            val dir = File(context.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
            val key = message.id.ifBlank { message.attachmentName.hashCode().toString() }
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .take(40)
            val cleanName = sanitizeFileName(
                message.attachmentName,
                defaultNameForType(message.attachmentType, message.attachmentMime)
            )
            val outFile = File(dir, "${key}_$cleanName")
            if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

            if (CloudinaryUploader.isHttpsUrl(message.attachmentData)) {
                val downloaded = CloudinaryUploader.downloadToFile(message.attachmentData, outFile)
                return@withContext if (downloaded) outFile else null
            }

            val base64Part = if (message.attachmentData.contains(",")) {
                message.attachmentData.substringAfter(",")
            } else {
                message.attachmentData
            }
            val decoded = Base64.decode(base64Part, Base64.DEFAULT)
            val tempFile = File(dir, "${key}_$cleanName.tmp")
            tempFile.writeBytes(decoded)
            if (!tempFile.renameTo(outFile)) {
                outFile.writeBytes(decoded)
                tempFile.delete()
            }
            outFile
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun openFileExternally(context: Context, file: File, mimeType: String): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val resolvedMime = mimeType.ifBlank { guessMimeFromName(file.name) }
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(viewIntent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareFileExternally(context: Context, file: File, mimeType: String, caption: String = ""): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val resolvedMime = mimeType.ifBlank { guessMimeFromName(file.name) }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = resolvedMime
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Prepares a recorded AAC (.m4a) voice note file for sending via Cloudinary (preferred)
     * or bounded base64 fallback, deleting the temporary recording file afterwards.
     */
    suspend fun prepareAudioFile(
        context: Context,
        file: File,
        durationMs: Long
    ): ChatAttachmentResult = withContext(Dispatchers.IO) {
        try {
            if (!file.exists() || file.length() <= 0L) {
                return@withContext ChatAttachmentResult.Unreadable
            }
            val secs = (durationMs / 1000L).coerceAtLeast(1L)
            val safeName = "voice_${secs}s_${System.currentTimeMillis() / 1000L}.m4a"
            val mimeType = "audio/mp4"

            if (CloudinaryUploader.isConfigured) {
                val maxBytes = CloudinaryUploader.MAX_CHAT_UPLOAD_BYTES
                if (file.length() > maxBytes) {
                    return@withContext ChatAttachmentResult.TooLarge
                }
                val uploaded = CloudinaryUploader.uploadUri(
                    context = context,
                    uri = Uri.fromFile(file),
                    fileName = safeName,
                    mimeType = mimeType,
                    resourceType = "video",
                    folder = "turaburane/chat",
                    maxBytes = maxBytes
                ).getOrNull()
                if (uploaded != null) {
                    return@withContext ChatAttachmentResult.Ready(
                        ChatAttachmentPayload(
                            type = TYPE_AUDIO,
                            dataUri = uploaded.secureUrl,
                            fileName = safeName,
                            mimeType = mimeType,
                            sizeBytes = uploaded.bytes.coerceAtLeast(file.length())
                        )
                    )
                }
            }

            if (file.length() > MAX_RAW_FILE_BYTES) {
                return@withContext ChatAttachmentResult.TooLarge
            }
            val bytes = file.readBytes()
            if (bytes.isEmpty()) return@withContext ChatAttachmentResult.Unreadable
            val dataUri = "data:$mimeType;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
            if (dataUri.length > MAX_BASE64_DATA_URI_CHARS) {
                return@withContext ChatAttachmentResult.TooLarge
            }
            ChatAttachmentResult.Ready(
                ChatAttachmentPayload(
                    type = TYPE_AUDIO,
                    dataUri = dataUri,
                    fileName = safeName,
                    mimeType = mimeType,
                    sizeBytes = bytes.size.toLong()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ChatAttachmentResult.Unreadable
        } finally {
            try {
                file.delete()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Saves chat media/documents directly to the user's device using zero-permission
     * scoped MediaStore on Android 10+ (API 29+) and app-external storage on API 24-28.
     */
    suspend fun saveAttachmentToDevice(
        context: Context,
        message: ChatMessage
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val source = materializeToFile(context, message)
                ?: return@withContext Result.failure(IllegalStateException("File unavailable"))
            val rawMime = message.attachmentMime.ifBlank { guessMimeFromName(source.name) }
                .ifBlank { "application/octet-stream" }
            val displayName = sanitizeFileName(
                message.attachmentName.ifBlank { source.name },
                defaultNameForType(message.attachmentType, rawMime)
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val (collection, relativePath) = when (message.attachmentType) {
                    TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/Turaburane"
                    TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/Turaburane"
                    TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/Turaburane"
                    else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/Turaburane"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, rawMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: return@withContext Result.failure(IllegalStateException("Could not create media entry"))
                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        source.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    } ?: return@withContext Result.failure(IllegalStateException("Could not write file"))
                    val doneValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(destUri, doneValues, null, null)
                } catch (e: Exception) {
                    resolver.delete(destUri, null, null)
                    throw e
                }
                Result.success(displayName)
            } else {
                val subDir = when (message.attachmentType) {
                    TYPE_IMAGE -> Environment.DIRECTORY_PICTURES
                    TYPE_VIDEO -> Environment.DIRECTORY_MOVIES
                    TYPE_AUDIO -> Environment.DIRECTORY_MUSIC
                    else -> Environment.DIRECTORY_DOWNLOADS
                }
                val baseDir = context.getExternalFilesDir(subDir) ?: context.filesDir
                val targetDir = File(baseDir, "Turaburane").apply { mkdirs() }
                var target = File(targetDir, displayName)
                if (target.exists()) {
                    val base = displayName.substringBeforeLast('.')
                    val ext = displayName.substringAfterLast('.', "")
                    val dotExt = if (ext.isNotBlank() && ext != displayName) ".$ext" else ""
                    target = File(targetDir, "${base}_${System.currentTimeMillis() / 1000L}$dotExt")
                }
                source.copyTo(target, overwrite = true)
                Result.success(target.name)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isSameCalendarDay(a: Timestamp?, b: Timestamp?): Boolean {
        if (a == null || b == null) return false
        val calA = Calendar.getInstance().apply { time = a.toDate() }
        val calB = Calendar.getInstance().apply { time = b.toDate() }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun formatChatDateStamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val target = Calendar.getInstance().apply { time = date }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
            target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) ->
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(date)
            else ->
                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        }
    }

    fun inferAttachmentType(mimeType: String, fileName: String): String {
        val m = mimeType.lowercase(Locale.ROOT)
        return when {
            m.startsWith("image/") -> TYPE_IMAGE
            m.startsWith("video/") -> TYPE_VIDEO
            m.startsWith("audio/") -> TYPE_AUDIO
            else -> {
                val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                when (ext) {
                    "jpg", "jpeg", "png", "webp", "gif" -> TYPE_IMAGE
                    "mp4", "mkv", "mov", "webm", "3gp" -> TYPE_VIDEO
                    "mp3", "m4a", "aac", "wav", "ogg", "opus", "flac" -> TYPE_AUDIO
                    else -> TYPE_DOCUMENT
                }
            }
        }
    }

    fun formatPreviewLabel(
        attachmentType: String,
        attachmentName: String = ""
    ): String {
        val cleanName = attachmentName.trim()
        return when (attachmentType) {
            TYPE_IMAGE -> "Photo"
            TYPE_VIDEO -> "Video"
            TYPE_AUDIO -> if (cleanName.isNotBlank()) "Audio · $cleanName" else "Audio"
            TYPE_DOCUMENT -> if (cleanName.isNotBlank()) "File · $cleanName" else "Document"
            else -> ""
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun extensionBadge(fileName: String, mimeType: String, type: String): String {
        val ext = fileName.substringAfterLast('.', "").uppercase(Locale.ROOT)
        if (ext.isNotBlank() && ext.length <= 4 && ext != fileName.uppercase(Locale.ROOT)) {
            return ext
        }
        val m = mimeType.lowercase(Locale.ROOT)
        return when {
            m.contains("pdf") -> "PDF"
            m.contains("word") || m.contains("document") -> "DOC"
            m.contains("sheet") || m.contains("excel") || m.contains("csv") -> "XLS"
            m.contains("presentation") || m.contains("powerpoint") -> "PPT"
            m.contains("zip") || m.contains("rar") || m.contains("compressed") -> "ZIP"
            m.contains("text") -> "TXT"
            type == TYPE_AUDIO -> "AUD"
            type == TYPE_VIDEO -> "VID"
            type == TYPE_IMAGE -> "IMG"
            else -> "FILE"
        }
    }

    fun sanitizeFileName(raw: String, fallback: String): String {
        val cleaned = raw
            .replace('\\', '_')
            .replace('/', '_')
            .replace("..", "_")
            .replace(Regex("[\\x00-\\x1F]"), "")
            .trim()
        return cleaned.ifBlank { fallback }.take(120)
    }

    private fun ensureExtension(name: String, ext: String): String {
        return if (name.contains('.')) name else "$name.$ext"
    }

    private fun defaultNameForType(type: String, mimeType: String): String {
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.lowercase(Locale.ROOT).orEmpty()
        val suffix = if (ext.isNotBlank()) ".$ext" else when (type) {
            TYPE_IMAGE -> ".jpg"
            TYPE_VIDEO -> ".mp4"
            TYPE_AUDIO -> ".m4a"
            else -> ".bin"
        }
        val base = when (type) {
            TYPE_IMAGE -> "photo"
            TYPE_VIDEO -> "video"
            TYPE_AUDIO -> "audio"
            else -> "document"
        }
        return "${base}_${System.currentTimeMillis() / 1000L}$suffix"
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun estimateDecodedBytes(dataUri: String): Long {
        val b64 = if (dataUri.contains(",")) dataUri.substringAfter(",") else dataUri
        return ((b64.length * 3L) / 4L).coerceAtLeast(0L)
    }
}
