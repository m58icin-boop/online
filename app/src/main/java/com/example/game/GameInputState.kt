package com.example.game

import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoomMeta
import com.example.network.RoomSnapshot
import com.example.world.InteractPrompt
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Thread-safe bridge between the Jetpack Compose touch HUD and the libGDX GL thread.
 */
class GameInputState {
    @Volatile var joyX: Float = 0f
    @Volatile var joyY: Float = 0f
    @Volatile var cameraYawOffset: Float = 0f

    private val actionPressed = AtomicBoolean(false)
    private val selectedRoleRef = AtomicReference<Role?>(null)
    private val latestSnapshotRef = AtomicReference<RoomSnapshot?>(null)

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun addCameraDrag(deltaX: Float) {
        cameraYawOffset = (cameraYawOffset - deltaX * 0.25f) % 360f
    }

    fun triggerAction() {
        actionPressed.set(true)
    }

    fun consumeAction(): Boolean = actionPressed.getAndSet(false)

    fun setSelectedRole(role: Role) {
        selectedRoleRef.set(role)
    }

    fun consumeSelectedRole(): Role? = selectedRoleRef.getAndSet(null)

    fun pushRoomSnapshot(snapshot: RoomSnapshot?) {
        latestSnapshotRef.set(snapshot)
    }

    fun peekRoomSnapshot(): RoomSnapshot? = latestSnapshotRef.get()
}

data class FloatingBubble(
    val uid: String,
    val name: String,
    val roleEmoji: String,
    val emote: PresetEmote?,
    val screenX: Float, // Normalized 0..1 of view width
    val screenY: Float, // Normalized 0..1 from top of view height
    val isSelf: Boolean
)

data class GameHudSnapshot(
    val litCrystals: Int = 0,
    val crystalMask: Int = 0,
    val bridgeMask: Int = 0,
    val gateOpen: Boolean = false,
    val plateA: Boolean = false,
    val plateB: Boolean = false,
    val selfRoles: List<Role> = listOf(Role.EXPLORER),
    val activeRole: Role = Role.EXPLORER,
    val interactPrompt: InteractPrompt? = null,
    val hintMessageTr: String = "Adadaki 4 kristali birlikte yakalım!",
    val showHintCard: Boolean = true,
    val isCompleted: Boolean = false,
    val floatingBubbles: List<FloatingBubble> = emptyList(),
    val dashActive: Boolean = false,
    val metaSnapshot: RoomMeta = RoomMeta(),
    val guideAngleDeg: Float? = null,
    val guideTargetEmoji: String = "✨",
    val guideColorHex: Long = 0xFFFFCA3A,
    val guideDistance: Float = 0f
)
