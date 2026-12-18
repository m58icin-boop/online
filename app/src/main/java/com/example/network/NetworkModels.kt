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
    val emoji: String,
    val bodyColorHex: Long,
    val hatColorHex: Long
) {
    val bodyColor: Color get() = Color(bodyColorHex)
    val hatColor: Color get() = Color(hatColorHex)

    companion object {
        val ALL = listOf(
            AvatarStyle(0, "Deniz", "🐬", 0xFF19A7CE, 0xFFFFD166),
            AvatarStyle(1, "Çam", "🦊", 0xFFFF7F50, 0xFF2ECC71),
            AvatarStyle(2, "Güneş", "🦁", 0xFFFFB703, 0xFFFB8500),
            AvatarStyle(3, "Yıldız", "🦉", 0xFF8E5CF6, 0xFFFFD166),
            AvatarStyle(4, "Mercan", "🐰", 0xFFFF6B6B, 0xFFFFF3E2),
            AvatarStyle(5, "Yaprak", "🐸", 0xFF2ECC71, 0xFF145A32),
            AvatarStyle(6, "Bulut", "🐼", 0xFF4EA8DE, 0xFF2B2D42),
            AvatarStyle(7, "Böğürtlen", "🐧", 0xFFEC4899, 0xFF6D28D9)
        )

        fun byId(id: Int): AvatarStyle = ALL.getOrElse(id.coerceIn(0, ALL.lastIndex)) { ALL.first() }
    }
}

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
    PLATE("plate");

    companion object {
        fun fromWire(value: String?): ActionKind? = entries.firstOrNull { it.wire == value }
    }
}

data class RoomMeta(
    val code: String = "",
    val hostUid: String = "",
    val status: RoomStatus = RoomStatus.LOBBY,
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
    val expiresAt: Long = 0L
) {
    val litCrystalCount: Int get() = Integer.bitCount(crystalMask and 0b1111)
    val isAllCrystalsLit: Boolean get() = (crystalMask and 0b1111) == 0b1111
}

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

object RoleDistributor {
    /**
     * Shares all 4 roles (Explorer, Builder, Healer, Sage) evenly across 1–4 players.
     * With 2 players, each player receives 2 powers.
     * With 3 players, player 0 receives 2 powers and players 1–2 receive 1 each.
     * With 4 players, each player receives 1 unique role.
     */
    fun assignRoleMasks(orderedUids: List<String>): Map<String, Int> {
        if (orderedUids.isEmpty()) return emptyMap()
        val masks = orderedUids.associateWith { 0 }.toMutableMap()
        val roles = Role.entries
        roles.forEachIndexed { index, role ->
            val targetUid = orderedUids[index % orderedUids.size]
            masks[targetUid] = (masks[targetUid] ?: 0) or role.bit
        }
        return masks
    }

    const val ROOM_CODE_LENGTH = 3
    const val CODE_TTL_MS = 3L * 60L * 1000L // 3 minutes

    fun generateRoomCode(): String {
        val number = (100..999).random()
        return number.toString()
    }

    fun sanitizeNickname(raw: String): String {
        val cleaned = raw
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "")
            .trim()
            .take(14)
        return cleaned.ifEmpty { "Kaşif" }
    }
}
