package com.example.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.example.world.IslandWorldData
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute
import net.mgsx.gltf.scene3d.scene.SceneManager
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-impact real-time 3D particle & volumetric beam system:
 * - Floating sun motes / fireflies around the island
 * - Rising crystal embers & vertical translucent sky beams on lit crystals
 * - Luminous energy conduits connecting lit crystal islands straight to the central beacon
 * - Action burst explosions (bridge wood/gold sparks, healing aura, arcane rune shockwave, sprint dust)
 */
class Effects3D {

    private data class Particle(
        val instance: ModelInstance,
        val pos: Vector3,
        val vel: Vector3,
        var life: Float,
        val maxLife: Float,
        val startScale: Float,
        val endScale: Float,
        val gravity: Float,
        val spinSpeed: Float,
        var rotY: Float = 0f
    )

    private data class WarningRing(
        val instance: ModelInstance,
        val radius: Float,
        var age: Float,
        val duration: Float
    )

    private data class WarningBeam(
        val instance: ModelInstance,
        val x: Float,
        val z: Float,
        var age: Float,
        val duration: Float
    )

    private data class Shockwave(
        val instance: ModelInstance,
        val x: Float,
        val z: Float,
        var age: Float,
        val duration: Float,
        val startRadius: Float,
        val endRadius: Float,
        val baseY: Float,
        val rise: Float,
        val opacity: Float
    )

    private val builder = ModelBuilder()
    private val attrs = VertexAttributes.Usage.Position.toLong()
    private val models = mutableListOf<Model>()
    private val particles = mutableListOf<Particle>()

    private val sparkModel: Model
    private val ringModel: Model
    private val warningModel: Model
    private val bossWarningModels: List<Model>
    private val heroShieldModel: Model
    private val targetLockModel: Model
    private val beamModels = mutableMapOf<Int, ModelInstance>()
    private val conduitModels = mutableMapOf<Int, ModelInstance>()
    private val fireflyInstances = mutableListOf<Triple<ModelInstance, Vector3, Float>>()
    private val shockwaves = mutableListOf<Shockwave>()
    private val warningRings = mutableListOf<WarningRing>()
    private val warningBeams = mutableListOf<WarningBeam>()

    private var ambientSpawnTimer = 0f
    private var trailTimer = 0f

    init {
        sparkModel = track(
            builder.createSphere(
                0.26f, 0.34f, 0.26f, 4, 2,
                Material(
                    ColorAttribute.createDiffuse(Color.WHITE),
                    ColorAttribute.createEmissive(Color.WHITE),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.92f)
                ),
                attrs
            )
        )

        ringModel = track(
            builder.createCylinder(
                1.0f, 0.08f, 1.0f, 20,
                Material(
                    ColorAttribute.createDiffuse(Color(0.95f, 0.9f, 0.4f, 0.7f)),
                    ColorAttribute.createEmissive(Color(1.0f, 0.85f, 0.35f, 1f)),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.65f)
                ),
                attrs
            )
        )

        warningModel = createWarningDisc(Color(1f, 0.12f, 0.08f, 0.32f), Color(1f, 0.12f, 0.08f, 0.62f))
        bossWarningModels = listOf(
            createWarningDisc(Color(1f, 0.12f, 0.08f, 0.34f), Color(1f, 0.12f, 0.08f, 0.72f)),
            createWarningDisc(Color(1f, 0.58f, 0.12f, 0.30f), Color(1f, 0.38f, 0.06f, 0.70f)),
            createWarningDisc(Color(0.68f, 0.24f, 1f, 0.30f), Color(0.55f, 0.12f, 1f, 0.72f))
        )
        heroShieldModel = createWarningDisc(Color(0.18f, 0.52f, 1f, 0.24f), Color(0.12f, 0.44f, 1f, 0.65f))
        targetLockModel = track(
            builder.createCylinder(
                0.9f, 4.8f, 0.9f, 12,
                Material(
                    ColorAttribute.createDiffuse(Color(0.68f, 0.24f, 1f, 0.18f)),
                    ColorAttribute.createEmissive(Color(0.55f, 0.12f, 1f, 0.62f)),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.34f)
                ),
                attrs
            )
        )

        // Vertical sky light beams & island-to-beacon energy conduits for each crystal
        IslandWorldData.crystals.forEach { c ->
            val col = hexToColor(c.colorHex)
            val beamModel = track(
                builder.createCylinder(
                    1.05f, 28f, 1.05f, 10,
                    Material(
                        ColorAttribute.createDiffuse(col),
                        ColorAttribute.createEmissive(col),
                        BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.22f)
                    ),
                    attrs
                )
            )
            beamModels[c.id] = ModelInstance(beamModel, c.x, 14f, c.z)

            val dist = hypot(c.x, c.z)
            val midX = c.x * 0.5f
            val midZ = c.z * 0.5f
            val angleDeg = Math.toDegrees(atan2(c.x.toDouble(), c.z.toDouble())).toFloat()
            val conduitModel = track(
                builder.createBox(
                    0.28f, 0.28f, dist,
                    Material(
                        ColorAttribute.createDiffuse(col),
                        ColorAttribute.createEmissive(col),
                        BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.55f)
                    ),
                    attrs
                )
            )
            val conduitInst = ModelInstance(conduitModel)
            conduitInst.transform.setToTranslation(midX, 2.2f, midZ)
            conduitInst.transform.rotate(Vector3.Y, angleDeg)
            conduitModels[c.id] = conduitInst
        }

        // Ambient drifting golden sun motes across the island
        val moteMat = Material(
            ColorAttribute.createDiffuse(Color(1f, 0.92f, 0.55f, 0.85f)),
            ColorAttribute.createEmissive(Color(1f, 0.82f, 0.35f, 1f)),
            BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE, 0.72f)
        )
        val moteModel = track(builder.createSphere(0.18f, 0.18f, 0.18f, 5, 4, moteMat, attrs))
        repeat(12) { i ->
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val radius = 3f + Random.nextFloat() * 24f
            val base = Vector3(cos(angle) * radius, 1.2f + Random.nextFloat() * 5.2f, sin(angle) * radius)
            fireflyInstances.add(Triple(ModelInstance(moteModel, base), base, Random.nextFloat() * 10f + i * 0.4f))
        }
    }

    private fun track(m: Model): Model {
        m.materials.forEach { material ->
            if (!material.has(PBRColorAttribute.BaseColorFactor)) {
                val diffuse = material.get(ColorAttribute.Diffuse) as? ColorAttribute
                material.set(PBRColorAttribute.createBaseColorFactor(diffuse?.color ?: Color.WHITE.cpy()))
            }
            if (!material.has(PBRFloatAttribute.Roughness)) {
                material.set(PBRFloatAttribute.createRoughness(0.82f))
            }
        }
        models.add(m)
        return m
    }

    private fun setDiffuseColor(material: Material, color: Color) {
        material.set(ColorAttribute.createDiffuse(color))
        material.set(PBRColorAttribute.createBaseColorFactor(color))
    }

    private fun createWarningDisc(diffuse: Color, emissive: Color): Model =
        track(
            builder.createCylinder(
                2f, 0.06f, 2f, 24,
                Material(
                    ColorAttribute.createDiffuse(diffuse),
                    ColorAttribute.createEmissive(emissive),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, diffuse.a)
                ),
                attrs
            )
        )

    private fun hexToColor(hex: Long): Color {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        return Color(r, g, b, 1f)
    }

    fun spawnBurst(
        x: Float,
        y: Float,
        z: Float,
        colorHex: Long,
        count: Int = 26,
        speed: Float = 6.5f,
        shockwaveRadius: Float = 9f,
        shockwaveDuration: Float = 0.75f
    ) {
        val col = hexToColor(colorHex)
        repeat(count) {
            if (particles.size >= MAX_PARTICLES) return@repeat
            val theta = Random.nextFloat() * 2f * PI.toFloat()
            val phi = Random.nextFloat() * PI.toFloat() * 0.65f
            val mag = speed * (0.45f + Random.nextFloat() * 0.85f)
            val vx = sin(phi) * cos(theta) * mag
            val vy = cos(phi) * mag + 2.4f
            val vz = sin(phi) * sin(theta) * mag
            val inst = ModelInstance(sparkModel)
            inst.materials.firstOrNull()?.apply {
                setDiffuseColor(this, col)
                set(ColorAttribute.createEmissive(col))
            }
            particles.add(
                Particle(
                    instance = inst,
                    pos = Vector3(x, y, z),
                    vel = Vector3(vx, vy, vz),
                    life = 0f,
                    maxLife = 0.7f + Random.nextFloat() * 0.65f,
                    startScale = 1.15f + Random.nextFloat() * 0.85f,
                    endScale = 0.05f,
                    gravity = 7.5f,
                    spinSpeed = 160f + Random.nextFloat() * 220f
                )
            )
        }
        spawnShockwave(x, z, colorHex, endRadius = shockwaveRadius, duration = shockwaveDuration)
    }

    fun spawnHitEffect(x: Float, y: Float, z: Float, colorHex: Long, critical: Boolean) {
        spawnBurst(
            x,
            y,
            z,
            if (critical) 0xFFFFD166 else colorHex,
            count = if (critical) 28 else 18,
            speed = if (critical) 7.8f else 5.8f,
            shockwaveRadius = if (critical) 6.4f else 4.6f,
            shockwaveDuration = if (critical) 0.62f else 0.44f
        )
        if (critical) {
            spawnShockwave(
                x, z, colorHex,
                startRadius = 0.55f,
                endRadius = 3.8f,
                duration = 0.42f,
                baseY = 0.32f,
                rise = 0.18f,
                opacity = 0.58f
            )
        }
    }

    fun spawnDeathEffect(x: Float, y: Float, z: Float, colorHex: Long) {
        spawnBurst(
            x, y, z, colorHex,
            count = 42,
            speed = 8.2f,
            shockwaveRadius = 11f,
            shockwaveDuration = 1.05f
        )
        spawnShockwave(
            x, z, 0xFFFFD166,
            startRadius = 0.45f,
            endRadius = 5.6f,
            duration = 0.72f,
            baseY = 0.2f,
            rise = 0.42f,
            opacity = 0.78f
        )
    }

    fun spawnBossDeath(x: Float, y: Float, z: Float) {
        spawnDeathEffect(x, y, z, 0xFFFF6B4A)
        spawnShockwave(
            x, z, 0xFF70E1A1,
            startRadius = 0.65f,
            endRadius = 8f,
            duration = 0.9f,
            baseY = 0.42f,
            rise = 0.3f,
            opacity = 0.66f
        )
    }

    private fun spawnShockwave(
        x: Float,
        z: Float,
        colorHex: Long,
        startRadius: Float = 0.55f,
        endRadius: Float,
        duration: Float,
        baseY: Float = 0.25f,
        rise: Float = 0.5f,
        opacity: Float = 0.72f
    ) {
        val ringInst = ModelInstance(ringModel)
        val color = hexToColor(colorHex)
        ringInst.materials.firstOrNull()?.apply {
            setDiffuseColor(this, color)
            set(ColorAttribute.createEmissive(color))
        }
        ringInst.transform.setToTranslation(x, baseY, z)
        shockwaves.add(
            Shockwave(
                instance = ringInst,
                x = x,
                z = z,
                age = 0f,
                duration = duration.coerceAtLeast(0.1f),
                startRadius = startRadius.coerceAtLeast(0.1f),
                endRadius = endRadius.coerceAtLeast(startRadius),
                baseY = baseY,
                rise = rise,
                opacity = opacity
            )
        )
    }

    fun spawnWarningCircle(x: Float, z: Float, radius: Float, duration: Float = 0.9f) {
        addWarningRing(warningModel, x, z, radius, duration)
    }

    fun spawnBossTelegraph(attackId: Int, x: Float, z: Float, radius: Float, duration: Float = 0.85f) {
        val model = bossWarningModels[attackId.coerceIn(0, bossWarningModels.lastIndex)]
        when (attackId) {
            1 -> {
                addWarningRing(model, x, z, radius * 0.5f, duration)
                addWarningRing(model, x, z, radius * 0.74f, duration)
                addWarningRing(model, x, z, radius, duration)
            }
            2 -> {
                addWarningRing(model, x, z, radius, duration)
                addWarningBeam(x, z, duration)
            }
            else -> addWarningRing(model, x, z, radius, duration)
        }
    }

    fun spawnBossImpact(attackId: Int, x: Float, z: Float) {
        val (color, count, speed) = when (attackId) {
            1 -> Triple(0xFFFFA52F, 46, 9.5f)
            2 -> Triple(0xFFB56BFF, 32, 8.2f)
            else -> Triple(0xFFFF493D, 38, 8.8f)
        }
        spawnBurst(x, if (attackId == 2) 1.5f else 0.85f, z, color, count, speed)
    }

    fun spawnHeroSkill(
        avatarId: Int,
        heroX: Float,
        heroZ: Float,
        bossX: Float,
        bossZ: Float,
        bodyColorHex: Long,
        hatColorHex: Long
    ) {
        spawnShockwave(
            bossX,
            bossZ,
            hatColorHex,
            startRadius = 0.7f,
            endRadius = 6.4f,
            duration = 0.62f,
            baseY = 0.2f,
            rise = 0.3f,
            opacity = 0.68f
        )
        when (avatarId) {
            0 -> {
                addWarningRing(heroShieldModel, heroX, heroZ, 3.2f, 0.72f)
                spawnBurst(heroX, 1.2f, heroZ, bodyColorHex, count = 28, speed = 5.8f)
                spawnBurst(bossX, 1.6f, bossZ, hatColorHex, count = 26, speed = 6.5f)
            }
            1 -> {
                addWarningRing(bossWarningModels[1], bossX, bossZ, 5.4f, 0.58f)
                addWarningRing(bossWarningModels[1], bossX, bossZ, 3.8f, 0.58f)
                spawnBurst(bossX, 0.65f, bossZ, 0xFFFF9F1C, count = 44, speed = 9f)
            }
            2 -> {
                addWarningRing(bossWarningModels[2], bossX, bossZ, 2.8f, 0.7f)
                addWarningBeam(bossX, bossZ, 0.7f)
                spawnBurst(bossX, 3.2f, bossZ, 0xFFB084FF, count = 40, speed = 7.8f)
            }
            3 -> {
                spawnBurst(heroX, 1.2f, heroZ, bodyColorHex, count = 26, speed = 9f)
                addWarningRing(bossWarningModels[2], bossX, bossZ, 2.4f, 0.42f)
                spawnBurst(bossX, 1.4f, bossZ, hatColorHex, count = 30, speed = 10f)
            }
            5 -> {
                addWarningRing(bossWarningModels[0], bossX, bossZ, 4.6f, 0.7f)
                addWarningBeam(bossX, bossZ, 0.7f)
                spawnBurst(bossX, 2.4f, bossZ, 0xFFE6452D, count = 42, speed = 8.8f)
            }
            6 -> {
                addWarningRing(bossWarningModels[2], bossX, bossZ, 5.2f, 0.8f)
                addWarningRing(heroShieldModel, heroX, heroZ, 3.2f, 0.72f)
                spawnBurst(heroX, 1.2f, heroZ, 0xFF9BE7FF, count = 22, speed = 4.8f)
                spawnBurst(bossX, 0.75f, bossZ, 0xFF7DD3FC, count = 38, speed = 8.2f)
            }
            else -> {
                for (strike in -1..1) {
                    val strikeX = bossX + strike * 2f
                    addWarningRing(bossWarningModels[1], strikeX, bossZ, 1.5f, 0.52f)
                    spawnBurst(strikeX, 3.4f, bossZ, hatColorHex, count = 12, speed = 6f)
                }
            }
        }
    }

    fun spawnSkillReady(x: Float, y: Float, z: Float, colorHex: Long) {
        addWarningRing(heroShieldModel, x, z, 2.25f, 0.72f)
        spawnBurst(x, y, z, colorHex, count = 16, speed = 3.6f)
    }

    private fun addWarningBeam(x: Float, z: Float, duration: Float) {
        val beam = ModelInstance(targetLockModel)
        beam.transform.setToTranslation(x, 2.4f, z)
        warningBeams.add(WarningBeam(beam, x, z, 0f, duration))
    }

    private fun addWarningRing(model: Model, x: Float, z: Float, radius: Float, duration: Float) {
        val instance = ModelInstance(model)
        val safeRadius = radius.coerceAtLeast(0.5f)
        instance.transform.setToTranslation(x, 0.14f, z)
        instance.transform.scale(safeRadius, 1f, safeRadius)
        warningRings.add(WarningRing(instance, safeRadius, 0f, duration.coerceAtLeast(0.1f)))
    }

    fun spawnSprintTrail(x: Float, y: Float, z: Float, colorHex: Long, dt: Float) {
        trailTimer += dt
        if (trailTimer < 0.05f || particles.size >= MAX_PARTICLES) return
        trailTimer = 0f
        val col = hexToColor(colorHex)
        val inst = ModelInstance(sparkModel)
        inst.materials.firstOrNull()?.apply {
            setDiffuseColor(this, col)
            set(ColorAttribute.createEmissive(col))
        }
        particles.add(
            Particle(
                instance = inst,
                pos = Vector3(
                    x + (Random.nextFloat() - 0.5f) * 0.4f,
                    y + 0.22f,
                    z + (Random.nextFloat() - 0.5f) * 0.4f
                ),
                vel = Vector3((Random.nextFloat() - 0.5f) * 0.8f, 1.3f, (Random.nextFloat() - 0.5f) * 0.8f),
                life = 0f,
                maxLife = 0.42f,
                startScale = 0.75f,
                endScale = 0.04f,
                gravity = 0.4f,
                spinSpeed = 200f
            )
        )
    }

    fun update(dt: Float, elapsed: Float, crystalMask: Int, calmMask: Int) {
        // Gentle drifting sun motes
        fireflyInstances.forEach { (inst, base, phase) ->
            val ox = sin(elapsed * 0.55f + phase) * 1.4f
            val oy = cos(elapsed * 0.85f + phase * 1.3f) * 0.65f
            val oz = cos(elapsed * 0.48f + phase * 0.8f) * 1.4f
            inst.transform.setToTranslation(base.x + ox, base.y + oy, base.z + oz)
        }

        // Continuous rising sparkles over lit crystals & wisdom obelisk
        ambientSpawnTimer += dt
        if (ambientSpawnTimer >= 0.14f) {
            ambientSpawnTimer = 0f
            IslandWorldData.crystals.forEach { c ->
                val lit = (crystalMask and (1 shl c.id)) != 0
                if (lit && particles.size < MAX_PARTICLES) {
                    val col = hexToColor(c.colorHex)
                    val inst = ModelInstance(sparkModel)
                    inst.materials.firstOrNull()?.apply {
                        setDiffuseColor(this, col)
                        set(ColorAttribute.createEmissive(col))
                    }
                    particles.add(
                        Particle(
                            instance = inst,
                            pos = Vector3(
                                c.x + (Random.nextFloat() - 0.5f) * 1.6f,
                                1.1f + Random.nextFloat() * 1.2f,
                                c.z + (Random.nextFloat() - 0.5f) * 1.6f
                            ),
                            vel = Vector3((Random.nextFloat() - 0.5f) * 0.6f, 2.2f + Random.nextFloat() * 1.4f, (Random.nextFloat() - 0.5f) * 0.6f),
                            life = 0f,
                            maxLife = 1.2f,
                            startScale = 0.6f,
                            endScale = 0.04f,
                            gravity = -0.35f,
                            spinSpeed = 120f
                        )
                    )
                }
            }
            // Calmed creature heart/mint glow
            if ((calmMask and 0b001) != 0 && particles.size < MAX_PARTICLES) {
                val cr = IslandWorldData.creatures.first()
                val col = hexToColor(0xFF2ECC71)
                val inst = ModelInstance(sparkModel)
                inst.materials.firstOrNull()?.apply {
                    setDiffuseColor(this, col)
                    set(ColorAttribute.createEmissive(col))
                }
                particles.add(
                    Particle(
                        instance = inst,
                        pos = Vector3(cr.x + (Random.nextFloat() - 0.5f) * 1.4f, 0.9f, cr.z + (Random.nextFloat() - 0.5f) * 1.4f),
                        vel = Vector3(0f, 1.8f, 0f),
                        life = 0f,
                        maxLife = 0.95f,
                        startScale = 0.5f,
                        endScale = 0.05f,
                        gravity = -0.2f,
                        spinSpeed = 180f
                    )
                )
            }
        }

        // Update dynamic particles
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                it.remove()
                continue
            }
            p.vel.y -= p.gravity * dt
            p.pos.mulAdd(p.vel, dt)
            p.rotY += p.spinSpeed * dt
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val s = p.startScale + (p.endScale - p.startScale) * t
            p.instance.transform.idt()
            p.instance.transform.setToTranslation(p.pos)
            p.instance.transform.rotate(Vector3.Y, p.rotY)
            p.instance.transform.scale(s, s, s)
        }

        // Update expanding shockwaves safely in reverse order
        var i = shockwaves.lastIndex
        while (i >= 0) {
            val wave = shockwaves[i]
            wave.age += dt
            if (wave.age >= wave.duration) {
                shockwaves.removeAt(i)
            } else {
                val t = wave.age / wave.duration
                val radius = wave.startRadius + (wave.endRadius - wave.startRadius) * t
                wave.instance.transform.idt()
                wave.instance.transform.setToTranslation(wave.x, wave.baseY + wave.rise * t, wave.z)
                wave.instance.transform.scale(radius, 1f, radius)
                (wave.instance.materials.firstOrNull()?.get(BlendingAttribute.Type) as? BlendingAttribute)
                    ?.opacity = (1f - t) * wave.opacity
            }
            i--
        }

        val warningIterator = warningRings.iterator()
        while (warningIterator.hasNext()) {
            val warning = warningIterator.next()
            warning.age += dt
            if (warning.age >= warning.duration) {
                warningIterator.remove()
            } else {
                val pulse = 0.94f + sin(warning.age * 20f) * 0.06f
                val pos = Vector3()
                warning.instance.transform.getTranslation(pos)
                warning.instance.transform.idt()
                warning.instance.transform.setToTranslation(pos.x, pos.y, pos.z)
                warning.instance.transform.scale(warning.radius * pulse, 1f, warning.radius * pulse)
            }
        }

        val beamIterator = warningBeams.iterator()
        while (beamIterator.hasNext()) {
            val warning = beamIterator.next()
            warning.age += dt
            if (warning.age >= warning.duration) {
                beamIterator.remove()
            } else {
                val progress = warning.age / warning.duration
                val pulse = 0.75f + sin(warning.age * 22f) * 0.18f
                warning.instance.transform.idt()
                warning.instance.transform.setToTranslation(warning.x, 2.4f, warning.z)
                warning.instance.transform.scale(pulse, 1f, pulse)
                (warning.instance.materials.firstOrNull()?.get(BlendingAttribute.Type) as? BlendingAttribute)
                    ?.opacity = (1f - progress) * 0.45f
            }
        }
    }

    fun render(sceneManager: SceneManager, environment: Environment, crystalMask: Int, elapsed: Float) {
        val batch = sceneManager.getBatch()
        // Ambient sun motes
        fireflyInstances.forEach { (inst, _, _) -> batch.render(inst, environment) }

        // Vertical sky light beams & conduits for every ignited crystal
        IslandWorldData.crystals.forEach { c ->
            if ((crystalMask and (1 shl c.id)) != 0) {
                beamModels[c.id]?.let { beam ->
                    val pulse = 0.9f + sin(elapsed * 3.5f + c.id) * 0.2f
                    beam.transform.idt()
                    beam.transform.setToTranslation(c.x, 14f, c.z)
                    beam.transform.scale(pulse, 1f, pulse)
                    batch.render(beam, environment)
                }
                conduitModels[c.id]?.let { conduit ->
                    batch.render(conduit, environment)
                }
            }
        }

        // Expanding shockwaves & particles
        shockwaves.forEach { batch.render(it.instance, environment) }
        warningRings.forEach { batch.render(it.instance, environment) }
        warningBeams.forEach { batch.render(it.instance, environment) }
        particles.forEach { p -> batch.render(p.instance, environment) }
    }

    fun dispose() {
        models.forEach { runCatching { it.dispose() } }
        models.clear()
        particles.clear()
        shockwaves.clear()
        warningRings.clear()
        warningBeams.clear()
    }

    companion object {
        private const val MAX_PARTICLES = 64
    }
}
