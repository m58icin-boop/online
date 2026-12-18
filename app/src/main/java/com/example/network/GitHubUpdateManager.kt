package com.example.network

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val apkDownloadUrl: String,
    val apkSizeMb: Double,
    val htmlUrl: String
)

data class UpdateUiState(
    val repoSlug: String = "",
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadReadyFile: File? = null,
    val availableRelease: GitHubReleaseInfo? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val needsUnknownSourcePermission: Boolean = false,
    val showDialog: Boolean = false
)

/**
 * Self-contained GitHub Releases auto-updater (no third-party libraries).
 * Uses BuildConfig.GITHUB_REPO injected automatically by GitHub Actions,
 * or an optional user-entered "owner/repo" slug saved in SharedPreferences.
 */
class GitHubUpdateManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("kesif_updater", Context.MODE_PRIVATE)
    private val downloadManager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val _state = MutableStateFlow(
        UpdateUiState(
            repoSlug = resolveRepoSlug(),
            currentVersion = BuildConfig.VERSION_NAME
        )
    )
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var activeDownloadId: Long = -1L
    private var receiverRegistered: Boolean = false

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (completedId != activeDownloadId || activeDownloadId == -1L) return
            handleDownloadCompleted(completedId)
        }
    }

    init {
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        ContextCompat.registerReceiver(
            appContext,
            downloadReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun resolveRepoSlug(): String {
        val saved = prefs.getString("github_repo", "").orEmpty().trim()
        if (saved.isNotBlank()) return saved
        return BuildConfig.GITHUB_REPO.trim()
    }

    fun normalizeRepoInput(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    fun saveRepoSlug(raw: String) {
        val normalized = normalizeRepoInput(raw)
        if (normalized.isEmpty()) {
            _state.update {
                it.copy(errorMessage = "Geçerli bir GitHub deposu gir (ör: kullanici/kesif-adasi).")
            }
            return
        }
        prefs.edit().putString("github_repo", normalized).apply()
        _state.update {
            it.copy(
                repoSlug = normalized,
                errorMessage = null,
                statusMessage = "Depo kaydedildi: $normalized"
            )
        }
    }

    fun openDialog() {
        _state.update {
            it.copy(
                showDialog = true,
                errorMessage = null,
                needsUnknownSourcePermission = needsInstallPermission()
            )
        }
    }

    fun closeDialog() {
        _state.update { it.copy(showDialog = false) }
    }

    suspend fun checkForUpdates(silentIfUpToDate: Boolean = false) {
        val repo = resolveRepoSlug()
        _state.update {
            it.copy(
                repoSlug = repo,
                isChecking = true,
                errorMessage = null,
                statusMessage = if (silentIfUpToDate) it.statusMessage else "Güncellemeler kontrol ediliyor…"
            )
        }
        if (repo.isBlank() || !repo.contains("/")) {
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (silentIfUpToDate) null else "GitHub deposu henüz tanımlanmadı."
                )
            }
            return
        }

        val result = fetchLatestRelease(repo)
        result.onSuccess { release ->
            if (release == null) {
                _state.update {
                    it.copy(
                        isChecking = false,
                        availableRelease = null,
                        statusMessage = if (silentIfUpToDate) null else "Yayınlanmış APK sürümü bulunamadı."
                    )
                }
                return@onSuccess
            }
            val newer = isNewerVersion(release.versionName, BuildConfig.VERSION_NAME)
            _state.update {
                it.copy(
                    isChecking = false,
                    availableRelease = if (newer) release else null,
                    showDialog = if (newer) true else it.showDialog,
                    statusMessage = when {
                        newer -> "Yeni sürüm hazır: ${release.tagName}"
                        silentIfUpToDate -> null
                        else -> "Uygulama güncel (v${BuildConfig.VERSION_NAME})."
                    }
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = null,
                    errorMessage = if (silentIfUpToDate) null else (err.message ?: "Güncelleme kontrolü başarısız.")
                )
            }
        }
    }

    private suspend fun fetchLatestRelease(repo: String): Result<GitHubReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://api.github.com/repos/$repo/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "KesifAdasi-Android-Updater")
                }
                try {
                    val code = conn.responseCode
                    if (code == 404) return@runCatching null
                    if (code !in 200..299) {
                        error("GitHub yanıtı: HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name").trim()
                    if (tag.isEmpty()) return@runCatching null

                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }
                    if (apkUrl.isEmpty()) return@runCatching null

                    val rawNotes = json.optString("body").trim()
                        .ifEmpty { "Yeni iyileştirmeler ve hata düzeltmeleri içerir." }
                        .take(500)

                    GitHubReleaseInfo(
                        tagName = tag,
                        versionName = tag.removePrefix("v").removePrefix("V"),
                        title = json.optString("name").ifBlank { "Keşif Adası $tag" },
                        notes = rawNotes,
                        apkDownloadUrl = apkUrl,
                        apkSizeMb = apkSize / (1024.0 * 1024.0),
                        htmlUrl = json.optString("html_url")
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    fun downloadAndInstall(release: GitHubReleaseInfo) {
        if (_state.value.isDownloading) return

        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (dir == null) {
            _state.update { it.copy(errorMessage = "İndirme klasörüne erişilemedi.") }
            return
        }
        val targetFile = File(dir, UPDATE_FILE_NAME)
        if (targetFile.exists()) targetFile.delete()

        val request = DownloadManager.Request(Uri.parse(release.apkDownloadUrl)).apply {
            setTitle("Keşif Adası ${release.tagName}")
            setDescription("Güncelleme APK dosyası indiriliyor…")
            setMimeType(APK_MIME_TYPE)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                UPDATE_FILE_NAME
            )
            addRequestHeader("Accept", "application/octet-stream")
        }

        try {
            activeDownloadId = downloadManager.enqueue(request)
            _state.update {
                it.copy(
                    isDownloading = true,
                    downloadReadyFile = null,
                    errorMessage = null,
                    statusMessage = "İndiriliyor… Tamamlandığında kurulum açılacak."
                )
            }
        } catch (e: Throwable) {
            _state.update {
                it.copy(
                    isDownloading = false,
                    errorMessage = e.message ?: "İndirme başlatılamadı."
                )
            }
        }
    }

    private fun handleDownloadCompleted(downloadId: Long) {
        val query = DownloadManager.Query().setFilterById(downloadId)
        val cursor = downloadManager.query(query)
        cursor.use {
            if (!it.moveToFirst()) return
            val statusIdx = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val status = if (statusIdx >= 0) it.getInt(statusIdx) else DownloadManager.STATUS_FAILED
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                _state.update { st ->
                    st.copy(
                        isDownloading = false,
                        errorMessage = "APK indirilemedi. İnternet bağlantını kontrol et."
                    )
                }
                return
            }
        }
        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        val apkFile = File(dir, UPDATE_FILE_NAME)
        if (!apkFile.exists()) {
            _state.update {
                it.copy(isDownloading = false, errorMessage = "İndirilen APK dosyası bulunamadı.")
            }
            return
        }
        _state.update {
            it.copy(
                isDownloading = false,
                downloadReadyFile = apkFile,
                needsUnknownSourcePermission = needsInstallPermission(),
                statusMessage = "İndirme tamamlandı. Kuruluma hazır."
            )
        }
        launchInstaller(apkFile)
    }

    fun retryInstallReadyApk() {
        val file = _state.value.downloadReadyFile ?: return
        if (file.exists()) {
            launchInstaller(file)
        }
    }

    fun needsInstallPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()

    private fun launchInstaller(apkFile: File) {
        if (needsInstallPermission()) {
            _state.update {
                it.copy(
                    needsUnknownSourcePermission = true,
                    statusMessage = "Kurulum için 'Bu kaynaktan yükle' iznini açıp tekrar dokun."
                )
            }
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(permIntent)
            }
            return
        }
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
        }.onFailure { err ->
            _state.update {
                it.copy(errorMessage = err.message ?: "Kurulum ekranı açılamadı.")
            }
        }
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(downloadReceiver) }
            receiverRegistered = false
        }
    }

    companion object {
        private const val UPDATE_FILE_NAME = "kesif-adasi-update.apk"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        /**
         * Compares dotted numeric versions such as "1.0.10" > "1.0.2".
         */
        fun isNewerVersion(remote: String, local: String): Boolean {
            val rParts = remote.substringBefore("-").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val lParts = local.substringBefore("-").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, lParts.size)
            for (i in 0 until maxLen) {
                val rv = rParts.getOrElse(i) { 0 }
                val lv = lParts.getOrElse(i) { 0 }
                if (rv != lv) return rv > lv
            }
            return false
        }
    }
}
