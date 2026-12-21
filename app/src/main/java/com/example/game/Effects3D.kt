package com.example.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.example.world.IslandWorldData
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

    private val builder = ModelBuilder()
    private val attrs = VertexAttributes.Usage.Position.toLong()
    private val models = mutableListOf<Model>()
    private val particles = mutableListOf<Particle>()

    private val sparkModel: Model
    private val ringModel: Model
    private val warningModel: Model
    private val beamModels = mutableMapOf<Int, ModelInstance>()
    private val conduitModels = mutableMapOf<Int, ModelInstance>()
    private val fireflyInstances = mutableListOf<Triple<ModelInstance, Vector3, Float>>()
    private val shockwaves = mutableListOf<Triple<ModelInstance, Float, Float>>() // instance, age, maxAge
    private val warningRings = mutableListOf<WarningRing>()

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

        warningModel = track(
            builder.createCylinder(
                2f, 0.06f, 2f, 24,
                Material(
                    ColorAttribute.createDiffuse(Color(1f, 0.12f, 0.08f, 0.42f)),
                    ColorAttribute.createEmissive(Color(1f, 0.12f, 0.08f, 0.7f)),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 0.42f)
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
        models.add(m)
        return m
    }

    private fun hexToColor(hex: Long): Color {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        return Color(r, g, b, 1f)
    }

    fun spawnBurst(x: Float, y: Float, z: Float, colorHex: Long, count: Int = 26, speed: Float = 6.5f) {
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
                set(ColorAttribute.createDiffuse(col))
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
        // Expanding volumetric shockwave ring
        val ringInst = ModelInstance(ringModel)
        ringInst.materials.firstOrNull()?.apply {
            set(ColorAttribute.createDiffuse(col))
            set(ColorAttribute.createEmissive(col))
        }
        ringInst.transform.setToTranslation(x, 0.28f, z)
        shockwaves.add(Triple(ringInst, 0f, 0.75f))
    }

    fun spawnWarningCircle(x: Float, z: Float, radius: Float, duration: Float = 0.9f) {
        val instance = ModelInstance(warningModel)
        instance.transform.setToTranslation(x, 0.14f, z)
        val safeRadius = radius.coerceAtLeast(0.5f)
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
            set(ColorAttribute.createDiffuse(col))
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
                        set(ColorAttribute.createDiffuse(col))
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
                    set(ColorAttribute.createDiffuse(col))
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

        // Update expanding shockwave rings safely in reverse order
        var i = shockwaves.lastIndex
        while (i >= 0) {
            val (inst, age, maxAge) = shockwaves[i]
            val newAge = age + dt
            if (newAge >= maxAge) {
                shockwaves.removeAt(i)
            } else {
                val t = newAge / maxAge
                val radius = 0.8f + t * 8.2f
                val alpha = (1f - t) * 0.72f
                val pos = Vector3()
                inst.transform.getTranslation(pos)
                inst.transform.idt()
                inst.transform.setToTranslation(pos.x, 0.25f + t * 0.5f, pos.z)
                inst.transform.scale(radius, 1f, radius)
                (inst.materials.firstOrNull()?.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity = alpha
                shockwaves[i] = Triple(inst, newAge, maxAge)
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
    }

    fun render(batch: ModelBatch, crystalMask: Int, elapsed: Float) {
        // Ambient sun motes
        fireflyInstances.forEach { (inst, _, _) -> batch.render(inst) }

        // Vertical sky light beams & conduits for every ignited crystal
        IslandWorldData.crystals.forEach { c ->
            if ((crystalMask and (1 shl c.id)) != 0) {
                beamModels[c.id]?.let { beam ->
                    val pulse = 0.9f + sin(elapsed * 3.5f + c.id) * 0.2f
                    beam.transform.idt()
                    beam.transform.setToTranslation(c.x, 14f, c.z)
                    beam.transform.scale(pulse, 1f, pulse)
                    batch.render(beam)
                }
                conduitModels[c.id]?.let { conduit ->
                    batch.render(conduit)
                }
            }
        }

        // Expanding shockwaves & particles
        shockwaves.forEach { (inst, _, _) -> batch.render(inst) }
        warningRings.forEach { batch.render(it.instance) }
        particles.forEach { p -> batch.render(p.instance) }
    }

    fun dispose() {
        models.forEach { runCatching { it.dispose() } }
        models.clear()
        particles.clear()
        shockwaves.clear()
        warningRings.clear()
    }

    companion object {
        private const val MAX_PARTICLES = 64
    }
}
