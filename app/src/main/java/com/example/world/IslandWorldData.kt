package com.example.world

import com.example.network.ActionKind
import com.example.network.AvatarStyle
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

data class CottagePlacement(
    val x: Float,
    val z: Float,
    val yaw: Float,
    val roofHex: Long
)

data class VillageLandmark(
    val modelPath: String,
    val x: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float
)

data class OakTreePlacement(
    val x: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float,
    val foliageHex: Long
)

data class SailboatPlacement(
    val x: Float,
    val z: Float,
    val yaw: Float,
    val stripeHex: Long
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

data class AdventureQuestProgress(
    val titleTr: String,
    val completedCount: Int,
    val totalCount: Int,
    val objectiveTr: String,
    val nextStage: Int,
    val isComplete: Boolean
)

object IslandWorldData {

    data class MapOption(
        val id: Int,
        val nameTr: String,
        val descriptionTr: String,
        val accentHex: Long,
        val scaleX: Float,
        val scaleZ: Float,
        val tintHex: Long,
        val tintAmount: Float,
        val campaignTitleTr: String
    )

    @Volatile
    private var mapOptions = listOf(
        MapOption(
            0, "Zümrüt Ada", "Uçsuz yeşil kıyılar ve eski orman yolları",
            0xFF3B8F69, 3.2f, 3.2f, 0xFF879781, 0.26f, "Kayıp Baharın Işığı"
        ),
        MapOption(
            1, "Buzul Sırtı", "Uzak buz rafları ve fırtınalı geçitler",
            0xFF7898B8, 3.5f, 3.7f, 0xFF8199AE, 0.25f, "Buzulun Son Işığı"
        ),
        MapOption(
            2, "Kızıl Krater", "Geniş lav düzlükleri ve parçalanmış kaldera",
            0xFFC65B41, 3.8f, 3.6f, 0xFF795B50, 0.30f, "Kalderanın Kalbi"
        ),
        MapOption(
            RoomMeta.MAX_MAP_ID, "Sisli Karaçamlar", "Sonbahar ormanları ve yosunlu kadim geçitler",
            0xFF69795F, 3.9f, 4.0f, 0xFF4F6854, 0.32f, "Karaçamların Fısıltısı"
        )
    )

    val maps: List<MapOption> get() = mapOptions

    @Volatile
    private var activeMapValue = maps.first()

    private data class Geometry(
        val platforms: List<IslandPlatform>,
        val bridges: List<BridgeSpot>,
        val southWalkway: IslandPlatform,
        val gateZ: Float,
        val gateHalfWidth: Float,
        val plateA: PressurePlateSpot,
        val plateB: PressurePlateSpot,
        val creatures: List<CreatureSpot>,
        val puzzles: List<PuzzleSpot>,
        val crystals: List<CrystalSpot>,
        val lighthouseX: Float,
        val lighthouseZ: Float,
        val windmillX: Float,
        val windmillZ: Float,
        val dockX: Float,
        val dockZ: Float,
        val campfireX: Float,
        val campfireZ: Float,
        val signpostX: Float,
        val signpostZ: Float,
        val cottages: List<CottagePlacement>,
        val villageLandmarks: List<VillageLandmark>,
        val oakTrees: List<OakTreePlacement>,
        val sailboats: List<SailboatPlacement>,
        val props: List<PropPlacement>,
        val cloudPositions: List<Triple<Float, Float, Float>>,
        val ruinPillars: List<PropPlacement>,
        val flowerBushes: List<PropPlacement>,
        val seaStacks: List<PropPlacement>
    )

    // Expanded sunlit meadow hub + 4 distinct crystal islands (~2.3x total playable area)
    private val basePlatforms = listOf(
        IslandPlatform("hub", 0f, 0f, 17.5f, 17.5f, 0xFF56C973),
        IslandPlatform("west_emerald", -35f, 0f, 9.5f, 9.5f, 0xFF43BE6B),
        IslandPlatform("north_sapphire", 0f, -35f, 9.8f, 9.5f, 0xFF4CC9F0),
        IslandPlatform("east_ruby", 35f, 0f, 9.5f, 9.8f, 0xFF6DD47E),
        IslandPlatform("south_gold", 0f, 35f, 10.5f, 9.5f, 0xFF9BE564)
    )

    // 3 wider wooden bridges spanning the 8.0-unit lagoon channels (buildable by ANY player)
    private val baseBridges = listOf(
        BridgeSpot(
            id = 0,
            centerX = -21.5f,
            centerZ = 0f,
            halfWidth = 4.6f,
            halfDepth = 2.8f,
            horizontal = true,
            labelTr = "Zümrüt Köprüsü"
        ),
        BridgeSpot(
            id = 1,
            centerX = 0f,
            centerZ = -21.5f,
            halfWidth = 2.8f,
            halfDepth = 4.6f,
            horizontal = false,
            labelTr = "Safir Köprüsü"
        ),
        BridgeSpot(
            id = 2,
            centerX = 21.5f,
            centerZ = 0f,
            halfWidth = 4.6f,
            halfDepth = 2.8f,
            horizontal = true,
            labelTr = "Yakut Köprüsü"
        )
    )

    // South walkway stays solid behind the Sun Gate
    private val baseSouthWalkway = IslandPlatform("south_walk", 0f, 21.5f, 3.2f, 4.6f, 0xFFE9C46A)

    // Co-op Sun Gate opened by pressing Plate A and Plate B simultaneously
    private const val BASE_GATE_Z = 19.2f
    private const val BASE_GATE_HALF_WIDTH = 3.5f

    private val basePlateA = PressurePlateSpot(id = 0, x = -5.5f, z = 13.5f, radius = 2.2f)
    private val basePlateB = PressurePlateSpot(id = 1, x = 5.5f, z = 13.5f, radius = 2.2f)

    // Grumpy woodland creature calmed by ANY player
    private val baseCreatures = listOf(
        CreatureSpot(id = 0, x = 0f, z = -30.5f, nameTr = "Bulut Ayıcığı")
    )

    // Wisdom rune stone solved by ANY player
    private val basePuzzles = listOf(
        PuzzleSpot(id = 0, x = 30.5f, z = 0f, nameTr = "Bilgelik Taşı")
    )

    // 4 cooperative crystals to ignite together!
    private val baseCrystals = listOf(
        CrystalSpot(
            id = 0,
            x = -36.5f,
            z = 0f,
            nameTr = "Zümrüt Kristal",
            colorHex = 0xFF2ECC71,
            requiresBridgeId = 0
        ),
        CrystalSpot(
            id = 1,
            x = 0f,
            z = -37.2f,
            nameTr = "Safir Kristal",
            colorHex = 0xFF2EC4F1,
            requiresBridgeId = 1,
            requiresCalmId = 0
        ),
        CrystalSpot(
            id = 2,
            x = 37.2f,
            z = 0f,
            nameTr = "Yakut Kristal",
            colorHex = 0xFFFF595E,
            requiresBridgeId = 2,
            requiresPuzzleId = 0
        ),
        CrystalSpot(
            id = 3,
            x = 0f,
            z = 36.2f,
            nameTr = "Altın Kristal",
            colorHex = 0xFFFFCA3A,
            requiresGateOpen = true
        )
    )

    // Scenic lighthouse landmark position on NE corner of central hub
    private const val BASE_LIGHTHOUSE_X = 12.5f
    private const val BASE_LIGHTHOUSE_Z = -12.5f

    // Stylized coastal village landmarks framing the central hub without blocking paths
    private const val BASE_WINDMILL_X = -11.8f
    private const val BASE_WINDMILL_Z = 9.8f
    private const val BASE_DOCK_X = -19.6f
    private const val BASE_DOCK_Z = 12.6f
    private const val BASE_CAMPFIRE_X = -4.4f
    private const val BASE_CAMPFIRE_Z = -4.0f
    private const val BASE_SIGNPOST_X = 4.4f
    private const val BASE_SIGNPOST_Z = -4.2f

    private val baseCottages = listOf(
        CottagePlacement(-11.6f, -8.4f, yaw = 36f, roofHex = 0xFFD95D39),
        CottagePlacement(12.2f, 9.0f, yaw = -142f, roofHex = 0xFF2B6CB0)
    )

    private val baseOakTrees = listOf(
        // Central hub meadow canopy accents
        OakTreePlacement(-8.4f, -11.8f, 1.05f, 20f, 0xFF3DA35D),
        OakTreePlacement(8.2f, -11.6f, 0.98f, 140f, 0xFF52B788),
        OakTreePlacement(-9.0f, 12.6f, 0.95f, 65f, 0xFF8CC152),
        OakTreePlacement(8.8f, 12.6f, 1.02f, 210f, 0xFF3DA35D),
        // West Emerald island
        OakTreePlacement(-39.6f, 4.6f, 1.0f, 45f, 0xFF52B788),
        OakTreePlacement(-31.8f, -5.0f, 0.88f, 180f, 0xFF8CC152),
        // North Sapphire island
        OakTreePlacement(-5.2f, -38.8f, 0.96f, 95f, 0xFF3DA35D),
        OakTreePlacement(5.4f, -38.6f, 0.92f, 250f, 0xFF52B788),
        // East Ruby island
        OakTreePlacement(39.4f, 4.4f, 1.02f, 15f, 0xFF8CC152),
        OakTreePlacement(32.6f, -5.2f, 0.90f, 120f, 0xFF3DA35D),
        // South Gold island
        OakTreePlacement(-5.4f, 38.6f, 1.0f, 70f, 0xFF8CC152),
        OakTreePlacement(5.6f, 38.6f, 0.96f, 225f, 0xFF52B788)
    )

    private val baseSailboats = listOf(
        SailboatPlacement(-26.8f, 18.2f, yaw = 28f, stripeHex = 0xFFE05A47),
        SailboatPlacement(24.5f, -20.5f, yaw = -145f, stripeHex = 0xFF2B6CB0)
    )

    // Lush stylized pine trees & mossy rocks framing the enlarged islands without blocking paths
    private val baseProps = listOf(
        // Central hub perimeter groves
        PropPlacement(-13.2f, -12.6f, 1.35f, 12f, true),
        PropPlacement(-10.2f, -14.2f, 1.05f, 65f, true),
        PropPlacement(-14.6f, -9.2f, 1.15f, 140f, true),
        PropPlacement(-7.8f, -13.8f, 0.9f, 35f, false),
        PropPlacement(9.0f, -14.0f, 1.0f, 95f, false),
        PropPlacement(-13.6f, 12.4f, 1.3f, 200f, true),
        PropPlacement(-10.6f, 14.0f, 1.0f, 45f, true),
        PropPlacement(13.4f, 12.8f, 1.25f, 90f, true),
        PropPlacement(10.6f, 14.2f, 1.05f, 160f, true),
        PropPlacement(-14.5f, -5.8f, 0.95f, 22f, false),
        PropPlacement(14.6f, 6.2f, 1.0f, 75f, false),
        PropPlacement(-14.2f, 6.5f, 0.9f, 118f, false),
        PropPlacement(14.5f, -6.4f, 0.85f, 240f, false),
        // West Emerald island
        PropPlacement(-41.5f, -6.2f, 1.25f, 10f, true),
        PropPlacement(-41.2f, 6.2f, 1.15f, 120f, true),
        PropPlacement(-38.5f, -7.0f, 0.95f, 80f, true),
        PropPlacement(-29.5f, 6.8f, 0.9f, 45f, false),
        PropPlacement(-29.2f, -6.8f, 0.85f, 130f, false),
        // North Sapphire island
        PropPlacement(-6.6f, -41.2f, 1.25f, 50f, true),
        PropPlacement(6.8f, -40.8f, 1.15f, 190f, true),
        PropPlacement(-7.4f, -34.5f, 1.0f, 25f, true),
        PropPlacement(6.8f, -29.2f, 0.9f, 15f, false),
        PropPlacement(-6.8f, -29.0f, 0.85f, 175f, false),
        // East Ruby island
        PropPlacement(40.8f, -6.6f, 1.25f, 80f, true),
        PropPlacement(41.2f, 6.2f, 1.1f, 240f, true),
        PropPlacement(36.0f, 7.2f, 1.05f, 145f, true),
        PropPlacement(29.0f, -6.5f, 0.9f, 10f, false),
        PropPlacement(29.4f, 6.8f, 0.85f, 95f, false),
        // South Gold island
        PropPlacement(-7.2f, 40.6f, 1.25f, 30f, true),
        PropPlacement(7.4f, 40.8f, 1.18f, 170f, true),
        PropPlacement(-7.8f, 33.8f, 0.95f, 110f, true),
        PropPlacement(7.8f, 34.0f, 0.95f, 260f, true),
        PropPlacement(-6.8f, 29.0f, 0.9f, 100f, false),
        PropPlacement(6.8f, 29.2f, 0.85f, 55f, false)
    )

    private val baseCloudPositions = listOf(
        Triple(-44f, 21f, -34f),
        Triple(42f, 23f, -36f),
        Triple(-36f, 22f, 42f),
        Triple(40f, 19f, 38f),
        Triple(0f, 24f, -58f),
        Triple(0f, 21f, 58f),
        Triple(-62f, 24f, 6f),
        Triple(64f, 22f, -4f),
        Triple(-26f, 26f, -52f),
        Triple(28f, 25f, 52f)
    )

    // Ancient carved ruin pillars framing the grand plaza & crystal shrines
    private val baseRuinPillars = listOf(
        PropPlacement(-7.6f, -7.6f, 1.15f, 15f, false),
        PropPlacement(7.6f, -7.6f, 1.05f, 75f, false),
        PropPlacement(-7.6f, 7.6f, 1.1f, 130f, false),
        PropPlacement(7.6f, 7.6f, 1.15f, 210f, false),
        PropPlacement(-35.0f, -7.2f, 1.0f, 40f, false),
        PropPlacement(-35.0f, 7.2f, 0.95f, 190f, false),
        PropPlacement(35.0f, 7.2f, 1.0f, 160f, false),
        PropPlacement(35.0f, -7.2f, 0.95f, 35f, false)
    )

    // Lush flowering shrubs adding warm color contrast across the expanded meadows
    private val baseFlowerBushes = listOf(
        PropPlacement(-10.2f, -4.4f, 1.1f, 20f, false),
        PropPlacement(10.4f, -4.6f, 1.2f, 110f, false),
        PropPlacement(-10.8f, 6.2f, 1.05f, 65f, false),
        PropPlacement(8.2f, 10.6f, 1.15f, 200f, false),
        PropPlacement(-4.6f, -10.8f, 1.0f, 50f, false),
        PropPlacement(4.8f, -10.6f, 1.05f, 165f, false),
        PropPlacement(-38.5f, -3.5f, 1.0f, 15f, false),
        PropPlacement(-32.2f, -6.4f, 0.95f, 95f, false),
        PropPlacement(-32.4f, 5.8f, 1.0f, 215f, false),
        PropPlacement(-5.6f, -34.2f, 1.05f, 40f, false),
        PropPlacement(5.6f, -34.8f, 1.0f, 145f, false),
        PropPlacement(38.2f, -5.4f, 1.0f, 70f, false),
        PropPlacement(32.8f, 5.6f, 1.05f, 250f, false),
        PropPlacement(-5.8f, 36.6f, 1.1f, 30f, false),
        PropPlacement(5.8f, 36.2f, 1.1f, 180f, false)
    )

    // 12 distant scenic sea-stacks framing the wide turquoise lagoon horizon
    private val baseSeaStacks = listOf(
        PropPlacement(-64f, -48f, 1.75f, 25f, true),
        PropPlacement(-56f, 50f, 1.55f, 115f, true),
        PropPlacement(62f, -50f, 1.85f, 70f, true),
        PropPlacement(64f, 46f, 1.65f, 210f, false),
        PropPlacement(-28f, -72f, 1.6f, 155f, true),
        PropPlacement(34f, 72f, 1.7f, 45f, true),
        PropPlacement(-80f, 4f, 2.0f, 88f, false),
        PropPlacement(80f, -6f, 1.9f, 260f, true),
        PropPlacement(-10f, 78f, 1.45f, 130f, true),
        PropPlacement(16f, -76f, 1.5f, 310f, false),
        PropPlacement(-66f, -14f, 1.35f, 180f, true),
        PropPlacement(68f, 18f, 1.4f, 15f, true)
    )

    private var activeGeometry = buildGeometry(activeMapValue)

    val activeMap: MapOption get() = activeMapValue
    val platforms: List<IslandPlatform> get() = activeGeometry.platforms
    val bossArena: IslandPlatform get() = activeGeometry.platforms.first { it.id == "south_gold" }
    val bridges: List<BridgeSpot> get() = activeGeometry.bridges
    val southWalkway: IslandPlatform get() = activeGeometry.southWalkway
    val GATE_Z: Float get() = activeGeometry.gateZ
    val GATE_HALF_WIDTH: Float get() = activeGeometry.gateHalfWidth
    val plateA: PressurePlateSpot get() = activeGeometry.plateA
    val plateB: PressurePlateSpot get() = activeGeometry.plateB
    val creatures: List<CreatureSpot> get() = activeGeometry.creatures
    val puzzles: List<PuzzleSpot> get() = activeGeometry.puzzles
    val crystals: List<CrystalSpot> get() = activeGeometry.crystals
    val LIGHTHOUSE_X: Float get() = activeGeometry.lighthouseX
    val LIGHTHOUSE_Z: Float get() = activeGeometry.lighthouseZ
    val WINDMILL_X: Float get() = activeGeometry.windmillX
    val WINDMILL_Z: Float get() = activeGeometry.windmillZ
    val DOCK_X: Float get() = activeGeometry.dockX
    val DOCK_Z: Float get() = activeGeometry.dockZ
    val CAMPFIRE_X: Float get() = activeGeometry.campfireX
    val CAMPFIRE_Z: Float get() = activeGeometry.campfireZ
    val SIGNPOST_X: Float get() = activeGeometry.signpostX
    val SIGNPOST_Z: Float get() = activeGeometry.signpostZ
    val cottages: List<CottagePlacement> get() = activeGeometry.cottages
    val villageLandmarks: List<VillageLandmark> get() = activeGeometry.villageLandmarks
    val oakTrees: List<OakTreePlacement> get() = activeGeometry.oakTrees
    val sailboats: List<SailboatPlacement> get() = activeGeometry.sailboats
    val props: List<PropPlacement> get() = activeGeometry.props
    val cloudPositions: List<Triple<Float, Float, Float>> get() = activeGeometry.cloudPositions
    val ruinPillars: List<PropPlacement> get() = activeGeometry.ruinPillars
    val flowerBushes: List<PropPlacement> get() = activeGeometry.flowerBushes
    val seaStacks: List<PropPlacement> get() = activeGeometry.seaStacks

    fun mapOption(id: Int): MapOption = maps.firstOrNull { it.id == id } ?: maps.first()

    @Synchronized
    internal fun installMaps(options: List<MapOption>) {
        require(options.isNotEmpty()) { "En az bir harita tanımı gerekli." }
        val ordered = options.sortedBy { it.id }
        require(ordered.map { it.id } == ordered.indices.toList()) {
            "Harita kimlikleri sıfırdan başlayan kesintisiz bir sıra olmalı."
        }
        mapOptions = ordered
        val selected = ordered.firstOrNull { it.id == activeMapValue.id } ?: ordered.first()
        activeMapValue = selected
        activeGeometry = buildGeometry(selected)
    }

    fun selectMap(id: Int) {
        val selected = mapOption(id)
        if (selected.id == activeMapValue.id) return
        activeMapValue = selected
        activeGeometry = buildGeometry(selected)
    }

    private fun buildGeometry(map: MapOption): Geometry {
        fun point(x: Float, z: Float): Pair<Float, Float> {
            val (offsetX, offsetZ) = when (map.id) {
                1 -> when {
                    x < -20f -> 0f to 7f
                    z < -20f -> 8f to 0f
                    x > 20f -> 0f to -7f
                    else -> 0f to 0f
                }
                2 -> when {
                    x < -20f -> 0f to -9f
                    z < -20f -> -10f to 0f
                    x > 20f -> 0f to 9f
                    else -> 0f to 0f
                }
                3 -> when {
                    x < -20f -> 0f to 8.5f
                    z < -20f -> 7.5f to 0f
                    x > 20f -> 0f to -8.5f
                    else -> 0f to 0f
                }
                else -> 0f to 0f
            }
            return (x + offsetX) * map.scaleX to (z + offsetZ) * map.scaleZ
        }
        fun tint(color: Long) = tintHex(color, map.tintHex, map.tintAmount)
        fun prop(item: PropPlacement): PropPlacement {
            val (x, z) = point(item.x, item.z)
            val treeScale = when (map.id) {
                0 -> 1f
                3 -> 1.2f
                else -> 1.12f
            }
            return item.copy(
                x = x,
                z = z,
                scale = item.scale * if (item.isTree) treeScale else 1f
            )
        }
        val scale = kotlin.math.sqrt(map.scaleX * map.scaleZ)
        val additionalProps = when (map.id) {
            1 -> listOf(
                PropPlacement(-17f, -8f, 1.35f, 15f, false),
                PropPlacement(17f, -8f, 1.25f, 60f, false),
                PropPlacement(-17f, 8f, 1.3f, 115f, false),
                PropPlacement(17f, 8f, 1.4f, 205f, false)
            )
            2 -> listOf(
                PropPlacement(-18f, -5f, 1.45f, 20f, false),
                PropPlacement(18f, -5f, 1.3f, 80f, false),
                PropPlacement(-18f, 5f, 1.35f, 150f, false),
                PropPlacement(18f, 5f, 1.5f, 240f, false)
            )
            3 -> listOf(
                PropPlacement(-16f, -6f, 1.45f, 25f, false),
                PropPlacement(16f, -6f, 1.3f, 85f, false),
                PropPlacement(-16f, 6f, 1.35f, 155f, false),
                PropPlacement(16f, 6f, 1.5f, 245f, false)
            )
            else -> emptyList()
        }
        val islandCenters = listOf(
            -35f to 0f,
            0f to -35f,
            35f to 0f,
            0f to 35f
        )
        val groveProps = buildList {
            islandCenters.forEachIndexed { islandIndex, (centerX, centerZ) ->
                repeat(6) { index ->
                    val radians = Math.toRadians((index * 60 + islandIndex * 13).toDouble())
                    val radius = 8.1f
                    add(
                        PropPlacement(
                            centerX + kotlin.math.cos(radians).toFloat() * radius,
                            centerZ + kotlin.math.sin(radians).toFloat() * radius,
                            0.78f + (index % 3) * 0.12f,
                            ((index * 60 + islandIndex * 13) % 360).toFloat(),
                            index % 3 != 0
                        )
                    )
                }
            }
        }
        val mapProps = (baseProps + groveProps + additionalProps).map(::prop)
        val extraPlatforms = when (map.id) {
            1 -> listOf(
                IslandPlatform("ice_north_spur", 8f, -53f, 10.5f, 12f, 0xFFB4E5F5),
                IslandPlatform("ice_east_shelf", 53f, -7f, 10f, 8f, 0xFF9BD9F5)
            )
            2 -> listOf(
                IslandPlatform("caldera_west_rim", -53f, -9f, 10f, 12f, 0xFF9B4336),
                IslandPlatform("caldera_south_rim", 8f, 53f, 12f, 10f, 0xFFE86B3D)
            )
            else -> emptyList()
        }
        val bridgeNames = when (map.id) {
            1 -> listOf("Buz Yarığı", "Fırtına Geçidi", "Donmuş Raf")
            2 -> listOf("Kül Kemer", "Magma Geçidi", "Lav Sırtı")
            3 -> listOf("Karaçam Geçidi", "Sisli Vadi", "Yitik Köprü")
            else -> listOf("Zümrüt Köprüsü", "Safir Köprüsü", "Yakut Köprüsü")
        }
        val crystalNamesAndColors: List<Pair<String, Long>> = when (map.id) {
            1 -> listOf(
                "Ayaz Çekirdeği" to 0xFF69D8D0,
                "Fırtına Kristali" to 0xFF48A9F5,
                "Buzul Kalbi" to 0xFF9B8AFB,
                "Şafak Kristali" to 0xFFFFE6A6
            )
            2 -> listOf(
                "Kül Çekirdeği" to 0xFFFF7B54,
                "Magma Kristali" to 0xFFFF4D42,
                "Alev Kalbi" to 0xFFE83E2F,
                "Kaldera Kristali" to 0xFFFFC145
            )
            3 -> listOf(
                "Sis Çekirdeği" to 0xFF8CDBA5,
                "Karaçam Rünü" to 0xFF67C5A4,
                "Yosun Kalbi" to 0xFFB7DE78,
                "Sonbahar Mührü" to 0xFFF6A65C
            )
            else -> emptyList()
        }
        val villageBuildings = when (map.id) {
            1 -> listOf(
                VillageLandmark("models/village/House_2.glb", -12f, -11f, 3.1f, 18f),
                VillageLandmark("models/village/Stable.glb", 12f, -11f, 3.1f, -22f),
                VillageLandmark("models/village/Blacksmith.glb", -12f, 11f, 2.8f, 90f),
                VillageLandmark("models/village/Bell_Tower.glb", 12f, 11f, 2.8f, -35f),
                VillageLandmark("models/village/Inn.glb", 0f, -14f, 2.4f, 180f)
            )
            2 -> listOf(
                VillageLandmark("models/village/Blacksmith.glb", -12f, -11f, 3.1f, 18f),
                VillageLandmark("models/village/House_3.glb", 12f, -11f, 3.3f, -22f),
                VillageLandmark("models/village/Mill.glb", -12f, 11f, 2.8f, 90f),
                VillageLandmark("models/village/Bell_Tower.glb", 12f, 11f, 2.8f, -35f),
                VillageLandmark("models/village/Inn.glb", 0f, -14f, 2.4f, 180f)
            )
            3 -> listOf(
                VillageLandmark("models/nature/q-nature150-willow-2.glb", -12f, -11f, 0.92f, 18f),
                VillageLandmark("models/nature/q-nature150-birchtree-dead-2.glb", 12f, -11f, 1.2f, -22f),
                VillageLandmark("models/nature/q-nature150-rock-moss-1.glb", -12f, 11f, 2.1f, 90f),
                VillageLandmark("models/nature/q-nature150-pinetree-autumn-2.glb", 12f, 11f, 0.9f, -35f),
                VillageLandmark("models/nature/q-nature150-willow-2.glb", 0f, -14f, 0.76f, 180f)
            )
            else -> listOf(
                VillageLandmark("models/village/House_1.glb", -12f, -11f, 3.1f, 18f),
                VillageLandmark("models/village/House_2.glb", 12f, -11f, 3.1f, -22f),
                VillageLandmark("models/village/Inn.glb", -12f, 11f, 2.8f, 90f),
                VillageLandmark("models/village/Bell_Tower.glb", 12f, 11f, 2.8f, -35f),
                VillageLandmark("models/village/Mill.glb", 0f, -14f, 2.4f, 180f)
            )
        }

        return Geometry(
            platforms = (basePlatforms + extraPlatforms).map { p ->
                val (x, z) = point(p.centerX, p.centerZ)
                p.copy(
                    centerX = x,
                    centerZ = z,
                    halfWidth = p.halfWidth * map.scaleX,
                    halfDepth = p.halfDepth * map.scaleZ,
                    colorHex = tint(p.colorHex)
                )
            },
            bridges = baseBridges.map { bridge ->
                val (x, z) = point(bridge.centerX, bridge.centerZ)
                bridge.copy(
                    labelTr = bridgeNames[bridge.id],
                    centerX = x,
                    centerZ = z,
                    halfWidth = bridge.halfWidth * map.scaleX,
                    halfDepth = bridge.halfDepth * map.scaleZ
                )
            },
            southWalkway = baseSouthWalkway.let { walkway ->
                val (x, z) = point(walkway.centerX, walkway.centerZ)
                walkway.copy(
                    centerX = x,
                    centerZ = z,
                    halfWidth = walkway.halfWidth * map.scaleX,
                    halfDepth = walkway.halfDepth * map.scaleZ,
                    colorHex = tint(walkway.colorHex)
                )
            },
            gateZ = BASE_GATE_Z * map.scaleZ,
            gateHalfWidth = BASE_GATE_HALF_WIDTH * map.scaleX,
            plateA = basePlateA.let { it.copy(x = it.x * map.scaleX, z = it.z * map.scaleZ, radius = it.radius * scale) },
            plateB = basePlateB.let { it.copy(x = it.x * map.scaleX, z = it.z * map.scaleZ, radius = it.radius * scale) },
            creatures = baseCreatures.map {
                val (x, z) = point(it.x, it.z)
                it.copy(
                    x = x,
                    z = z,
                    nameTr = when (map.id) {
                        1 -> "Kar Ayıcığı"
                        2 -> "Kül Ayıcığı"
                        else -> it.nameTr
                    }
                )
            },
            puzzles = basePuzzles.map {
                val (x, z) = point(it.x, it.z)
                it.copy(
                    x = x,
                    z = z,
                    nameTr = when (map.id) {
                        1 -> "Kadim Buz Rünü"
                        2 -> "Kaldera Mührü"
                        else -> it.nameTr
                    }
                )
            },
            crystals = baseCrystals.map { crystal ->
                val (x, z) = point(crystal.x, crystal.z)
                val theme = crystalNamesAndColors.getOrNull(crystal.id)
                crystal.copy(
                    x = x,
                    z = z,
                    nameTr = theme?.first ?: crystal.nameTr,
                    colorHex = theme?.second ?: crystal.colorHex
                )
            },
            lighthouseX = point(BASE_LIGHTHOUSE_X, BASE_LIGHTHOUSE_Z).first,
            lighthouseZ = point(BASE_LIGHTHOUSE_X, BASE_LIGHTHOUSE_Z).second,
            windmillX = point(BASE_WINDMILL_X, BASE_WINDMILL_Z).first,
            windmillZ = point(BASE_WINDMILL_X, BASE_WINDMILL_Z).second,
            dockX = point(BASE_DOCK_X, BASE_DOCK_Z).first,
            dockZ = point(BASE_DOCK_X, BASE_DOCK_Z).second,
            campfireX = point(BASE_CAMPFIRE_X, BASE_CAMPFIRE_Z).first,
            campfireZ = point(BASE_CAMPFIRE_X, BASE_CAMPFIRE_Z).second,
            signpostX = point(BASE_SIGNPOST_X, BASE_SIGNPOST_Z).first,
            signpostZ = point(BASE_SIGNPOST_X, BASE_SIGNPOST_Z).second,
            cottages = baseCottages.map {
                val (x, z) = point(it.x, it.z)
                it.copy(x = x, z = z, roofHex = tint(it.roofHex))
            },
            villageLandmarks = villageBuildings.map { building ->
                val (x, z) = point(building.x, building.z)
                building.copy(x = x, z = z, scale = building.scale * scale)
            },
            oakTrees = baseOakTrees.map {
                val (x, z) = point(it.x, it.z)
                it.copy(x = x, z = z, foliageHex = tint(it.foliageHex))
            },
            sailboats = baseSailboats.map {
                val (x, z) = point(it.x, it.z)
                it.copy(x = x, z = z, stripeHex = tint(it.stripeHex))
            },
            props = mapProps,
            cloudPositions = baseCloudPositions.map {
                val (x, z) = point(it.first, it.third)
                Triple(x, it.second, z)
            },
            ruinPillars = baseRuinPillars.map(::prop),
            flowerBushes = baseFlowerBushes.map(::prop),
            seaStacks = baseSeaStacks.map(::prop)
        )
    }

    private fun tintHex(base: Long, tint: Long, amount: Float): Long {
        if (amount <= 0f) return base
        fun channel(shift: Int): Long {
            val original = (base shr shift) and 0xFF
            val target = (tint shr shift) and 0xFF
            return (original + ((target - original) * amount).toLong()).coerceIn(0L, 255L)
        }
        return (channel(24) shl 24) or (channel(16) shl 16) or
            (channel(8) shl 8) or channel(0)
    }

    fun isWalkable(x: Float, z: Float, bridgeMask: Int, gateOpen: Boolean): Boolean {
        val margin = 0.45f
        val onPlatform = platforms.any { p ->
            val normalizedX = (x - p.centerX) / (p.halfWidth - margin)
            val normalizedZ = (z - p.centerZ) / (p.halfDepth - margin)
            normalizedX * normalizedX + normalizedZ * normalizedZ <= 1f
        }
        if (onPlatform) {
            if (!gateOpen && z > GATE_Z - 0.6f && z < GATE_Z + 1.0f && abs(x) < GATE_HALF_WIDTH) {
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

    /**
     * All cooperative actions are unlocked for EVERY player with generous interaction radii
     * so bridges, creature calming, rune puzzles, and crystals always respond reliably.
     */
    fun findNearestInteractable(
        player: PlayerNetState,
        meta: RoomMeta,
        heroStyle: AvatarStyle = AvatarStyle.byId(player.avatar)
    ): InteractPrompt {
        // 0. Active Shared Raid Boss combat takes top priority once spawned!
        if (meta.isBossActive) {
            val dist = hypot(player.x - meta.bossX, player.z - meta.bossZ)
            if (dist <= heroStyle.attackRange) {
                return InteractPrompt(
                    kind = ActionKind.ATTACK,
                    targetId = 1,
                    buttonLabelTr = heroStyle.skillNameTr,
                    badgeEmoji = heroStyle.emoji,
                    canPerform = true,
                    helperHintTr = null
                )
            } else {
                return InteractPrompt(
                    kind = ActionKind.CRYSTAL,
                    targetId = 9,
                    buttonLabelTr = "Hızlı Adım",
                    badgeEmoji = "⚡",
                    canPerform = true,
                    helperHintTr = "Son adadaki muhafıza yaklaş ve saldır! (${heroStyle.attackRange.toInt()}m menzil)"
                )
            }
        }

        // 1. Nearby unbuilt bridges (generous shoreline reach!)
        bridges.forEach { bridge ->
            val isBuilt = (meta.bridgeMask and (1 shl bridge.id)) != 0
            if (!isBuilt) {
                val dist = hypot(player.x - bridge.centerX, player.z - bridge.centerZ)
                val reach = maxOf(bridge.halfWidth, bridge.halfDepth) + 2.8f
                if (dist < reach) {
                    return InteractPrompt(
                        kind = ActionKind.BRIDGE,
                        targetId = bridge.id,
                        buttonLabelTr = "Köprü Kur",
                        badgeEmoji = "🔨",
                        canPerform = true,
                        helperHintTr = null
                    )
                }
            }
        }

        // 2. Nearby grumpy creatures
        creatures.forEach { creature ->
            val isCalm = (meta.calmMask and (1 shl creature.id)) != 0
            if (!isCalm) {
                val dist = hypot(player.x - creature.x, player.z - creature.z)
                if (dist < 5.6f) {
                    return InteractPrompt(
                        kind = ActionKind.CALM,
                        targetId = creature.id,
                        buttonLabelTr = "Sakinleştir",
                        badgeEmoji = "💚",
                        canPerform = true,
                        helperHintTr = null
                    )
                }
            }
        }

        // 3. Nearby wisdom rune puzzle
        puzzles.forEach { puzzle ->
            val solved = (meta.calmMask and (1 shl (puzzle.id + 1))) != 0
            if (!solved) {
                val dist = hypot(player.x - puzzle.x, player.z - puzzle.z)
                if (dist < 5.6f) {
                    return InteractPrompt(
                        kind = ActionKind.PUZZLE,
                        targetId = puzzle.id,
                        buttonLabelTr = "Bulmaca Çöz",
                        badgeEmoji = "🔮",
                        canPerform = true,
                        helperHintTr = null
                    )
                }
            }
        }

        // 4. Nearby unlit crystals (unlocked once prerequisite bridge/challenge/gate is complete)
        crystals.forEach { crystal ->
            val isLit = (meta.crystalMask and (1 shl crystal.id)) != 0
            if (!isLit) {
                val dist = hypot(player.x - crystal.x, player.z - crystal.z)
                if (dist < 5.6f) {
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
                            !calmOk -> "Önce Bulut Ayıcığını sakinleştirin!"
                            !puzzleOk -> "Önce Bilgelik Taşını çözün!"
                            !gateOk -> "Güneş Kapısını açmak için iki sarı düğmeye aynı anda basın!"
                            else -> null
                        }
                    )
                }
            }
        }

        // 5. Fallback: Explorer Dash always available!
        return InteractPrompt(
            kind = ActionKind.CRYSTAL,
            targetId = 9,
            buttonLabelTr = "Hızlı Adım",
            badgeEmoji = "⚡",
            canPerform = true,
            helperHintTr = null
        )
    }

    fun questProgress(meta: RoomMeta): AdventureQuestProgress {
        val stage = when {
            (meta.bridgeMask and 0b001) == 0 -> 0
            (meta.crystalMask and 0b0001) == 0 -> 1
            (meta.bridgeMask and 0b010) == 0 -> 2
            (meta.calmMask and 0b001) == 0 -> 3
            (meta.crystalMask and 0b0010) == 0 -> 4
            (meta.bridgeMask and 0b100) == 0 -> 5
            (meta.calmMask and 0b010) == 0 -> 6
            (meta.crystalMask and 0b0100) == 0 -> 7
            !meta.gateOpen -> 8
            (meta.crystalMask and 0b1000) == 0 -> 9
            !meta.isBossDefeated -> 10
            else -> 11
        }
        val completed = Integer.bitCount(meta.bridgeMask and 0b111) +
            Integer.bitCount(meta.calmMask and 0b011) +
            Integer.bitCount(meta.crystalMask and 0b1111) +
            (if (meta.gateOpen) 1 else 0) +
            (if (meta.isBossDefeated) 1 else 0)
        val objective = when (stage) {
            0 -> "${bridges[0].labelTr} kurun ve ilk adaya ulaşın."
            1 -> "${crystals[0].nameTr} yanında etkileşim düğmesine basın."
            2 -> "${bridges[1].labelTr} kurup yeni kıyıya geçin."
            3 -> "${creatures.first().nameTr} ile barışın."
            4 -> "${crystals[1].nameTr} ışığını uyandırın."
            5 -> "${bridges[2].labelTr} kurun ve dış bölgeyi açın."
            6 -> "${puzzles.first().nameTr} üzerindeki işareti çözün."
            7 -> "${crystals[2].nameTr} ışığını uyandırın."
            8 -> "İki oyuncu ayrı güneş levhalarına aynı anda bassın."
            9 -> "Kapının ötesindeki ${crystals[3].nameTr} kristalini yakın."
            10 -> if (meta.isBossActive) {
                "${BossVisual.forWave(meta.bossWave, activeMap.id).titleTr} ile birlikte savaşın."
            } else {
                "Dört kristali tamamlayıp son koruyucuyu çağırın."
            }
            else -> "Sefer tamamlandı! Ödülleriniz karakter gelişimine eklendi."
        }
        return AdventureQuestProgress(
            titleTr = activeMap.campaignTitleTr,
            completedCount = completed.coerceIn(0, 11),
            totalCount = 11,
            objectiveTr = objective,
            nextStage = stage,
            isComplete = stage == 11
        )
    }

    fun findNextGuideTarget(meta: RoomMeta): GuideTarget? {
        return when (questProgress(meta).nextStage) {
            0 -> bridges[0].let { GuideTarget(it.centerX, it.centerZ, "🔨", 0xFFFFB703) }
            1 -> crystals[0].let { GuideTarget(it.x, it.z, "✨", it.colorHex) }
            2 -> bridges[1].let { GuideTarget(it.centerX, it.centerZ, "🔨", 0xFFFFB703) }
            3 -> creatures.first().let { GuideTarget(it.x, it.z, "💚", 0xFF2ECC71) }
            4 -> crystals[1].let { GuideTarget(it.x, it.z, "✨", it.colorHex) }
            5 -> bridges[2].let { GuideTarget(it.centerX, it.centerZ, "🔨", 0xFFFFB703) }
            6 -> puzzles.first().let { GuideTarget(it.x, it.z, "🔮", 0xFFA855F7) }
            7 -> crystals[2].let { GuideTarget(it.x, it.z, "✨", it.colorHex) }
            8 -> if (!meta.plateA) {
                GuideTarget(plateA.x, plateA.z, "🟡", 0xFFFFD166)
            } else {
                GuideTarget(plateB.x, plateB.z, "🟡", 0xFFFFD166)
            }
            9 -> crystals[3].let { GuideTarget(it.x, it.z, "✨", it.colorHex) }
            10 -> GuideTarget(meta.bossX, meta.bossZ, "💀", 0xFFEF4444)
            else -> null
        }
    }

    fun hintTextById(hintId: Int, meta: RoomMeta): String =
        questProgress(meta).objectiveTr
}
