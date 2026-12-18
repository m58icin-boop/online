package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.GameHudSnapshot
import com.example.game.GameInputState
import com.example.network.GitHubReleaseInfo
import com.example.network.GitHubUpdateManager
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoleDistributor
import com.example.network.RoomProvider
import com.example.network.RoomRepository
import com.example.network.RoomSnapshot
import com.example.network.RoomStatus
import com.example.network.UpdateUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    MENU,
    LOBBY,
    PLAYING
}

data class AppUiState(
    val screen: AppScreen = AppScreen.MENU,
    val nickname: String = "Gezgin",
    val avatarId: Int = 0,
    val joinCodeInput: String = "",
    val roomCode: String = "",
    val selfUid: String = "",
    val isCloudBackend: Boolean = false,
    val backendNotice: String? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val roomSnapshot: RoomSnapshot? = null,
    val hud: GameHudSnapshot = GameHudSnapshot(),
    val showQuickChat: Boolean = false,
    val showGuideModal: Boolean = false,
    val showJoinDialog: Boolean = false,
    val remainingCodeSeconds: Int = 180
)

class AppViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("kesif_profile", Context.MODE_PRIVATE)
    val repository: RoomRepository = RoomProvider.createRepository(application)
    val voiceChat = com.example.network.VoiceChatManager(application)
    val updater = GitHubUpdateManager(application)
    val gameInput = GameInputState()

    private val _uiState = MutableStateFlow(
        AppUiState(
            nickname = prefs.getString("nickname", "Gezgin") ?: "Gezgin",
            avatarId = prefs.getInt("avatarId", 0).coerceIn(0, 7),
            isCloudBackend = repository.isCloudBackend,
            backendNotice = repository.backendNotice
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()
    val voiceState: StateFlow<com.example.network.VoiceChatUiState> = voiceChat.state
    val updateState: StateFlow<UpdateUiState> = updater.state

    private var observeJob: Job? = null
    private var expiryJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSignedIn().onSuccess { uid ->
                _uiState.update { it.copy(selfUid = uid) }
            }
        }
        viewModelScope.launch {
            updater.checkForUpdates(silentIfUpToDate = true)
        }
    }

    fun openUpdateDialog() = updater.openDialog()
    fun closeUpdateDialog() = updater.closeDialog()

    fun checkUpdatesNow() {
        viewModelScope.launch {
            updater.checkForUpdates(silentIfUpToDate = false)
        }
    }

    fun downloadUpdate(release: GitHubReleaseInfo) = updater.downloadAndInstall(release)
    fun retryInstallUpdate() = updater.retryInstallReadyApk()

    fun applyInviteCode(code: String) {
        val digits = code.filter { it.isDigit() }.take(RoleDistributor.ROOM_CODE_LENGTH)
        if (digits.length == RoleDistributor.ROOM_CODE_LENGTH && _uiState.value.screen == AppScreen.MENU) {
            _uiState.update { it.copy(joinCodeInput = digits, showJoinDialog = true, errorMessage = null) }
        }
    }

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
        val trimmed = raw.take(14)
        _uiState.update { it.copy(nickname = trimmed, errorMessage = null) }
        prefs.edit().putString("nickname", RoleDistributor.sanitizeNickname(trimmed)).apply()
    }

    fun selectAvatar(id: Int) {
        val safe = id.coerceIn(0, 7)
        _uiState.update { it.copy(avatarId = safe) }
        prefs.edit().putInt("avatarId", safe).apply()
    }

    fun updateJoinCode(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }.take(RoleDistributor.ROOM_CODE_LENGTH)
        _uiState.update { it.copy(joinCodeInput = digitsOnly, errorMessage = null) }
    }

    fun toggleJoinDialog(show: Boolean) {
        _uiState.update { it.copy(showJoinDialog = show, errorMessage = null) }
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

    fun createRoom() {
        val s = _uiState.value
        val safeName = RoleDistributor.sanitizeNickname(s.nickname)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, nickname = safeName) }
        prefs.edit().putString("nickname", safeName).apply()

        viewModelScope.launch {
            repository.createRoom(safeName, s.avatarId)
                .onSuccess { code ->
                    val uid = repository.currentUid.orEmpty()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            roomCode = code,
                            selfUid = uid,
                            screen = AppScreen.LOBBY,
                            showJoinDialog = false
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

    fun joinRoom() {
        val s = _uiState.value
        val safeName = RoleDistributor.sanitizeNickname(s.nickname)
        _uiState.update { it.copy(isBusy = true, errorMessage = null, nickname = safeName) }
        prefs.edit().putString("nickname", safeName).apply()

        viewModelScope.launch {
            repository.joinRoom(s.joinCodeInput, safeName, s.avatarId)
                .onSuccess { code ->
                    val uid = repository.currentUid.orEmpty()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            roomCode = code,
                            selfUid = uid,
                            screen = AppScreen.LOBBY,
                            showJoinDialog = false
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
        val uid = _uiState.value.selfUid.ifEmpty { repository.currentUid.orEmpty() }
        voiceChat.joinRoomVoice(code, uid, _uiState.value.isCloudBackend)
        observeJob = viewModelScope.launch {
            repository.observeRoom(code).collect { snapshot ->
                gameInput.pushRoomSnapshot(snapshot)
                if (snapshot == null) {
                    voiceChat.leaveRoomVoice()
                    if (_uiState.value.screen != AppScreen.MENU) {
                        _uiState.update {
                            it.copy(
                                screen = AppScreen.MENU,
                                roomCode = "",
                                roomSnapshot = null,
                                showQuickChat = false,
                                errorMessage = "Oda kapatıldı."
                            )
                        }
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
                if (nextScreen == AppScreen.LOBBY && snapshot.meta.expiresAt > 0L) {
                    startLobbyExpiryTicker(code, snapshot.meta.expiresAt, snapshot.meta.hostUid == uid)
                } else {
                    expiryJob?.cancel()
                    expiryJob = null
                }
            }
        }
    }

    private fun startLobbyExpiryTicker(code: String, expiresAt: Long, isHost: Boolean) {
        if (expiryJob?.isActive == true) return
        expiryJob = viewModelScope.launch {
            while (true) {
                val leftMs = expiresAt - System.currentTimeMillis()
                val leftSec = ((leftMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                _uiState.update { it.copy(remainingCodeSeconds = leftSec) }
                if (leftMs <= 0L) {
                    if (_uiState.value.screen == AppScreen.LOBBY && _uiState.value.roomCode == code) {
                        finishAndReturnToMenu(deleteRoom = isHost)
                        _uiState.update { it.copy(errorMessage = "Oda kodunun 3 dakikalık süresi doldu.") }
                    }
                    break
                }
                delay(1000L)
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
        _uiState.update { it.copy(hud = snapshot) }
    }

    fun finishAndReturnToMenu(deleteRoom: Boolean) {
        val s = _uiState.value
        observeJob?.cancel()
        observeJob = null
        expiryJob?.cancel()
        expiryJob = null
        voiceChat.leaveRoomVoice()
        gameInput.pushRoomSnapshot(null)
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                roomCode = "",
                roomSnapshot = null,
                showQuickChat = false,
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
        observeJob?.cancel()
        expiryJob?.cancel()
        voiceChat.release()
        updater.release()
        super.onCleared()
    }
}
