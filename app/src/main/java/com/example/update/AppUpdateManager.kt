package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = "",
    val sha256: String = "",
    val mandatory: Boolean = false,
    val fileSizeBytes: Long = 0L
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersionName: String) : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(
        val info: AppUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class Verifying(val info: AppUpdateInfo) : AppUpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : AppUpdateState
    data class NeedsInstallPermission(val info: AppUpdateInfo, val apkFile: File) : AppUpdateState
    data class Error(
        val messageRes: Int,
        val detail: String? = null,
        val retryInfo: AppUpdateInfo? = null
    ) : AppUpdateState
}

object AppUpdateManager {
    private const val TAG = "AppUpdateManager"
    private const val PREFS_NAME = "turaburane_updater"
    private const val KEY_PENDING_VERSION_CODE = "pending_version_code"
    private const val KEY_PENDING_APK_CLEANED_FLAG = "pending_apk_cleaned_flag"
    private const val UPDATES_DIR_NAME = "turaburane_updates"
    private const val APK_FILE_NAME = "turaburane-update.apk"
    private const val APK_PART_FILE_NAME = "turaburane-update.apk.part"
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L // 150 MB safety cap
    private const val GITHUB_REPO_PATTERN = "^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"
    private const val SHA256_PATTERN = "^[0-9a-fA-F]{64}$"

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun updatesDir(context: Context): File {
        val dir = File(context.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun safeUpdateFile(context: Context, name: String): File {
        val dir = updatesDir(context).canonicalFile
        val target = File(dir, name).canonicalFile
        require(target.path.startsWith(dir.path + File.separator)) {
            "Resolved APK path escapes updates directory"
        }
        return target
    }

    /**
     * Checks Firestore `appConfig/latestUpdate` (and optionally the configured GitHub Releases API
     * endpoint) for a newer Turaburane APK version.
     */
    suspend fun checkForUpdate(
        context: Context,
        silentIfUpToDate: Boolean = false
    ): AppUpdateState {
        // Avoid interrupting an active download or install prompt
        val current = _state.value
        if (current is AppUpdateState.Downloading ||
            current is AppUpdateState.Verifying ||
            current is AppUpdateState.ReadyToInstall ||
            current is AppUpdateState.NeedsInstallPermission
        ) {
            return current
        }

        if (!silentIfUpToDate) {
            _state.value = AppUpdateState.Checking
        }

        return withContext(Dispatchers.IO) {
            try {
                val doc = FirebaseFirestore.getInstance()
                    .collection("appConfig")
                    .document("latestUpdate")
                    .get()
                    .await()

                if (!doc.exists()) {
                    val result = if (silentIfUpToDate) AppUpdateState.Idle
                    else AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                    _state.value = result
                    return@withContext result
                }

                val docVersionCode = doc.getLong("versionCode") ?: 0L
                val docVersionName = doc.getString("versionName")?.trim().orEmpty()
                val docApkUrl = doc.getString("apkUrl")?.trim().orEmpty()
                val docReleaseNotes = doc.getString("releaseNotes")?.trim().orEmpty()
                val docSha256 = doc.getString("sha256")?.trim().orEmpty()
                val docMandatory = doc.getBoolean("mandatory") ?: false
                val docGithubRepo = doc.getString("githubRepo")?.trim().orEmpty()
                val docFileSize = doc.getLong("fileSizeBytes") ?: 0L

                val resolved: AppUpdateInfo? = when {
                    docApkUrl.isNotBlank() -> {
                        if (!isSafeHttpsUrl(docApkUrl)) {
                            val err = AppUpdateState.Error(R.string.update_error_no_url)
                            _state.value = err
                            return@withContext err
                        }
                        AppUpdateInfo(
                            versionCode = docVersionCode,
                            versionName = docVersionName.ifBlank { docVersionCode.toString() },
                            apkUrl = docApkUrl,
                            releaseNotes = docReleaseNotes,
                            sha256 = docSha256,
                            mandatory = docMandatory,
                            fileSizeBytes = docFileSize
                        )
                    }
                    docGithubRepo.matches(Regex(GITHUB_REPO_PATTERN)) -> {
                        fetchLatestFromGitHubReleases(
                            repo = docGithubRepo,
                            fallbackMandatory = docMandatory,
                            fallbackVersionCode = docVersionCode,
                            fallbackNotes = docReleaseNotes,
                            fallbackSha256 = docSha256
                        )
                    }
                    else -> null
                }

                if (resolved == null) {
                    val result = if (silentIfUpToDate) AppUpdateState.Idle
                    else AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                    _state.value = result
                    return@withContext result
                }

                val currentCode = getInstalledVersionCode(context)
                val isNewer = when {
                    resolved.versionCode > 0L -> resolved.versionCode > currentCode
                    else -> isNewerVersionName(resolved.versionName, BuildConfig.VERSION_NAME)
                }

                val result = if (isNewer) {
                    AppUpdateState.Available(resolved)
                } else {
                    if (silentIfUpToDate) AppUpdateState.Idle
                    else AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                }
                _state.value = result
                result
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed: ${e.message}")
                val result = if (silentIfUpToDate) {
                    AppUpdateState.Idle
                } else {
                    AppUpdateState.Error(
                        messageRes = R.string.update_error_generic,
                        detail = e.localizedMessage
                    )
                }
                _state.value = result
                result
            }
        }
    }

    private fun fetchLatestFromGitHubReleases(
        repo: String,
        fallbackMandatory: Boolean,
        fallbackVersionCode: Long,
        fallbackNotes: String,
        fallbackSha256: String
    ): AppUpdateInfo? {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        if (!isSafeHttpsUrl(url)) return null

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Turaburane-Android/${BuildConfig.VERSION_NAME}")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
            val releaseNotes = fallbackNotes.ifBlank { json.optString("body").trim() }
            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").lowercase()
                if (!name.endsWith(".apk")) continue
                val downloadUrl = asset.optString("browser_download_url").trim()
                if (!isSafeHttpsUrl(downloadUrl)) continue
                return AppUpdateInfo(
                    versionCode = fallbackVersionCode,
                    versionName = tagName.ifBlank { BuildConfig.VERSION_NAME },
                    apkUrl = downloadUrl,
                    releaseNotes = releaseNotes,
                    sha256 = fallbackSha256,
                    mandatory = fallbackMandatory,
                    fileSizeBytes = asset.optLong("size", 0L)
                )
            }
            return null
        }
    }

    /**
     * Downloads the APK strictly inside app-private cache storage, validates HTTPS, size,
     * optional SHA-256 checksum, and Android package archive integrity, then triggers installation.
     */
    suspend fun downloadAndVerifyUpdate(
        context: Context,
        info: AppUpdateInfo
    ): AppUpdateState {
        if (!isSafeHttpsUrl(info.apkUrl)) {
            val err = AppUpdateState.Error(R.string.update_error_no_url, retryInfo = info)
            _state.value = err
            return err
        }

        val partFile = safeUpdateFile(context, APK_PART_FILE_NAME)
        val finalFile = safeUpdateFile(context, APK_FILE_NAME)

        _state.value = AppUpdateState.Downloading(info, 0L, info.fileSizeBytes)

        return withContext(Dispatchers.IO) {
            try {
                // Clean any previous downloaded files first
                deleteFileQuietly(partFile)
                deleteFileQuietly(finalFile)

                val request = Request.Builder()
                    .url(info.apkUrl)
                    .header("User-Agent", "Turaburane-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    // Ensure redirects stayed on safe HTTPS hosts
                    if (!isSafeHttpsUrl(response.request.url)) {
                        val err = AppUpdateState.Error(R.string.update_error_no_url, retryInfo = info)
                        _state.value = err
                        return@withContext err
                    }
                    if (!response.isSuccessful) {
                        val err = AppUpdateState.Error(
                            messageRes = R.string.update_error_generic,
                            detail = "HTTP ${response.code}",
                            retryInfo = info
                        )
                        _state.value = err
                        return@withContext err
                    }

                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val contentLength = body.contentLength().takeIf { it > 0L } ?: info.fileSizeBytes
                    if (contentLength > MAX_APK_BYTES) {
                        val err = AppUpdateState.Error(R.string.update_error_too_large, retryInfo = info)
                        _state.value = err
                        return@withContext err
                    }

                    val digest = MessageDigest.getInstance("SHA-256")
                    var totalRead = 0L
                    var lastEmitMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                totalRead += read
                                if (totalRead > MAX_APK_BYTES) {
                                    deleteFileQuietly(partFile)
                                    val err = AppUpdateState.Error(
                                        R.string.update_error_too_large,
                                        retryInfo = info
                                    )
                                    _state.value = err
                                    return@withContext err
                                }
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)

                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 120L || (contentLength > 0 && totalRead == contentLength)) {
                                    lastEmitMs = now
                                    _state.value = AppUpdateState.Downloading(info, totalRead, contentLength)
                                }
                            }
                            output.flush()
                        }
                    }

                    _state.value = AppUpdateState.Verifying(info)

                    // Optional SHA-256 verification (strongly recommended in appConfig/latestUpdate)
                    val expectedHex = info.sha256.trim()
                    if (expectedHex.isNotEmpty()) {
                        if (!expectedHex.matches(Regex(SHA256_PATTERN))) {
                            deleteFileQuietly(partFile)
                            val err = AppUpdateState.Error(R.string.update_error_checksum, retryInfo = info)
                            _state.value = err
                            return@withContext err
                        }
                        val actualBytes = digest.digest()
                        val expectedBytes = hexToBytes(expectedHex)
                        if (!MessageDigest.isEqual(actualBytes, expectedBytes)) {
                            deleteFileQuietly(partFile)
                            val err = AppUpdateState.Error(R.string.update_error_checksum, retryInfo = info)
                            _state.value = err
                            return@withContext err
                        }
                    }

                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        deleteFileQuietly(partFile)
                    }

                    // Validate APK archive belongs to this app before launching the installer
                    val archiveInfo = getArchivePackageInfo(context, finalFile)
                    val archiveCode = archiveInfo?.let { extractVersionCode(it) } ?: -1L
                    val installedCode = getInstalledVersionCode(context)
                    if (archiveInfo == null ||
                        archiveInfo.packageName != context.packageName ||
                        archiveCode <= installedCode
                    ) {
                        deleteFileQuietly(finalFile)
                        val err = AppUpdateState.Error(R.string.update_error_invalid_apk, retryInfo = info)
                        _state.value = err
                        return@withContext err
                    }

                    // Persist pending version so post-install cleanup can delete the APK reliably
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putLong(KEY_PENDING_VERSION_CODE, archiveCode)
                        .apply()

                    val next = if (canInstallPackages(context)) {
                        AppUpdateState.ReadyToInstall(info, finalFile)
                    } else {
                        AppUpdateState.NeedsInstallPermission(info, finalFile)
                    }
                    _state.value = next
                    next
                }
            } catch (ce: CancellationException) {
                deleteFileQuietly(partFile)
                deleteFileQuietly(finalFile)
                _state.value = AppUpdateState.Idle
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Update download failed: ${e.message}")
                deleteFileQuietly(partFile)
                deleteFileQuietly(finalFile)
                val err = AppUpdateState.Error(
                    messageRes = R.string.update_error_generic,
                    detail = e.localizedMessage,
                    retryInfo = info
                )
                _state.value = err
                err
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun onPermissionCheckResumed(context: Context) {
        val current = _state.value
        if (current is AppUpdateState.NeedsInstallPermission && canInstallPackages(context)) {
            _state.value = AppUpdateState.ReadyToInstall(current.info, current.apkFile)
            launchInstaller(context, current.apkFile)
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val canonicalDir = updatesDir(context).canonicalFile
            val canonicalFile = apkFile.canonicalFile
            if (!canonicalFile.path.startsWith(canonicalDir.path + File.separator)) {
                return false
            }
            if (!canInstallPackages(context)) {
                val info = (_state.value as? AppUpdateState.ReadyToInstall)?.info
                    ?: (_state.value as? AppUpdateState.NeedsInstallPermission)?.info
                    ?: return false
                _state.value = AppUpdateState.NeedsInstallPermission(info, canonicalFile)
                return false
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer: ${e.message}")
            _state.value = AppUpdateState.Error(
                messageRes = R.string.update_error_generic,
                detail = e.localizedMessage
            )
            false
        }
    }

    /**
     * Deletes any cached update APK once the new version has been installed (called from
     * PackageUpdatedReceiver AND MainActivity.onCreate/onResume as a safety net).
     * Returns true if an update APK was deleted during this call.
     */
    fun cleanupInstalledApkIfNeeded(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingCode = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        val installedCode = getInstalledVersionCode(context)

        if (pendingCode > 0L && installedCode >= pendingCode) {
            val deleted = deleteAllUpdateFiles(context)
            prefs.edit()
                .remove(KEY_PENDING_VERSION_CODE)
                .putBoolean(KEY_PENDING_APK_CLEANED_FLAG, deleted || prefs.getBoolean(KEY_PENDING_APK_CLEANED_FLAG, false))
                .apply()
            _state.value = AppUpdateState.Idle
            return deleted
        }

        // Clean any stale/older APK files left over inside updates cache
        val dir = updatesDir(context)
        var removedStale = false
        dir.listFiles()?.forEach { file ->
            if (file.name == APK_FILE_NAME) {
                val archive = getArchivePackageInfo(context, file)
                val archiveCode = archive?.let { extractVersionCode(it) } ?: -1L
                if (archive == null || archiveCode <= installedCode) {
                    if (deleteFileQuietly(file)) {
                        removedStale = true
                    }
                }
            } else if (file.name == APK_PART_FILE_NAME && _state.value !is AppUpdateState.Downloading) {
                deleteFileQuietly(file)
            }
        }
        if (removedStale) {
            prefs.edit().putBoolean(KEY_PENDING_APK_CLEANED_FLAG, true).apply()
        }
        return removedStale
    }

    /**
     * Returns true once after a previously downloaded update APK was deleted post-install.
     */
    fun consumeApkCleanedNotice(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val flag = prefs.getBoolean(KEY_PENDING_APK_CLEANED_FLAG, false)
        if (flag) {
            prefs.edit().putBoolean(KEY_PENDING_APK_CLEANED_FLAG, false).apply()
        }
        return flag
    }

    /**
     * Force-deletes all downloaded APK files (invoked by PackageUpdatedReceiver right after
     * Android completes replacing the package).
     */
    fun forceCleanupUpdateFiles(context: Context) {
        val deletedAny = deleteAllUpdateFiles(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hadPending = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L) > 0L
        prefs.edit()
            .remove(KEY_PENDING_VERSION_CODE)
            .putBoolean(KEY_PENDING_APK_CLEANED_FLAG, deletedAny || hadPending)
            .apply()
        _state.value = AppUpdateState.Idle
    }

    fun dismiss(context: Context, deleteDownloadedApk: Boolean = false) {
        if (deleteDownloadedApk) {
            deleteAllUpdateFiles(context)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_VERSION_CODE)
                .apply()
        }
        _state.value = AppUpdateState.Idle
    }

    private fun deleteAllUpdateFiles(context: Context): Boolean {
        val dir = File(context.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists()) return false
        var deletedAny = false
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) {
                deletedAny = true
            }
        }
        return deletedAny
    }

    private fun deleteFileQuietly(file: File): Boolean {
        return try {
            if (file.exists()) file.delete() else false
        } catch (_: Exception) {
            false
        }
    }

    private fun getInstalledVersionCode(context: Context): Long {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            extractVersionCode(info)
        } catch (_: Exception) {
            BuildConfig.VERSION_CODE.toLong()
        }
    }

    private fun getArchivePackageInfo(context: Context, apkFile: File): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    internal fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        return isSafeHttpsUrl(parsed)
    }

    internal fun isSafeHttpsUrl(url: HttpUrl): Boolean {
        if (!url.isHttps) return false
        val host = url.host.lowercase()
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        return try {
            val addresses = InetAddress.getAllByName(host)
            addresses.none { addr ->
                addr.isLoopbackAddress ||
                    addr.isAnyLocalAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress
            }
        } catch (_: Exception) {
            // Allow valid public hostnames if DNS isn't reachable yet (download call will fail cleanly)
            !host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) && !host.contains(":")
        }
    }

    internal fun isNewerVersionName(remote: String, local: String): Boolean {
        val rParts = remote.trim().removePrefix("v").removePrefix("V")
            .split(".", "-", "_")
            .mapNotNull { it.toIntOrNull() }
        val lParts = local.trim().removePrefix("v").removePrefix("V")
            .split(".", "-", "_")
            .mapNotNull { it.toIntOrNull() }
        if (rParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToInt(16)
            val lo = hex[i * 2 + 1].digitToInt(16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
