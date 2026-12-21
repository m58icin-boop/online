package com.example.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class GameContentUpdateState(
    val isChecking: Boolean = true,
    val statusMessage: String = "Oyun dosyaları kontrol ediliyor…",
    val errorMessage: String? = null
)

private data class GameContentFile(
    val path: String,
    val sha256: String,
    val size: Long
)

private data class GameContentManifest(
    val version: String,
    val archiveSha256: String,
    val contentSha256: String,
    val files: List<GameContentFile>
)

/**
 * Downloads only non-executable game assets. Application code remains in the installed APK.
 */
class GameContentUpdateManager(
    context: Context,
    private val repository: String = com.example.BuildConfig.GITHUB_REPO.trim()
) {
    private val appContext = context.applicationContext
    private val contentDirectory = File(appContext.filesDir, CONTENT_DIRECTORY)
    private val manifestFile = File(contentDirectory, INSTALLED_MANIFEST)
    private val bundledManifestMarker = File(appContext.filesDir, BUNDLED_MARKER)
    private val backupDirectory = File(appContext.filesDir, "$CONTENT_DIRECTORY-previous")

    private val _state = MutableStateFlow(GameContentUpdateState())
    val state: StateFlow<GameContentUpdateState> = _state.asStateFlow()

    suspend fun updateAtStartup(): File? = withContext(Dispatchers.IO) {
        _state.update {
            GameContentUpdateState(isChecking = true, statusMessage = "Oyun dosyaları kontrol ediliyor…")
        }

        try {
            recoverPreviousContent()
            val remote = fetchRemoteManifest()
            if (remote == null) {
                val installed = verifiedInstalledContent()
                _state.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = "Yeni içerik paketi bulunamadı; mevcut oyun dosyaları kullanılacak."
                    )
                }
                return@withContext installed
            }

            if (isInstalledContentValid(remote.manifest)) {
                _state.update {
                    it.copy(isChecking = false, statusMessage = "Oyun dosyaları güncel.")
                }
                return@withContext contentDirectory
            }

            if (isBundledContentValid(remote.manifest)) {
                deleteDirectoryIfPresent(contentDirectory)
                saveBundledManifestMarker(remote.manifest)
                _state.update {
                    it.copy(isChecking = false, statusMessage = "Oyun dosyaları güncel.")
                }
                return@withContext null
            }

            _state.update {
                it.copy(isChecking = true, statusMessage = "Yeni oyun dosyaları indiriliyor…")
            }
            installContent(remote.manifest, remote.archiveUrl, remote.manifestBytes)
            _state.update {
                it.copy(isChecking = false, statusMessage = "Oyun dosyaları güncellendi (${remote.manifest.version}).")
            }
            contentDirectory
        } catch (error: IOException) {
            val installed = verifiedInstalledContent()
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (installed == null) {
                        "Güncelleme alınamadı; uygulamayla gelen dosyalar kullanılacak."
                    } else {
                        "Güncelleme alınamadı; kayıtlı oyun dosyaları kullanılacak."
                    },
                    errorMessage = error.message ?: "Oyun dosyaları kontrol edilemedi."
                )
            }
            installed
        } catch (error: JSONException) {
            val installed = verifiedInstalledContent()
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (installed == null) {
                        "Güncelleme paketi okunamadı; uygulamayla gelen dosyalar kullanılacak."
                    } else {
                        "Güncelleme paketi okunamadı; kayıtlı oyun dosyaları kullanılacak."
                    },
                    errorMessage = error.message ?: "Oyun dosyaları manifesti geçersiz."
                )
            }
            installed
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    private data class RemoteManifest(
        val manifest: GameContentManifest,
        val archiveUrl: String,
        val manifestBytes: ByteArray
    )

    private fun fetchRemoteManifest(): RemoteManifest? {
        if (!REPOSITORY_PATTERN.matches(repository)) {
            throw IOException("Oyun dosyası deposu doğru yapılandırılmamış.")
        }

        val manifestUrl =
            "https://github.com/$repository/releases/download/$CONTENT_TAG/$MANIFEST_ASSET?check=${System.currentTimeMillis()}"
        val connection = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = NETWORK_TIMEOUT_MS
            readTimeout = NETWORK_TIMEOUT_MS
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "KesifAdasi-GameContent")
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (responseCode !in 200..299) {
                throw IOException("Oyun paketi sunucusu HTTP $responseCode döndürdü.")
            }
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() + read > MAX_MANIFEST_BYTES) {
                        throw IOException("Oyun paketi manifesti izin verilen boyutu aşıyor.")
                    }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            val manifest = parseManifest(JSONObject(bytes.toString(Charsets.UTF_8)))
            val archiveUrl =
                "https://github.com/$repository/releases/download/$CONTENT_TAG/$ARCHIVE_ASSET" +
                    "?check=${manifest.archiveSha256}"
            return RemoteManifest(manifest, archiveUrl, bytes)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseManifest(json: JSONObject): GameContentManifest {
        if (json.optInt("schemaVersion", -1) != MANIFEST_SCHEMA_VERSION) {
            throw IOException("Oyun paketi manifest sürümü desteklenmiyor.")
        }
        val version = json.optString("version").trim()
        val archiveSha = json.optString("archiveSha256").lowercase()
        val contentSha = json.optString("contentSha256").lowercase()
        if (
            version.isEmpty() ||
            !SHA256_PATTERN.matches(archiveSha) ||
            !SHA256_PATTERN.matches(contentSha)
        ) {
            throw IOException("Oyun paketi manifestindeki sürüm veya checksum geçersiz.")
        }

        val fileArray = json.optJSONArray("files")
            ?: throw IOException("Oyun paketi manifestinde dosya listesi yok.")
        if (fileArray.length() !in 1..MAX_FILE_COUNT) {
            throw IOException("Oyun paketi manifestindeki dosya sayısı geçersiz.")
        }

        val files = buildList {
            var totalBytes = 0L
            for (index in 0 until fileArray.length()) {
                val entry = fileArray.optJSONObject(index)
                    ?: throw IOException("Oyun paketi manifestinde geçersiz dosya girdisi var.")
                val path = entry.optString("path")
                val sha256 = entry.optString("sha256").lowercase()
                val size = entry.optLong("size", -1L)
                if (!isSafeAssetPath(path) || !SHA256_PATTERN.matches(sha256) || size !in 0..MAX_ASSET_BYTES) {
                    throw IOException("Oyun paketi manifestinde izin verilmeyen dosya var.")
                }
                if (any { existing -> existing.path == path }) {
                    throw IOException("Oyun paketi manifestinde yinelenen dosya var.")
                }
                totalBytes += size
                if (totalBytes > MAX_CONTENT_BYTES) {
                    throw IOException("Oyun paketi toplam boyutu izin verilen sınırı aşıyor.")
                }
                add(GameContentFile(path, sha256, size))
            }
        }
        if (contentSha256(files) != contentSha) {
            throw IOException("Oyun paketi içerik checksum'u geçersiz.")
        }
        return GameContentManifest(version, archiveSha, contentSha, files)
    }

    private fun installContent(
        manifest: GameContentManifest,
        archiveUrl: String,
        manifestBytes: ByteArray
    ) {
        val archiveFile = File(appContext.cacheDir, ARCHIVE_TEMP_FILE)
        val stagingDirectory = File(appContext.filesDir, "$CONTENT_DIRECTORY-staging")
        deleteDirectoryIfPresent(stagingDirectory)
        archiveFile.delete()

        try {
            downloadArchive(archiveUrl, archiveFile)
            if (sha256(archiveFile) != manifest.archiveSha256) {
                throw IOException("İndirilen oyun paketi checksum doğrulamasından geçemedi.")
            }
            if (!stagingDirectory.mkdirs() && !stagingDirectory.isDirectory) {
                throw IOException("Güncelleme için geçici klasör oluşturulamadı.")
            }
            extractAndVerify(archiveFile, stagingDirectory, manifest)
            FileOutputStream(File(stagingDirectory, INSTALLED_MANIFEST)).use {
                it.write(manifestBytes)
                it.fd.sync()
            }

            deleteDirectoryIfPresent(backupDirectory)
            val movedCurrent = contentDirectory.exists()
            if (movedCurrent && !contentDirectory.renameTo(backupDirectory)) {
                throw IOException("Mevcut oyun dosyaları yedeklenemedi.")
            }
            if (!stagingDirectory.renameTo(contentDirectory)) {
                if (movedCurrent) backupDirectory.renameTo(contentDirectory)
                throw IOException("Yeni oyun dosyaları etkinleştirilemedi.")
            }
            deleteDirectoryIfPresent(backupDirectory)
        } finally {
            archiveFile.delete()
            deleteDirectoryIfPresent(stagingDirectory)
        }
    }

    private fun downloadArchive(url: String, destination: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = NETWORK_TIMEOUT_MS
            readTimeout = NETWORK_TIMEOUT_MS
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "KesifAdasi-GameContent")
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("Oyun paketi indirilemedi: HTTP $responseCode.")
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_ARCHIVE_BYTES) {
                            throw IOException("İndirilen oyun paketi izin verilen boyutu aşıyor.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractAndVerify(
        archiveFile: File,
        stagingDirectory: File,
        manifest: GameContentManifest
    ) {
        val expectedFiles = manifest.files.associateBy { it.path }
        val extractedPaths = mutableSetOf<String>()
        ZipInputStream(archiveFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val spec = expectedFiles[entry.name]
                    ?: throw IOException("Oyun paketi manifestte bulunmayan bir dosya içeriyor.")
                if (entry.isDirectory || !extractedPaths.add(entry.name)) {
                    throw IOException("Oyun paketi içinde geçersiz veya yinelenen dosya var.")
                }

                val outputFile = File(stagingDirectory, spec.path)
                val stagingPath = stagingDirectory.canonicalPath + File.separator
                if (!outputFile.canonicalPath.startsWith(stagingPath)) {
                    throw IOException("Oyun paketi geçersiz bir dosya yolu içeriyor.")
                }
                outputFile.parentFile?.let { parent ->
                    if (!parent.mkdirs() && !parent.isDirectory) {
                        throw IOException("Oyun dosyası için klasör oluşturulamadı.")
                    }
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var written = 0L
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        written += read
                        if (written > spec.size) {
                            throw IOException("Oyun paketi dosya boyutu manifest ile eşleşmiyor.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
                if (written != spec.size || digest.digest().toHexString() != spec.sha256) {
                    throw IOException("Oyun dosyası checksum doğrulamasından geçemedi: ${spec.path}")
                }
                zip.closeEntry()
            }
        }
        if (extractedPaths != expectedFiles.keys) {
            throw IOException("Oyun paketi eksik dosyalar içeriyor.")
        }
    }

    private fun isInstalledContentValid(manifest: GameContentManifest): Boolean {
        if (!contentDirectory.isDirectory || !manifestFile.isFile) return false
        val installed = parseManifest(JSONObject(manifestFile.readText()))
        if (
            installed.contentSha256 != manifest.contentSha256 ||
            installed.files != manifest.files
        ) return false
        return manifest.files.all { spec ->
            val file = File(contentDirectory, spec.path)
            file.isFile && file.length() == spec.size && sha256(file) == spec.sha256
        }
    }

    private fun verifiedInstalledContent(): File? {
        if (!contentDirectory.isDirectory || !manifestFile.isFile) return null
        return try {
            val manifest = parseManifest(JSONObject(manifestFile.readText()))
            if (isInstalledContentValid(manifest)) contentDirectory else null
        } catch (_: JSONException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun isBundledContentValid(manifest: GameContentManifest): Boolean {
        if (bundledManifestMarker.isFile) {
            try {
                val marker = JSONObject(bundledManifestMarker.readText())
                if (
                    marker.optString("contentSha256") == manifest.contentSha256 &&
                    marker.optString("appVersion") == com.example.BuildConfig.VERSION_NAME
                ) {
                    return true
                }
            } catch (_: JSONException) {
                bundledManifestMarker.delete()
            }
        }

        val matches = manifest.files.all { spec ->
            try {
                appContext.assets.open(spec.path).use { input ->
                    sha256(input) == spec.sha256
                }
            } catch (_: FileNotFoundException) {
                false
            }
        }
        if (matches) saveBundledManifestMarker(manifest)
        return matches
    }

    private fun saveBundledManifestMarker(manifest: GameContentManifest) {
        val temporary = File(appContext.filesDir, "$BUNDLED_MARKER.part")
        val marker = JSONObject()
            .put("contentSha256", manifest.contentSha256)
            .put("appVersion", com.example.BuildConfig.VERSION_NAME)
        FileOutputStream(temporary).use {
            it.write(marker.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        if (bundledManifestMarker.exists() && !bundledManifestMarker.delete()) {
            throw IOException("Önbellekli oyun paketi kaydı güncellenemedi.")
        }
        if (!temporary.renameTo(bundledManifestMarker)) {
            temporary.delete()
            throw IOException("Önbellekli oyun paketi kaydı kaydedilemedi.")
        }
    }

    private fun sha256(file: File): String {
        return file.inputStream().use(::sha256)
    }

    private fun sha256(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = inputStream.buffered()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHexString()
    }

    private fun contentSha256(files: List<GameContentFile>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        files.sortedBy { it.path }.forEach { file ->
            digest.update(file.path.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
            digest.update(file.sha256.toByteArray(Charsets.US_ASCII))
            digest.update(0.toByte())
            digest.update(file.size.toString().toByteArray(Charsets.US_ASCII))
            digest.update('\n'.code.toByte())
        }
        return digest.digest().toHexString()
    }

    private fun deleteDirectoryIfPresent(directory: File) {
        if (directory.exists() && !directory.deleteRecursively()) {
            throw IOException("Eski oyun dosyaları temizlenemedi.")
        }
    }

    private fun recoverPreviousContent() {
        if (!contentDirectory.exists() && backupDirectory.exists() && !backupDirectory.renameTo(contentDirectory)) {
            throw IOException("Önceki oyun dosyaları geri yüklenemedi.")
        }
    }

    companion object {
        internal fun isSafeAssetPath(path: String): Boolean {
            if (path.isBlank() || path.startsWith("/") || path.contains('\\')) return false
            if (!ASSET_PATH_PATTERN.matches(path)) return false
            val parts = path.split('/')
            if (parts.any { it.isBlank() || it == "." || it == ".." }) return false
            return parts.size >= 2 &&
                parts.first() in ALLOWED_ASSET_ROOTS &&
                path.substringAfterLast('.').lowercase() in ALLOWED_ASSET_EXTENSIONS
        }

        private const val CONTENT_TAG = "content-latest"
        private const val MANIFEST_ASSET = "game-content-manifest.json"
        private const val ARCHIVE_ASSET = "game-content-pack.zip"
        private const val CONTENT_DIRECTORY = "game-content"
        private const val INSTALLED_MANIFEST = ".content-manifest.json"
        private const val BUNDLED_MARKER = "game-content-bundled.json"
        private const val ARCHIVE_TEMP_FILE = "game-content-pack.zip.part"
        private const val MANIFEST_SCHEMA_VERSION = 1
        private const val NETWORK_TIMEOUT_MS = 12_000
        private const val MAX_MANIFEST_BYTES = 1_048_576
        private const val MAX_FILE_COUNT = 500
        private const val MAX_ASSET_BYTES = 50L * 1024L * 1024L
        private const val MAX_CONTENT_BYTES = 150L * 1024L * 1024L
        private const val MAX_ARCHIVE_BYTES = 160L * 1024L * 1024L
        private val ALLOWED_ASSET_ROOTS = setOf("audio", "models")
        private val ALLOWED_ASSET_EXTENSIONS =
            setOf("glb", "ogg", "txt", "png", "jpg", "jpeg", "json", "wav")
        private val ASSET_PATH_PATTERN = Regex("[A-Za-z0-9._/-]+")
        private val REPOSITORY_PATTERN = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
        private val SHA256_PATTERN = Regex("[a-f0-9]{64}")
    }
}
