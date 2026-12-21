package com.example.network

import kotlinx.coroutines.flow.Flow

interface RoomRepository {
    val isCloudBackend: Boolean
    val backendNotice: String? get() = null
    val currentUid: String?

    suspend fun ensureSignedIn(): Result<String>

    suspend fun createRoom(nickname: String, avatarId: Int): Result<String>

    suspend fun joinRoom(roomCode: String, nickname: String, avatarId: Int): Result<String>

    fun observeOpenRooms(): Flow<OpenRoomsResult>

    fun observeRoom(roomCode: String): Flow<RoomSnapshot?>

    suspend fun setReady(roomCode: String, ready: Boolean): Result<Unit>

    suspend fun startGame(roomCode: String, currentSnapshot: RoomSnapshot): Result<Unit>

    /**
     * Sends player transform & role data throttled to at most 10 Hz (100 ms interval)
     * and skips redundant writes when the player hasn't moved or changed state.
     */
    fun sendSelfStateThrottled(
        roomCode: String,
        state: PlayerNetState,
        force: Boolean = false
    )

    suspend fun sendEmote(roomCode: String, emoteId: Int): Result<Unit>

    suspend fun sendAction(roomCode: String, kind: ActionKind, target: Int): Result<Unit>

    suspend fun updateHostMeta(roomCode: String, meta: RoomMeta): Result<Unit>

    suspend fun updatePlayerRoleMask(roomCode: String, targetUid: String, roleMask: Int): Result<Unit>

    suspend fun leaveRoom(roomCode: String, currentSnapshot: RoomSnapshot?): Result<Unit>

    suspend fun completeAndDeleteRoom(roomCode: String): Result<Unit>

    suspend fun measurePingMs(roomCode: String): Long? = null
}
