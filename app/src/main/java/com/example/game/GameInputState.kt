package com.example.game

import com.example.network.HeroGear
import com.example.network.LootSummary
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoomMeta
import com.example.network.RoomSnapshot
import com.example.world.InteractPrompt
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

enum class GraphicsQuality(
    val shadowMapResolution: Int,
    val msaaSamples: Int
) {
    LOW(512, 0),
    MEDIUM(1024, 2),
    HIGH(2048, 4);

    companion object {
        fun fromPreference(value: String?): GraphicsQuality =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

/**
 * Thread-safe bridge between the Jetpack Compose touch HUD and the libGDX GL thread.
 */
class GameInputState {
    @Volatile var joyX: Float = 0f
    @Volatile var joyY: Float = 0f
    @Volatile var cameraYawOffset: Float = 0f
    @Volatile var heroGear: HeroGear = HeroGear()
    @Volatile var previewAvatarId: Int = 0
    @Volatile var showHeroPreview: Boolean = true
    @Volatile var audioEnabled: Boolean = true
    @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile var selectedMapId: Int = 0
    @Volatile var contentRootPath: String = ""
    @Volatile var contentReady: Boolean = false

    private val actionPressed = AtomicBoolean(false)
    private val skillPressed = AtomicBoolean(false)
    private val nextBossWavePressed = AtomicBoolean(false)
    private val previewActionPressed = AtomicBoolean(false)
    private val uiClickRequested = AtomicBoolean(false)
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

    fun triggerSkill() {
        skillPressed.set(true)
    }

    fun consumeSkill(): Boolean = skillPressed.getAndSet(false)

    fun triggerNextBossWave() {
        nextBossWavePressed.set(true)
    }

    fun consumeNextBossWave(): Boolean = nextBossWavePressed.getAndSet(false)

    fun triggerPreviewAction() {
        previewActionPressed.set(true)
    }

    fun consumePreviewAction(): Boolean = previewActionPressed.getAndSet(false)

    fun triggerUiClick() {
        uiClickRequested.set(true)
    }

    fun consumeUiClick(): Boolean = uiClickRequested.getAndSet(false)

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

data class BossScreenMarker(
    val screenX: Float,
    val screenY: Float,
    val isOnScreen: Boolean,
    val bearingDeg: Float,
    val distance: Float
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
    val hintMessageTr: String = "4 kristali yak → Son Muhafız'ı yen → Silah & Zırh kazan!",
    val showHintCard: Boolean = true,
    val questTitleTr: String = "Kayıp Baharın Işığı",
    val questObjectiveTr: String = "",
    val questCompletedCount: Int = 0,
    val questTotalCount: Int = 11,
    val questComplete: Boolean = false,
    val isCompleted: Boolean = false,
    val floatingBubbles: List<FloatingBubble> = emptyList(),
    val dashActive: Boolean = false,
    val metaSnapshot: RoomMeta = RoomMeta(),
    val guideAngleDeg: Float? = null,
    val guideTargetEmoji: String = "✨",
    val guideColorHex: Long = 0xFFFFCA3A,
    val guideDistance: Float = 0f,
    // Shared Raid Boss & Hero RPG Combat Telemetry
    val bossActive: Boolean = false,
    val bossHp: Int = 0,
    val bossMaxHp: Int = 0,
    val bossWave: Int = 0,
    val bossNameTr: String = "Kadim Savaşçı",
    val bossMarker: BossScreenMarker? = null,
    val heroHp: Int = 100,
    val heroMaxHp: Int = 100,
    val heroGear: HeroGear = HeroGear(),
    val heroClassLabelTr: String = "Şövalye",
    val heroShieldActive: Boolean = false,
    val activeSkillNameTr: String = "Aktif Yetenek",
    val activeSkillCooldownRemaining: Float = 0f,
    val activeSkillCooldownSec: Float = 0f,
    val combatToastTr: String? = null,
    val lastLoot: LootSummary? = null,
    // Real-time debug telemetry
    val fps: Int = 0,
    val frameMs: Float = 0f,
    val posX: Float = 0f,
    val posZ: Float = 0f,
    val yaw: Float = 0f,
    val joyX: Float = 0f,
    val joyY: Float = 0f,
    val camYaw: Float = 0f,
    val walkable: Boolean = true,
    val modelCacheActive: Boolean = false,
    val isHost: Boolean = false,
    val playerCount: Int = 1,
    val lastEngineError: String? = null
)
