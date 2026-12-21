package com.example.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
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

data class GameContentUpdateState(
    val isChecking: Boolean = true,
    val statusMessage: String = "Oyun dosyaları kontrol ediliyor…",
    val errorMessage: String? = null
)

internal data class GameContentFile(
    val path: String,
    val sha256: String,
    val size: Long
)

private data class GameContentManifest(
    val version: String,
    val files: List<GameContentFile>
)

private data class BundledAssetCache(
    val checkedPaths: Set<String>,
    val files: Map<String, GameContentFile>
)

internal fun shouldDownloadGameContentFile(
    remote: GameContentFile,
    bundled: GameContentFile?,
    overlayMatchesRemote: Boolean
): Boolean = !overlayMatchesRemote && bundled != remote

/**
 * Downloads only changed, non-executable game assets. Application code remains in the installed APK.
 */
class GameContentUpdateManager(
    context: Context,
    private val repository: String = com.example.BuildConfig.GITHUB_REPO.trim()
) {
    private val appContext = context.applicationContext
    private val contentDirectory = File(appContext.filesDir, CONTENT_DIRECTORY)
    private val installedManifestFile = File(contentDirectory, INSTALLED_MANIFEST)
    private val bundledAssetCacheFile = File(appContext.filesDir, BUNDLED_ASSET_CACHE)

    private val _state = MutableStateFlow(GameContentUpdateState())
    val state: StateFlow<GameContentUpdateState> = _state.asStateFlow()

    suspend fun updateAtStartup(): File? = withContext(Dispatchers.IO) {
        _state.update {
            GameContentUpdateState(isChecking = true, statusMessage = "Oyun dosyaları kontrol ediliyor…")
        }

        try {
            val remote = fetchRemoteManifest()
            if (remote == null) {
                val cached = verifiedCachedContent()
                _state.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = "Yeni içerik paketi bulunamadı; mevcut oyun dosyaları kullanılacak."
                    )
                }
                return@withContext cached
            }

            val contentDirectory = synchronizeContent(remote)
            _state.update {
                it.copy(isChecking = false, statusMessage = "Oyun dosyaları güncel.")
            }
            contentDirectory
        } catch (error: IOException) {
            val cached = verifiedCachedContent()
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (cached == null) {
                        "Güncelleme alınamadı; uygulamayla gelen dosyalar kullanılacak."
                    } else {
                        "Güncelleme alınamadı; kayıtlı oyun dosyaları kullanılacak."
                    },
                    errorMessage = error.message ?: "Oyun dosyaları kontrol edilemedi."
                )
            }
            cached
        } catch (error: JSONException) {
            val cached = verifiedCachedContent()
            _state.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (cached == null) {
                        "Güncelleme paketi okunamadı; uygulamayla gelen dosyalar kullanılacak."
                    } else {
                        "Güncelleme paketi okunamadı; kayıtlı oyun dosyaları kullanılacak."
                    },
                    errorMessage = error.message ?: "Oyun dosyaları manifesti geçersiz."
                )
            }
            cached
        }
    }

    private data class RemoteManifest(
        val manifest: GameContentManifest,
        val manifestBytes: ByteArray
    )

    private fun fetchRemoteManifest(): RemoteManifest? {
        if (!REPOSITORY_PATTERN.matches(repository)) {
            throw IOException("Oyun dosyası deposu doğru yapılandırılmamış.")
        }

        val manifestUrl =
            "https://github.com/$repository/releases/download/$CONTENT_TAG/$MANIFEST_ASSET" +
                "?check=${System.currentTimeMillis()}"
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

            val bytes = connection.inputStream.use { readBounded(it, MAX_MANIFEST_BYTES) }
            val manifest = parseManifest(JSONObject(bytes.toString(Charsets.UTF_8)))
            return RemoteManifest(manifest, bytes)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseManifest(json: JSONObject): GameContentManifest {
        if (json.optInt("schemaVersion", -1) != MANIFEST_SCHEMA_VERSION) {
            throw IOException("Oyun paketi manifest sürümü desteklenmiyor.")
        }
        val version = json.optString("version").lowercase()
        if (!COMMIT_PATTERN.matches(version)) {
            throw IOException("Oyun paketi sürümü geçersiz.")
        }

        val entries = json.optJSONArray("files")
            ?: throw IOException("Oyun paketi manifestinde dosya listesi yok.")
        if (entries.length() !in 1..MAX_FILE_COUNT) {
            throw IOException("Oyun paketi manifestindeki dosya sayısı geçersiz.")
        }

        val files = mutableListOf<GameContentFile>()
        val paths = mutableSetOf<String>()
        var totalBytes = 0L
        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index)
                ?: throw IOException("Oyun paketi manifestinde geçersiz dosya girdisi var.")
            val path = entry.optString("path")
            val checksum = entry.optString("sha256").lowercase()
            val size = entry.optLong("size", -1L)
            if (!isSafeAssetPath(path) || !SHA256_PATTERN.matches(checksum) || size !in 0..MAX_ASSET_BYTES) {
                throw IOException("Oyun paketi manifestinde izin verilmeyen dosya var.")
            }
            if (!paths.add(path)) {
                throw IOException("Oyun paketi manifestinde yinelenen dosya var.")
            }
            totalBytes += size
            if (totalBytes > MAX_CONTENT_BYTES) {
                throw IOException("Oyun paketi toplam boyutu izin verilen sınırı aşıyor.")
            }
            files.add(GameContentFile(path, checksum, size))
        }
        return GameContentManifest(version, files)
    }

    private fun synchronizeContent(remote: RemoteManifest): File? {
        val bundledAssets = updateBundledAssetCache(remote.manifest)
        val filesToDownload = mutableListOf<GameContentFile>()

        remote.manifest.files.forEach { spec ->
            val overlay = contentFile(spec.path)
            if (overlay.exists() && !overlay.isFile) {
                throw IOException("Oyun dosyası konumunda beklenmeyen bir klasör var.")
            }
            val overlayMatchesRemote = overlay.isFile && matches(overlay, spec)
            if (shouldDownloadGameContentFile(spec, bundledAssets.files[spec.path], overlayMatchesRemote)) {
                filesToDownload.add(spec)
            } else if (overlay.isFile && !overlayMatchesRemote && !overlay.delete()) {
                throw IOException("Eski oyun dosyası temizlenemedi: ${spec.path}")
            }
        }

        if (filesToDownload.isNotEmpty()) {
            _state.update {
                it.copy(
                    statusMessage = if (filesToDownload.size == 1) {
                        "Güncelleniyor: ${filesToDownload.single().path.substringAfterLast('/')}"
                    } else {
                        "${filesToDownload.size} değişen oyun dosyası indiriliyor..."
                    }
                )
            }
            downloadChangedFiles(remote.manifest.version, filesToDownload)
        }

        val remotePaths = remote.manifest.files.mapTo(mutableSetOf()) { it.path }
        removeObsoleteOverrides(remotePaths)
        writeAtomically(installedManifestFile, remote.manifestBytes)

        return contentDirectory.takeIf { hasOverrideFiles(remotePaths) }
    }

    private fun updateBundledAssetCache(manifest: GameContentManifest): BundledAssetCache {
        val cache = loadBundledAssetCache()
        val checkedPaths = cache.checkedPaths.toMutableSet()
        val files = cache.files.toMutableMap()
        var changed = false

        manifest.files.forEach { spec ->
            if (checkedPaths.add(spec.path)) {
                changed = true
                val bundled = try {
                    hashBundledAsset(spec.path)
                } catch (_: FileNotFoundException) {
                    null
                }
                if (bundled == null) {
                    files.remove(spec.path)
                } else {
                    files[spec.path] = bundled
                }
            }
        }

        val updated = BundledAssetCache(checkedPaths, files)
        if (changed) saveBundledAssetCache(updated)
        return updated
    }

    private fun loadBundledAssetCache(): BundledAssetCache {
        if (!bundledAssetCacheFile.isFile) return BundledAssetCache(emptySet(), emptyMap())
        return try {
            val json = JSONObject(bundledAssetCacheFile.readText())
            if (json.optString("appVersion") != com.example.BuildConfig.VERSION_NAME) {
                return BundledAssetCache(emptySet(), emptyMap())
            }
            val checked = json.optJSONArray("checkedPaths") ?: return BundledAssetCache(emptySet(), emptyMap())
            val entries = json.optJSONArray("files") ?: return BundledAssetCache(emptySet(), emptyMap())
            val checkedPaths = mutableSetOf<String>()
            for (index in 0 until checked.length()) {
                val path = checked.optString(index)
                if (!isSafeAssetPath(path)) return BundledAssetCache(emptySet(), emptyMap())
                checkedPaths.add(path)
            }
            val files = mutableMapOf<String, GameContentFile>()
            for (index in 0 until entries.length()) {
                val entry = entries.optJSONObject(index) ?: return BundledAssetCache(emptySet(), emptyMap())
                val path = entry.optString("path")
                val sha256 = entry.optString("sha256")
                val size = entry.optLong("size", -1L)
                if (!isSafeAssetPath(path) || !SHA256_PATTERN.matches(sha256) || size !in 0..MAX_ASSET_BYTES) {
                    return BundledAssetCache(emptySet(), emptyMap())
                }
                files[path] = GameContentFile(path, sha256, size)
            }
            BundledAssetCache(checkedPaths, files)
        } catch (_: JSONException) {
            BundledAssetCache(emptySet(), emptyMap())
        } catch (_: IOException) {
            BundledAssetCache(emptySet(), emptyMap())
        }
    }

    private fun saveBundledAssetCache(cache: BundledAssetCache) {
        val checkedPaths = JSONArray()
        cache.checkedPaths.sorted().forEach { path -> checkedPaths.put(path) }
        val files = JSONArray()
        cache.files.values.sortedBy { it.path }.forEach { spec ->
            files.put(
                JSONObject()
                    .put("path", spec.path)
                    .put("sha256", spec.sha256)
                    .put("size", spec.size)
            )
        }
        val json = JSONObject()
            .put("appVersion", com.example.BuildConfig.VERSION_NAME)
            .put("checkedPaths", checkedPaths)
            .put("files", files)
        writeAtomically(bundledAssetCacheFile, json.toString().toByteArray(Charsets.UTF_8))
    }

    private fun hashBundledAsset(path: String): GameContentFile =
        appContext.assets.open(path).use { input ->
            val (checksum, size) = hash(input)
            GameContentFile(path, checksum, size)
        }

    private fun downloadChangedFiles(version: String, files: List<GameContentFile>) {
        val stagingDirectory = File(appContext.filesDir, STAGING_DIRECTORY)
        deleteDirectoryIfPresent(stagingDirectory)
        if (!stagingDirectory.mkdirs() && !stagingDirectory.isDirectory) {
            throw IOException("Güncelleme için geçici klasör oluşturulamadı.")
        }

        try {
            files.forEach { spec ->
                downloadOneFile(version, spec, File(stagingDirectory, spec.path))
            }
            files.forEach { spec ->
                val staged = File(stagingDirectory, spec.path)
                val destination = contentFile(spec.path)
                destination.parentFile?.let { parent ->
                    if (!parent.mkdirs() && !parent.isDirectory) {
                        throw IOException("Oyun dosyası için klasör oluşturulamadı.")
                    }
                }
                if (destination.exists() && !destination.delete()) {
                    throw IOException("Eski oyun dosyası değiştirilemedi: ${spec.path}")
                }
                if (!staged.renameTo(destination)) {
                    throw IOException("Yeni oyun dosyası etkinleştirilemedi: ${spec.path}")
                }
            }
        } finally {
            deleteDirectoryIfPresent(stagingDirectory)
        }
    }

    private fun downloadOneFile(version: String, spec: GameContentFile, destination: File) {
        val url =
            "https://raw.githubusercontent.com/$repository/$version/app/src/main/assets/${spec.path}"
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
                throw IOException("Dosya indirilemedi (${spec.path}): HTTP $responseCode.")
            }
            destination.parentFile?.let { parent ->
                if (!parent.mkdirs() && !parent.isDirectory) {
                    throw IOException("Dosya indirme klasörü oluşturulamadı.")
                }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        received += read
                        if (received > spec.size) {
                            throw IOException("İndirilen dosya beklenenden büyük: ${spec.path}")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            if (received != spec.size || digest.digest().toHexString() != spec.sha256) {
                throw IOException("İndirilen dosyanın checksum'u eşleşmedi: ${spec.path}")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun removeObsoleteOverrides(remotePaths: Set<String>) {
        if (!contentDirectory.isDirectory) return
        contentDirectory.walkTopDown()
            .filter { it.isFile && it != installedManifestFile }
            .forEach { file ->
                val relativePath = file.relativeTo(contentDirectory).invariantSeparatorsPath
                if (relativePath !in remotePaths && !file.delete()) {
                    throw IOException("Kullanılmayan oyun dosyası silinemedi.")
                }
            }
    }

    private fun hasOverrideFiles(remotePaths: Set<String>): Boolean =
        remotePaths.any { contentFile(it).isFile }

    private fun verifiedCachedContent(): File? {
        if (!contentDirectory.isDirectory || !installedManifestFile.isFile) return null
        return try {
            val manifest = parseManifest(JSONObject(installedManifestFile.readText()))
            val filesByPath = manifest.files.associateBy { it.path }
            val overrideFiles = contentDirectory.walkTopDown()
                .filter { it.isFile && it != installedManifestFile }
                .toList()
            if (overrideFiles.isEmpty()) return null
            val allValid = overrideFiles.all { file ->
                val path = file.relativeTo(contentDirectory).invariantSeparatorsPath
                val spec = filesByPath[path] ?: return@all false
                matches(file, spec)
            }
            contentDirectory.takeIf { allValid }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }

    private fun matches(file: File, spec: GameContentFile): Boolean =
        file.isFile && file.length() == spec.size && sha256(file) == spec.sha256

    private fun contentFile(path: String): File = File(contentDirectory, path)

    private fun writeAtomically(destination: File, bytes: ByteArray) {
        destination.parentFile?.let { parent ->
            if (!parent.mkdirs() && !parent.isDirectory) {
                throw IOException("Güncelleme klasörü oluşturulamadı.")
            }
        }
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(bytes)
            it.fd.sync()
        }
        if (destination.exists() && !destination.delete()) {
            throw IOException("Önceki güncelleme kaydı silinemedi.")
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Güncelleme kaydı kaydedilemedi.")
        }
    }

    private fun readBounded(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (output.size() + read > limit) {
                throw IOException("Oyun paketi manifesti izin verilen boyutu aşıyor.")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun sha256(file: File): String = file.inputStream().use { hash(it).first }

    private fun hash(input: InputStream): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            size += read
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHexString() to size
    }

    private fun deleteDirectoryIfPresent(directory: File) {
        if (directory.exists() && !directory.deleteRecursively()) {
            throw IOException("Geçici oyun dosyaları temizlenemedi.")
        }
    }

    companion object {
        internal fun isSafeAssetPath(path: String): Boolean {
            if (path.isBlank() || path.startsWith("/") || path.contains('\\')) return false
            if (!ASSET_PATH_PATTERN.matches(path)) return false
            val parts = path.split('/')
            if (parts.size < 2 || parts.any { it.isBlank() || it == "." || it == ".." }) return false
            return parts.first() in ALLOWED_ASSET_ROOTS &&
                path.substringAfterLast('.').lowercase() in ALLOWED_ASSET_EXTENSIONS
        }

        private const val CONTENT_TAG = "content-latest"
        private const val MANIFEST_ASSET = "game-content-manifest.json"
        private const val CONTENT_DIRECTORY = "game-content"
        private const val INSTALLED_MANIFEST = ".content-manifest.json"
        private const val BUNDLED_ASSET_CACHE = "game-content-bundled.json"
        private const val STAGING_DIRECTORY = "game-content-staging"
        private const val MANIFEST_SCHEMA_VERSION = 1
        private const val NETWORK_TIMEOUT_MS = 12_000
        private const val MAX_MANIFEST_BYTES = 1_048_576
        private const val MAX_FILE_COUNT = 500
        private const val MAX_ASSET_BYTES = 50L * 1024L * 1024L
        private const val MAX_CONTENT_BYTES = 150L * 1024L * 1024L
        private val ALLOWED_ASSET_ROOTS = setOf("audio", "models")
        private val ALLOWED_ASSET_EXTENSIONS =
            setOf("glb", "ogg", "txt", "png", "jpg", "jpeg", "json", "wav")
        private val ASSET_PATH_PATTERN = Regex("[A-Za-z0-9._/-]+")
        private val COMMIT_PATTERN = Regex("(?:[a-f0-9]{40}|[a-f0-9]{64})")
        private val REPOSITORY_PATTERN = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
        private val SHA256_PATTERN = Regex("[a-f0-9]{64}")
    }
}

private fun ByteArray.toHexString(): String =
    joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
