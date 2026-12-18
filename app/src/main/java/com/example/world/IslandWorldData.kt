package com.example.world

import com.example.network.ActionKind
import com.example.network.PlayerNetState
import com.example.network.Role
import com.example.network.RoomMeta
import kotlin.math.abs
import kotlin.math.hypot

data class IslandPlatform(
    val id: String,
    val centerX: Float,
    val centerZ: Float,
    val halfWidth: Float,
    val halfDepth: Float,
    val colorHex: Long
)

data class BridgeSpot(
    val id: Int,
    val centerX: Float,
    val centerZ: Float,
    val halfWidth: Float,
    val halfDepth: Float,
    val horizontal: Boolean,
    val labelTr: String
)

data class CrystalSpot(
    val id: Int,
    val x: Float,
    val z: Float,
    val nameTr: String,
    val colorHex: Long,
    val requiresBridgeId: Int? = null,
    val requiresCalmId: Int? = null,
    val requiresPuzzleId: Int? = null,
    val requiresGateOpen: Boolean = false
)

data class CreatureSpot(
    val id: Int,
    val x: Float,
    val z: Float,
    val nameTr: String
)

data class PuzzleSpot(
    val id: Int,
    val x: Float,
    val z: Float,
    val nameTr: String
)

data class PressurePlateSpot(
    val id: Int,
    val x: Float,
    val z: Float,
    val radius: Float
)

data class PropPlacement(
    val x: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float,
    val isTree: Boolean
)

data class InteractPrompt(
    val kind: ActionKind,
    val targetId: Int,
    val buttonLabelTr: String,
    val badgeEmoji: String,
    val canPerform: Boolean,
    val helperHintTr: String? = null
)

data class GuideTarget(
    val x: Float,
    val z: Float,
    val emoji: String,
    val colorHex: Long
)

object IslandWorldData {

    // Main sunlit meadow + 4 distinct crystal islands
    val platforms = listOf(
        IslandPlatform("hub", 0f, 0f, 11.5f, 11.5f, 0xFF56C973),
        IslandPlatform("west_emerald", -22f, 0f, 6.2f, 6.2f, 0xFF43BE6B),
        IslandPlatform("north_sapphire", 0f, -22f, 6.4f, 6.2f, 0xFF4CC9F0),
        IslandPlatform("east_ruby", 22f, 0f, 6.2f, 6.4f, 0xFF6DD47E),
        IslandPlatform("south_gold", 0f, 22f, 6.8f, 6.2f, 0xFF9BE564)
    )

    // 3 broken wooden bridges repaired by Yapıcı (Builder)
    val bridges = listOf(
        BridgeSpot(
            id = 0,
            centerX = -13.7f,
            centerZ = 0f,
            halfWidth = 2.7f,
            halfDepth = 2.1f,
            horizontal = true,
            labelTr = "Zümrüt Köprüsü"
        ),
        BridgeSpot(
            id = 1,
            centerX = 0f,
            centerZ = -13.7f,
            halfWidth = 2.1f,
            halfDepth = 2.7f,
            horizontal = false,
            labelTr = "Safir Köprüsü"
        ),
        BridgeSpot(
            id = 2,
            centerX = 13.7f,
            centerZ = 0f,
            halfWidth = 2.7f,
            halfDepth = 2.1f,
            horizontal = true,
            labelTr = "Yakut Köprüsü"
        )
    )

    // South walkway stays solid behind the Sun Gate
    val southWalkway = IslandPlatform("south_walk", 0f, 13.8f, 2.5f, 3.0f, 0xFFE9C46A)

    // Co-op Sun Gate opened by pressing Plate A and Plate B simultaneously (solvable with 2+ players!)
    const val GATE_Z = 12.2f
    const val GATE_HALF_WIDTH = 2.8f

    val plateA = PressurePlateSpot(id = 0, x = -3.8f, z = 8.6f, radius = 1.6f)
    val plateB = PressurePlateSpot(id = 1, x = 3.8f, z = 8.6f, radius = 1.6f)

    // Grumpy woodland creature calmed by Şifacı (Healer)
    val creatures = listOf(
        CreatureSpot(id = 0, x = 0f, z = -19.2f, nameTr = "Bulut Ayıcığı")
    )

    // Wisdom rune stone solved by Bilge (Sage)
    val puzzles = listOf(
        PuzzleSpot(id = 0, x = 19.3f, z = 0f, nameTr = "Bilgelik Taşı")
    )

    // 4 cooperative crystals to ignite together!
    val crystals = listOf(
        CrystalSpot(
            id = 0,
            x = -23.0f,
            z = 0f,
            nameTr = "Zümrüt Kristal",
            colorHex = 0xFF2ECC71,
            requiresBridgeId = 0
        ),
        CrystalSpot(
            id = 1,
            x = 0f,
            z = -23.5f,
            nameTr = "Safir Kristal",
            colorHex = 0xFF2EC4F1,
            requiresBridgeId = 1,
            requiresCalmId = 0
        ),
        CrystalSpot(
            id = 2,
            x = 23.5f,
            z = 0f,
            nameTr = "Yakut Kristal",
            colorHex = 0xFFFF595E,
            requiresBridgeId = 2,
            requiresPuzzleId = 0
        ),
        CrystalSpot(
            id = 3,
            x = 0f,
            z = 22.8f,
            nameTr = "Altın Kristal",
            colorHex = 0xFFFFCA3A,
            requiresGateOpen = true
        )
    )

    // Decorative low-poly pine trees & rocks framing paths without blocking movement
    val props = listOf(
        // Central hub corners
        PropPlacement(-8.5f, -8.2f, 1.15f, 12f, true),
        PropPlacement(-6.4f, -9.2f, 0.9f, 65f, true),
        PropPlacement(8.2f, -8.0f, 1.2f, 140f, true),
        PropPlacement(6.5f, -9.4f, 0.85f, 35f, false),
        PropPlacement(-8.8f, 8.0f, 1.1f, 200f, true),
        PropPlacement(8.8f, 8.4f, 1.0f, 90f, true),
        PropPlacement(-9.2f, -4.6f, 0.75f, 22f, false),
        PropPlacement(9.4f, 4.5f, 0.85f, 75f, false),
        // West island
        PropPlacement(-25.6f, -4.2f, 1.1f, 10f, true),
        PropPlacement(-25.4f, 4.2f, 0.95f, 120f, true),
        PropPlacement(-19.5f, 4.5f, 0.8f, 45f, false),
        // North island
        PropPlacement(-4.4f, -25.2f, 1.15f, 50f, true),
        PropPlacement(4.4f, -25.0f, 1.0f, 190f, true),
        PropPlacement(4.2f, -19.2f, 0.75f, 15f, false),
        // East island
        PropPlacement(25.2f, -4.4f, 1.15f, 80f, true),
        PropPlacement(25.4f, 4.2f, 0.95f, 240f, true),
        PropPlacement(19.0f, -4.2f, 0.75f, 10f, false),
        // South island
        PropPlacement(-4.8f, 25.0f, 1.1f, 30f, true),
        PropPlacement(4.8f, 25.2f, 1.05f, 170f, true),
        PropPlacement(-4.5f, 19.2f, 0.8f, 100f, false),
        PropPlacement(4.5f, 19.4f, 0.75f, 55f, false)
    )

    val cloudPositions = listOf(
        Triple(-28f, 15f, -20f),
        Triple(26f, 17f, -22f),
        Triple(-20f, 16f, 28f),
        Triple(24f, 14f, 26f),
        Triple(0f, 18f, -38f),
        Triple(0f, 16f, 38f),
        Triple(-40f, 19f, 4f),
        Triple(42f, 18f, -2f)
    )

    // Ancient carved ruin pillars flanking paths & crystal shrines (non-blocking)
    val ruinPillars = listOf(
        PropPlacement(-5.5f, -5.5f, 1.0f, 15f, false),
        PropPlacement(5.5f, -5.5f, 0.92f, 75f, false),
        PropPlacement(-5.5f, 5.5f, 0.95f, 130f, false),
        PropPlacement(5.5f, 5.5f, 1.05f, 210f, false),
        PropPlacement(-22.0f, -5.0f, 0.9f, 40f, false),
        PropPlacement(22.0f, 5.0f, 0.9f, 160f, false)
    )

    // Lush flowering shrubs adding warm color contrast on meadows
    val flowerBushes = listOf(
        PropPlacement(-7.2f, -3.2f, 1.0f, 20f, false),
        PropPlacement(7.4f, -3.4f, 1.1f, 110f, false),
        PropPlacement(-7.6f, 4.6f, 0.95f, 65f, false),
        PropPlacement(7.2f, 6.2f, 1.05f, 200f, false),
        PropPlacement(-24.2f, -2.5f, 0.9f, 15f, false),
        PropPlacement(-20.2f, -4.6f, 0.85f, 95f, false),
        PropPlacement(-3.8f, -21.2f, 0.95f, 40f, false),
        PropPlacement(3.8f, -21.6f, 0.9f, 145f, false),
        PropPlacement(23.8f, -3.8f, 0.9f, 70f, false),
        PropPlacement(20.6f, 3.8f, 0.95f, 250f, false),
        PropPlacement(-3.6f, 23.6f, 1.0f, 30f, false),
        PropPlacement(3.8f, 23.2f, 1.0f, 180f, false)
    )

    // Distant scenic sea-stacks framing the lagoon horizon
    val seaStacks = listOf(
        PropPlacement(-44f, -32f, 1.35f, 25f, true),
        PropPlacement(-38f, 34f, 1.15f, 115f, true),
        PropPlacement(42f, -34f, 1.45f, 70f, true),
        PropPlacement(44f, 30f, 1.25f, 210f, false),
        PropPlacement(-18f, -48f, 1.2f, 155f, true),
        PropPlacement(24f, 48f, 1.3f, 45f, true),
        PropPlacement(-54f, 2f, 1.6f, 88f, false),
        PropPlacement(54f, -4f, 1.5f, 260f, true)
    )

    fun isWalkable(x: Float, z: Float, bridgeMask: Int, gateOpen: Boolean): Boolean {
        val margin = 0.45f
        val onPlatform = platforms.any { p ->
            abs(x - p.centerX) <= p.halfWidth - margin &&
                abs(z - p.centerZ) <= p.halfDepth - margin
        }
        if (onPlatform) {
            if (!gateOpen && z > GATE_Z - 0.5f && z < GATE_Z + 0.9f && abs(x) < GATE_HALF_WIDTH) {
                return false
            }
            return true
        }
        // Check repaired bridges
        val onBridge = bridges.any { b ->
            val built = (bridgeMask and (1 shl b.id)) != 0
            built &&
                abs(x - b.centerX) <= b.halfWidth &&
                abs(z - b.centerZ) <= b.halfDepth
        }
        if (onBridge) return true

        // South walkway (only traversable past the Sun Gate when opened!)
        val onSouthWalk = abs(x - southWalkway.centerX) <= southWalkway.halfWidth - margin &&
            abs(z - southWalkway.centerZ) <= southWalkway.halfDepth
        if (onSouthWalk) {
            return gateOpen || z < GATE_Z - 0.45f
        }
        return false
    }

    fun findNearestInteractable(
        player: PlayerNetState,
        meta: RoomMeta
    ): InteractPrompt? {
        val roleMask = player.roleMask

        // 1. Check nearby unbuilt bridges (Yapıcı)
        bridges.forEach { bridge ->
            val isBuilt = (meta.bridgeMask and (1 shl bridge.id)) != 0
            if (!isBuilt) {
                val dist = hypot(player.x - bridge.centerX, player.z - bridge.centerZ)
                if (dist < 4.5f) {
                    val canBuild = Role.hasRole(roleMask, Role.BUILDER)
                    return InteractPrompt(
                        kind = ActionKind.BRIDGE,
                        targetId = bridge.id,
                        buttonLabelTr = if (canBuild) "Köprü Kur" else "Yapıcı Gerekli",
                        badgeEmoji = "🔨",
                        canPerform = canBuild,
                        helperHintTr = if (canBuild) null else "Bu kırık köprüyü Yapıcı rolündeki arkadaşın kurabilir!"
                    )
                }
            }
        }

        // 2. Check nearby grumpy creatures (Şifacı)
        creatures.forEach { creature ->
            val isCalm = (meta.calmMask and (1 shl creature.id)) != 0
            if (!isCalm) {
                val dist = hypot(player.x - creature.x, player.z - creature.z)
                if (dist < 4.2f) {
                    val canCalm = Role.hasRole(roleMask, Role.HEALER)
                    return InteractPrompt(
                        kind = ActionKind.CALM,
                        targetId = creature.id,
                        buttonLabelTr = if (canCalm) "Sakinleştir" else "Şifacı Gerekli",
                        badgeEmoji = "💚",
                        canPerform = canCalm,
                        helperHintTr = if (canCalm) null else "${creature.nameTr} biraz heyecanlı! Şifacı arkadaşından yardım iste."
                    )
                }
            }
        }

        // 3. Check nearby wisdom rune puzzle (Bilge)
        puzzles.forEach { puzzle ->
            val isSolved = (meta.gateOpen && false) // puzzle solved tracked in bridge/calm? Wait: keep bit 3 of calmMask!
            val solved = (meta.calmMask and (1 shl (puzzle.id + 1))) != 0
            if (!solved) {
                val dist = hypot(player.x - puzzle.x, player.z - puzzle.z)
                if (dist < 4.2f) {
                    val canSolve = Role.hasRole(roleMask, Role.SAGE)
                    return InteractPrompt(
                        kind = ActionKind.PUZZLE,
                        targetId = puzzle.id,
                        buttonLabelTr = if (canSolve) "Bulmaca Çöz" else "Bilge Gerekli",
                        badgeEmoji = "🔮",
                        canPerform = canSolve,
                        helperHintTr = if (canSolve) null else "Bu rün taşını Bilge rolündeki arkadaşın çözebilir!"
                    )
                }
            }
        }

        // 4. Check nearby unlit crystals (anyone can ignite once path/challenge is unlocked!)
        crystals.forEach { crystal ->
            val isLit = (meta.crystalMask and (1 shl crystal.id)) != 0
            if (!isLit) {
                val dist = hypot(player.x - crystal.x, player.z - crystal.z)
                if (dist < 4.0f) {
                    val bridgeOk = crystal.requiresBridgeId == null ||
                        (meta.bridgeMask and (1 shl crystal.requiresBridgeId)) != 0
                    val calmOk = crystal.requiresCalmId == null ||
                        (meta.calmMask and (1 shl crystal.requiresCalmId)) != 0
                    val puzzleOk = crystal.requiresPuzzleId == null ||
                        (meta.calmMask and (1 shl (crystal.requiresPuzzleId + 1))) != 0
                    val gateOk = !crystal.requiresGateOpen || meta.gateOpen
                    val unlocked = bridgeOk && calmOk && puzzleOk && gateOk
                    return InteractPrompt(
                        kind = ActionKind.CRYSTAL,
                        targetId = crystal.id,
                        buttonLabelTr = if (unlocked) "Kristali Yak!" else "Kilitli",
                        badgeEmoji = "✨",
                        canPerform = unlocked,
                        helperHintTr = when {
                            !calmOk -> "Önce Şifacı ile Bulut Ayıcığını sakinleştirin!"
                            !puzzleOk -> "Önce Bilge ile Bilgelik Taşını çözün!"
                            !gateOk -> "Güneş Kapısını açmak için iki sarı düğmeye aynı anda basın!"
                            else -> null
                        }
                    )
                }
            }
        }

        // 5. Fallback: Explorer Dash!
        if (Role.hasRole(roleMask, Role.EXPLORER)) {
            return InteractPrompt(
                kind = ActionKind.CRYSTAL,
                targetId = 9,
                buttonLabelTr = "Hızlı Adım",
                badgeEmoji = "🧭",
                canPerform = true,
                helperHintTr = null
            )
        }

        return null
    }

    fun findNextGuideTarget(meta: RoomMeta): GuideTarget? {
        return when {
            meta.isAllCrystalsLit -> null
            (meta.bridgeMask and 0b001) == 0 -> GuideTarget(-13.7f, 0f, "🔨", 0xFFFFB703)
            (meta.crystalMask and 0b0001) == 0 -> GuideTarget(-23.0f, 0f, "💚", 0xFF2ECC71)
            (meta.bridgeMask and 0b010) == 0 -> GuideTarget(0f, -13.7f, "🔨", 0xFFFFB703)
            (meta.calmMask and 0b001) == 0 -> GuideTarget(0f, -19.2f, "💚", 0xFF2ECC71)
            (meta.crystalMask and 0b0010) == 0 -> GuideTarget(0f, -23.5f, "💙", 0xFF2EC4F1)
            (meta.bridgeMask and 0b100) == 0 -> GuideTarget(13.7f, 0f, "🔨", 0xFFFFB703)
            (meta.calmMask and 0b010) == 0 -> GuideTarget(19.3f, 0f, "🔮", 0xFFA855F7)
            (meta.crystalMask and 0b0100) == 0 -> GuideTarget(23.5f, 0f, "❤️", 0xFFFF595E)
            !meta.gateOpen -> if (!meta.plateA) {
                GuideTarget(plateA.x, plateA.z, "🟡", 0xFFFFD166)
            } else {
                GuideTarget(plateB.x, plateB.z, "🟡", 0xFFFFD166)
            }
            (meta.crystalMask and 0b1000) == 0 -> GuideTarget(0f, 22.8f, "💛", 0xFFFFCA3A)
            else -> null
        }
    }

    fun hintTextById(hintId: Int, meta: RoomMeta): String {
        return when {
            meta.isAllCrystalsLit -> "Tebrikler! 4 kristali de birlikte yaktınız! 🎉"
            hintId == 2 || (meta.bridgeMask and 0b001) == 0 ->
                "İpucu: Batıdaki kırık köprüyü Yapıcı rolüyle kurup Zümrüt Kristali yakın! 🔨"
            (meta.crystalMask and 0b0001) == 0 ->
                "İpucu: Zümrüt Köprüsü hazır! Karşıya geçip yeşil kristali yakın. ✨"
            (meta.bridgeMask and 0b010) == 0 ->
                "İpucu: Kuzeydeki Safir Köprüsünü Yapıcı kursun, sonra Şifacı ayıcığı sakinleştirsin! 💚"
            (meta.calmMask and 0b001) == 0 ->
                "İpucu: Kuzey adasındaki Bulut Ayıcığını Şifacı ile sakinleştirip Safir Kristali yakın! 💚"
            (meta.crystalMask and 0b0010) == 0 ->
                "İpucu: Safir Kristal sizi bekliyor! Mavi kristalin yanına gidip dokunun. ✨"
            (meta.bridgeMask and 0b100) == 0 ->
                "İpucu: Doğudaki Yakut Köprüsünü Yapıcı kursun, Bilgelik Taşına ulaşın! 🔮"
            (meta.calmMask and 0b010) == 0 ->
                "İpucu: Doğu adasındaki Bilgelik Taşını Bilge rolüyle çözüp Yakut Kristali yakın! 🔮"
            (meta.crystalMask and 0b0100) == 0 ->
                "İpucu: Yakut Kristal açıldı! Kırmızı kristale yürüyüp yakın. ✨"
            !meta.gateOpen ->
                "İpucu: Güneydeki Güneş Kapısı için iki oyuncu aynı anda iki sarı düğmeye bassın! 🟡"
            else ->
                "İpucu: Güneş Kapısı açık! Altın Kristali yakıp macerayı birlikte bitirin! 🌟"
        }
    }
}
