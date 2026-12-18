package com.example.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.DirectionalShadowLight
import com.badlogic.gdx.graphics.g3d.environment.PointLight
import com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider
import com.badlogic.gdx.math.Vector3
import com.example.network.ActionKind
import com.example.network.AvatarStyle
import com.example.network.PlayerNetState
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoleDistributor
import com.example.network.RoomMeta
import com.example.network.RoomRepository
import com.example.network.RoomSnapshot
import com.example.network.RoomStatus
import com.example.world.AtmosphericSkyDome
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Upgraded Keşif Adası 3D engine featuring open-source libGDX rendering techniques:
 * - Real-time DirectionalShadowLight shadow mapping pass (DepthShaderProvider)
 * - Custom GLSL AtmosphericSkyDome gradient with golden sun disc & volumetric halo
 * - Custom GLSL OceanWaterShader with vertex waves, Fresnel sky reflection, sun glints & foam
 * - Distance atmospheric fog (ColorAttribute.Fog) + dynamic PointLights per lit crystal
 * - Effects3D particle bursts, vertical sky light beams, energy conduits, shockwave rings & camera shake
 * - Optional CC0 Kenney .glb loading via gdx-gltf
 */
class KesifAdasiGame(
    private var roomCode: String,
    private var selfUid: String,
    private var initialNickname: String,
    private var initialAvatarId: Int,
    private val repository: RoomRepository,
    private val inputState: GameInputState,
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
            optimisticBridgeMask = 0
            optimisticCalmMask = 0
            optimisticCrystalMask = 0
            optimisticUntilMs = 0L
            lastActionProcessedTs.clear()
            lastSyncedMeta = RoomMeta()
            inputState.setJoystick(0f, 0f)
        }
    }

    private lateinit var camera: PerspectiveCamera
    private lateinit var modelBatch: ModelBatch
    private lateinit var shadowBatch: ModelBatch
    private lateinit var environment: Environment
    private var shadowLight: DirectionalShadowLight? = null
    private lateinit var skyDome: AtmosphericSkyDome
    private lateinit var oceanShader: OceanWaterShader
    private lateinit var effects3D: Effects3D

    private lateinit var textures: ProceduralTextures
    private lateinit var factory: LowPolyModelFactory
    private lateinit var assetLoader: KenneyAssetLoader

    private val networkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Reusable static models & instances
    private val disposableModels = mutableListOf<Model>()
    private val staticInstances = mutableListOf<ModelInstance>()
    private val cloudInstances = mutableListOf<Pair<ModelInstance, Vector3>>()
    private val crystalPointLights = mutableMapOf<Int, PointLight>()

    private lateinit var sunGateDoorInstance: ModelInstance
    private lateinit var guideArrowInstance: ModelInstance
    private var guideArrowVisible: Boolean = false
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

    // Character models cached by avatar ID (0..7)
    private val avatarModels = mutableMapOf<Int, Model>()
    private val playerInstances = mutableMapOf<String, ModelInstance>()
    private val interpolatedPlayers = mutableMapOf<String, PlayerNetState>()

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

    // Short-lived optimistic masks so bridge/calm/puzzle/crystal taps respond instantaneously
    private var optimisticBridgeMask = 0
    private var optimisticCalmMask = 0
    private var optimisticCrystalMask = 0
    private var optimisticUntilMs = 0L

    private var lastActionProcessedTs = mutableMapOf<String, Long>()
    private var lastHostSyncMs = 0L
    private var lastSyncedMeta = RoomMeta()

    private val projectedPos = Vector3()
    private val shadowCenter = Vector3()

    override fun create() {
        camera = PerspectiveCamera(50f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat())
        camera.near = 1.0f
        camera.far = 280f

        modelBatch = ModelBatch()
        shadowBatch = ModelBatch(DepthShaderProvider())
        skyDome = AtmosphericSkyDome()
        oceanShader = OceanWaterShader()
        effects3D = Effects3D()

        environment = Environment().apply {
            set(ColorAttribute(ColorAttribute.AmbientLight, 0.44f, 0.50f, 0.60f, 1f))
            // Atmospheric horizon fog matching SkyDome
            set(ColorAttribute(ColorAttribute.Fog, 0.56f, 0.82f, 0.94f, 1f))
            // Cool sky bounce rim light
            add(DirectionalLight().set(0.34f, 0.54f, 0.78f, 0.65f, -0.35f, 0.68f))
            // Warm golden lantern point light in the central plaza
            add(PointLight().set(1.0f, 0.84f, 0.54f, 0f, 4.4f, 0f, 68f))
            // Warm beacon light atop the coastal lighthouse landmark
            add(
                PointLight().set(
                    1.0f, 0.90f, 0.58f,
                    IslandWorldData.LIGHTHOUSE_X, 11.4f, IslandWorldData.LIGHTHOUSE_Z, 55f
                )
            )
        }

        // Ultra-sharp 2048x2048 real-time shadow map covering the enlarged island
        try {
            @Suppress("DEPRECATION")
            val sl = DirectionalShadowLight(2048, 2048, 76f, 76f, 2f, 130f).apply {
                set(1.0f, 0.93f, 0.78f, -0.52f, -0.78f, -0.45f)
            }
            shadowLight = sl
            environment.add(sl)
            environment.shadowMap = sl
        } catch (t: Throwable) {
            try {
                @Suppress("DEPRECATION")
                val sl = DirectionalShadowLight(1024, 1024, 68f, 68f, 2f, 120f).apply {
                    set(1.0f, 0.93f, 0.78f, -0.52f, -0.78f, -0.45f)
                }
                shadowLight = sl
                environment.add(sl)
                environment.shadowMap = sl
            } catch (t2: Throwable) {
                Gdx.app.log("KesifAdasi", "Shadow map fallback to directional light: ${t2.message}")
                environment.add(DirectionalLight().set(1.0f, 0.93f, 0.78f, -0.52f, -0.78f, -0.45f))
            }
        }

        textures = ProceduralTextures()
        factory = LowPolyModelFactory(textures)
        assetLoader = KenneyAssetLoader(factory)

        buildWorldModels()
        Gdx.app.log("KesifAdasi", "3D world + procedural textures + 2K shadows + ocean shader initialized")
    }

    private fun track(model: Model): Model {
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

        // Iconic coastal lighthouse landmark on NE corner of central hub
        staticInstances.add(
            ModelInstance(
                track(factory.createLighthouse()),
                IslandWorldData.LIGHTHOUSE_X,
                0f,
                IslandWorldData.LIGHTHOUSE_Z
            )
        )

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

        // Layered pine trees, mossy boulders, ancient ruin pillars & flower bushes
        val treeModel = track(assetLoader.loadTreeOrFallback())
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

        // Distant scenic sea-stacks framing the lagoon horizon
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

        // 4 Crystal shrines + dynamic PointLights that switch on when ignited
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
            val r = ((c.colorHex shr 16) and 0xFF) / 255f
            val g = ((c.colorHex shr 8) and 0xFF) / 255f
            val b = (c.colorHex and 0xFF) / 255f
            val pl = PointLight().set(r, g, b, c.x, 3.4f, c.z, 0f)
            crystalPointLights[c.id] = pl
            environment.add(pl)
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
    }

    override fun resize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            camera.viewportWidth = width.toFloat()
            camera.viewportHeight = height.toFloat()
            camera.update()
        }
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime.coerceAtMost(0.05f)
        elapsed += dt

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
                shadowFocus = Vector3.Zero,
                includePlayers = false
            )
            return
        }

        if (dashTimer > 0f) dashTimer = (dashTimer - dt).coerceAtLeast(0f)
        if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)

        val snapshot = inputState.peekRoomSnapshot()
        val nowMs = System.currentTimeMillis()
        if (nowMs > optimisticUntilMs) {
            optimisticBridgeMask = 0
            optimisticCalmMask = 0
            optimisticCrystalMask = 0
        }
        val rawMeta = snapshot?.meta ?: lastSyncedMeta
        val meta = rawMeta.copy(
            bridgeMask = rawMeta.bridgeMask or optimisticBridgeMask,
            calmMask = rawMeta.calmMask or optimisticCalmMask,
            crystalMask = rawMeta.crystalMask or optimisticCrystalMask
        )
        val isHost = meta.hostUid.isEmpty() || meta.hostUid == selfUid
        val selfRemote = snapshot?.players?.get(selfUid)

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
        if (dashTimer > 0f && localMoving) {
            effects3D.spawnSprintTrail(localPos.x, localPos.y, localPos.z, 0xFFFFB703, dt)
        } else if (localMoving) {
            effects3D.spawnSprintTrail(localPos.x, localPos.y, localPos.z, 0xFFCBD5E1, dt * 0.45f)
        }

        // 2. Process interact button press
        val selfStateNow = (selfRemote ?: PlayerNetState(uid = selfUid, name = initialNickname, avatar = initialAvatarId)).copy(
            x = localPos.x,
            y = localPos.y,
            z = localPos.z,
            yaw = localYaw,
            roleMask = effectiveRoleMask,
            activeRole = activeRole.id,
            moving = localMoving
        )
        val prompt = IslandWorldData.findNearestInteractable(selfStateNow, meta)
        if (inputState.consumeAction()) {
            idleHintTimer = 0f
            if (prompt.canPerform) {
                if (prompt.targetId == 9) {
                    dashTimer = 2.6f
                    effects3D.spawnBurst(localPos.x, 0.8f, localPos.z, 0xFFFFB703, count = 14, speed = 4.2f)
                } else {
                    // Instant optimistic visual + collision update so actions feel crisp on every device
                    val optUpdated = applyActionToMeta(prompt.kind, prompt.targetId, meta)
                    optimisticBridgeMask = optimisticBridgeMask or optUpdated.bridgeMask
                    optimisticCalmMask = optimisticCalmMask or optUpdated.calmMask
                    optimisticCrystalMask = optimisticCrystalMask or optUpdated.crystalMask
                    optimisticUntilMs = System.currentTimeMillis() + 2500L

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

        // 3. Host-authoritative simulation
        if (isHost && snapshot != null && snapshot.meta.status == RoomStatus.PLAYING) {
            runHostLogic(snapshot, meta)
        }

        // 4. Trigger 3D bursts & camera shake on world state transitions (for ALL players!)
        triggerTransitionEffects(meta)

        // 5. Update players, lighting, particles, animations & camera
        updateInterpolatedPlayers(dt, snapshot, selfStateNow)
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

        // 6. Multi-pass 3D render (Shadows -> SkyDome -> Shaded World -> Ocean Shader -> Particle Beams)
        renderWorldPasses(meta = meta, shadowFocus = localPos, includePlayers = true)

        // 7. Throttled HUD snapshot push (~15 Hz)
        hudPushTimer += dt
        if (hudPushTimer >= 0.065f) {
            hudPushTimer = 0f
            val bubbles = buildProjectedBubbles()
            val showHint = idleHintTimer > 5f || prompt.helperHintTr != null || meta.litCrystalCount == 0
            val hintMsg = prompt.helperHintTr ?: IslandWorldData.hintTextById(meta.activeHintId, meta)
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
                    isCompleted = meta.status == RoomStatus.COMPLETED || meta.isAllCrystalsLit,
                    floatingBubbles = bubbles,
                    dashActive = dashTimer > 0f,
                    metaSnapshot = meta,
                    guideAngleDeg = guideAngleDeg,
                    guideTargetEmoji = guideTarget?.emoji ?: "✨",
                    guideColorHex = guideTarget?.colorHex ?: 0xFFFFCA3A,
                    guideDistance = guideDist
                )
            )
        }
    }

    private fun renderWorldPasses(meta: RoomMeta, shadowFocus: Vector3, includePlayers: Boolean) {
        // Pass 1: Real-time directional shadow map pass
        shadowLight?.let { sl ->
            shadowCenter.set(shadowFocus.x, 0f, shadowFocus.z)
            sl.begin(shadowCenter, camera.direction)
            shadowBatch.begin(sl.camera)
            renderGeometry(shadowBatch, meta, includePlayers, withEnvironment = false)
            shadowBatch.end()
            sl.end()
        }

        // Pass 2: Main viewport clear + atmospheric sky dome
        Gdx.gl.glViewport(0, 0, Gdx.graphics.width, Gdx.graphics.height)
        Gdx.gl.glClearColor(0.56f, 0.82f, 0.94f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        skyDome.render(camera, elapsed)

        // Pass 3: Lit, shadowed, fogged solid 3D world geometry
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        modelBatch.begin(camera)
        renderGeometry(modelBatch, meta, includePlayers, withEnvironment = true)
        if (includePlayers && guideArrowVisible) {
            modelBatch.render(guideArrowInstance, environment)
        }
        cloudInstances.forEach { (inst, _) -> modelBatch.render(inst, environment) }
        modelBatch.end()

        // Pass 4: Custom GLSL animated ocean waves (depth-read only so water never floods terrain)
        oceanShader.render(camera, elapsed)

        // Pass 5: Additive 3D particles, shockwaves, sky light beams & conduits
        Gdx.gl.glDepthMask(false)
        modelBatch.begin(camera)
        effects3D.render(modelBatch, meta.crystalMask, elapsed)
        modelBatch.end()
        Gdx.gl.glDepthMask(true)
    }

    private fun renderGeometry(
        batch: ModelBatch,
        meta: RoomMeta,
        includePlayers: Boolean,
        withEnvironment: Boolean
    ) {
        val env = if (withEnvironment) environment else null
        staticInstances.forEach { batch.render(it, env) }

        IslandWorldData.bridges.forEach { b ->
            val built = (meta.bridgeMask and (1 shl b.id)) != 0
            val inst = if (built) builtBridgeInstances[b.id] else ghostBridgeInstances[b.id]
            if (inst != null && (withEnvironment || built)) batch.render(inst, env)
        }

        batch.render(if (meta.plateA) plateAOn else plateAOff, env)
        batch.render(if (meta.plateB) plateBOn else plateBOff, env)
        if (!meta.gateOpen || sunGateDoorInstance.transform.getTranslation(projectedPos).y > -2.0f) {
            batch.render(sunGateDoorInstance, env)
        }

        IslandWorldData.creatures.forEach { cr ->
            val calm = (meta.calmMask and (1 shl cr.id)) != 0
            val inst = if (calm) calmCreatureInstances[cr.id] else grumpyCreatureInstances[cr.id]
            if (inst != null) batch.render(inst, env)
        }

        IslandWorldData.puzzles.forEach { pz ->
            val solved = (meta.calmMask and (1 shl (pz.id + 1))) != 0
            val inst = if (solved) solvedPuzzleInstances[pz.id] else unsolvedPuzzleInstances[pz.id]
            if (inst != null) batch.render(inst, env)
        }

        IslandWorldData.crystals.forEach { c ->
            val lit = (meta.crystalMask and (1 shl c.id)) != 0
            val inst = if (lit) litCrystalInstances[c.id] else unlitCrystalInstances[c.id]
            if (inst != null) batch.render(inst, env)
        }

        if (includePlayers) {
            playerInstances.values.forEach { batch.render(it, env) }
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
            effects3D.spawnBurst(0f, 1.8f, IslandWorldData.GATE_Z, 0xFFFFCA3A, count = 38, speed = 7.5f)
            triggerCameraShake(0.45f, 0.48f)
        }
        prevBridgeMask = meta.bridgeMask
        prevCalmMask = meta.calmMask
        prevCrystalMask = meta.crystalMask
        prevGateOpen = meta.gateOpen
    }

    private fun triggerCameraShake(duration: Float, intensity: Float) {
        shakeTimer = duration
        shakeIntensity = intensity
    }

    private fun updateCrystalLights(crystalMask: Int, elapsed: Float) {
        IslandWorldData.crystals.forEach { c ->
            val pl = crystalPointLights[c.id] ?: return@forEach
            val lit = (crystalMask and (1 shl c.id)) != 0
            pl.intensity = if (lit) {
                48f + sin(elapsed * 3.2f + c.id) * 12f
            } else {
                0f
            }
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
        if (mag > 0.05f) {
            idleHintTimer = 0f
            localMoving = true
            val baseSpeed = when {
                dashTimer > 0f -> 11.5f
                else -> 7.8f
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

    private fun runHostLogic(snapshot: RoomSnapshot, currentMeta: RoomMeta) {
        var next = currentMeta
        val now = System.currentTimeMillis()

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
            plateA = onA,
            plateB = onB,
            plateLockUntil = lockUntil,
            gateOpen = gateNowOpen
        )

        if (next.isAllCrystalsLit && next.status != RoomStatus.COMPLETED) {
            next = next.copy(status = RoomStatus.COMPLETED)
        }

        if (next != lastSyncedMeta && (processedNewAction || now - lastHostSyncMs > 180L)) {
            lastSyncedMeta = next
            lastHostSyncMs = now
            networkScope.launch {
                repository.updateHostMeta(roomCode, next)
            }
        }
    }

    private fun applyHostAction(kind: ActionKind, target: Int, meta: RoomMeta) {
        val updated = applyActionToMeta(kind, target, meta)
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
                    val completed = (lit and 0b1111) == 0b1111
                    meta.copy(
                        crystalMask = lit,
                        status = if (completed) RoomStatus.COMPLETED else meta.status
                    )
                } else {
                    meta
                }
            }
            ActionKind.PLATE -> meta
        }
    }

    private fun updateInterpolatedPlayers(
        dt: Float,
        snapshot: RoomSnapshot?,
        selfState: PlayerNetState
    ) {
        val playersMap = snapshot?.players?.toMutableMap() ?: mutableMapOf()
        playersMap[selfUid] = selfState

        val activeUids = playersMap.keys
        playerInstances.keys.filter { it !in activeUids }.forEach { deadUid ->
            playerInstances.remove(deadUid)
            interpolatedPlayers.remove(deadUid)
        }

        playersMap.forEach { (uid, target) ->
            val current = interpolatedPlayers[uid] ?: target
            val alpha = if (uid == selfUid) 1f else (dt * 10f).coerceIn(0f, 1f)
            val ix = current.x + (target.x - current.x) * alpha
            val iz = current.z + (target.z - current.z) * alpha
            val iyaw = if (uid == selfUid) target.yaw else lerpAngle(current.yaw, target.yaw, alpha)
            val bob = if (target.moving) abs(sin(elapsed * 11f)) * 0.14f else sin(elapsed * 2.4f) * 0.03f

            val updated = target.copy(x = ix, y = bob, z = iz, yaw = iyaw)
            interpolatedPlayers[uid] = updated

            val instance = playerInstances.getOrPut(uid) {
                val style = AvatarStyle.byId(target.avatar)
                val model = avatarModels.getOrPut(style.id) {
                    track(factory.createCharacter(style.bodyColorHex, style.hatColorHex))
                }
                ModelInstance(model)
            }
            instance.transform.idt()
            instance.transform.setToTranslation(ix, bob, iz)
            instance.transform.rotate(Vector3.Y, iyaw)
        }
    }

    private fun updateAnimations(dt: Float, meta: RoomMeta) {
        cloudInstances.forEachIndexed { idx, (inst, base) ->
            val dx = sin(elapsed * 0.11f + idx * 1.4f) * 3.0f
            val dy = cos(elapsed * 0.22f + idx) * 0.4f
            inst.transform.setToTranslation(base.x + dx, base.y + dy, base.z)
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
        camera.lookAt(localPos.x + sx, 1.4f + sy, localPos.z)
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
            val recentEmote = if (now - p.emoteTs < 4500L) PresetEmote.byId(p.emoteId) else null
            FloatingBubble(
                uid = p.uid,
                name = p.name,
                roleEmoji = p.currentRole.emoji,
                emote = recentEmote,
                screenX = nx,
                screenY = ny,
                isSelf = p.uid == selfUid
            )
        }
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }

    override fun dispose() {
        networkScope.cancel()
        assetLoader.dispose()
        skyDome.dispose()
        oceanShader.dispose()
        effects3D.dispose()
        shadowLight?.dispose()
        disposableModels.forEach { runCatching { it.dispose() } }
        disposableModels.clear()
        if (::textures.isInitialized) textures.dispose()
        if (::modelBatch.isInitialized) modelBatch.dispose()
        if (::shadowBatch.isInitialized) shadowBatch.dispose()
    }
}
