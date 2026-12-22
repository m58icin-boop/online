package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.GameHudSnapshot
import com.example.game.GameInputState
import com.example.game.GraphicsQuality
import com.example.network.GameContentUpdateManager
import com.example.network.GameContentUpdateState
import com.example.network.GitHubReleaseInfo
import com.example.network.GitHubUpdateManager
import com.example.network.AvatarStyle
import com.example.network.CloudPlayerProfile
import com.example.network.FirestorePlayerProfileRepository
import com.example.network.HeroGear
import com.example.network.InvalidCloudPlayerProfileException
import com.example.network.LootSummary
import com.example.network.OpenRoomInfo
import com.example.network.OpenRoomsResult
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoleDistributor
import com.example.network.RoomProvider
import com.example.network.RoomRepository
import com.example.network.RoomSnapshot
import com.example.network.RoomStatus
import com.example.network.UpdateUiState
import com.example.world.IslandWorldData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    MENU,
    OPEN_ROOMS,
    LOBBY,
    PLAYING
}

data class AppUiState(
    val screen: AppScreen = AppScreen.MENU,
    val nickname: String = "Gezgin",
    val avatarId: Int = 0,
    val audioEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val heroGear: HeroGear = HeroGear(),
    val roomCode: String = "",
    val selfUid: String = "",
    val isCloudBackend: Boolean = false,
    val backendNotice: String? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val openRooms: List<OpenRoomInfo> = emptyList(),
    val openRoomsLoading: Boolean = false,
    val openRoomsError: String? = null,
    val roomSnapshot: RoomSnapshot? = null,
    val hud: GameHudSnapshot = GameHudSnapshot(),
    val showQuickChat: Boolean = false,
    val showGuideModal: Boolean = false,
    val pingMs: Long? = null,
    val showDebugOverlay: Boolean = false,
    val debugLogs: List<String> = emptyList(),
    val contentUpdateReady: Boolean = false
)

class AppViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {
    private companion object {
        const val PROFILE_SYNC_DEBOUNCE_MS = 700L
    }

    private val prefs = application.getSharedPreferences("kesif_profile", Context.MODE_PRIVATE)
    val repository: RoomRepository = RoomProvider.createRepository(application)
    private val profileRepository =
        if (repository.isCloudBackend) FirestorePlayerProfileRepository() else null
    val voiceChat = com.example.network.VoiceChatManager(application)
    val updater = GitHubUpdateManager(application)
    val contentUpdater = GameContentUpdateManager(application)
    val gameInput = GameInputState()

    private val initialGear = HeroGear(
        weaponLv = prefs.getInt("weaponLv", 1).coerceAtLeast(1),
        armorLv = prefs.getInt("armorLv", 1).coerceAtLeast(1),
        vitalityLv = prefs.getInt("vitalityLv", 1).coerceAtLeast(1),
        heroLevel = prefs.getInt("heroLevel", 1).coerceIn(1, 99),
        heroXp = prefs.getInt("heroXp", 0).coerceAtLeast(0)
    )

    private val _uiState = MutableStateFlow(
        AppUiState(
            nickname = prefs.getString("nickname", "Gezgin") ?: "Gezgin",
            avatarId = AvatarStyle.normalizeId(prefs.getInt("avatarId", 0)),
            audioEnabled = prefs.getBoolean("audioEnabled", true),
            graphicsQuality = GraphicsQuality.fromPreference(prefs.getString("graphicsQuality", null)),
            heroGear = initialGear,
            isCloudBackend = repository.isCloudBackend,
            backendNotice = repository.backendNotice
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()
    val voiceState: StateFlow<com.example.network.VoiceChatUiState> = voiceChat.state
    val updateState: StateFlow<UpdateUiState> = updater.state
    val contentUpdateState: StateFlow<GameContentUpdateState> = contentUpdater.state

    private var openRoomsJob: Job? = null
    private var observeJob: Job? = null
    private var pingJob: Job? = null
    private var profileSyncJob: Job? = null
    private var cloudProfileReady = false

    init {
        gameInput.heroGear = initialGear
        gameInput.previewAvatarId = _uiState.value.avatarId
        gameInput.audioEnabled = _uiState.value.audioEnabled
        gameInput.graphicsQuality = _uiState.value.graphicsQuality
        viewModelScope.launch {
            val uid = repository.ensureSignedIn().getOrElse { error ->
                _uiState.update {
                    it.copy(errorMessage = "Firebase oturumu açılamadı: ${error.message ?: error::class.java.simpleName}")
                }
                return@launch
            }
            _uiState.update { it.copy(selfUid = uid) }

            val profiles = profileRepository ?: return@launch
            val profile = try {
                profiles.load(uid)
            } catch (error: FirebaseFirestoreException) {
                _uiState.update {
                    it.copy(errorMessage = "Firestore profili yüklenemedi: ${error.message ?: error::class.java.simpleName}")
                }
                return@launch
            } catch (error: InvalidCloudPlayerProfileException) {
                _uiState.update { it.copy(errorMessage = error.message) }
                return@launch
            }
            if (profile != null) {
                applyCloudProfile(profile)
            }
            cloudProfileReady = true
            if (profile == null) scheduleCloudProfileSync()
        }
        viewModelScope.launch {
            try {
                val contentDirectory = contentUpdater.updateAtStartup()
                gameInput.contentRootPath = contentDirectory?.absolutePath.orEmpty()
                contentUpdater.state.value.errorMessage?.let { message ->
                    _uiState.update {
                        it.copy(errorMessage = "Oyun dosyaları güncellenemedi: $message")
                    }
                }
            } finally {
                gameInput.contentReady = true
                _uiState.update { it.copy(contentUpdateReady = true) }
            }
        }
    }

    fun openUpdateDialog() = updater.openDialog()

    fun selectMap(mapId: Int) {
        val state = _uiState.value
        val snapshot = state.roomSnapshot ?: return
        if (snapshot.meta.status != RoomStatus.LOBBY || snapshot.meta.hostUid != state.selfUid) return

        val selectedMapId = IslandWorldData.mapOption(mapId).id
        if (selectedMapId == snapshot.meta.mapId) return
        val previousMapId = snapshot.meta.mapId
        val updatedMeta = snapshot.meta.copy(
            mapId = selectedMapId,
            updatedAt = System.currentTimeMillis()
        )
        _uiState.update { it.copy(roomSnapshot = snapshot.copy(meta = updatedMeta)) }
        viewModelScope.launch {
            repository.updateHostMeta(state.roomCode, updatedMeta)
                .onFailure { error ->
                    _uiState.update { current ->
                        val latest = current.roomSnapshot
                        if (current.roomCode != state.roomCode || latest == null || latest.meta.mapId != selectedMapId) {
                            current.copy(errorMessage = error.message ?: "Harita seçimi kaydedilemedi.")
                        } else {
                            current.copy(
                                errorMessage = error.message ?: "Harita seçimi kaydedilemedi.",
                                roomSnapshot = latest.copy(meta = latest.meta.copy(mapId = previousMapId))
                            )
                        }
                    }
                }
        }
    }
    fun closeUpdateDialog() = updater.closeDialog()

    fun checkUpdatesNow() {
        viewModelScope.launch {
            updater.checkForUpdates(silentIfUpToDate = false)
        }
    }

    fun downloadUpdate(release: GitHubReleaseInfo) = updater.downloadAndInstall(release)
    fun retryInstallUpdate() = updater.retryInstallReadyApk()

    fun onMicPermissionResult(granted: Boolean) {
        voiceChat.setPermissionGranted(granted)
        val s = _uiState.value
        if (granted && s.roomCode.isNotEmpty() && s.selfUid.isNotEmpty()) {
            voiceChat.joinRoomVoice(s.roomCode, s.selfUid, s.isCloudBackend)
            s.roomSnapshot?.players?.keys?.let { voiceChat.syncPeers(it) }
        }
    }

    fun toggleMicMute() = voiceChat.toggleMicMute()

    fun toggleVoiceEnabled() {
        voiceChat.toggleVoiceEnabled()
        val s = _uiState.value
        if (voiceChat.state.value.isVoiceEnabled && s.roomCode.isNotEmpty()) {
            s.roomSnapshot?.players?.keys?.let { voiceChat.syncPeers(it) }
        }
    }

    fun updateNickname(raw: String) {
        val codePoints = raw.codePoints().limit(14).toArray()
        val trimmed = String(codePoints, 0, codePoints.size)
        _uiState.update { it.copy(nickname = trimmed, errorMessage = null) }
        prefs.edit().putString("nickname", RoleDistributor.sanitizeNickname(trimmed)).apply()
        scheduleCloudProfileSync()
    }

    fun selectAvatar(id: Int) {
        val safe = AvatarStyle.normalizeId(id)
        gameInput.previewAvatarId = safe
        gameInput.triggerPreviewAction()
        _uiState.update { it.copy(avatarId = safe) }
        prefs.edit().putInt("avatarId", safe).apply()
        scheduleCloudProfileSync()
    }

    fun triggerHeroPreviewAction() {
        gameInput.triggerPreviewAction()
    }

    fun playUiSound() {
        gameInput.triggerUiClick()
    }

    fun toggleAudio() {
        val enabled = !_uiState.value.audioEnabled
        gameInput.audioEnabled = enabled
        gameInput.triggerUiClick()
        prefs.edit().putBoolean("audioEnabled", enabled).apply()
        _uiState.update { it.copy(audioEnabled = enabled) }
    }

    fun selectGraphicsQuality(quality: GraphicsQuality) {
        gameInput.graphicsQuality = quality
        prefs.edit().putString("graphicsQuality", quality.name).apply()
        _uiState.update { it.copy(graphicsQuality = quality) }
    }

    fun toggleQuickChat(show: Boolean) {
        _uiState.update { it.copy(showQuickChat = show) }
    }

    fun toggleGuideModal(show: Boolean) {
        _uiState.update { it.copy(showGuideModal = show) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun openRoomsBrowser() {
        val safeName = RoleDistributor.sanitizeNickname(_uiState.value.nickname)
        prefs.edit().putString("nickname", safeName).apply()
        _uiState.update {
            it.copy(
                nickname = safeName,
                screen = AppScreen.OPEN_ROOMS,
                errorMessage = null,
                openRoomsError = null,
                openRoomsLoading = true
            )
        }
        startObservingOpenRooms()
    }

    fun closeRoomsBrowser() {
        openRoomsJob?.cancel()
        openRoomsJob = null
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                errorMessage = null,
                openRoomsError = null,
                openRoomsLoading = false
            )
        }
    }

    fun refreshOpenRooms() {
        _uiState.update { it.copy(openRoomsLoading = true, openRoomsError = null, errorMessage = null) }
        startObservingOpenRooms()
    }

    private fun startObservingOpenRooms() {
        openRoomsJob?.cancel()
        openRoomsJob = viewModelScope.launch {
            repository.ensureSignedIn().onSuccess { uid ->
                _uiState.update { it.copy(selfUid = uid) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        openRoomsLoading = false,
                        openRoomsError = "Giriş yapılamadı: ${err.message}"
                    )
                }
                return@launch
            }
            repository.observeOpenRooms().collect { result ->
                when (result) {
                    is OpenRoomsResult.Success -> _uiState.update {
                        it.copy(
                            openRooms = result.rooms,
                            openRoomsLoading = false,
                            openRoomsError = null
                        )
                    }
                    is OpenRoomsResult.Error -> _uiState.update {
                        it.copy(
                            openRoomsLoading = false,
                            openRoomsError = result.messageTr
                        )
                    }
                }
            }
        }
    }

    fun toggleDebugOverlay() {
        _uiState.update {
            val next = !it.showDebugOverlay
            it.copy(
                showDebugOverlay = next,
                debugLogs = if (next) com.example.network.DebugLogBuffer.snapshot() else it.debugLogs
            )
        }
    }

    fun clearDebugLogs() {
        com.example.network.DebugLogBuffer.clear()
        _uiState.update { it.copy(debugLogs = emptyList()) }
    }

    fun buildDebugReport(): String {
        val s = _uiState.value
        val v = voiceState.value
        val h = s.hud
        val logs = com.example.network.DebugLogBuffer.snapshot()
        return buildString {
            appendLine("=== Keşif Adası Hata Ayıklama ===")
            appendLine("Backend: ${if (s.isCloudBackend) "Firebase RTDB" else "Lokal"}")
            appendLine("Oda: ${s.roomCode.ifEmpty { "-" }} | Host: ${h.isHost} | Oyuncu: ${h.playerCount}")
            appendLine("Ping: ${s.pingMs?.let { "${it} ms" } ?: "timeout/yok"}")
            appendLine("FPS: ${h.fps} (${"%.1f".format(h.frameMs)} ms) | ModelCache: ${h.modelCacheActive}")
            appendLine("Pos: (${"%.2f".format(h.posX)}, ${"%.2f".format(h.posZ)}) | Yaw: ${"%.0f".format(h.yaw)} | Walk: ${h.walkable}")
            appendLine("Joy: (${"%.2f".format(h.joyX)}, ${"%.2f".format(h.joyY)}) | CamYaw: ${"%.0f".format(h.camYaw)}")
            appendLine("Masks: B=${h.bridgeMask.toString(2)} C=${h.metaSnapshot.calmMask.toString(2)} K=${h.crystalMask.toString(2)} G=${h.gateOpen}")
            appendLine("Ses: aktif=${v.isVoiceEnabled} izin=${v.hasMicPermission} mute=${v.isMicMuted} bağlı=${v.connectedPeerCount}")
            h.lastEngineError?.let { appendLine("Son Engine Hata: $it") }
            if (logs.isNotEmpty()) {
                appendLine("--- Son Kayıtlar ---")
                logs.forEach { appendLine(it) }
            }
        }
    }

    fun createRoom() {
        val s = _uiState.value
        val safeName = RoleDistributor.sanitizeNickname(s.nickname)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, nickname = safeName) }
        prefs.edit().putString("nickname", safeName).apply()

        viewModelScope.launch {
            repository.createRoom(safeName, s.avatarId)
                .onSuccess { code ->
                    openRoomsJob?.cancel()
                    openRoomsJob = null
                    val uid = repository.currentUid.orEmpty()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            roomCode = code,
                            selfUid = uid,
                            screen = AppScreen.LOBBY
                        )
                    }
                    subscribeToRoom(code)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Oda oluşturulamadı."
                        )
                    }
                }
        }
    }

    fun joinOpenRoom(roomId: String) {
        val s = _uiState.value
        val safeName = RoleDistributor.sanitizeNickname(s.nickname)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, nickname = safeName) }
        prefs.edit().putString("nickname", safeName).apply()

        viewModelScope.launch {
            repository.joinRoom(roomId, safeName, s.avatarId)
                .onSuccess { code ->
                    openRoomsJob?.cancel()
                    openRoomsJob = null
                    val uid = repository.currentUid.orEmpty()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            roomCode = code,
                            selfUid = uid,
                            screen = AppScreen.LOBBY
                        )
                    }
                    subscribeToRoom(code)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Odaya katılınamadı."
                        )
                    }
                }
        }
    }

    private fun subscribeToRoom(code: String) {
        observeJob?.cancel()
        startPingLoop(code)
        val uid = _uiState.value.selfUid.ifEmpty { repository.currentUid.orEmpty() }
        voiceChat.joinRoomVoice(code, uid, _uiState.value.isCloudBackend)
        com.example.network.DebugLogBuffer.log("ROOM", "Oda dinleniyor: $code (cloud=${_uiState.value.isCloudBackend})")
        observeJob = viewModelScope.launch {
            repository.observeRoom(code).collect { snapshot ->
                gameInput.pushRoomSnapshot(snapshot)
                if (snapshot == null) {
                    voiceChat.leaveRoomVoice()
                    if (_uiState.value.screen != AppScreen.MENU && _uiState.value.screen != AppScreen.OPEN_ROOMS) {
                        _uiState.update {
                            it.copy(
                                screen = AppScreen.OPEN_ROOMS,
                                roomCode = "",
                                roomSnapshot = null,
                                showQuickChat = false,
                                errorMessage = "Oda kapatıldı."
                            )
                        }
                        startObservingOpenRooms()
                    }
                    return@collect
                }
                voiceChat.syncPeers(snapshot.players.keys)
                val nextScreen = when {
                    snapshot.meta.status == RoomStatus.PLAYING ||
                        snapshot.meta.status == RoomStatus.COMPLETED -> AppScreen.PLAYING
                    else -> AppScreen.LOBBY
                }
                _uiState.update {
                    it.copy(
                        roomSnapshot = snapshot,
                        screen = nextScreen
                    )
                }
            }
        }
    }

    private fun startPingLoop(code: String) {
        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            while (true) {
                val rtt = repository.measurePingMs(code)
                _uiState.update { s ->
                    s.copy(
                        pingMs = rtt,
                        debugLogs = if (s.showDebugOverlay) com.example.network.DebugLogBuffer.snapshot() else s.debugLogs
                    )
                }
                delay(2500L)
            }
        }
    }

    fun toggleReady() {
        val s = _uiState.value
        val self = s.roomSnapshot?.players?.get(s.selfUid) ?: return
        viewModelScope.launch {
            repository.setReady(s.roomCode, !self.ready)
        }
    }

    fun startGame() {
        val s = _uiState.value
        val snap = s.roomSnapshot ?: return
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            repository.startGame(s.roomCode, snap)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, screen = AppScreen.PLAYING) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Oyun başlatılamadı."
                        )
                    }
                }
        }
    }

    fun sendPresetEmote(emote: PresetEmote) {
        val code = _uiState.value.roomCode
        if (code.isEmpty()) return
        _uiState.update { it.copy(showQuickChat = false) }
        viewModelScope.launch {
            repository.sendEmote(code, emote.id)
        }
    }

    fun selectRole(role: Role) {
        gameInput.setSelectedRole(role)
    }

    fun onHudSnapshotFromEngine(snapshot: GameHudSnapshot) {
        _uiState.update {
            it.copy(
                hud = snapshot,
                debugLogs = if (it.showDebugOverlay) com.example.network.DebugLogBuffer.snapshot() else it.debugLogs
            )
        }
    }

    fun onLootEarned(loot: LootSummary) {
        val gear = loot.newGear
        prefs.edit()
            .putInt("weaponLv", gear.weaponLv)
            .putInt("armorLv", gear.armorLv)
            .putInt("vitalityLv", gear.vitalityLv)
            .putInt("heroLevel", gear.heroLevel)
            .putInt("heroXp", gear.heroXp)
            .apply()
        gameInput.heroGear = gear
        _uiState.update { it.copy(heroGear = gear) }
        scheduleCloudProfileSync()
    }

    private fun applyCloudProfile(profile: CloudPlayerProfile) {
        val nickname = RoleDistributor.sanitizeNickname(profile.nickname)
        val avatarId = AvatarStyle.normalizeId(profile.avatarId)
        val gear = profile.gear
        prefs.edit()
            .putString("nickname", nickname)
            .putInt("avatarId", avatarId)
            .putInt("weaponLv", gear.weaponLv)
            .putInt("armorLv", gear.armorLv)
            .putInt("vitalityLv", gear.vitalityLv)
            .putInt("heroLevel", gear.heroLevel)
            .putInt("heroXp", gear.heroXp)
            .apply()
        gameInput.heroGear = gear
        gameInput.previewAvatarId = avatarId
        _uiState.update {
            it.copy(nickname = nickname, avatarId = avatarId, heroGear = gear)
        }
    }

    private fun scheduleCloudProfileSync() {
        val profiles = profileRepository ?: return
        if (!cloudProfileReady) return
        val uid = _uiState.value.selfUid
        if (uid.isBlank()) return

        profileSyncJob?.cancel()
        profileSyncJob = viewModelScope.launch {
            delay(PROFILE_SYNC_DEBOUNCE_MS)
            val state = _uiState.value
            try {
                profiles.save(
                    uid,
                    CloudPlayerProfile(
                        nickname = state.nickname,
                        avatarId = state.avatarId,
                        gear = state.heroGear
                    )
                )
            } catch (error: FirebaseFirestoreException) {
                _uiState.update {
                    it.copy(errorMessage = "Firestore profili kaydedilemedi: ${error.message ?: error::class.java.simpleName}")
                }
            }
        }
    }

    fun spawnNextBossWave() {
        gameInput.triggerNextBossWave()
    }

    fun finishAndReturnToMenu(deleteRoom: Boolean) {
        val s = _uiState.value
        observeJob?.cancel()
        observeJob = null
        pingJob?.cancel()
        pingJob = null
        voiceChat.leaveRoomVoice()
        gameInput.pushRoomSnapshot(null)
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                roomCode = "",
                roomSnapshot = null,
                showQuickChat = false,
                pingMs = null,
                showDebugOverlay = false,
                hud = GameHudSnapshot()
            )
        }
        viewModelScope.launch {
            if (s.roomCode.isNotEmpty()) {
                if (deleteRoom) {
                    repository.completeAndDeleteRoom(s.roomCode)
                } else {
                    repository.leaveRoom(s.roomCode, s.roomSnapshot)
                }
            }
        }
    }

    fun replayFromVictory() {
        val s = _uiState.value
        val snap = s.roomSnapshot ?: return
        if (snap.meta.hostUid == s.selfUid) {
            viewModelScope.launch {
                repository.startGame(s.roomCode, snap)
            }
        } else {
            finishAndReturnToMenu(deleteRoom = false)
        }
    }

    override fun onCleared() {
        openRoomsJob?.cancel()
        observeJob?.cancel()
        pingJob?.cancel()
        voiceChat.release()
        updater.release()
        super.onCleared()
    }
}
