package com.example.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Cubemap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelCache
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.PointLight
import com.badlogic.gdx.graphics.g3d.utils.AnimationController
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.example.network.ActionKind
import com.example.network.AvatarStyle
import com.example.network.PlayerNetState
import com.example.network.HeroGear
import com.example.network.LootSummary
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoleDistributor
import com.example.network.RoomMeta
import com.example.network.RoomRepository
import com.example.network.RoomSnapshot
import com.example.network.RoomStatus
import com.example.network.advanceToNextSection
import com.example.world.AtmosphericSkyDome
import com.example.world.BossVisual
import com.example.world.IslandWorldData
import com.example.world.KenneyAssetLoader
import com.example.world.LowPolyModelFactory
import com.example.world.OceanWaterShader
import com.example.world.ProceduralTextures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ktx.app.KtxApplicationAdapter
import ktx.math.vec3
import net.mgsx.gltf.scene3d.attributes.FogAttribute
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute
import net.mgsx.gltf.scene3d.scene.SceneManager
import net.mgsx.gltf.scene3d.shaders.PBRDepthShaderProvider
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider
import net.mgsx.gltf.scene3d.utils.IBLBuilder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Upgraded Keşif Adası 3D engine featuring open-source libGDX rendering techniques:
 * - Custom GLSL AtmosphericSkyDome gradient with golden sun disc & volumetric halo
 * - Custom GLSL OceanWaterShader with vertex waves, Fresnel sky reflection, sun glints & foam
 * - PBR rendering with gdx-gltf, IBL, distance fog, and dynamic PointLights
 * - Effects3D particle bursts, vertical sky light beams & camera shake
 * - Animated CC0 Quaternius RPG heroes and raid bosses via gdx-gltf
 */
class KesifAdasiGame(
    private var roomCode: String,
    private var selfUid: String,
    private var initialNickname: String,
    private var initialAvatarId: Int,
    private val repository: RoomRepository,
    private val inputState: GameInputState,
    private val onLootEarned: (LootSummary) -> Unit = {},
    private val onHudUpdate: (GameHudSnapshot) -> Unit
) : KtxApplicationAdapter {

    @Volatile private var sessionActive: Boolean = false

    fun configureSession(
        active: Boolean,
        roomCode: String = "",
        selfUid: String = "",
        nickname: String = initialNickname,
        avatarId: Int = initialAvatarId
    ) {
        val newlyActivated = active && !sessionActive
        this.roomCode = roomCode
        this.selfUid = selfUid.ifEmpty { "local-player" }
        this.initialNickname = nickname
        this.initialAvatarId = avatarId
        this.sessionActive = active
        if (newlyActivated) {
            localPos = vec3(0f, 0f, 2.2f)
            localYaw = 0f
            localMoving = false
            dashTimer = 0f
            idleHintTimer = 0f
            shakeTimer = 0f
            shakeIntensity = 0f
            prevBridgeMask = 0
            prevCalmMask = 0
            prevCrystalMask = 0
            prevGateOpen = false
            prevBossWave = 0
            lastLootedWave = 0
            lastLootSummary = null
            optimisticBridgeMask = 0
            optimisticCalmMask = 0
            optimisticCrystalMask = 0
            optimisticBossHpFloor = Int.MAX_VALUE
            optimisticUntilMs = 0L
            localHeroHp = inputState.heroGear.totalMaxHp(AvatarStyle.byId(initialAvatarId))
            attackCooldownTimer = 0f
            activeSkillCooldownTimer = 0f
            shieldTimer = 0f
            selfAttackAnimTimer = 0f
            selfHitAnimTimer = 0f
            selfDeathAnimTimer = 0f
            footstepTimer = 0f
            combatToastTr = null
            combatToastTimer = 0f
            lastBossAttackTs = 0L
            bossWarningTimer = 0f
            bossAnimName = "Idle"
            bossInstance = null
            bossIsGltf = false
            bossAnimController = null
            bossShadowInstance = null
            bossModelPath = null
            bossRenderX = 0f
            bossRenderZ = -4.5f
            bossRenderYaw = 0f
            bossAttackAnimTimer = 0f
            elapsed = 0f
            lastActionProcessedTs.clear()
            lastSyncedMeta = RoomMeta()
            inputState.setJoystick(0f, 0f)
        }
    }

    private lateinit var camera: PerspectiveCamera
    private lateinit var previewCamera: PerspectiveCamera
    private lateinit var sceneManager: SceneManager
    private lateinit var environment: Environment
    private lateinit var previewEnvironment: Environment
    private lateinit var sunLight: DirectionalLight
    private var diffuseIbl: Cubemap? = null
    private var specularIbl: Cubemap? = null
    private var brdfLut: Texture? = null
    private lateinit var skyDome: AtmosphericSkyDome
    private lateinit var oceanShader: OceanWaterShader
    private lateinit var effects3D: Effects3D

    private lateinit var textures: ProceduralTextures
    private lateinit var factory: LowPolyModelFactory
    private lateinit var assetLoader: KenneyAssetLoader
    private var gameAudio: GameAudio? = null

    private val networkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Reusable static models & instances (merged via ModelCache to slash draw calls!)
    private val disposableModels = mutableListOf<Model>()
    private val staticInstances = mutableListOf<ModelInstance>()
    private var staticCache: ModelCache? = null
    private var useStaticCache: Boolean = false
    private var staticCacheBuilt: Boolean = false
    private var worldReady: Boolean = false
    private var builtMapId: Int = 0
    private var startupFrames: Int = 0
    private val cloudInstances = mutableListOf<Pair<ModelInstance, Vector3>>()
    private var activeCrystalLight: PointLight? = null
    private var playerShadowModel: Model? = null
    private val playerShadowInstances = mutableMapOf<String, ModelInstance>()

    private lateinit var sunGateDoorInstance: ModelInstance
    private lateinit var guideArrowInstance: ModelInstance
    private var guideArrowVisible: Boolean = false

    private data class SailboatAnim(
        val instance: ModelInstance,
        val baseX: Float,
        val baseZ: Float,
        val baseYaw: Float,
        val phase: Float
    )

    private data class SeagullAnim(
        val instance: ModelInstance,
        val radius: Float,
        val height: Float,
        val speed: Float,
        val phase: Float
    )

    private class InterpolatedPlayer(
        var target: PlayerNetState,
        var x: Float,
        var y: Float,
        var z: Float,
        var yaw: Float
    )

    private val sailboatInstances = mutableListOf<SailboatAnim>()
    private val seagullInstances = mutableListOf<SeagullAnim>()
    private val builtBridgeInstances = mutableMapOf<Int, ModelInstance>()
    private val ghostBridgeInstances = mutableMapOf<Int, ModelInstance>()
    private val unlitCrystalInstances = mutableMapOf<Int, ModelInstance>()
    private val litCrystalInstances = mutableMapOf<Int, ModelInstance>()
    private val grumpyCreatureInstances = mutableMapOf<Int, ModelInstance>()
    private val calmCreatureInstances = mutableMapOf<Int, ModelInstance>()
    private val unsolvedPuzzleInstances = mutableMapOf<Int, ModelInstance>()
    private val solvedPuzzleInstances = mutableMapOf<Int, ModelInstance>()
    private lateinit var plateAOff: ModelInstance
    private lateinit var plateAOn: ModelInstance
    private lateinit var plateBOff: ModelInstance
    private lateinit var plateBOn: ModelInstance

    // Rigged GLB hero instances cached by avatar ID (0..4)
    private val playerInstances = mutableMapOf<String, ModelInstance>()
    private val playerAvatarIds = mutableMapOf<String, Int>()
    private val playerIsGltf = mutableMapOf<String, Boolean>()
    private val playerAnimControllers = mutableMapOf<String, AnimationController?>()
    private val playerAnimNames = mutableMapOf<String, String>()
    private val interpolatedPlayers = mutableMapOf<String, InterpolatedPlayer>()
    private val playersRenderScratch = mutableMapOf<String, PlayerNetState>()
    private val companionInstances = mutableMapOf<String, ModelInstance>()

    // Live menu hero showcase
    private var previewAvatarId: Int = -1
    private var previewHeroInstance: ModelInstance? = null
    private var previewHeroIsGltf: Boolean = false
    private var previewAnimController: AnimationController? = null
    private var previewAnimTimer: Float = 0f
    private var previewPlayingAction: Boolean = false
    private var previewPedestalInstance: ModelInstance? = null
    private var previewRingInstance: ModelInstance? = null
    private var previewShadowInstance: ModelInstance? = null

    // Shared Raid Boss (Skeleton Warlord GLB)
    private var bossInstance: ModelInstance? = null
    private var bossIsGltf: Boolean = false
    private var bossAnimController: AnimationController? = null
    private var bossShadowInstance: ModelInstance? = null
    private var bossAnimName: String = "Idle"
    private var bossModelPath: String? = null
    private var bossRenderX: Float = 0f
    private var bossRenderZ: Float = -4.5f
    private var bossRenderYaw: Float = 0f
    private var bossAttackAnimTimer: Float = 0f
    private var lastBossAttackTs: Long = 0L
    private var bossWarningTimer: Float = 0f
    private var prevBossWave: Int = 0
    private var lastLootedWave: Int = 0
    private var lastLootSummary: LootSummary? = null

    // Local hero RPG combat state
    private var localHeroHp: Int = 145
    private var attackCooldownTimer: Float = 0f
    private var activeSkillCooldownTimer: Float = 0f
    private var shieldTimer: Float = 0f
    private var selfAttackAnimTimer: Float = 0f
    private var selfHitAnimTimer: Float = 0f
    private var selfDeathAnimTimer: Float = 0f
    private var footstepTimer: Float = 0f
    private var combatToastTr: String? = null
    private var combatToastTimer: Float = 0f

    // Local player state
    private var localPos = vec3(0f, 0f, 2.2f)
    private var localYaw = 0f
    private var localMoving = false
    private var dashTimer = 0f
    private var elapsed = 0f
    private var hudPushTimer = 0f
    private var idleHintTimer = 0f
    private var shakeTimer = 0f
    private var shakeIntensity = 0f

    // Event-diff trackers so all players see particle bursts & shake when teammates act
    private var prevBridgeMask = 0
    private var prevCalmMask = 0
    private var prevCrystalMask = 0
    private var prevGateOpen = false

    // Short-lived optimistic masks so bridge/calm/puzzle/crystal/attack taps respond instantaneously
    private var optimisticBridgeMask = 0
    private var optimisticCalmMask = 0
    private var optimisticCrystalMask = 0
    private var optimisticBossHpFloor = Int.MAX_VALUE
    private var optimisticUntilMs = 0L

    private var lastActionProcessedTs = mutableMapOf<String, Long>()
    private var lastHostSyncMs = 0L
    private var lastSyncedMeta = RoomMeta()

    // Live FPS / frame-time diagnostics
    private var fpsAccumTime = 0f
    private var fpsAccumFrames = 0
    private var measuredFps = 0
    private var measuredFrameMs = 0f
    private var lastEngineError: String? = null

    private val projectedPos = Vector3()

    override fun create() {
        camera = PerspectiveCamera(50f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat())
        camera.near = 1.0f
        camera.far = 280f

        previewCamera = PerspectiveCamera(40f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat())
        previewCamera.near = 0.5f
        previewCamera.far = 40f

        val shaderConfig = PBRShaderProvider.createDefaultConfig().apply {
            numBones = 48
            numDirectionalLights = 2
            numPointLights = 2
            numSpotLights = 0
        }
        val depthShaderConfig = PBRShaderProvider.createDefaultDepthConfig().apply {
            numBones = 48
        }
        sceneManager = SceneManager(
            PBRShaderProvider.createDefault(shaderConfig),
            PBRDepthShaderProvider(depthShaderConfig)
        )
        environment = sceneManager.environment
        // Keep create() lightweight so the SurfaceView commits its first frame well under 1000ms
        skyDome = AtmosphericSkyDome()

        environment.apply {
            set(ColorAttribute(ColorAttribute.AmbientLight, 0.50f, 0.56f, 0.65f, 1f))
            set(ColorAttribute(ColorAttribute.Fog, 0.56f, 0.82f, 0.94f, 1f))
            set(FogAttribute.createFog(18f, 110f, 1f))
            sunLight = DirectionalLight().set(1.0f, 0.94f, 0.80f, -0.52f, -0.78f, -0.45f)
            add(sunLight)
            add(DirectionalLight().set(0.36f, 0.56f, 0.80f, 0.65f, -0.35f, 0.68f))
            add(PointLight().set(1.0f, 0.84f, 0.54f, 0f, 4.4f, 0f, 68f))
            val dynamicCrystal = PointLight().set(0.2f, 0.9f, 0.6f, 0f, 3.4f, 0f, 0f)
            activeCrystalLight = dynamicCrystal
            add(dynamicCrystal)
        }

        previewEnvironment = Environment().apply {
            set(ColorAttribute(ColorAttribute.AmbientLight, 0.62f, 0.66f, 0.74f, 1f))
            set(ColorAttribute(ColorAttribute.Fog, 0.56f, 0.82f, 0.94f, 1f))
            set(FogAttribute.createFog(18f, 110f, 1f))
            add(DirectionalLight().set(1.0f, 0.96f, 0.88f, -0.35f, -0.55f, -0.76f))
            add(DirectionalLight().set(0.42f, 0.68f, 0.96f, 0.75f, -0.25f, 0.60f))
        }
    }

    private fun initializeIbl() {
        val iblBuilder = IBLBuilder.createOutdoor(sunLight)
        try {
            diffuseIbl = iblBuilder.buildIrradianceMap(32)
            specularIbl = iblBuilder.buildRadianceMap(7)
            brdfLut = Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"))
        } finally {
            iblBuilder.dispose()
        }
        val diffuse = requireNotNull(diffuseIbl)
        val specular = requireNotNull(specularIbl)
        val lut = requireNotNull(brdfLut)
        listOf(environment, previewEnvironment).forEach { target ->
            target.set(PBRCubemapAttribute.createDiffuseEnv(diffuse))
            target.set(PBRCubemapAttribute.createSpecularEnv(specular))
            target.set(PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, lut))
        }
    }

    private fun ensureWorldReady() {
        if (worldReady) return
        worldReady = true

        initializeIbl()
        oceanShader = OceanWaterShader()
        effects3D = Effects3D()

        buildPreviewPedestal()
        textures = ProceduralTextures()
        factory = LowPolyModelFactory(textures)
        assetLoader = KenneyAssetLoader(factory) { inputState.contentRootPath }

        buildWorldModels()
        previewShadowInstance = playerShadowModel?.let { ModelInstance(it) }
        Gdx.app.log("KesifAdasi", "3D world ready (PBR SceneManager + 48-bone shaders)")
    }

    private fun buildPreviewPedestal() {
        val mb = ModelBuilder()
        val attrs = (VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        val pedestalModel = track(
            mb.createCylinder(2.15f, 0.24f, 2.15f, 24, Material(ColorAttribute.createDiffuse(0.18f, 0.26f, 0.34f, 1f)), attrs)
        )
        val ringModel = track(
            mb.createCylinder(2.34f, 0.08f, 2.34f, 24, Material(ColorAttribute.createDiffuse(0.99f, 0.78f, 0.24f, 1f)), attrs)
        )
        previewPedestalInstance = ModelInstance(pedestalModel)
        previewRingInstance = ModelInstance(ringModel)
    }

    private fun rebuildWorldForSelectedMap(mapId: Int) {
        IslandWorldData.selectMap(mapId)
        if (!worldReady) {
            builtMapId = IslandWorldData.activeMap.id
            return
        }

        staticCache?.dispose()
        staticCache = null
        useStaticCache = false
        staticCacheBuilt = false
        assetLoader.dispose()
        disposableModels.forEach { runCatching { it.dispose() } }
        disposableModels.clear()
        effects3D.dispose()
        effects3D = Effects3D()

        staticInstances.clear()
        cloudInstances.clear()
        sailboatInstances.clear()
        seagullInstances.clear()
        builtBridgeInstances.clear()
        ghostBridgeInstances.clear()
        unlitCrystalInstances.clear()
        litCrystalInstances.clear()
        grumpyCreatureInstances.clear()
        calmCreatureInstances.clear()
        unsolvedPuzzleInstances.clear()
        solvedPuzzleInstances.clear()
        playerInstances.clear()
        playerAvatarIds.clear()
        playerIsGltf.clear()
        playerAnimControllers.clear()
        playerAnimNames.clear()
        interpolatedPlayers.clear()
        playersRenderScratch.clear()
        companionInstances.clear()
        playerShadowInstances.clear()
        previewAvatarId = -1
        previewHeroInstance = null
        previewAnimController = null
        previewPedestalInstance = null
        previewRingInstance = null
        previewShadowInstance = null
        bossInstance = null
        bossAnimController = null
        bossShadowInstance = null
        playerShadowModel = null

        assetLoader = KenneyAssetLoader(factory) { inputState.contentRootPath }
        buildPreviewPedestal()
        buildWorldModels()
        previewShadowInstance = playerShadowModel?.let { ModelInstance(it) }
        builtMapId = IslandWorldData.activeMap.id
        lastEngineError = null
        Gdx.app.log("KesifAdasi", "Harita yüklendi: ${IslandWorldData.activeMap.nameTr}")
    }

    private fun track(model: Model): Model {
        model.materials.forEach { material ->
            if (!material.has(PBRTextureAttribute.BaseColorTexture)) {
                val diffuseTexture = material.get(TextureAttribute.Diffuse) as? TextureAttribute
                if (diffuseTexture != null) {
                    material.set(
                        PBRTextureAttribute(
                            PBRTextureAttribute.BaseColorTexture,
                            diffuseTexture.textureDescription
                        ).apply {
                            scaleU = diffuseTexture.scaleU
                            scaleV = diffuseTexture.scaleV
                            offsetU = diffuseTexture.offsetU
                            offsetV = diffuseTexture.offsetV
                        }
                    )
                }
            }
            if (!material.has(PBRColorAttribute.BaseColorFactor)) {
                val diffuse = material.get(ColorAttribute.Diffuse) as? ColorAttribute
                material.set(PBRColorAttribute.createBaseColorFactor(diffuse?.color ?: Color.WHITE.cpy()))
            }
            if (!material.has(PBRFloatAttribute.Roughness)) {
                material.set(PBRFloatAttribute.createRoughness(0.82f))
            }
        }
        disposableModels.add(model)
        return model
    }

    private fun buildWorldModels() {
        // Main & crystal islands (ocean is rendered by animated GLSL OceanWaterShader)
        IslandWorldData.platforms.forEach { p ->
            val m = track(factory.createPlatform(p.halfWidth, p.halfDepth, p.colorHex))
            staticInstances.add(ModelInstance(m, p.centerX, 0f, p.centerZ))
        }
        val southWalkModel = track(
            factory.createPlatform(
                IslandWorldData.southWalkway.halfWidth,
                IslandWorldData.southWalkway.halfDepth,
                IslandWorldData.southWalkway.colorHex
            )
        )
        staticInstances.add(
            ModelInstance(
                southWalkModel,
                IslandWorldData.southWalkway.centerX,
                0f,
                IslandWorldData.southWalkway.centerZ
            )
        )

        // Central carved stone beacon altar
        staticInstances.add(ModelInstance(track(factory.createCentralBeacon()), 0f, 0f, 0f))

        // Glowing 3D directional guide arrow floating near the player
        guideArrowInstance = ModelInstance(track(factory.createGuideArrow()))

        // Distinct CC0 medieval landmarks make each map's hub read as a place, not a platform set.
        IslandWorldData.villageLandmarks.forEach { landmark ->
            val model = assetLoader.loadVillageModel(landmark.modelPath, IslandWorldData.activeMap.id)
            val instance = ModelInstance(model)
            instance.transform.setToTranslation(landmark.x, 0f, landmark.z)
            instance.transform.rotate(Vector3.Y, landmark.yaw)
            instance.transform.scale(landmark.scale, landmark.scale, landmark.scale)
            staticInstances.add(instance)
        }

        val oakModels = mutableMapOf<Long, Model>()
        IslandWorldData.oakTrees.forEach { oak ->
            val oakModel = oakModels.getOrPut(oak.foliageHex) {
                track(factory.createOakTree(oak.foliageHex))
            }
            val inst = ModelInstance(oakModel)
            inst.transform.setToTranslation(oak.x, 0f, oak.z)
            inst.transform.rotate(Vector3.Y, oak.yaw)
            inst.transform.scale(oak.scale, oak.scale, oak.scale)
            staticInstances.add(inst)
        }

        // Bobbing sailboats in the turquoise bays (animated outside ModelCache)
        IslandWorldData.sailboats.forEachIndexed { idx, sb ->
            val boatInst = ModelInstance(track(factory.createSailboat(sb.stripeHex)))
            sailboatInstances.add(
                SailboatAnim(boatInst, sb.x, sb.z, sb.yaw, phase = idx * 2.1f)
            )
        }

        // Soaring coastal seagulls orbiting above the islands
        val seagullModel = track(factory.createSeagull())
        seagullInstances.add(SeagullAnim(ModelInstance(seagullModel), 20f, 15.0f, 0.24f, 0f))
        seagullInstances.add(SeagullAnim(ModelInstance(seagullModel), 28f, 17.5f, 0.19f, 2.2f))
        seagullInstances.add(SeagullAnim(ModelInstance(seagullModel), 36f, 19.2f, 0.16f, 4.4f))

        // Glowing warm lantern posts framing every wider bridge entrance & Sun Gate plaza
        val lanternModel = track(factory.createLanternPost())
        listOf(
            -15.8f to -3.6f, -15.8f to 3.6f,
            15.8f to -3.6f, 15.8f to 3.6f,
            -3.6f to -15.8f, 3.6f to -15.8f,
            -5.6f to 17.5f, 5.6f to 17.5f
        ).forEach { (lx, lz) ->
            staticInstances.add(ModelInstance(lanternModel, lx, 0f, lz))
        }

        // Sun Gate ancient arch + glowing barrier door
        staticInstances.add(ModelInstance(track(factory.createSunGate()), 0f, 0f, IslandWorldData.GATE_Z))
        sunGateDoorInstance = ModelInstance(
            track(factory.createSunGateDoor()),
            0f,
            2.2f,
            IslandWorldData.GATE_Z
        )

        // Dual pressure plates
        val pOffModel = track(factory.createPressurePlate(false))
        val pOnModel = track(factory.createPressurePlate(true))
        plateAOff = ModelInstance(pOffModel, IslandWorldData.plateA.x, 0f, IslandWorldData.plateA.z)
        plateAOn = ModelInstance(pOnModel, IslandWorldData.plateA.x, 0f, IslandWorldData.plateA.z)
        plateBOff = ModelInstance(pOffModel, IslandWorldData.plateB.x, 0f, IslandWorldData.plateB.z)
        plateBOn = ModelInstance(pOnModel, IslandWorldData.plateB.x, 0f, IslandWorldData.plateB.z)

        // Layered birch trees, mossy boulders, ancient ruin pillars & flower bushes
        val loadedTree = assetLoader.loadTreeOrFallback(IslandWorldData.activeMap.id)
        val treeModel = if (loadedTree.isGltf) loadedTree.model else track(loadedTree.model)
        val rockModel = track(factory.createRock())
        IslandWorldData.props.forEach { prop ->
            val inst = ModelInstance(if (prop.isTree) treeModel else rockModel)
            inst.transform.setToTranslation(prop.x, 0f, prop.z)
            inst.transform.rotate(Vector3.Y, prop.yaw)
            inst.transform.scale(prop.scale, prop.scale, prop.scale)
            staticInstances.add(inst)
        }

        val pillarModel = track(factory.createRuinPillar())
        IslandWorldData.ruinPillars.forEach { p ->
            val inst = ModelInstance(pillarModel)
            inst.transform.setToTranslation(p.x, 0f, p.z)
            inst.transform.rotate(Vector3.Y, p.yaw)
            inst.transform.scale(p.scale, p.scale, p.scale)
            staticInstances.add(inst)
        }

        val bushModel = track(factory.createFlowerBush())
        IslandWorldData.flowerBushes.forEach { b ->
            val inst = ModelInstance(bushModel)
            inst.transform.setToTranslation(b.x, 0f, b.z)
            inst.transform.rotate(Vector3.Y, b.yaw)
            inst.transform.scale(b.scale, b.scale, b.scale)
            staticInstances.add(inst)
        }

        // Distant scenic sea-stacks framing the lagoon horizon (excluded from shadow pass for speed)
        val stackTreeModel = track(factory.createSeaStack(true))
        val stackBareModel = track(factory.createSeaStack(false))
        IslandWorldData.seaStacks.forEach { s ->
            val inst = ModelInstance(if (s.isTree) stackTreeModel else stackBareModel)
            inst.transform.setToTranslation(s.x, 0f, s.z)
            inst.transform.rotate(Vector3.Y, s.yaw)
            inst.transform.scale(s.scale, s.scale, s.scale)
            staticInstances.add(inst)
        }

        // Floating atmospheric clouds
        val cloudModel = track(factory.createCloud())
        IslandWorldData.cloudPositions.forEach { (cx, cy, cz) ->
            cloudInstances.add(ModelInstance(cloudModel, cx, cy, cz) to vec3(cx, cy, cz))
        }

        // 3 Repairable bridges
        IslandWorldData.bridges.forEach { b ->
            val builtM = track(factory.createBridge(b.halfWidth, b.halfDepth, true))
            val ghostM = track(factory.createBridge(b.halfWidth, b.halfDepth, false))
            builtBridgeInstances[b.id] = ModelInstance(builtM, b.centerX, 0f, b.centerZ)
            ghostBridgeInstances[b.id] = ModelInstance(ghostM, b.centerX, 0f, b.centerZ)
        }

        // 4 Crystal shrines (single dynamic PointLight tracks nearest lit crystal for GPU speed)
        IslandWorldData.crystals.forEach { c ->
            unlitCrystalInstances[c.id] = ModelInstance(
                track(factory.createCrystal(c.colorHex, false)),
                c.x,
                0f,
                c.z
            )
            litCrystalInstances[c.id] = ModelInstance(
                track(assetLoader.loadCrystalOrFallback(c.colorHex, true)),
                c.x,
                0f,
                c.z
            )
        }

        // Elemental guardian creature
        IslandWorldData.creatures.forEach { cr ->
            grumpyCreatureInstances[cr.id] = ModelInstance(
                track(assetLoader.loadCreatureOrFallback(false)),
                cr.x,
                0f,
                cr.z
            )
            calmCreatureInstances[cr.id] = ModelInstance(
                track(assetLoader.loadCreatureOrFallback(true)),
                cr.x,
                0f,
                cr.z
            )
        }

        // Ancient Wisdom Rune Obelisk
        IslandWorldData.puzzles.forEach { pz ->
            unsolvedPuzzleInstances[pz.id] = ModelInstance(
                track(factory.createPuzzleObelisk(false)),
                pz.x,
                0f,
                pz.z
            )
            solvedPuzzleInstances[pz.id] = ModelInstance(
                track(factory.createPuzzleObelisk(true)),
                pz.x,
                0f,
                pz.z
            )
        }

        // Lightweight flat contact shadow disc for characters (replaces heavy 3D shadow map pass!)
        playerShadowModel = track(
            com.badlogic.gdx.graphics.g3d.utils.ModelBuilder().createCylinder(
                1.05f, 0.02f, 1.05f, 10,
                com.badlogic.gdx.graphics.g3d.Material(
                    ColorAttribute.createDiffuse(0.05f, 0.12f, 0.18f, 1f),
                    com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 0.34f)
                ),
                com.badlogic.gdx.graphics.VertexAttributes.Usage.Position.toLong()
            )
        )

        // Defer ModelCache batching to frame 2 so frame 1 commits immediately to SurfaceSyncGroup
        com.example.network.DebugLogBuffer.log(
            "GFX",
            "Dünya hazır (statik=${staticInstances.size}, cache erteleniyor)"
        )
    }

    private fun buildStaticCacheOnce() {
        if (staticCacheBuilt) return
        staticCacheBuilt = true
        runCatching {
            val cache = ModelCache()
            cache.begin()
            cache.add(staticInstances)
            cache.end()
            staticCache = cache
            useStaticCache = true
            com.example.network.DebugLogBuffer.log(
                "GFX",
                "ModelCache hazır (statik=${staticInstances.size})"
            )
        }.onFailure { err ->
            Gdx.app.log("KesifAdasi", "ModelCache fallback: ${err.message}")
            lastEngineError = "ModelCache: ${err.message}"
            com.example.network.DebugLogBuffer.log("GFX", "ModelCache hata: ${err.message}")
            useStaticCache = false
        }
    }

    override fun resize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            camera.viewportWidth = width.toFloat()
            camera.viewportHeight = height.toFloat()
            camera.update()
            previewCamera.viewportWidth = width.toFloat()
            previewCamera.viewportHeight = height.toFloat()
            previewCamera.update()
        }
    }

    override fun render() {
        val selectedMapId = IslandWorldData.mapOption(inputState.selectedMapId).id
        if (selectedMapId != builtMapId) {
            rebuildWorldForSelectedMap(selectedMapId)
        }

        val rawDt = Gdx.graphics.deltaTime
        val dt = rawDt.coerceAtMost(0.05f)
        elapsed += dt

        fpsAccumTime += rawDt
        fpsAccumFrames += 1
        if (fpsAccumTime >= 0.5f) {
            measuredFps = (fpsAccumFrames / fpsAccumTime).toInt().coerceAtLeast(1)
            measuredFrameMs = (fpsAccumTime * 1000f) / fpsAccumFrames
            fpsAccumTime = 0f
            fpsAccumFrames = 0
        }

        if (startupFrames < 10) startupFrames += 1

        // Frame 1: draw ONLY the instant sky dome so Android's SurfaceSyncGroup commits in <50ms
        if (startupFrames == 1 && !worldReady && !sessionActive) {
            camera.position.set(0f, 24f, 52f)
            camera.lookAt(0f, 1.8f, 0f)
            camera.up.set(Vector3.Y)
            camera.update()
            Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
            Gdx.gl.glClearColor(0.56f, 0.82f, 0.94f, 1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
            skyDome.render(camera, elapsed)
            return
        }

        if (!inputState.contentReady) {
            Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
            Gdx.gl.glClearColor(0.56f, 0.82f, 0.94f, 1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
            skyDome.render(camera, elapsed)
            return
        }

        // Frame 2: build ocean, particles, textures, and island meshes
        if (gameAudio == null) gameAudio = GameAudio(inputState)
        gameAudio?.update()
        ensureWorldReady()

        // Frame 3: merge static props into ModelCache for steady high FPS
        if (startupFrames == 3 && !staticCacheBuilt) {
            buildStaticCacheOnce()
        }

        if (!sessionActive) {
            // Cinematic Menu/Lobby orbit showing animated ocean waves, sky dome, beams & particles!
            updateAnimations(dt, RoomMeta(crystalMask = 0b1111))
            effects3D.update(dt, elapsed, crystalMask = 0b1111, calmMask = 0)
            updateCrystalLights(0b1111, elapsed)

            val orbitAngle = elapsed * 0.11f
            camera.position.set(sin(orbitAngle) * 52f, 24f, cos(orbitAngle) * 52f)
            camera.lookAt(0f, 1.8f, 0f)
            camera.up.set(Vector3.Y)
            camera.update()

            renderWorldPasses(
                meta = RoomMeta(crystalMask = 0b1111),
                includePlayers = false
            )
            // Defer 3.5 MB GLB + 48-bone shader compile until frame 4 so startup stays silky smooth
            if (inputState.showHeroPreview && startupFrames >= 4) {
                renderMenuHeroPreview(dt)
            }
            return
        }

        if (dashTimer > 0f) dashTimer = (dashTimer - dt).coerceAtLeast(0f)
        if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
        if (attackCooldownTimer > 0f) attackCooldownTimer = (attackCooldownTimer - dt).coerceAtLeast(0f)
        val heroStyle = AvatarStyle.byId(initialAvatarId)
        if (activeSkillCooldownTimer > 0f) {
            activeSkillCooldownTimer = (activeSkillCooldownTimer - dt).coerceAtLeast(0f)
            if (activeSkillCooldownTimer <= 0f) {
                effects3D.spawnSkillReady(localPos.x, 0.9f, localPos.z, heroStyle.bodyColorHex)
            }
        }
        if (shieldTimer > 0f) shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        if (selfAttackAnimTimer > 0f) selfAttackAnimTimer = (selfAttackAnimTimer - dt).coerceAtLeast(0f)
        if (selfHitAnimTimer > 0f) selfHitAnimTimer = (selfHitAnimTimer - dt).coerceAtLeast(0f)
        if (selfDeathAnimTimer > 0f) selfDeathAnimTimer = (selfDeathAnimTimer - dt).coerceAtLeast(0f)
        if (bossAttackAnimTimer > 0f) bossAttackAnimTimer = (bossAttackAnimTimer - dt).coerceAtLeast(0f)
        if (combatToastTimer > 0f) {
            combatToastTimer = (combatToastTimer - dt).coerceAtLeast(0f)
            if (combatToastTimer <= 0f) combatToastTr = null
        }

        val currentGear = inputState.heroGear
        val heroMaxHp = currentGear.totalMaxHp(heroStyle)
        localHeroHp = localHeroHp.coerceIn(0, heroMaxHp)

        val snapshot = inputState.peekRoomSnapshot()
        val nowMs = System.currentTimeMillis()
        if (nowMs > optimisticUntilMs) {
            optimisticBridgeMask = 0
            optimisticCalmMask = 0
            optimisticCrystalMask = 0
            optimisticBossHpFloor = Int.MAX_VALUE
        }
        val rawMeta = snapshot?.meta ?: lastSyncedMeta
        val meta = rawMeta.copy(
            bridgeMask = rawMeta.bridgeMask or optimisticBridgeMask,
            calmMask = rawMeta.calmMask or optimisticCalmMask,
            crystalMask = rawMeta.crystalMask or optimisticCrystalMask,
            bossHp = if (rawMeta.isBossActive && optimisticBossHpFloor < rawMeta.bossHp) {
                optimisticBossHpFloor.coerceAtLeast(0)
            } else {
                rawMeta.bossHp
            }
        )
        val isHost = meta.hostUid.isEmpty() || meta.hostUid == selfUid
        val selfRemote = snapshot?.players?.get(selfUid)

        // Her bölümün tek bossunu yenildikten sonra oda sahibinin sonraki bölümünü açmasına izin ver.
        if (inputState.consumeNextBossWave() && isHost) {
            val nextSection = advanceToNextSection(meta)?.copy(updatedAt = nowMs)
            if (nextSection == null) {
                val completed = meta.copy(
                    status = RoomStatus.COMPLETED,
                    updatedAt = nowMs
                )
                lastSyncedMeta = completed
                lastHostSyncMs = nowMs
                networkScope.launch { repository.updateHostMeta(roomCode, completed) }
                showCombatToast("Macera tamamlandı!", 2.0f)
                return
            }

            inputState.selectedMapId = nextSection.mapId
            rebuildWorldForSelectedMap(nextSection.mapId)
            localPos = vec3(0f, 0f, 2.2f)
            localYaw = 0f
            localMoving = false
            prevBridgeMask = 0
            prevCalmMask = 0
            prevCrystalMask = 0
            prevGateOpen = false
            prevBossWave = 0
            lastLootedWave = 0
            lastLootSummary = null
            optimisticBridgeMask = 0
            optimisticCalmMask = 0
            optimisticCrystalMask = 0
            optimisticBossHpFloor = Int.MAX_VALUE
            optimisticUntilMs = 0L
            localHeroHp = heroMaxHp
            bossInstance = null
            bossAnimController = null
            bossShadowInstance = null
            bossModelPath = null
            lastSyncedMeta = nextSection
            lastHostSyncMs = nowMs
            networkScope.launch { repository.updateHostMeta(roomCode, nextSection) }
            val bossArena = IslandWorldData.bossArena
            effects3D.spawnBurst(bossArena.centerX, 2.2f, bossArena.centerZ, 0xFFFFCA3A, count = 42, speed = 8.4f)
            triggerCameraShake(0.45f, 0.5f)
            showCombatToast(
                "Yeni bölüm: ${IslandWorldData.activeMap.nameTr}",
                2.0f
            )
        }

        // All 4 cooperative roles are granted to every player simultaneously
        val effectiveRoleMask = RoleDistributor.ALL_ROLES_MASK
        val myRoles = Role.rolesFromMask(effectiveRoleMask)

        inputState.consumeSelectedRole()?.let { picked ->
            if (myRoles.contains(picked)) {
                val base = (selfRemote ?: PlayerNetState(uid = selfUid, name = initialNickname, avatar = initialAvatarId))
                repository.sendSelfStateThrottled(
                    roomCode,
                    base.copy(
                        x = localPos.x,
                        y = localPos.y,
                        z = localPos.z,
                        yaw = localYaw,
                        roleMask = effectiveRoleMask,
                        activeRole = picked.id,
                        moving = localMoving
                    ),
                    force = true
                )
            }
        }

        val activeRole = selfRemote?.currentRole?.takeIf { myRoles.contains(it) } ?: myRoles.first()

        // 1. Update local player movement + sprint dust particles
        updateLocalMovement(dt, meta, activeRole, effectiveRoleMask, selfRemote)
        if (localMoving) {
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                gameAudio?.playFootstep()
                footstepTimer = 0.42f
            }
        } else {
            footstepTimer = 0f
        }
        if (dashTimer > 0f && localMoving) {
            effects3D.spawnSprintTrail(localPos.x, localPos.y, localPos.z, 0xFFFFB703, dt)
        } else if (localMoving) {
            effects3D.spawnSprintTrail(localPos.x, localPos.y, localPos.z, 0xFFCBD5E1, dt * 0.45f)
        }

        // 2. Process interact / combat skill button press
        val selfStateNow = (selfRemote ?: PlayerNetState(uid = selfUid, name = initialNickname, avatar = initialAvatarId)).copy(
            x = localPos.x,
            y = localPos.y,
            z = localPos.z,
            yaw = localYaw,
            roleMask = effectiveRoleMask,
            activeRole = activeRole.id,
            moving = localMoving
        )
        val prompt = IslandWorldData.findNearestInteractable(selfStateNow, meta, heroStyle)
        if (inputState.consumeAction()) {
            idleHintTimer = 0f
            if (prompt.canPerform) {
                if (prompt.kind == ActionKind.ATTACK && meta.isBossActive) {
                    if (attackCooldownTimer <= 0f) {
                        attackCooldownTimer = heroStyle.attackCooldownSec
                        selfAttackAnimTimer = 0.42f
                        gameAudio?.playAttack(initialAvatarId)
                        val baseAtk = currentGear.totalAttack(heroStyle)
                        val isCrit = Random.nextFloat() < heroStyle.critChance
                        val dmg = if (isCrit) baseAtk * 2 else baseAtk

                        // Face the boss dramatically when striking
                        localYaw = Math.toDegrees(
                            atan2((meta.bossX - localPos.x).toDouble(), (meta.bossZ - localPos.z).toDouble())
                        ).toFloat()

                        // Hero-specific utility & VFX!
                        val toast = when {
                            heroStyle.healOnAttack > 0 -> {
                                localHeroHp = (localHeroHp + heroStyle.healOnAttack).coerceAtMost(heroMaxHp)
                                effects3D.spawnBurst(localPos.x, 1.3f, localPos.z, 0xFF2ECC71, count = 16, speed = 4.6f)
                                effects3D.spawnBurst(meta.bossX, 2.4f, meta.bossZ, 0xFFA855F7, count = 24, speed = 6.2f)
                                if (isCrit) "KRİTİK -$dmg · +${heroStyle.healOnAttack} Can!" else "-$dmg · +${heroStyle.healOnAttack} Can!"
                            }
                            heroStyle.damageMitigation > 0f -> {
                                shieldTimer = 2.6f
                                effects3D.spawnBurst(localPos.x, 1.2f, localPos.z, 0xFF3B82F6, count = 16, speed = 4.0f)
                                effects3D.spawnBurst(meta.bossX, 2.2f, meta.bossZ, 0xFFE2E8F0, count = 20, speed = 5.8f)
                                if (isCrit) "KRİTİK -$dmg · Kalkan!" else "-$dmg · Kalkan Açıldı!"
                            }
                            isCrit -> {
                                effects3D.spawnBurst(meta.bossX, 2.6f, meta.bossZ, 0xFFFFD166, count = 30, speed = 7.4f)
                                "KRİTİK -$dmg!"
                            }
                            else -> {
                                effects3D.spawnBurst(meta.bossX, 2.2f, meta.bossZ, heroStyle.bodyColorHex, count = 20, speed = 5.8f)
                                "-$dmg"
                            }
                        }
                        showCombatToast(toast, 1.35f)
                        triggerCameraShake(if (isCrit) 0.25f else 0.14f, if (isCrit) 0.36f else 0.18f)

                        optimisticBossHpFloor = (meta.bossHp - dmg).coerceAtLeast(0)
                        optimisticUntilMs = nowMs + 1600L

                        if (isHost) {
                            applyHostAction(ActionKind.ATTACK, dmg, meta)
                        } else {
                            networkScope.launch {
                                repository.sendAction(roomCode, ActionKind.ATTACK, dmg)
                            }
                        }
                    }
                } else if (prompt.targetId == 9) {
                    dashTimer = 2.6f
                    effects3D.spawnBurst(localPos.x, 0.8f, localPos.z, 0xFFFFB703, count = 14, speed = 4.2f)
                } else {
                    gameAudio?.playAction(prompt.kind)
                    // Instant optimistic visual + collision update so actions feel crisp on every device
                    val optUpdated = applyActionToMeta(prompt.kind, prompt.targetId, meta)
                    optimisticBridgeMask = optimisticBridgeMask or optUpdated.bridgeMask
                    optimisticCalmMask = optimisticCalmMask or optUpdated.calmMask
                    optimisticCrystalMask = optimisticCrystalMask or optUpdated.crystalMask
                    optimisticUntilMs = nowMs + 2500L

                    if (prompt.kind == ActionKind.CRYSTAL) {
                        localHeroHp = (localHeroHp + 15).coerceAtMost(heroMaxHp)
                        showCombatToast("+15 Can & Kristal Gücü!", 1.5f)
                    }

                    com.example.network.DebugLogBuffer.log(
                        "ACT",
                        "${prompt.kind.wire}#${prompt.targetId} (host=$isHost)"
                    )
                    if (isHost) {
                        applyHostAction(prompt.kind, prompt.targetId, optUpdated)
                    } else {
                        networkScope.launch {
                            repository.sendAction(roomCode, prompt.kind, prompt.targetId)
                        }
                    }
                }
            }
        }

        if (inputState.consumeSkill()) {
            val bossDistance = hypot(localPos.x - meta.bossX, localPos.z - meta.bossZ)
            when {
                activeSkillCooldownTimer > 0f -> showCombatToast(
                    "${heroStyle.activeSkillNameTr}: ${activeSkillCooldownTimer.toInt() + 1} sn",
                    1.0f
                )
                !meta.isBossActive -> showCombatToast("Yetenek için boss karşılaşması gerekli.", 1.2f)
                bossDistance > heroStyle.activeSkillRange -> showCombatToast("Boss yetenek menzilinin dışında.", 1.2f)
                else -> {
                    activeSkillCooldownTimer = heroStyle.activeSkillCooldownSec
                    selfAttackAnimTimer = 0.52f
                    localYaw = Math.toDegrees(
                        atan2((meta.bossX - localPos.x).toDouble(), (meta.bossZ - localPos.z).toDouble())
                    ).toFloat()
                    val damage = (currentGear.totalAttack(heroStyle) * heroStyle.activeSkillDamageMultiplier)
                        .toInt().coerceIn(1, 250)
                    if (heroStyle.activeSkillHeal > 0) {
                        localHeroHp = (localHeroHp + heroStyle.activeSkillHeal).coerceAtMost(heroMaxHp)
                    }
                    shieldTimer = maxOf(shieldTimer, heroStyle.activeSkillShieldSec)
                    if (heroStyle.activeSkillDashSec > 0f) {
                        dashTimer = maxOf(dashTimer, heroStyle.activeSkillDashSec)
                    }
                    effects3D.spawnHeroSkill(
                        initialAvatarId,
                        localPos.x,
                        localPos.z,
                        meta.bossX,
                        meta.bossZ,
                        heroStyle.bodyColorHex,
                        heroStyle.hatColorHex
                    )
                    triggerCameraShake(0.28f, 0.38f)
                    gameAudio?.playAttack(initialAvatarId)
                    optimisticBossHpFloor = (meta.bossHp - damage).coerceAtLeast(0)
                    optimisticUntilMs = nowMs + 1600L
                    val extras = buildList {
                        if (heroStyle.activeSkillHeal > 0) add("+${heroStyle.activeSkillHeal} Can")
                        if (heroStyle.activeSkillShieldSec > 0f) add("Kalkan")
                        if (heroStyle.activeSkillDashSec > 0f) add("Atılma")
                    }
                    showCombatToast(
                        "${heroStyle.activeSkillNameTr} · -$damage${if (extras.isEmpty()) "" else " · ${extras.joinToString(" · ")}"}",
                        1.8f
                    )
                    if (isHost) {
                        applyHostAction(ActionKind.ATTACK, damage, meta)
                    } else {
                        networkScope.launch {
                            repository.sendAction(roomCode, ActionKind.ATTACK, damage)
                        }
                    }
                }
            }
        }

        // 3. Host-authoritative simulation (quests + shared boss AI)
        if (isHost && snapshot != null && snapshot.meta.status == RoomStatus.PLAYING) {
            runHostLogic(dt, snapshot, meta)
        }

        // 3b. Resolve the host-scheduled boss attack after its shared warning period.
        if (meta.isBossActive && meta.bossAttackTs > lastBossAttackTs) {
            lastBossAttackTs = meta.bossAttackTs
            bossWarningTimer = 0.85f
            effects3D.spawnBossTelegraph(
                meta.bossAttackId,
                meta.bossAttackX,
                meta.bossAttackZ,
                meta.bossAttackRadius
            )
            showCombatToast(
                when (meta.bossAttackId) {
                    1 -> "Dikkat: Şok dalgası!"
                    2 -> "Dikkat: Hedefli darbe!"
                    else -> "Dikkat: Ezici darbe!"
                },
                0.9f
            )
        }
        if (bossWarningTimer > 0f) {
            bossWarningTimer = (bossWarningTimer - dt).coerceAtLeast(0f)
            if (bossWarningTimer == 0f && meta.isBossActive) {
                bossAttackAnimTimer = 0.72f
                effects3D.spawnBossImpact(
                    meta.bossAttackId,
                    meta.bossAttackX,
                    meta.bossAttackZ
                )
                val distance = hypot(localPos.x - meta.bossAttackX, localPos.z - meta.bossAttackZ)
                if (distance <= meta.bossAttackRadius) {
                    val afterArmor = (meta.bossAttackDamage - currentGear.totalArmor(heroStyle)).coerceAtLeast(4)
                    val mitigated = if (shieldTimer > 0f) {
                        (afterArmor * (1f - heroStyle.damageMitigation)).toInt().coerceAtLeast(2)
                    } else {
                        afterArmor
                    }
                    localHeroHp = (localHeroHp - mitigated).coerceAtLeast(0)
                    gameAudio?.playHit()
                    triggerCameraShake(0.24f, 0.30f)
                    if (localHeroHp <= 0) {
                        selfDeathAnimTimer = 0.85f
                        selfHitAnimTimer = 0f
                        localPos = vec3(0f, 0f, 11.0f)
                        localHeroHp = heroMaxHp
                        effects3D.spawnBurst(localPos.x, 1.2f, localPos.z, 0xFF2ECC71, count = 22, speed = 5.0f)
                        showCombatToast("Yeniden doğdun! (Tam Can)", 1.8f)
                    } else {
                        selfHitAnimTimer = 0.34f
                        showCombatToast("Boss darbesi -$mitigated Can!", 1.15f)
                    }
                }
            }
        }

        // 4. Trigger 3D bursts, boss spawn roar & loot reward on boss defeat (for ALL players!)
        triggerTransitionEffects(meta)

        // 5. Update players, boss animation, lighting, particles, animations & camera
        updateInterpolatedPlayers(dt, snapshot, selfStateNow, meta)
        updateBossInstance(dt, meta)
        updateAnimations(dt, meta)
        updateCrystalLights(meta.crystalMask, elapsed)
        effects3D.update(dt, elapsed, meta.crystalMask, meta.calmMask)
        updateCamera(dt, meta)

        // Update 3D floating directional guide arrow pointing toward next objective
        val guideTarget = IslandWorldData.findNextGuideTarget(meta)
        var guideAngleDeg: Float? = null
        var guideDist = 0f
        if (guideTarget != null) {
            val dx = guideTarget.x - localPos.x
            val dz = guideTarget.z - localPos.z
            guideDist = hypot(dx, dz)
            if (guideDist > 2.4f) {
                val camYawRad = Math.toRadians(inputState.cameraYawOffset.toDouble())
                val sinY = sin(camYawRad).toFloat()
                val cosY = cos(camYawRad).toFloat()
                val screenRight = dx * cosY + dz * sinY
                val screenUp = dx * sinY - dz * cosY
                guideAngleDeg = Math.toDegrees(atan2(screenRight.toDouble(), screenUp.toDouble())).toFloat()

                val nx = dx / guideDist
                val nz = dz / guideDist
                val worldYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val bob = sin(elapsed * 4.5f) * 0.14f
                val pulse = 0.95f + sin(elapsed * 5.0f) * 0.1f
                guideArrowInstance.transform.idt()
                guideArrowInstance.transform.setToTranslation(
                    localPos.x + nx * 2.15f,
                    0.78f + bob,
                    localPos.z + nz * 2.15f
                )
                guideArrowInstance.transform.rotate(Vector3.Y, worldYaw)
                guideArrowInstance.transform.scale(pulse, pulse, pulse)

                val r = ((guideTarget.colorHex shr 16) and 0xFF) / 255f
                val g = ((guideTarget.colorHex shr 8) and 0xFF) / 255f
                val b = (guideTarget.colorHex and 0xFF) / 255f
                guideArrowInstance.materials.forEach { mat ->
                    mat.set(ColorAttribute.createDiffuse(r, g, b, 1f))
                    mat.set(ColorAttribute.createEmissive(r * 0.9f, g * 0.9f, b * 0.9f, 1f))
                }
                guideArrowVisible = true
            } else {
                guideArrowVisible = false
            }
        } else {
            guideArrowVisible = false
        }

        // 6. Fast 4-pass 3D render (SkyDome -> Cached Solid World -> Ocean -> Additive Particles)
        renderWorldPasses(meta = meta, includePlayers = true)

        // 7. Throttled HUD snapshot push (~7 Hz for smooth Compose UI with minimal lag)
        hudPushTimer += dt
        if (hudPushTimer >= 0.14f) {
            hudPushTimer = 0f
            val bubbles = buildProjectedBubbles()
            val showHint = idleHintTimer > 5f || prompt.helperHintTr != null || meta.litCrystalCount == 0
            val quest = IslandWorldData.questProgress(meta)
            val hintMsg = prompt.helperHintTr ?: quest.objectiveTr
            onHudUpdate(
                GameHudSnapshot(
                    litCrystals = meta.litCrystalCount,
                    crystalMask = meta.crystalMask,
                    bridgeMask = meta.bridgeMask,
                    gateOpen = meta.gateOpen,
                    plateA = meta.plateA,
                    plateB = meta.plateB,
                    selfRoles = myRoles,
                    activeRole = activeRole,
                    interactPrompt = prompt,
                    hintMessageTr = hintMsg,
                    showHintCard = showHint,
                    questTitleTr = quest.titleTr,
                    questObjectiveTr = quest.objectiveTr,
                    questCompletedCount = quest.completedCount,
                    questTotalCount = quest.totalCount,
                    questComplete = quest.isComplete,
                    isCompleted = meta.isBossDefeated || meta.status == RoomStatus.COMPLETED,
                    floatingBubbles = bubbles,
                    dashActive = dashTimer > 0f,
                    metaSnapshot = meta,
                    guideAngleDeg = guideAngleDeg,
                    guideTargetEmoji = guideTarget?.emoji ?: "✨",
                    guideColorHex = guideTarget?.colorHex ?: 0xFFFFCA3A,
                    guideDistance = guideDist,
                    bossActive = meta.isBossActive,
                    bossHp = meta.bossHp,
                    bossMaxHp = meta.bossMaxHp,
                    bossWave = meta.bossWave,
                    bossNameTr = BossVisual.forWave(meta.bossWave, IslandWorldData.activeMap.id).titleTr,
                    bossMarker = buildBossScreenMarker(meta),
                    heroHp = localHeroHp,
                    heroMaxHp = heroMaxHp,
                    heroGear = currentGear,
                    heroClassLabelTr = heroStyle.labelTr,
                    heroShieldActive = shieldTimer > 0f,
                    activeSkillNameTr = heroStyle.activeSkillNameTr,
                    activeSkillCooldownRemaining = activeSkillCooldownTimer,
                    activeSkillCooldownSec = heroStyle.activeSkillCooldownSec,
                    combatToastTr = combatToastTr,
                    lastLoot = lastLootSummary,
                    fps = measuredFps,
                    frameMs = measuredFrameMs,
                    posX = localPos.x,
                    posZ = localPos.z,
                    yaw = localYaw,
                    joyX = inputState.joyX,
                    joyY = inputState.joyY,
                    camYaw = inputState.cameraYawOffset,
                    walkable = IslandWorldData.isWalkable(localPos.x, localPos.z, meta.bridgeMask, meta.gateOpen),
                    modelCacheActive = useStaticCache,
                    isHost = isHost,
                    playerCount = snapshot?.players?.size ?: 1,
                    lastEngineError = lastEngineError
                )
            )
        }
    }

    private fun renderWorldPasses(meta: RoomMeta, includePlayers: Boolean) {
        // Pass 1: Clear + atmospheric sky dome
        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(0.56f, 0.82f, 0.94f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        skyDome.render(camera, elapsed)

        // Pass 2: Lit, fogged solid 3D world geometry (batched via ModelCache!)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        sceneManager.getRenderableProviders().clear()
        renderGeometry(meta, includePlayers)
        sailboatInstances.forEach { sceneManager.getRenderableProviders().add(it.instance) }
        seagullInstances.forEach { sceneManager.getRenderableProviders().add(it.instance) }
        if (includePlayers && guideArrowVisible) {
            sceneManager.getRenderableProviders().add(guideArrowInstance)
        }
        cloudInstances.forEach { (inst, _) -> sceneManager.getRenderableProviders().add(inst) }
        sceneManager.setCamera(camera)
        sceneManager.update(Gdx.graphics.deltaTime)
        sceneManager.renderColors()

        // Pass 3: Fast GLSL animated ocean waves (depth-read only so water never floods terrain)
        oceanShader.render(camera, elapsed)

        // Pass 4: Lightweight contact shadows + additive 3D particles & sky beams
        Gdx.gl.glDepthMask(false)
        val batch = sceneManager.getBatch()
        batch.begin(camera)
        if (includePlayers) {
            playerShadowInstances.values.forEach { batch.render(it) }
            if (meta.isBossActive) {
                bossShadowInstance?.let { batch.render(it) }
            }
        }
        effects3D.render(sceneManager, environment, meta.crystalMask, elapsed)
        batch.end()
        Gdx.gl.glDepthMask(true)
    }

    private fun renderGeometry(meta: RoomMeta, includePlayers: Boolean) {
        val providers = sceneManager.getRenderableProviders()
        if (useStaticCache) {
            staticCache?.let { providers.add(it) }
        } else {
            staticInstances.forEach { providers.add(it) }
        }

        IslandWorldData.bridges.forEach { b ->
            val built = (meta.bridgeMask and (1 shl b.id)) != 0
            val inst = if (built) builtBridgeInstances[b.id] else ghostBridgeInstances[b.id]
            if (inst != null) providers.add(inst)
        }

        providers.add(if (meta.plateA) plateAOn else plateAOff)
        providers.add(if (meta.plateB) plateBOn else plateBOff)
        if (!meta.gateOpen || sunGateDoorInstance.transform.getTranslation(projectedPos).y > -2.0f) {
            providers.add(sunGateDoorInstance)
        }

        IslandWorldData.creatures.forEach { cr ->
            val calm = (meta.calmMask and (1 shl cr.id)) != 0
            val inst = if (calm) calmCreatureInstances[cr.id] else grumpyCreatureInstances[cr.id]
            if (inst != null) providers.add(inst)
        }

        IslandWorldData.puzzles.forEach { pz ->
            val solved = (meta.calmMask and (1 shl (pz.id + 1))) != 0
            val inst = if (solved) solvedPuzzleInstances[pz.id] else unsolvedPuzzleInstances[pz.id]
            if (inst != null) providers.add(inst)
        }

        IslandWorldData.crystals.forEach { c ->
            val lit = (meta.crystalMask and (1 shl c.id)) != 0
            val inst = if (lit) litCrystalInstances[c.id] else unlitCrystalInstances[c.id]
            if (inst != null) providers.add(inst)
        }

        if (includePlayers) {
            playerInstances.values.forEach { providers.add(it) }
            if ((meta.calmMask and 0b001) != 0) {
                companionInstances.values.forEach { providers.add(it) }
            }
            if (meta.isBossActive || meta.isBossDefeated) {
                bossInstance?.let { providers.add(it) }
            }
        }
    }

    private fun triggerTransitionEffects(meta: RoomMeta) {
        val newBridges = meta.bridgeMask and prevBridgeMask.inv()
        if (newBridges != 0) {
            IslandWorldData.bridges.forEach { b ->
                if ((newBridges and (1 shl b.id)) != 0) {
                    effects3D.spawnBurst(b.centerX, 0.8f, b.centerZ, 0xFFFFB703, count = 28, speed = 6.2f)
                    triggerCameraShake(0.28f, 0.35f)
                }
            }
        }
        val newCalm = meta.calmMask and prevCalmMask.inv()
        if (newCalm != 0) {
            if ((newCalm and 0b001) != 0) {
                val cr = IslandWorldData.creatures.first()
                effects3D.spawnBurst(cr.x, 1.3f, cr.z, 0xFF2ECC71, count = 32, speed = 6.5f)
                triggerCameraShake(0.25f, 0.28f)
            }
            if ((newCalm and 0b010) != 0) {
                val pz = IslandWorldData.puzzles.first()
                effects3D.spawnBurst(pz.x, 2.2f, pz.z, 0xFFA855F7, count = 34, speed = 7.0f)
                triggerCameraShake(0.3f, 0.32f)
            }
        }
        val newCrystals = meta.crystalMask and prevCrystalMask.inv()
        if (newCrystals != 0) {
            IslandWorldData.crystals.forEach { c ->
                if ((newCrystals and (1 shl c.id)) != 0) {
                    effects3D.spawnBurst(c.x, 2.1f, c.z, c.colorHex, count = 42, speed = 8.4f)
                    triggerCameraShake(0.45f, 0.55f)
                }
            }
        }
        if (meta.gateOpen && !prevGateOpen) {
            gameAudio?.playGateOpen()
            effects3D.spawnBurst(0f, 1.8f, IslandWorldData.GATE_Z, 0xFFFFCA3A, count = 38, speed = 7.5f)
            triggerCameraShake(0.45f, 0.48f)
        }
        // Shared Raid Boss spawned!
        if (meta.bossWave > prevBossWave && meta.bossHp > 0) {
            gameAudio?.playBossSpawn()
            prevBossWave = meta.bossWave
            lastLootSummary = null
            bossRenderX = meta.bossX
            bossRenderZ = meta.bossZ
            effects3D.spawnBurst(meta.bossX, 2.2f, meta.bossZ, 0xFFEF4444, count = 48, speed = 9.0f)
            triggerCameraShake(0.55f, 0.62f)
            showCombatToast(
                "💀 ${BossVisual.forWave(meta.bossWave, IslandWorldData.activeMap.id).titleTr} ortaya çıktı!",
                2.4f
            )
        }
        // Shared Raid Boss defeated -> grant Silah + Zırh + Can loot upgrades!
        if (meta.isBossDefeated && meta.bossWave > lastLootedWave) {
            gameAudio?.playLoot()
            lastLootedWave = meta.bossWave
            effects3D.spawnBurst(meta.bossX, 2.4f, meta.bossZ, 0xFFFFD166, count = 56, speed = 9.5f)
            effects3D.spawnBurst(meta.bossX, 1.6f, meta.bossZ, 0xFF2ECC71, count = 30, speed = 7.0f)
            triggerCameraShake(0.6f, 0.65f)
            val prevGear = inputState.heroGear
            val xpReward = 100 + meta.bossWave.coerceAtLeast(1) * 50
            val upgraded = prevGear.copy(
                weaponLv = prevGear.weaponLv + 1,
                armorLv = prevGear.armorLv + 1,
                vitalityLv = prevGear.vitalityLv + 1
            ).gainExperience(xpReward)
            val loot = LootSummary(
                bossWaveCleared = meta.bossWave,
                weaponBonus = 1,
                armorBonus = 1,
                vitalityBonus = 1,
                xpBonus = xpReward,
                newGear = upgraded
            )
            inputState.heroGear = upgraded
            lastLootSummary = loot
            localHeroHp = upgraded.totalMaxHp(AvatarStyle.byId(initialAvatarId))
            onLootEarned(loot)
            showCombatToast(
                "Ödül: +$xpReward XP · Seviye ${upgraded.heroLevel}",
                2.4f
            )
        }
        prevBridgeMask = meta.bridgeMask
        prevCalmMask = meta.calmMask
        prevCrystalMask = meta.crystalMask
        prevGateOpen = meta.gateOpen
    }

    private fun bossHpForWave(wave: Int): Int = 260 + wave.coerceAtLeast(1) * 120

    private fun showCombatToast(msg: String, duration: Float) {
        combatToastTr = msg
        combatToastTimer = duration
    }

    private fun triggerCameraShake(duration: Float, intensity: Float) {
        shakeTimer = duration
        shakeIntensity = intensity
    }

    private fun updateCrystalLights(crystalMask: Int, elapsed: Float) {
        val pl = activeCrystalLight ?: return
        var bestDist = Float.MAX_VALUE
        var chosen: com.example.world.CrystalSpot? = null
        IslandWorldData.crystals.forEach { c ->
            val lit = (crystalMask and (1 shl c.id)) != 0
            if (lit) {
                val d = hypot(localPos.x - c.x, localPos.z - c.z)
                if (d < bestDist) {
                    bestDist = d
                    chosen = c
                }
            }
        }
        val target = chosen
        if (target != null) {
            val r = ((target.colorHex shr 16) and 0xFF) / 255f
            val g = ((target.colorHex shr 8) and 0xFF) / 255f
            val b = (target.colorHex and 0xFF) / 255f
            pl.set(r, g, b, target.x, 3.4f, target.z, 52f + sin(elapsed * 3.0f) * 10f)
        } else {
            pl.intensity = 0f
        }
    }

    private fun updateLocalMovement(
        dt: Float,
        meta: RoomMeta,
        activeRole: Role,
        roleMask: Int,
        remoteSelf: PlayerNetState?
    ) {
        val jx = inputState.joyX
        val jy = inputState.joyY
        val mag = hypot(jx, jy)
        if (mag > 0.04f) {
            idleHintTimer = 0f
            localMoving = true
            val baseSpeed = when {
                dashTimer > 0f -> 12.2f
                else -> 8.4f
            }
            val camYawRad = Math.toRadians(inputState.cameraYawOffset.toDouble())
            val sinY = sin(camYawRad).toFloat()
            val cosY = cos(camYawRad).toFloat()

            // Exact camera-basis movement: Right = (cosY, sinY), Up = (sinY, -cosY), Down = (-sinY, cosY)
            val worldDirX = jx * cosY - jy * sinY
            val worldDirZ = jx * sinY + jy * cosY
            val norm = hypot(worldDirX, worldDirZ).coerceAtLeast(0.001f)
            val vx = (worldDirX / norm) * baseSpeed * mag.coerceAtMost(1f)
            val vz = (worldDirZ / norm) * baseSpeed * mag.coerceAtMost(1f)

            val candidateX = localPos.x + vx * dt
            val candidateZ = localPos.z + vz * dt

            if (IslandWorldData.isWalkable(candidateX, candidateZ, meta.bridgeMask, meta.gateOpen)) {
                localPos.x = candidateX
                localPos.z = candidateZ
            } else if (IslandWorldData.isWalkable(candidateX, localPos.z, meta.bridgeMask, meta.gateOpen)) {
                localPos.x = candidateX
            } else if (IslandWorldData.isWalkable(localPos.x, candidateZ, meta.bridgeMask, meta.gateOpen)) {
                localPos.z = candidateZ
            } else if (!IslandWorldData.isWalkable(localPos.x, localPos.z, meta.bridgeMask, meta.gateOpen)) {
                // Recovery safety so player can never stay stuck outside walkable bounds
                val dx = -localPos.x
                val dz = -localPos.z
                val d = hypot(dx, dz).coerceAtLeast(0.01f)
                localPos.x += (dx / d) * baseSpeed * dt
                localPos.z += (dz / d) * baseSpeed * dt
            }
            localYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
        } else {
            localMoving = false
            idleHintTimer += dt
        }

        val stateToSend = (remoteSelf ?: PlayerNetState(
            uid = selfUid,
            name = initialNickname,
            avatar = initialAvatarId,
            ready = true
        )).copy(
            x = localPos.x,
            y = localPos.y,
            z = localPos.z,
            yaw = localYaw,
            roleMask = roleMask,
            activeRole = activeRole.id,
            moving = localMoving
        )
        repository.sendSelfStateThrottled(roomCode, stateToSend)
    }

    private fun runHostLogic(dt: Float, snapshot: RoomSnapshot, currentMeta: RoomMeta) {
        val now = System.currentTimeMillis()
        var next = if (
            lastSyncedMeta.code == currentMeta.code &&
            lastSyncedMeta.updatedAt > currentMeta.updatedAt
        ) lastSyncedMeta else currentMeta

        var processedNewAction = false
        snapshot.actions.forEach { (uid, action) ->
            val lastTs = lastActionProcessedTs[uid] ?: 0L
            if (action.ts > lastTs) {
                lastActionProcessedTs[uid] = action.ts
                next = applyActionToMeta(action.kind, action.target, next)
                processedNewAction = true
            }
        }

        val allPlayers = snapshot.players.values.map { p ->
            if (p.uid == selfUid) p.copy(x = localPos.x, z = localPos.z) else p
        }
        val onA = allPlayers.any { hypot(it.x - IslandWorldData.plateA.x, it.z - IslandWorldData.plateA.z) < IslandWorldData.plateA.radius }
        val onB = allPlayers.any { hypot(it.x - IslandWorldData.plateB.x, it.z - IslandWorldData.plateB.z) < IslandWorldData.plateB.radius }
        var lockUntil = next.plateLockUntil
        if (onA && onB) {
            lockUntil = now + 7000L
        }
        val gateNowOpen = next.gateOpen || (onA && onB) || lockUntil > now
        next = next.copy(
            playerCount = allPlayers.size.coerceIn(1, 4),
            plateA = onA,
            plateB = onB,
            plateLockUntil = lockUntil,
            gateOpen = gateNowOpen
        )

        // Stage 2: When all 4 crystals are lit, summon the Shared Raid Boss!
        if (next.isAllCrystalsLit && next.bossWave == 0) {
            val hp = bossHpForWave(1)
            val bossArena = IslandWorldData.bossArena
            next = next.copy(
                bossWave = 1,
                bossMaxHp = hp,
                bossHp = hp,
                bossX = bossArena.centerX,
                bossZ = bossArena.centerZ,
                status = RoomStatus.PLAYING
            )
            processedNewAction = true
        }

        // Boss AI: chase nearest player inside the central plaza arena
        if (next.isBossActive && allPlayers.isNotEmpty()) {
            val bossArena = IslandWorldData.bossArena
            val target = allPlayers.minByOrNull { hypot(it.x - next.bossX, it.z - next.bossZ) }!!
            val dx = target.x - next.bossX
            val dz = target.z - next.bossZ
            val dist = hypot(dx, dz)
            if (dist > 2.6f) {
                val speed = (2.1f + next.bossWave * 0.25f).coerceAtMost(3.6f)
                val step = (speed * dt).coerceAtMost(dist)
                val nx = (next.bossX + (dx / dist) * step).coerceIn(
                    bossArena.centerX - bossArena.halfWidth + 2.5f,
                    bossArena.centerX + bossArena.halfWidth - 2.5f
                )
                val nz = (next.bossZ + (dz / dist) * step).coerceIn(
                    bossArena.centerZ - bossArena.halfDepth + 2.5f,
                    bossArena.centerZ + bossArena.halfDepth - 2.5f
                )
                next = next.copy(bossX = nx, bossZ = nz)
            }
        }

        if (next.isBossActive && (next.bossAttackTs == 0L || now - next.bossAttackTs >= 4_500L)) {
            val attackId = (next.bossAttackId + 1).mod(3)
            val target = allPlayers.minByOrNull { hypot(it.x - next.bossX, it.z - next.bossZ) }
            val attackX = if (attackId == 2) target?.x ?: next.bossX else next.bossX
            val attackZ = if (attackId == 2) target?.z ?: next.bossZ else next.bossZ
            val baseDamage = 14 + next.bossWave * 4
            next = next.copy(
                bossAttackId = attackId,
                bossAttackTs = now,
                bossAttackX = attackX,
                bossAttackZ = attackZ,
                bossAttackRadius = when (attackId) {
                    1 -> 8.5f
                    2 -> 3.4f
                    else -> 4.8f
                },
                bossAttackDamage = when (attackId) {
                    1 -> (baseDamage * 0.75f).toInt()
                    2 -> (baseDamage * 1.35f).toInt()
                    else -> baseDamage
                }
            )
            processedNewAction = true
        }

        if (next.isBossDefeated && next.status != RoomStatus.COMPLETED) {
            next = next.copy(status = RoomStatus.COMPLETED)
            processedNewAction = true
        }

        if (next != lastSyncedMeta && (processedNewAction || now - lastHostSyncMs > 220L)) {
            next = next.copy(updatedAt = now)
            lastSyncedMeta = next
            lastHostSyncMs = now
            networkScope.launch {
                repository.updateHostMeta(roomCode, next)
            }
        }
    }

    private fun applyHostAction(kind: ActionKind, target: Int, meta: RoomMeta) {
        val updated = applyActionToMeta(kind, target, meta).copy(updatedAt = System.currentTimeMillis())
        lastSyncedMeta = updated
        lastHostSyncMs = System.currentTimeMillis()
        networkScope.launch {
            repository.updateHostMeta(roomCode, updated)
        }
    }

    private fun applyActionToMeta(kind: ActionKind, target: Int, meta: RoomMeta): RoomMeta {
        return when (kind) {
            ActionKind.BRIDGE -> meta.copy(bridgeMask = meta.bridgeMask or (1 shl target.coerceIn(0, 2)))
            ActionKind.CALM -> meta.copy(calmMask = meta.calmMask or (1 shl target.coerceIn(0, 0)))
            ActionKind.PUZZLE -> meta.copy(calmMask = meta.calmMask or (1 shl (target.coerceIn(0, 0) + 1)))
            ActionKind.CRYSTAL -> {
                if (target in 0..3) {
                    val lit = meta.crystalMask or (1 shl target)
                    val allLit = (lit and 0b1111) == 0b1111
                    if (allLit && meta.bossWave == 0) {
                        val hp = bossHpForWave(1)
                        val bossArena = IslandWorldData.bossArena
                        meta.copy(
                            crystalMask = lit,
                            bossWave = 1,
                            bossMaxHp = hp,
                            bossHp = hp,
                            bossX = bossArena.centerX,
                            bossZ = bossArena.centerZ,
                            status = RoomStatus.PLAYING
                        )
                    } else {
                        meta.copy(crystalMask = lit)
                    }
                } else {
                    meta
                }
            }
            ActionKind.ATTACK -> {
                if (meta.isBossActive) {
                    val remaining = (meta.bossHp - target.coerceIn(1, 250)).coerceAtLeast(0)
                    meta.copy(
                        bossHp = remaining,
                        status = if (remaining == 0) RoomStatus.COMPLETED else RoomStatus.PLAYING
                    )
                } else {
                    meta
                }
            }
            ActionKind.PLATE -> meta
        }
    }

    private fun updateBossInstance(dt: Float, meta: RoomMeta) {
        if (!meta.isBossActive && !meta.isBossDefeated) return
        val bossVisual = BossVisual.forWave(meta.bossWave, IslandWorldData.activeMap.id)
        if (bossInstance == null || bossModelPath != bossVisual.modelPath) {
            val loaded = assetLoader.loadBossOrFallback(meta.bossWave, IslandWorldData.activeMap.id)
            val created = ModelInstance(loaded.model)
            bossIsGltf = loaded.isGltf
            bossInstance = created
            bossModelPath = bossVisual.modelPath
            bossAnimName = ""
            bossAnimController = if (loaded.isGltf && loaded.model.animations.size > 0) {
                AnimationController(created).apply {
                    allowSameAnimation = true
                    setAnimation("Idle", -1)
                }
            } else {
                null
            }
            playerShadowModel?.let { sModel ->
                bossShadowInstance = ModelInstance(sModel)
            }
        }
        val inst = bossInstance ?: return

        val alpha = (dt * 6f).coerceIn(0f, 1f)
        val dx = meta.bossX - bossRenderX
        val dz = meta.bossZ - bossRenderZ
        val moving = hypot(dx, dz) > 0.08f
        bossRenderX += dx * alpha
        bossRenderZ += dz * alpha
        if (moving) {
            bossRenderYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        } else {
            bossRenderYaw = Math.toDegrees(
                atan2((localPos.x - bossRenderX).toDouble(), (localPos.z - bossRenderZ).toDouble())
            ).toFloat()
        }

        bossAnimController?.let { ctrl ->
            val desired = when {
                meta.isBossDefeated -> "Death"
                bossAttackAnimTimer > 0f -> bossAttackAnimationClip(meta.bossAttackId, bossVisual, inst.model)
                moving -> "Run"
                else -> "Idle"
            }
            if (bossAnimName != desired) {
                val clip = availableAnimation(inst.model, desired, "Walk", "Walking_A", "Idle")
                val loops = if (meta.isBossDefeated || bossAttackAnimTimer > 0f) 1 else -1
                runCatching {
                    ctrl.animate(clip, loops, 1.0f, null, 0.16f)
                    bossAnimName = desired
                }
            }
            ctrl.update(dt)
        }

        val scale = if (bossIsGltf) 2.15f else 1.85f
        inst.transform.idt()
        inst.transform.setToTranslation(bossRenderX, 0f, bossRenderZ)
        inst.transform.rotate(Vector3.Y, bossRenderYaw)
        inst.transform.scale(scale, scale, scale)

        bossShadowInstance?.transform?.apply {
            idt()
            setToTranslation(bossRenderX, 0.06f, bossRenderZ)
            scale(2.4f, 1f, 2.4f)
        }
    }

    private fun bossAttackAnimationClip(attackId: Int, visual: BossVisual, model: Model): String {
        val preferred = when {
            visual.modelPath.endsWith("/Wizard.glb") ||
                visual.modelPath.endsWith("/Cleric.glb") -> listOf("Spell1", "Staff_Attack", "Attack", "Punch")
            visual.modelPath.endsWith("/Rogue.glb") -> listOf("Dagger_Attack", "Attack", "Punch")
            visual.modelPath.contains("/q-toonshooter-b-") ->
                if (attackId == 2) listOf("Weapon", "Punch") else listOf("Punch", "Weapon")
            attackId == 1 -> listOf("Sword_Attack", "Attack", "Punch")
            else -> listOf("Sword_Attack", "Attack", "Punch")
        }
        return availableAnimation(model, *preferred.toTypedArray(), "Idle")
    }

    private fun availableAnimation(model: Model, vararg candidates: String): String =
        candidates.firstOrNull { model.getAnimation(it) != null }
            ?: model.animations.firstOrNull()?.id
            ?: "Idle"

    private fun updateInterpolatedPlayers(
        dt: Float,
        snapshot: RoomSnapshot?,
        selfState: PlayerNetState,
        meta: RoomMeta
    ) {
        val playersMap = playersRenderScratch
        playersMap.clear()
        playersMap.putAll(snapshot?.players.orEmpty())
        playersMap[selfUid] = selfState

        val activeUids = playersMap.keys
        val playerIterator = playerInstances.keys.iterator()
        while (playerIterator.hasNext()) {
            val deadUid = playerIterator.next()
            if (deadUid !in activeUids) {
                playerIterator.remove()
                playerAvatarIds.remove(deadUid)
                playerIsGltf.remove(deadUid)
                playerAnimControllers.remove(deadUid)
                playerAnimNames.remove(deadUid)
                playerShadowInstances.remove(deadUid)
                interpolatedPlayers.remove(deadUid)
                companionInstances.remove(deadUid)
            }
        }

        playersMap.forEach { (uid, target) ->
            val current = interpolatedPlayers[uid] ?: InterpolatedPlayer(
                target = target,
                x = target.x,
                y = target.y,
                z = target.z,
                yaw = target.yaw
            )
            current.target = target
            val alpha = if (uid == selfUid) 1f else (dt * 10f).coerceIn(0f, 1f)
            val ix = current.x + (target.x - current.x) * alpha
            val iz = current.z + (target.z - current.z) * alpha
            val iyaw = if (uid == selfUid) target.yaw else lerpAngle(current.yaw, target.yaw, alpha)

            val style = AvatarStyle.byId(target.avatar)
            val needRebuild = playerInstances[uid] == null || playerAvatarIds[uid] != style.id
            val instance = if (needRebuild) {
                val loaded = assetLoader.loadCharacterOrFallback(style)
                val inst = ModelInstance(loaded.model)
                playerInstances[uid] = inst
                playerAvatarIds[uid] = style.id
                playerIsGltf[uid] = loaded.isGltf
                val ctrl = if (loaded.isGltf && loaded.model.animations.size > 0) {
                    AnimationController(inst).apply {
                        allowSameAnimation = true
                        setAnimation("Idle", -1)
                    }
                } else {
                    null
                }
                playerAnimControllers[uid] = ctrl
                playerAnimNames[uid] = "Idle"
                inst
            } else {
                playerInstances.getValue(uid)
            }

            val isGltf = playerIsGltf[uid] == true
            val bob = if (isGltf) {
                0f
            } else if (target.moving) {
                abs(sin(elapsed * 11f)) * 0.14f
            } else {
                sin(elapsed * 2.4f) * 0.03f
            }

            current.x = ix
            current.y = bob
            current.z = iz
            current.yaw = iyaw
            interpolatedPlayers[uid] = current

            // Map game actions onto each rig's own animation clip names.
            playerAnimControllers[uid]?.let { ctrl ->
                val isLocal = uid == selfUid
                val desiredAnim = when {
                    isLocal && selfDeathAnimTimer > 0f -> "Death"
                    isLocal && selfAttackAnimTimer > 0f -> "Attack"
                    isLocal && selfHitAnimTimer > 0f -> "Hit"
                    target.moving -> "Running_A"
                    else -> "Idle"
                }
                if (playerAnimNames[uid] != desiredAnim) {
                    val clipName = when {
                        desiredAnim == "Death" -> availableAnimation(instance.model, "Death", "Death_A", "Idle")
                        desiredAnim == "Attack" -> availableAnimation(
                            instance.model,
                            "Sword_Attack",
                            "Dagger_Attack",
                            "Staff_Attack",
                            "Bow_Attack_Draw",
                            "Spell1",
                            "Attack",
                            "Punch",
                            "Weapon",
                            "Idle"
                        )
                        desiredAnim == "Hit" -> availableAnimation(
                            instance.model,
                            "RecieveHit",
                            "HitReact",
                            "Hit_A",
                            "Hit",
                            "Idle"
                        )
                        desiredAnim == "Running_A" -> availableAnimation(instance.model, "Run", "Running_A", "Walk", "Walking_A", "Idle")
                        else -> "Idle"
                    }
                    runCatching {
                        val loopCount = if (desiredAnim in setOf("Attack", "Hit", "Death")) 1 else -1
                        ctrl.animate(clipName, loopCount, 1.0f, null, 0.12f)
                        playerAnimNames[uid] = desiredAnim
                    }
                }
                ctrl.update(dt)
            }

            instance.transform.idt()
            instance.transform.setToTranslation(ix, bob, iz)
            instance.transform.rotate(Vector3.Y, iyaw)
            if (isGltf) {
                instance.transform.scale(1.08f, 1.08f, 1.08f)
            }

            playerShadowModel?.let { sModel ->
                val sh = playerShadowInstances.getOrPut(uid) { ModelInstance(sModel) }
                sh.transform.setToTranslation(ix, 0.05f, iz)
            }

            if ((meta.calmMask and 0b001) != 0) {
                val companionModel = calmCreatureInstances[0]?.model
                if (companionModel != null) {
                    val companion = companionInstances.getOrPut(uid) { ModelInstance(companionModel) }
                    val yawRadians = Math.toRadians(iyaw.toDouble())
                    val companionX = ix - sin(yawRadians).toFloat() * 2.0f
                    val companionZ = iz - cos(yawRadians).toFloat() * 2.0f
                    companion.transform.idt()
                    companion.transform.setToTranslation(
                        companionX,
                        abs(sin(elapsed * 3f + uid.hashCode() * 0.01f)) * 0.08f,
                        companionZ
                    )
                    companion.transform.rotate(Vector3.Y, iyaw)
                    companion.transform.scale(0.62f, 0.62f, 0.62f)
                }
            }
        }
    }

    private fun updateAnimations(dt: Float, meta: RoomMeta) {
        cloudInstances.forEachIndexed { idx, (inst, base) ->
            val dx = sin(elapsed * 0.11f + idx * 1.4f) * 3.0f
            val dy = cos(elapsed * 0.22f + idx) * 0.4f
            inst.transform.setToTranslation(base.x + dx, base.y + dy, base.z)
        }

        // Gentle wave bobbing and rolling for coastal sailboats
        sailboatInstances.forEach { sb ->
            val bobY = OceanWaterShader.OCEAN_Y_LEVEL - 0.10f + sin(elapsed * 1.45f + sb.phase) * 0.12f
            val roll = sin(elapsed * 1.1f + sb.phase) * 3.8f
            val pitch = cos(elapsed * 0.9f + sb.phase * 1.3f) * 2.2f
            sb.instance.transform.apply {
                idt()
                setToTranslation(sb.baseX, bobY, sb.baseZ)
                rotate(Vector3.Y, sb.baseYaw)
                rotate(Vector3.Z, roll)
                rotate(Vector3.X, pitch)
            }
        }

        // Gracefully orbiting seagulls with gentle flapping silhouette
        seagullInstances.forEach { sg ->
            val angle = elapsed * sg.speed + sg.phase
            val gx = cos(angle) * sg.radius
            val gz = sin(angle) * sg.radius
            val gy = sg.height + sin(elapsed * 1.2f + sg.phase) * 0.9f
            val yawDeg = Math.toDegrees(atan2(-sin(angle).toDouble(), cos(angle).toDouble())).toFloat()
            val flapScaleY = 0.85f + sin(elapsed * 5.2f + sg.phase * 2f) * 0.65f
            sg.instance.transform.apply {
                idt()
                setToTranslation(gx, gy, gz)
                rotate(Vector3.Y, yawDeg)
                rotate(Vector3.Z, 12f)
                scale(1.1f, flapScaleY, 1.1f)
            }
        }

        val targetGateY = if (meta.gateOpen) -2.8f else 2.2f
        val currentDoorPos = Vector3()
        sunGateDoorInstance.transform.getTranslation(currentDoorPos)
        val newY = currentDoorPos.y + (targetGateY - currentDoorPos.y) * (dt * 4f).coerceIn(0f, 1f)
        sunGateDoorInstance.transform.setToTranslation(0f, newY, IslandWorldData.GATE_Z)

        IslandWorldData.crystals.forEach { c ->
            val lit = (meta.crystalMask and (1 shl c.id)) != 0
            val bob = if (lit) sin(elapsed * 2.8f + c.id) * 0.24f else 0f
            val rot = if (lit) (elapsed * 52f) % 360f else (elapsed * 10f) % 360f
            val inst = if (lit) litCrystalInstances[c.id] else unlitCrystalInstances[c.id]
            inst?.transform?.apply {
                idt()
                setToTranslation(c.x, bob, c.z)
                rotate(Vector3.Y, rot)
            }
        }

        IslandWorldData.creatures.forEach { cr ->
            val calm = (meta.calmMask and (1 shl cr.id)) != 0
            val hop = if (calm) abs(sin(elapsed * 2.0f)) * 0.16f else abs(sin(elapsed * 6.5f)) * 0.34f
            val inst = if (calm) calmCreatureInstances[cr.id] else grumpyCreatureInstances[cr.id]
            inst?.transform?.apply {
                idt()
                setToTranslation(cr.x, hop, cr.z)
                rotate(Vector3.Y, sin(elapsed * 1.4f) * 18f)
            }
        }
    }

    private fun updateCamera(dt: Float, meta: RoomMeta) {
        val camYawRad = Math.toRadians(inputState.cameraYawOffset.toDouble())
        val dist = if (meta.isAllCrystalsLit) 24.0f else 15.0f
        val height = if (meta.isAllCrystalsLit) 14.5f else 9.4f
        val targetX = localPos.x - sin(camYawRad).toFloat() * dist
        val targetZ = localPos.z + cos(camYawRad).toFloat() * dist
        val lookAhead = 3.2f
        val smooth = (dt * 7.2f).coerceIn(0f, 1f)
        camera.position.x += (targetX - camera.position.x) * smooth
        camera.position.y += (height - camera.position.y) * smooth
        camera.position.z += (targetZ - camera.position.z) * smooth

        var sx = 0f
        var sy = 0f
        if (shakeTimer > 0f) {
            sx = (Random.nextFloat() - 0.5f) * shakeIntensity
            sy = (Random.nextFloat() - 0.5f) * shakeIntensity
        }
        camera.lookAt(
            localPos.x + sin(camYawRad).toFloat() * lookAhead + sx,
            1.4f + sy,
            localPos.z - cos(camYawRad).toFloat() * lookAhead
        )
        camera.up.set(Vector3.Y)
        camera.update()
    }

    private fun buildProjectedBubbles(): List<FloatingBubble> {
        val now = System.currentTimeMillis()
        val w = Gdx.graphics.width.toFloat().coerceAtLeast(1f)
        val h = Gdx.graphics.height.toFloat().coerceAtLeast(1f)
        return interpolatedPlayers.values.mapNotNull { p ->
            projectedPos.set(p.x, p.y + 2.95f, p.z)
            camera.project(projectedPos)
            if (projectedPos.z < 0f || projectedPos.z > 1f) return@mapNotNull null
            val nx = projectedPos.x / w
            val ny = 1f - (projectedPos.y / h)
            if (nx !in -0.1f..1.1f || ny !in -0.1f..1.1f) return@mapNotNull null
            val target = p.target
            val recentEmote = if (now - target.emoteTs < 4500L) PresetEmote.byId(target.emoteId) else null
            FloatingBubble(
                uid = target.uid,
                name = target.name,
                roleEmoji = target.currentRole.emoji,
                emote = recentEmote,
                screenX = nx,
                screenY = ny,
                isSelf = target.uid == selfUid
            )
        }
    }

    private fun buildBossScreenMarker(meta: RoomMeta): BossScreenMarker? {
        if (!meta.isBossActive || Gdx.graphics.width <= 0 || Gdx.graphics.height <= 0) return null

        projectedPos.set(bossRenderX, 4.1f, bossRenderZ)
        camera.project(projectedPos)

        val width = Gdx.graphics.width.toFloat()
        val height = Gdx.graphics.height.toFloat()
        val rawX = projectedPos.x / width
        val rawY = 1f - projectedPos.y / height
        val inFront = projectedPos.z in 0f..1f
        val bearing = Math.toDegrees(
            atan2(
                (bossRenderX - camera.position.x).toDouble(),
                (bossRenderZ - camera.position.z).toDouble()
            ) - atan2(camera.direction.x.toDouble(), camera.direction.z.toDouble())
        ).toFloat()
        val relativeBearing = ((bearing + 540f) % 360f) - 180f
        val onScreen = inFront && rawX in 0.05f..0.95f && rawY in 0.08f..0.92f

        return BossScreenMarker(
            screenX = if (inFront) rawX.coerceIn(0.06f, 0.94f) else {
                if (relativeBearing >= 0f) 0.9f else 0.1f
            },
            screenY = if (inFront) rawY.coerceIn(0.08f, 0.92f) else 0.12f,
            isOnScreen = onScreen,
            bearingDeg = relativeBearing,
            distance = hypot(bossRenderX - localPos.x, bossRenderZ - localPos.z)
        )
    }

    private fun renderMenuHeroPreview(dt: Float) {
        val targetAvatarId = AvatarStyle.normalizeId(inputState.previewAvatarId)
        val style = AvatarStyle.byId(targetAvatarId)
        val actionRequested = inputState.consumePreviewAction()

        // Rebuild cached preview instance only when the selected hero changes
        if (previewHeroInstance == null || previewAvatarId != style.id) {
            val loaded = assetLoader.loadCharacterOrFallback(style)
            val inst = ModelInstance(loaded.model)
            previewHeroInstance = inst
            previewHeroIsGltf = loaded.isGltf
            previewAvatarId = style.id
            previewAnimController = if (loaded.isGltf && loaded.model.animations.size > 0) {
                AnimationController(inst).apply {
                    allowSameAnimation = true
                }
            } else {
                null
            }
            previewPlayingAction = false
            playPreviewFlourishOrIdle(inst, preferAction = true)
        } else if (actionRequested) {
            previewHeroInstance?.let { playPreviewFlourishOrIdle(it, preferAction = true) }
        }

        val heroInst = previewHeroInstance ?: return
        previewAnimController?.let { ctrl ->
            if (previewPlayingAction) {
                previewAnimTimer -= dt
                if (previewAnimTimer <= 0f) {
                    previewPlayingAction = false
                    playPreviewFlourishOrIdle(heroInst, preferAction = false)
                }
            }
            runCatching { ctrl.update(dt) }
        }

        // Dynamic aspect-aware placement dead-center inside the MenuScreen left pane
        val w = previewCamera.viewportWidth.coerceAtLeast(1f)
        val h = previewCamera.viewportHeight.coerceAtLeast(1f)
        val aspect = w / h
        previewCamera.position.set(0f, 1.48f, 7.6f)
        previewCamera.lookAt(0f, 1.02f, 0f)
        previewCamera.up.set(Vector3.Y)
        previewCamera.update()

        val halfHeight = 7.6f * kotlin.math.tan(Math.toRadians(20.0)).toFloat()
        val halfWidth = halfHeight * aspect
        val heroX = -0.49f * halfWidth
        val baseY = -0.34f
        val heroYaw = 20f + sin(elapsed * 0.72f) * 26f
        val bobY = if (previewHeroIsGltf) 0f else sin(elapsed * 2.6f) * 0.05f

        previewPedestalInstance?.transform?.setToTranslation(heroX, baseY - 0.12f, 0f)
        previewRingInstance?.transform?.apply {
            idt()
            setToTranslation(heroX, baseY - 0.19f, 0f)
            rotate(Vector3.Y, (elapsed * 22f) % 360f)
        }
        // Tint pedestal glow ring to match selected hero's signature color
        previewRingInstance?.materials?.firstOrNull()?.let { mat ->
            val hex = style.bodyColorHex
            val r = ((hex shr 16) and 0xFF) / 255f
            val g = ((hex shr 8) and 0xFF) / 255f
            val b = (hex and 0xFF) / 255f
            mat.set(ColorAttribute.createDiffuse(r, g, b, 1f))
        }
        previewShadowInstance?.transform?.setToTranslation(heroX, baseY + 0.02f, 0f)

        heroInst.transform.apply {
            idt()
            setToTranslation(heroX, baseY + bobY, 0f)
            rotate(Vector3.Y, heroYaw)
            if (previewHeroIsGltf) {
                scale(1.12f, 1.12f, 1.12f)
            } else {
                scale(1.22f, 1.22f, 1.22f)
            }
        }

        // Clear depth buffer so the animated hero stands crisply in front of the live orbiting island
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        val batch = sceneManager.getBatch()
        batch.begin(previewCamera)
        previewPedestalInstance?.let { batch.render(it, previewEnvironment) }
        previewRingInstance?.let { batch.render(it, previewEnvironment) }
        previewShadowInstance?.let { batch.render(it, previewEnvironment) }
        batch.render(heroInst, previewEnvironment)
        batch.end()
    }

    private fun playPreviewFlourishOrIdle(inst: ModelInstance, preferAction: Boolean) {
        val ctrl = previewAnimController ?: return
        val candidates = if (preferAction) {
            listOf("Sword_Attack", "Staff_Attack", "Spell1", "Dagger_Attack", "Attack", "Run", "Idle")
        } else {
            listOf("Idle", "Walk", "Run")
        }
        val clip = candidates.firstOrNull { inst.model.getAnimation(it) != null } ?: return
        val isAction = preferAction && clip != "Idle"
        previewPlayingAction = isAction
        previewAnimTimer = if (isAction) 1.25f else 0f
        runCatching {
            ctrl.animate(clip, if (isAction) 1 else -1, 1.0f, null, 0.14f)
        }
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }

    override fun pause() {
        gameAudio?.pause()
    }

    override fun resume() {
        gameAudio?.resume()
    }

    override fun dispose() {
        gameAudio?.dispose()
        gameAudio = null
        networkScope.cancel()
        if (::assetLoader.isInitialized) assetLoader.dispose()
        if (::skyDome.isInitialized) skyDome.dispose()
        if (::oceanShader.isInitialized) oceanShader.dispose()
        if (::effects3D.isInitialized) effects3D.dispose()
        staticCache?.dispose()
        staticCache = null
        disposableModels.forEach { runCatching { it.dispose() } }
        disposableModels.clear()
        if (::textures.isInitialized) textures.dispose()
        if (::sceneManager.isInitialized) sceneManager.dispose()
        diffuseIbl?.dispose()
        diffuseIbl = null
        specularIbl?.dispose()
        specularIbl = null
        brdfLut?.dispose()
        brdfLut = null
    }
}
