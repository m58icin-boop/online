package com.example.network

import androidx.compose.ui.graphics.Color

enum class RoomStatus(val wire: String) {
    LOBBY("lobby"),
    PLAYING("playing"),
    COMPLETED("completed");

    companion object {
        fun fromWire(value: String?): RoomStatus =
            entries.firstOrNull { it.wire == value } ?: LOBBY
    }
}

enum class Role(
    val id: Int,
    val bit: Int,
    val titleTr: String,
    val actionTr: String,
    val powerSummaryTr: String,
    val colorHex: Long,
    val emoji: String
) {
    EXPLORER(
        id = 0,
        bit = 1 shl 0,
        titleTr = "Kaşif",
        actionTr = "Hızlan!",
        powerSummaryTr = "Daha hızlı koşar ve iz sürer",
        colorHex = 0xFF19A7CE,
        emoji = "🧭"
    ),
    BUILDER(
        id = 1,
        bit = 1 shl 1,
        titleTr = "Yapıcı",
        actionTr = "Köprü Kur!",
        powerSummaryTr = "Kırık tahta köprüleri onarır",
        colorHex = 0xFFFF9F1C,
        emoji = "🔨"
    ),
    HEALER(
        id = 2,
        bit = 1 shl 2,
        titleTr = "Şifacı",
        actionTr = "Sakinleştir!",
        powerSummaryTr = "Huysuz yaratıkları sakinleştirir",
        colorHex = 0xFF2ECC71,
        emoji = "💚"
    ),
    SAGE(
        id = 3,
        bit = 1 shl 3,
        titleTr = "Bilge",
        actionTr = "Bulmaca Çöz!",
        powerSummaryTr = "Rün taşlarını ve bulmacaları çözer",
        colorHex = 0xFF8E5CF6,
        emoji = "🔮"
    );

    val composeColor: Color get() = Color(colorHex)

    companion object {
        fun fromId(id: Int): Role = entries.firstOrNull { it.id == id } ?: EXPLORER

        fun rolesFromMask(mask: Int): List<Role> =
            entries.filter { (mask and it.bit) != 0 }.ifEmpty { listOf(EXPLORER) }

        fun hasRole(mask: Int, role: Role): Boolean = (mask and role.bit) != 0
    }
}

data class AvatarStyle(
    val id: Int,
    val labelTr: String,
    val roleLabelTr: String,
    val skillNameTr: String,
    val emoji: String,
    val bodyColorHex: Long,
    val hatColorHex: Long,
    val modelFile: String,
    val keepLeftItems: Set<String> = emptySet(),
    val keepRightItems: Set<String> = emptySet(),
    val baseHp: Int = 100,
    val baseArmor: Int = 6,
    val baseAttack: Int = 20,
    val attackRange: Float = 5.2f,
    val attackCooldownSec: Float = 0.75f,
    val critChance: Float = 0.12f,
    val healOnAttack: Int = 0,
    val damageMitigation: Float = 0f,
    val activeSkillNameTr: String,
    val activeSkillCooldownSec: Float,
    val activeSkillDamageMultiplier: Float,
    val activeSkillRange: Float,
    val activeSkillHeal: Int = 0,
    val activeSkillShieldSec: Float = 0f,
    val activeSkillDashSec: Float = 0f
) {
    val bodyColor: Color get() = Color(bodyColorHex)
    val hatColor: Color get() = Color(hatColorHex)

    companion object {
        @Volatile
        private var allStyles = listOf(
            AvatarStyle(
                id = 0,
                labelTr = "Savaşçı",
                roleLabelTr = "Tank & Kalkan",
                skillNameTr = "Kalkan Vuruşu",
                emoji = "⚔️",
                bodyColorHex = 0xFF3B82F6,
                hatColorHex = 0xFFE2E8F0,
                modelFile = "models/rpg/Warrior.glb",
                baseHp = 145,
                baseArmor = 12,
                baseAttack = 20,
                attackRange = 5.2f,
                attackCooldownSec = 0.75f,
                critChance = 0.10f,
                damageMitigation = 0.42f,
                activeSkillNameTr = "Kalkan Dalgası",
                activeSkillCooldownSec = 10f,
                activeSkillDamageMultiplier = 1.4f,
                activeSkillRange = 8f,
                activeSkillShieldSec = 4f
            ),
            AvatarStyle(
                id = 1,
                labelTr = "Keşiş",
                roleLabelTr = "Ağır Hasar",
                skillNameTr = "Balta Biçme",
                emoji = "🪓",
                bodyColorHex = 0xFFEF4444,
                hatColorHex = 0xFFB45309,
                modelFile = "models/rpg/Monk.glb",
                baseHp = 125,
                baseArmor = 8,
                baseAttack = 34,
                attackRange = 5.5f,
                attackCooldownSec = 0.90f,
                critChance = 0.16f,
                activeSkillNameTr = "Deprem Darbesi",
                activeSkillCooldownSec = 8f,
                activeSkillDamageMultiplier = 2.5f,
                activeSkillRange = 8f
            ),
            AvatarStyle(
                id = 2,
                labelTr = "Büyücü",
                roleLabelTr = "Büyü & Şifa",
                skillNameTr = "Büyü & Şifa",
                emoji = "🪄",
                bodyColorHex = 0xFF8B5CF6,
                hatColorHex = 0xFFF59E0B,
                modelFile = "models/rpg/Wizard.glb",
                baseHp = 100,
                baseArmor = 5,
                baseAttack = 24,
                attackRange = 12.0f,
                attackCooldownSec = 0.85f,
                critChance = 0.12f,
                healOnAttack = 18,
                activeSkillNameTr = "Yıldız Yağmuru",
                activeSkillCooldownSec = 10f,
                activeSkillDamageMultiplier = 1.75f,
                activeSkillRange = 24f,
                activeSkillHeal = 28
            ),
            AvatarStyle(
                id = 3,
                labelTr = "Haydut",
                roleLabelTr = "Kritik Hız",
                skillNameTr = "Kritik Hançer",
                emoji = "🗡️",
                bodyColorHex = 0xFF10B981,
                hatColorHex = 0xFF334155,
                modelFile = "models/rpg/Rogue.glb",
                baseHp = 108,
                baseArmor = 6,
                baseAttack = 24,
                attackRange = 5.0f,
                attackCooldownSec = 0.55f,
                critChance = 0.36f,
                activeSkillNameTr = "Gölge Sıçrayışı",
                activeSkillCooldownSec = 8f,
                activeSkillDamageMultiplier = 1.6f,
                activeSkillRange = 16f,
                activeSkillDashSec = 2.4f
            ),
            AvatarStyle(
                id = 4,
                labelTr = "Kolcu",
                roleLabelTr = "Uzak Nişancı",
                skillNameTr = "Arbalet Atışı",
                emoji = "🏹",
                bodyColorHex = 0xFFF59E0B,
                hatColorHex = 0xFF1E293B,
                modelFile = "models/rpg/Ranger.glb",
                baseHp = 104,
                baseArmor = 6,
                baseAttack = 28,
                attackRange = 13.0f,
                attackCooldownSec = 0.72f,
                critChance = 0.22f,
                activeSkillNameTr = "Arbalet Yağmuru",
                activeSkillCooldownSec = 9f,
                activeSkillDamageMultiplier = 2.0f,
                activeSkillRange = 28f
            ),
            AvatarStyle(
                id = 5,
                labelTr = "İblis",
                roleLabelTr = "Alev & Alan Hasarı",
                skillNameTr = "Cehennem Yumruğu",
                emoji = "😈",
                bodyColorHex = 0xFFB91C1C,
                hatColorHex = 0xFFEA580C,
                modelFile = "models/enemies/q-toonshooter-b-demon.glb",
                baseHp = 118,
                baseArmor = 7,
                baseAttack = 30,
                attackRange = 7.5f,
                attackCooldownSec = 0.82f,
                critChance = 0.18f,
                activeSkillNameTr = "Cehennem Yarığı",
                activeSkillCooldownSec = 11f,
                activeSkillDamageMultiplier = 2.2f,
                activeSkillRange = 18f
            ),
            AvatarStyle(
                id = 6,
                labelTr = "Yaban Devi",
                roleLabelTr = "Buz & Dayanıklılık",
                skillNameTr = "Buz Yumruğu",
                emoji = "❄️",
                bodyColorHex = 0xFF38BDF8,
                hatColorHex = 0xFFE0F2FE,
                modelFile = "models/enemies/q-toonshooter-b-yeti.glb",
                baseHp = 155,
                baseArmor = 11,
                baseAttack = 27,
                attackRange = 6.5f,
                attackCooldownSec = 0.92f,
                critChance = 0.12f,
                damageMitigation = 0.12f,
                activeSkillNameTr = "Buzul Çarpması",
                activeSkillCooldownSec = 12f,
                activeSkillDamageMultiplier = 2.15f,
                activeSkillRange = 10f,
                activeSkillShieldSec = 2.5f
            )
        )

        val ALL: List<AvatarStyle> get() = allStyles

        internal fun install(styles: List<AvatarStyle>) {
            require(styles.isNotEmpty()) { "En az bir kahraman tanımı gerekli." }
            allStyles = styles.toList()
        }

        fun byId(id: Int): AvatarStyle =
            ALL.firstOrNull { it.id == id } ?: ALL[((id % ALL.size) + ALL.size) % ALL.size]

        fun normalizeId(id: Int): Int = id.coerceIn(0, ALL.lastIndex)
    }
}

data class HeroGear(
    val weaponLv: Int = 1,
    val armorLv: Int = 1,
    val vitalityLv: Int = 1,
    val heroLevel: Int = 1,
    val heroXp: Int = 0
) {
    val xpToNextLevel: Int get() = heroLevel.coerceIn(1, 99) * 100
    val xpProgress: Float get() = (heroXp.toFloat() / xpToNextLevel).coerceIn(0f, 1f)

    fun gainExperience(amount: Int): HeroGear {
        var level = heroLevel.coerceIn(1, 99)
        var xp = heroXp.coerceAtLeast(0).toLong() + amount.coerceAtLeast(0).toLong()
        while (level < 99 && xp >= level * 100L) {
            xp -= level * 100L
            level += 1
        }
        if (level == 99) xp = 0L
        return copy(heroLevel = level, heroXp = xp.toInt())
    }

    fun totalAttack(style: AvatarStyle): Int =
        style.baseAttack + (weaponLv - 1) * 6 + (heroLevel - 1) * 2

    fun totalArmor(style: AvatarStyle): Int =
        style.baseArmor + (armorLv - 1) * 3 + (heroLevel - 1) / 2

    fun totalMaxHp(style: AvatarStyle): Int =
        style.baseHp + (vitalityLv - 1) * 25 + (heroLevel - 1) * 8
}

data class LootSummary(
    val bossWaveCleared: Int,
    val weaponBonus: Int = 1,
    val armorBonus: Int = 1,
    val vitalityBonus: Int = 1,
    val xpBonus: Int = 0,
    val newGear: HeroGear = HeroGear()
)

data class PresetEmote(
    val id: Int,
    val emoji: String,
    val textTr: String
) {
    companion object {
        val ALL = listOf(
            PresetEmote(1, "👋", "Merhaba!"),
            PresetEmote(2, "🧭", "Beni takip et!"),
            PresetEmote(3, "🔨", "Burada köprü var!"),
            PresetEmote(4, "💚", "Yaratık burada!"),
            PresetEmote(5, "🔮", "Bulmaca burada!"),
            PresetEmote(6, "🟡", "Düğmeye bas!"),
            PresetEmote(7, "✨", "Kristal hazır!"),
            PresetEmote(8, "🎉", "Harikasınız!"),
            PresetEmote(9, "🤝", "Yardım et!"),
            PresetEmote(10, "⏳", "Bekle!"),
            PresetEmote(11, "❤️", "Teşekkürler!"),
            PresetEmote(12, "😄", "Çok eğlenceli!")
        )

        fun byId(id: Int): PresetEmote? = ALL.firstOrNull { it.id == id }
    }
}

enum class ActionKind(val wire: String) {
    BRIDGE("bridge"),
    CALM("calm"),
    PUZZLE("puzzle"),
    CRYSTAL("crystal"),
    PLATE("plate"),
    ATTACK("attack");

    companion object {
        fun fromWire(value: String?): ActionKind? = entries.firstOrNull { it.wire == value }
    }
}

data class RoomMeta(
    val code: String = "",
    val hostUid: String = "",
    val status: RoomStatus = RoomStatus.LOBBY,
    val mapId: Int = 0,
    val playerCount: Int = 0,
    val crystalMask: Int = 0,
    val bridgeMask: Int = 0,
    val gateOpen: Boolean = false,
    val calmMask: Int = 0,
    val plateA: Boolean = false,
    val plateB: Boolean = false,
    val plateLockUntil: Long = 0L,
    val activeHintId: Int = 0,
    val updatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val bossHp: Int = 0,
    val bossMaxHp: Int = 0,
    val bossWave: Int = 0,
    val bossX: Float = 0f,
    val bossZ: Float = -4.5f,
    val bossAttackId: Int = -1,
    val bossAttackTs: Long = 0L,
    val bossAttackX: Float = 0f,
    val bossAttackZ: Float = -4.5f,
    val bossAttackRadius: Float = 0f,
    val bossAttackDamage: Int = 0
) {
    companion object {
        const val MAX_MAP_ID = 3
    }

    val litCrystalCount: Int get() = Integer.bitCount(crystalMask and 0b1111)
    val isAllCrystalsLit: Boolean get() = (crystalMask and 0b1111) == 0b1111
    val isBossActive: Boolean get() = isAllCrystalsLit && bossHp > 0
    val isBossDefeated: Boolean get() = isAllCrystalsLit && bossWave > 0 && bossHp <= 0
}

internal fun normalizeProgressMask(mask: Int): Int = mask and 0b1111

internal fun sanitizeWorldCoordinate(value: Float): Float =
    if (value.isFinite()) value.coerceIn(-250f, 250f) else 0f

data class PlayerNetState(
    val uid: String = "",
    val name: String = "Kaşif",
    val avatar: Int = 0,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val roleMask: Int = Role.EXPLORER.bit,
    val activeRole: Int = Role.EXPLORER.id,
    val ready: Boolean = false,
    val moving: Boolean = false,
    val emoteId: Int = 0,
    val emoteTs: Long = 0L,
    val t: Long = 0L
) {
    val roles: List<Role> get() = Role.rolesFromMask(roleMask)
    val currentRole: Role get() = Role.fromId(activeRole)
}

data class PlayerAction(
    val uid: String = "",
    val kind: ActionKind = ActionKind.CRYSTAL,
    val target: Int = 0,
    val ts: Long = 0L
)

data class RoomSnapshot(
    val meta: RoomMeta = RoomMeta(),
    val players: Map<String, PlayerNetState> = emptyMap(),
    val actions: Map<String, PlayerAction> = emptyMap()
)

internal fun validateStartGameRequest(uid: String?, snapshot: RoomSnapshot) {
    require(!uid.isNullOrBlank()) { "Oturum açık değil." }
    require(snapshot.meta.hostUid == uid) { "Oyunu sadece oda sahibi başlatabilir." }
    require(snapshot.meta.status == RoomStatus.LOBBY) { "Bu oda artık lobi durumunda değil." }
    require(snapshot.meta.mapId in 0..RoomMeta.MAX_MAP_ID) { "Geçersiz harita seçimi." }
    require(snapshot.players.isNotEmpty()) { "Odada oyuncu yok." }
    require(snapshot.players.size <= 4) { "Oda oyuncu sınırını aşıyor." }
    require(snapshot.players.containsKey(uid)) { "Oda sahibi artık bu odada değil." }
}

internal fun validateJoinRoomRequest(
    uid: String,
    snapshotExists: Boolean,
    meta: RoomMeta,
    playerCount: Int,
    alreadyInRoom: Boolean,
    now: Long = System.currentTimeMillis()
) {
    require(snapshotExists) { "Bu oda kapanmış olabilir. Listeyi yenileyin." }
    if (alreadyInRoom) return
    require(meta.expiresAt <= 0L || now <= meta.expiresAt) { "Bu oda artık aktif değil." }
    require(playerCount < 4) { "Bu oda dolu (en fazla 4 oyuncu)." }
    require(meta.status != RoomStatus.COMPLETED) { "Bu odadaki macera tamamlanmış." }
}

internal fun advanceToNextSection(meta: RoomMeta): RoomMeta? {
    val currentMapId = meta.mapId.coerceIn(0, RoomMeta.MAX_MAP_ID)
    if (currentMapId >= RoomMeta.MAX_MAP_ID) return null

    return meta.copy(
        mapId = currentMapId + 1,
        status = RoomStatus.PLAYING,
        crystalMask = 0,
        bridgeMask = 0,
        gateOpen = false,
        calmMask = 0,
        plateA = false,
        plateB = false,
        plateLockUntil = 0L,
        activeHintId = 1,
        bossHp = 0,
        bossMaxHp = 0,
        bossWave = 0,
        bossX = 0f,
        bossZ = -4.5f,
        bossAttackId = -1,
        bossAttackTs = 0L,
        bossAttackX = 0f,
        bossAttackZ = -4.5f,
        bossAttackRadius = 0f,
        bossAttackDamage = 0
    )
}

data class OpenRoomInfo(
    val roomId: String,
    val roomName: String,
    val hostUid: String,
    val hostName: String,
    val hostAvatar: Int,
    val playerCount: Int,
    val maxPlayers: Int = 4,
    val status: RoomStatus = RoomStatus.LOBBY,
    val updatedAt: Long = 0L
)

sealed class OpenRoomsResult {
    data class Success(val rooms: List<OpenRoomInfo>) : OpenRoomsResult()
    data class Error(val messageTr: String) : OpenRoomsResult()
}

object RoleDistributor {
    const val ALL_ROLES_MASK = 0b1111 // EXPLORER | BUILDER | HEALER | SAGE

    /**
     * Grants every player all 4 cooperative powers so anyone can sprint, build bridges,
     * calm guardians, solve rune puzzles, and ignite crystals without getting blocked.
     */
    fun assignRoleMasks(orderedUids: List<String>): Map<String, Int> {
        if (orderedUids.isEmpty()) return emptyMap()
        return orderedUids.associateWith { ALL_ROLES_MASK }
    }

    const val ROOM_CODE_LENGTH = 3
    const val CODE_TTL_MS = 2L * 60L * 60L * 1000L // 2 hours for open public rooms

    fun generateRoomCode(): String {
        val number = (100..999).random()
        return number.toString()
    }

    fun sanitizeNickname(raw: String): String {
        val cleaned = raw
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "")
            .trim()
        val codePoints = cleaned.codePoints().limit(14).toArray()
        return String(codePoints, 0, codePoints.size).ifEmpty { "Kaşif" }
    }
}
