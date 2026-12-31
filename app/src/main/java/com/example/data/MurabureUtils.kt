package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Helpers for Murabure anonymous groups (salted PBKDF2 password hashing,
 * referral code generation, anonymous aliases) and persistent chat wallpapers.
 */
object MurabureUtils {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val BG_DIR = "chat_backgrounds"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_KEY_BITS = 256
    private const val PREFIX_SHA256 = "pbkdf2"
    private const val PREFIX_SHA1_LEGACY_API = "pbkdf2s1"

    private val ADJECTIVES = listOf(
        "Silent", "Hidden", "Quiet", "Ghost", "Velvet", "Midnight",
        "Echo", "Cloud", "Silver", "Shadow", "Calm", "Amber",
        "Lunar", "Wild", "Swift", "Kind", "Cosmic", "Mystic"
    )

    private val NOUNS = listOf(
        "Owl", "Fox", "Wave", "Star", "Hawk", "Mist",
        "Lotus", "Spark", "Moon", "River", "Wolf", "Fern",
        "Comet", "Pine", "Crow", "Drift", "Reed", "Lynx"
    )

    val ANON_COLORS: List<Long> = listOf(
        0xFF6366F1L, // Indigo
        0xFFEC4899L, // Pink
        0xFF10B981L, // Emerald
        0xFFF59E0BL, // Amber
        0xFF0EA5E9L, // Sky
        0xFF8B5CF6L, // Violet
        0xFFEF4444L, // Red
        0xFF14B8A6L  // Teal
    )

    private val secureRandom = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun decodeSalt(saltHex: String): ByteArray {
        val clean = saltHex.trim()
        return if (clean.length >= 2 && clean.length % 2 == 0 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } else {
            clean.toByteArray(Charsets.UTF_8)
        }
    }

    private fun derivePbkdf2Hex(
        algorithm: String,
        saltBytes: ByteArray,
        rawPassword: String,
        iterations: Int
    ): String {
        val chars = rawPassword.trim().toCharArray()
        val spec = PBEKeySpec(chars, saltBytes, iterations, PBKDF2_KEY_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            val derived = factory.generateSecret(spec).encoded
            return derived.joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    /**
     * Hashes a password with a per-password random salt using PBKDF2 (100,000 iterations).
     */
    fun hashPassword(salt: String, rawPassword: String): String {
        val safeSalt = salt.ifBlank { generateSalt() }
        val saltBytes = decodeSalt(safeSalt)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hex = derivePbkdf2Hex("PBKDF2WithHmacSHA256", saltBytes, rawPassword, PBKDF2_ITERATIONS)
            "$PREFIX_SHA256$$PBKDF2_ITERATIONS$$hex"
        } else {
            val hex = derivePbkdf2Hex("PBKDF2WithHmacSHA1", saltBytes, rawPassword, PBKDF2_ITERATIONS)
            "$PREFIX_SHA1_LEGACY_API$$PBKDF2_ITERATIONS$$hex"
        }
    }

    /**
     * Verifies a password against a salted PBKDF2 hash (or legacy salted SHA-256 hash)
     * using constant-time byte comparison.
     */
    fun verifyPassword(salt: String, rawPassword: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank()) return true
        val actual = when {
            expectedHash.startsWith("$PREFIX_SHA256$") -> {
                val parts = expectedHash.split('$')
                val iterations = parts.getOrNull(1)?.toIntOrNull() ?: return false
                if (iterations < 1_000 || iterations > 500_000) return false
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
                val hex = derivePbkdf2Hex("PBKDF2WithHmacSHA256", decodeSalt(salt), rawPassword, iterations)
                "$PREFIX_SHA256$$iterations$$hex"
            }
            expectedHash.startsWith("$PREFIX_SHA1_LEGACY_API$") -> {
                val parts = expectedHash.split('$')
                val iterations = parts.getOrNull(1)?.toIntOrNull() ?: return false
                if (iterations < 1_000 || iterations > 500_000) return false
                val hex = derivePbkdf2Hex("PBKDF2WithHmacSHA1", decodeSalt(salt), rawPassword, iterations)
                "$PREFIX_SHA1_LEGACY_API$$iterations$$hex"
            }
            else -> {
                // Backward compatibility for legacy salted SHA-256 hashes
                val md = MessageDigest.getInstance("SHA-256")
                val input = "$salt:${rawPassword.trim()}".toByteArray(Charsets.UTF_8)
                md.digest(input).joinToString("") { "%02x".format(it) }
            }
        }
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun generateReferralCode(): String {
        val suffix = buildString {
            repeat(6) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
        return "MRB-$suffix"
    }

    fun normalizeReferralCode(raw: String): String {
        return raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9-]"), "")
            .take(20)
    }

    fun randomAlias(): String {
        val adj = ADJECTIVES[secureRandom.nextInt(ADJECTIVES.size)]
        val noun = NOUNS[secureRandom.nextInt(NOUNS.size)]
        val num = 10 + secureRandom.nextInt(89)
        return "$adj $noun $num"
    }

    fun randomColor(): Long = ANON_COLORS[secureRandom.nextInt(ANON_COLORS.size)]

    /**
     * Copies and downscales a picked gallery image into app-private storage so a custom
     * chat wallpaper persists reliably across restarts with zero storage permissions.
     */
    suspend fun saveChatBackground(
        context: Context,
        chatKey: String,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        try {
            val safeKey = chatKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
            val dir = File(context.filesDir, BG_DIR).apply { mkdirs() }
            val outFile = File(dir, "bg_${safeKey}.jpg")
            val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext null
            if (rawBytes.isEmpty()) return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxDim = 1080
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: return@withContext null
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (!decoded.isRecycled) decoded.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun removeChatBackground(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == BG_DIR) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
