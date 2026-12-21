package com.example.world

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

/**
 * Upgraded stylized-realistic 3D model factory with mipmapped procedural surface textures,
 * deep cliff foundations anchored below the ocean floor, sturdy bridge piers, ancient ruin pillars,
 * flower shrubs, sea stacks, specular highlights, and layered lighting materials.
 */
class LowPolyModelFactory(private val textures: ProceduralTextures? = null) {

    private val builder = ModelBuilder()
    private val attrs = (
        VertexAttributes.Usage.Position or
            VertexAttributes.Usage.Normal or
            VertexAttributes.Usage.TextureCoordinates
        ).toLong()

    private fun mat(
        hex: Long,
        emissiveHex: Long? = null,
        alpha: Float = 1f,
        specularStrength: Float = 0.22f,
        shininess: Float = 16f,
        texture: Texture? = null,
        uvScale: Float = 1f
    ): Material {
        val m = Material(
            ColorAttribute.createDiffuse(colorFromHex(hex)),
            ColorAttribute.createSpecular(specularStrength, specularStrength, specularStrength, 1f),
            FloatAttribute.createShininess(shininess)
        )
        if (texture != null) {
            val ta = TextureAttribute.createDiffuse(texture)
            ta.scaleU = uvScale
            ta.scaleV = uvScale
            m.set(ta)
        }
        if (emissiveHex != null) {
            m.set(ColorAttribute.createEmissive(colorFromHex(emissiveHex)))
        }
        if (alpha < 0.99f) {
            m.set(BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, alpha))
        }
        return m
    }

    private fun colorFromHex(hex: Long): Color {
        val a = ((hex shr 24) and 0xFF) / 255f
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        return Color(r, g, b, if (a == 0f) 1f else a)
    }

    /**
     * Athletic stylized 3D adventurer rig with cloak, leather harness, pauldrons, hood/helm, and glowing pack lantern.
     */
    fun createCharacter(bodyHex: Long, hatHex: Long): Model {
        builder.begin()
        val armorMat = mat(bodyHex, specularStrength = 0.45f, shininess = 28f)
        val trimMat = mat(hatHex, specularStrength = 0.5f, shininess = 32f)
        val darkMat = mat(0xFF1E293B, specularStrength = 0.3f, shininess = 18f)
        val leatherMat = mat(0xFF5C3A21, specularStrength = 0.2f, shininess = 10f, texture = textures?.bark, uvScale = 1.5f)

        val legL = builder.part("legL", GL20.GL_TRIANGLES, attrs, darkMat)
        legL.setVertexTransform(Matrix4().setToTranslation(-0.18f, 0.36f, 0f))
        legL.box(0.24f, 0.72f, 0.28f)
        val legR = builder.part("legR", GL20.GL_TRIANGLES, attrs, darkMat)
        legR.setVertexTransform(Matrix4().setToTranslation(0.18f, 0.36f, 0f))
        legR.box(0.24f, 0.72f, 0.28f)

        val torso = builder.part("torso", GL20.GL_TRIANGLES, attrs, armorMat)
        torso.setVertexTransform(Matrix4().setToTranslation(0f, 1.08f, 0f))
        torso.box(0.66f, 0.78f, 0.42f)

        val belt = builder.part("belt", GL20.GL_TRIANGLES, attrs, leatherMat)
        belt.setVertexTransform(Matrix4().setToTranslation(0f, 0.76f, 0f))
        belt.box(0.72f, 0.14f, 0.46f)
        val buckle = builder.part("buckle", GL20.GL_TRIANGLES, attrs, mat(0xFFF5B700, emissiveHex = 0xFF5E4200, specularStrength = 0.85f, shininess = 48f))
        buckle.setVertexTransform(Matrix4().setToTranslation(0f, 0.76f, 0.24f))
        buckle.box(0.18f, 0.15f, 0.06f)

        val cape = builder.part("cape", GL20.GL_TRIANGLES, attrs, trimMat)
        cape.setVertexTransform(Matrix4().setToTranslation(0f, 1.02f, -0.32f).rotate(Vector3.X, -14f))
        cape.box(0.62f, 0.92f, 0.08f)

        val pack = builder.part("pack", GL20.GL_TRIANGLES, attrs, leatherMat)
        pack.setVertexTransform(Matrix4().setToTranslation(0f, 1.12f, -0.38f))
        pack.box(0.42f, 0.48f, 0.22f)
        val lamp = builder.part("lamp", GL20.GL_TRIANGLES, attrs, mat(0xFF7CE8FF, emissiveHex = 0xFF19A7CE, specularStrength = 0.9f, shininess = 60f))
        lamp.setVertexTransform(Matrix4().setToTranslation(0f, 1.18f, -0.52f))
        lamp.sphere(0.18f, 0.22f, 0.18f, 8, 6)

        val shL = builder.part("shL", GL20.GL_TRIANGLES, attrs, trimMat)
        shL.setVertexTransform(Matrix4().setToTranslation(-0.44f, 1.38f, 0f))
        shL.sphere(0.32f, 0.26f, 0.34f, 8, 6)
        val shR = builder.part("shR", GL20.GL_TRIANGLES, attrs, trimMat)
        shR.setVertexTransform(Matrix4().setToTranslation(0.44f, 1.38f, 0f))
        shR.sphere(0.32f, 0.26f, 0.34f, 8, 6)

        val armL = builder.part("armL", GL20.GL_TRIANGLES, attrs, armorMat)
        armL.setVertexTransform(Matrix4().setToTranslation(-0.46f, 1.02f, 0f))
        armL.box(0.2f, 0.62f, 0.22f)
        val armR = builder.part("armR", GL20.GL_TRIANGLES, attrs, armorMat)
        armR.setVertexTransform(Matrix4().setToTranslation(0.46f, 1.02f, 0f))
        armR.box(0.2f, 0.62f, 0.22f)

        val head = builder.part("head", GL20.GL_TRIANGLES, attrs, mat(0xFFE9C9A8, specularStrength = 0.15f))
        head.setVertexTransform(Matrix4().setToTranslation(0f, 1.72f, 0f))
        head.sphere(0.48f, 0.52f, 0.5f, 12, 10)

        val visor = builder.part("visor", GL20.GL_TRIANGLES, attrs, mat(0xFF0F172A, emissiveHex = 0xFF0C4A6E, specularStrength = 0.9f, shininess = 64f))
        visor.setVertexTransform(Matrix4().setToTranslation(0f, 1.75f, 0.2f))
        visor.box(0.38f, 0.13f, 0.16f)

        val hood = builder.part("hood", GL20.GL_TRIANGLES, attrs, trimMat)
        hood.setVertexTransform(Matrix4().setToTranslation(0f, 1.94f, -0.04f))
        hood.cone(0.68f, 0.38f, 0.68f, 10)

        return builder.end()
    }

    /**
     * High-relief multi-tiered island terrain:
     * - Meadow plateau: y = 0.0 to -0.48
     * - Carved stone lip: y = -0.48 to -0.84
     * - Wide golden beach ledge: y = -0.84 to -1.56 (safely above ocean y = -2.9!)
     * - Deep stratified cliff foundation: y = -1.56 down to -6.8 (submerged cleanly below waves)
     */
    fun createPlatform(halfW: Float, halfD: Float, grassHex: Long): Model {
        builder.begin()
        val w = halfW * 2f
        val d = halfD * 2f
        val uvGrass = (maxOf(w, d) / 6f).coerceIn(1.5f, 4.5f)
        val uvStone = (maxOf(w, d) / 5f).coerceIn(1.5f, 5.0f)

        // Lush meadow cap with crisp procedural grass texture
        val top = builder.part(
            "grass",
            GL20.GL_TRIANGLES,
            attrs,
            mat(grassHex, specularStrength = 0.12f, shininess = 10f, texture = textures?.grass, uvScale = uvGrass)
        )
        top.setVertexTransform(Matrix4().setToTranslation(0f, -0.24f, 0f))
        top.box(w, 0.48f, d)

        // Carved cobblestone rim framing the island plateau
        val stoneTrim = builder.part(
            "trim",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFD5D0C3, specularStrength = 0.28f, shininess = 20f, texture = textures?.stone, uvScale = uvStone)
        )
        stoneTrim.setVertexTransform(Matrix4().setToTranslation(0f, -0.66f, 0f))
        stoneTrim.box(w + 0.42f, 0.36f, d + 0.42f)

        // Wide golden sandy beach shelf strictly above wave crests
        val sand = builder.part(
            "sand",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFF6DFB0, specularStrength = 0.16f, shininess = 8f, texture = textures?.sand, uvScale = uvGrass)
        )
        sand.setVertexTransform(Matrix4().setToTranslation(0f, -1.20f, 0f))
        sand.box(w + 1.15f, 0.72f, d + 1.15f)

        // Deep stratified cliff base plunging cleanly down to y = -6.8
        val cliff = builder.part(
            "cliff",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFB5A092, specularStrength = 0.18f, shininess = 12f, texture = textures?.cliff, uvScale = 2.6f)
        )
        cliff.setVertexTransform(Matrix4().setToTranslation(0f, -4.18f, 0f))
        cliff.box(w - 0.15f, 5.24f, d - 0.15f)

        // Cobblestone plaza cross inside central hub
        if (halfW > 9f) {
            val stonePath = mat(
                0xFFE5E0D4,
                specularStrength = 0.26f,
                shininess = 18f,
                texture = textures?.stone,
                uvScale = 3.2f
            )
            val pNS = builder.part("pNS", GL20.GL_TRIANGLES, attrs, stonePath)
            pNS.setVertexTransform(Matrix4().setToTranslation(0f, 0.03f, 0f))
            pNS.box(2.9f, 0.08f, d - 1.0f)
            val pEW = builder.part("pEW", GL20.GL_TRIANGLES, attrs, stonePath)
            pEW.setVertexTransform(Matrix4().setToTranslation(0f, 0.03f, 0f))
            pEW.box(w - 1.0f, 0.08f, 2.9f)
        }
        return builder.end()
    }

    /**
     * Layered stylized alpine pine with textured needles and furrowed bark trunk.
     */
    fun createPineTree(): Model {
        builder.begin()
        val trunk = builder.part(
            "trunk",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFC49A74, specularStrength = 0.08f, texture = textures?.bark, uvScale = 1.5f)
        )
        trunk.setVertexTransform(Matrix4().setToTranslation(0f, 1.05f, 0f))
        trunk.cylinder(0.54f, 2.1f, 0.58f, 9)

        val f1 = builder.part(
            "f1",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFF1F6B43, specularStrength = 0.15f, texture = textures?.foliage, uvScale = 2.0f)
        )
        f1.setVertexTransform(Matrix4().setToTranslation(0f, 2.4f, 0f))
        f1.cone(2.7f, 2.4f, 2.7f, 9)

        val f2 = builder.part(
            "f2",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFF288652, specularStrength = 0.18f, texture = textures?.foliage, uvScale = 1.8f)
        )
        f2.setVertexTransform(Matrix4().setToTranslation(0f, 3.72f, 0f).rotate(Vector3.Y, 22f))
        f2.cone(2.05f, 2.15f, 2.05f, 9)

        val f3 = builder.part(
            "f3",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFF34A866, specularStrength = 0.20f, texture = textures?.foliage, uvScale = 1.5f)
        )
        f3.setVertexTransform(Matrix4().setToTranslation(0f, 4.98f, 0f).rotate(Vector3.Y, 48f))
        f3.cone(1.35f, 1.85f, 1.35f, 9)
        return builder.end()
    }

    fun createRock(): Model {
        builder.begin()
        val mainMat = mat(0xFFB3ABA0, specularStrength = 0.30f, shininess = 20f, texture = textures?.cliff, uvScale = 1.4f)
        val mossMat = mat(0xFF529663, specularStrength = 0.12f, texture = textures?.grass, uvScale = 1.2f)
        val r1 = builder.part("r1", GL20.GL_TRIANGLES, attrs, mainMat)
        r1.setVertexTransform(Matrix4().setToTranslation(0f, 0.45f, 0f))
        r1.sphere(1.95f, 1.30f, 1.70f, 8, 6)
        val r2 = builder.part("r2", GL20.GL_TRIANGLES, attrs, mossMat)
        r2.setVertexTransform(Matrix4().setToTranslation(0.24f, 0.88f, 0.1f))
        r2.sphere(1.15f, 0.56f, 1.02f, 8, 4)
        return builder.end()
    }

    fun createFlowerBush(): Model {
        builder.begin()
        val leafMat = mat(0xFF329955, specularStrength = 0.14f, texture = textures?.foliage, uvScale = 1.4f)
        val b1 = builder.part("b1", GL20.GL_TRIANGLES, attrs, leafMat)
        b1.setVertexTransform(Matrix4().setToTranslation(0f, 0.42f, 0f))
        b1.sphere(1.25f, 0.85f, 1.15f, 8, 6)
        val b2 = builder.part("b2", GL20.GL_TRIANGLES, attrs, leafMat)
        b2.setVertexTransform(Matrix4().setToTranslation(0.42f, 0.32f, 0.25f))
        b2.sphere(0.8f, 0.62f, 0.8f, 7, 5)
        val coral = mat(0xFFFF6B6B, emissiveHex = 0xFF421212, specularStrength = 0.4f)
        val gold = mat(0xFFFFD166, emissiveHex = 0xFF4A3800, specularStrength = 0.4f)
        listOf(
            Triple(-0.28f, 0.72f, 0.22f) to coral,
            Triple(0.22f, 0.76f, -0.18f) to gold,
            Triple(0.52f, 0.56f, 0.24f) to coral,
            Triple(-0.18f, 0.62f, -0.36f) to gold
        ).forEachIndexed { i, (pos, m) ->
            val fl = builder.part("fl$i", GL20.GL_TRIANGLES, attrs, m)
            fl.setVertexTransform(Matrix4().setToTranslation(pos.first, pos.second, pos.third))
            fl.sphere(0.24f, 0.24f, 0.24f, 6, 4)
        }
        return builder.end()
    }

    fun createRuinPillar(): Model {
        builder.begin()
        val stoneMat = mat(0xFFD5D0C5, specularStrength = 0.32f, shininess = 22f, texture = textures?.stone, uvScale = 1.6f)
        val goldMat = mat(0xFFE6B54C, emissiveHex = 0xFF4B3500, specularStrength = 0.78f, shininess = 48f)
        val base = builder.part("base", GL20.GL_TRIANGLES, attrs, stoneMat)
        base.setVertexTransform(Matrix4().setToTranslation(0f, 0.22f, 0f))
        base.box(1.1f, 0.44f, 1.1f)
        val col = builder.part("col", GL20.GL_TRIANGLES, attrs, stoneMat)
        col.setVertexTransform(Matrix4().setToTranslation(0f, 1.75f, 0f))
        col.cylinder(0.72f, 2.7f, 0.78f, 8)
        val cap = builder.part("cap", GL20.GL_TRIANGLES, attrs, stoneMat)
        cap.setVertexTransform(Matrix4().setToTranslation(0f, 3.18f, 0f))
        cap.box(1.05f, 0.30f, 1.05f)
        val rune = builder.part("rune", GL20.GL_TRIANGLES, attrs, goldMat)
        rune.setVertexTransform(Matrix4().setToTranslation(0f, 1.8f, 0.38f))
        rune.box(0.18f, 0.9f, 0.08f)
        return builder.end()
    }

    /**
     * Scenic distant sea-stack rising cleanly from the seabed (-6.5) above waves (-2.9) to +4.8.
     */
    fun createSeaStack(withTree: Boolean): Model {
        builder.begin()
        val rockMat = mat(0xFFAB9688, specularStrength = 0.20f, texture = textures?.cliff, uvScale = 2.2f)
        val mossMat = mat(0xFF4EA864, specularStrength = 0.14f, texture = textures?.grass, uvScale = 1.8f)

        val base = builder.part("stBase", GL20.GL_TRIANGLES, attrs, rockMat)
        base.setVertexTransform(Matrix4().setToTranslation(0f, -1.6f, 0f))
        base.cylinder(5.8f, 10.2f, 7.6f, 8)

        val peak = builder.part("stPeak", GL20.GL_TRIANGLES, attrs, rockMat)
        peak.setVertexTransform(Matrix4().setToTranslation(0.6f, 3.8f, -0.4f))
        peak.cone(4.6f, 4.4f, 4.2f, 7)

        val cap = builder.part("stCap", GL20.GL_TRIANGLES, attrs, mossMat)
        cap.setVertexTransform(Matrix4().setToTranslation(0f, 3.45f, 0f))
        cap.cylinder(5.2f, 0.55f, 5.4f, 8)

        if (withTree) {
            val trunk = builder.part(
                "stTrunk",
                GL20.GL_TRIANGLES,
                attrs,
                mat(0xFFC49A74, texture = textures?.bark, uvScale = 1.2f)
            )
            trunk.setVertexTransform(Matrix4().setToTranslation(-1.0f, 4.5f, 0.8f))
            trunk.cylinder(0.42f, 1.8f, 0.45f, 7)
            val fol = builder.part(
                "stFol",
                GL20.GL_TRIANGLES,
                attrs,
                mat(0xFF288652, texture = textures?.foliage, uvScale = 1.6f)
            )
            fol.setVertexTransform(Matrix4().setToTranslation(-1.0f, 6.2f, 0.8f))
            fol.cone(2.2f, 3.2f, 2.2f, 8)
        }
        return builder.end()
    }

    /**
     * Multi-shard glowing crystal shrine standing on a carved octagonal ruin altar.
     */
    fun createCrystal(colorHex: Long, lit: Boolean): Model {
        builder.begin()
        val base = builder.part(
            "pedestal",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFC9C4B8, specularStrength = 0.4f, shininess = 26f, texture = textures?.stone, uvScale = 1.6f)
        )
        base.setVertexTransform(Matrix4().setToTranslation(0f, 0.30f, 0f))
        base.cylinder(2.7f, 0.60f, 2.7f, 8)

        val ring = builder.part(
            "ring",
            GL20.GL_TRIANGLES,
            attrs,
            mat(
                if (lit) 0xFFFFD166 else 0xFF475569,
                emissiveHex = if (lit) 0xFF8A6500 else null,
                specularStrength = 0.85f,
                shininess = 52f
            )
        )
        ring.setVertexTransform(Matrix4().setToTranslation(0f, 0.62f, 0f))
        ring.cylinder(2.05f, 0.16f, 2.05f, 8)

        val cMat = if (lit) {
            mat(colorHex, emissiveHex = colorHex, alpha = 0.94f, specularStrength = 0.95f, shininess = 76f)
        } else {
            mat(0xFF4B5563, specularStrength = 0.45f, shininess = 32f)
        }

        val mainTop = builder.part("gemTop", GL20.GL_TRIANGLES, attrs, cMat)
        mainTop.setVertexTransform(Matrix4().setToTranslation(0f, 2.95f, 0f))
        mainTop.cone(1.18f, 2.7f, 1.18f, 6)
        val mainBot = builder.part("gemBot", GL20.GL_TRIANGLES, attrs, cMat)
        mainBot.setVertexTransform(Matrix4().setToTranslation(0f, 1.15f, 0f).rotate(Vector3.X, 180f))
        mainBot.cone(1.18f, 1.15f, 1.18f, 6)

        listOf(
            Triple(0.70f, 0.15f, -24f),
            Triple(-0.64f, 0.35f, 22f),
            Triple(0.12f, -0.64f, 18f)
        ).forEachIndexed { idx, (ox, oz, tilt) ->
            val shard = builder.part("shard$idx", GL20.GL_TRIANGLES, attrs, cMat)
            shard.setVertexTransform(
                Matrix4().setToTranslation(ox, 1.5f, oz).rotate(Vector3.Z, tilt)
            )
            shard.cone(0.48f, 1.6f, 0.48f, 5)
        }

        return builder.end()
    }

    fun createLanternPost(): Model {
        builder.begin()
        val pole = builder.part(
            "pole",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFF7A583E, specularStrength = 0.15f, texture = textures?.bark, uvScale = 1.5f)
        )
        pole.setVertexTransform(Matrix4().setToTranslation(0f, 1.35f, 0f))
        pole.cylinder(0.18f, 2.7f, 0.22f, 8)
        val cap = builder.part("cap", GL20.GL_TRIANGLES, attrs, mat(0xFF27303F, specularStrength = 0.6f, shininess = 32f))
        cap.setVertexTransform(Matrix4().setToTranslation(0f, 2.85f, 0f))
        cap.cone(0.64f, 0.44f, 0.64f, 8)
        val bulb = builder.part(
            "bulb",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFFFD86B, emissiveHex = 0xFFFF9F1C, specularStrength = 1f, shininess = 64f)
        )
        bulb.setVertexTransform(Matrix4().setToTranslation(0f, 2.48f, 0f))
        bulb.sphere(0.38f, 0.44f, 0.38f, 8, 6)
        return builder.end()
    }

    /**
     * Sturdy timber bridge with textured planks, gold-capped railings, and deep stone/timber piers
     * plunging well below the ocean surface down to y = -6.4 so bridges never appear floating.
     */
    fun createBridge(halfW: Float, halfD: Float, built: Boolean): Model {
        builder.begin()
        val w = halfW * 2f
        val d = halfD * 2f
        if (built) {
            val woodMat = mat(
                0xFFD4A77E,
                specularStrength = 0.18f,
                shininess = 12f,
                texture = textures?.wood,
                uvScale = 2.0f
            )
            val railMat = mat(
                0xFF9C6D46,
                specularStrength = 0.22f,
                shininess = 16f,
                texture = textures?.bark,
                uvScale = 1.6f
            )
            val pierMat = mat(
                0xFFBEB7AA,
                specularStrength = 0.25f,
                shininess = 18f,
                texture = textures?.stone,
                uvScale = 2.0f
            )
            val goldTrim = mat(0xFFD9A441, specularStrength = 0.72f, shininess = 42f)

            // Deck planks flush with island plateau (y = 0f)
            val plank = builder.part("planks", GL20.GL_TRIANGLES, attrs, woodMat)
            plank.setVertexTransform(Matrix4().setToTranslation(0f, -0.18f, 0f))
            plank.box(w, 0.36f, d)

            // Deep support piers plunging to y = -6.4
            if (halfW > halfD) {
                val r1 = builder.part("r1", GL20.GL_TRIANGLES, attrs, railMat)
                r1.setVertexTransform(Matrix4().setToTranslation(0f, 0.56f, -halfD + 0.18f))
                r1.box(w, 0.24f, 0.24f)
                val r2 = builder.part("r2", GL20.GL_TRIANGLES, attrs, railMat)
                r2.setVertexTransform(Matrix4().setToTranslation(0f, 0.56f, halfD - 0.18f))
                r2.box(w, 0.24f, 0.24f)
                listOf(-halfW + 0.35f, 0f, halfW - 0.35f).forEachIndexed { idx, px ->
                    val pier = builder.part("pier$idx", GL20.GL_TRIANGLES, attrs, pierMat)
                    pier.setVertexTransform(Matrix4().setToTranslation(px, -3.35f, 0f))
                    pier.box(0.56f, 6.1f, d - 0.4f)
                }
                listOf(-halfW + 0.25f, halfW - 0.25f).forEachIndexed { idx, px ->
                    val pA = builder.part("pa$idx", GL20.GL_TRIANGLES, attrs, goldTrim)
                    pA.setVertexTransform(Matrix4().setToTranslation(px, 0.62f, -halfD + 0.18f))
                    pA.box(0.32f, 1.15f, 0.32f)
                    val pB = builder.part("pb$idx", GL20.GL_TRIANGLES, attrs, goldTrim)
                    pB.setVertexTransform(Matrix4().setToTranslation(px, 0.62f, halfD - 0.18f))
                    pB.box(0.32f, 1.15f, 0.32f)
                }
            } else {
                val r1 = builder.part("r1", GL20.GL_TRIANGLES, attrs, railMat)
                r1.setVertexTransform(Matrix4().setToTranslation(-halfW + 0.18f, 0.56f, 0f))
                r1.box(0.24f, 0.24f, d)
                val r2 = builder.part("r2", GL20.GL_TRIANGLES, attrs, railMat)
                r2.setVertexTransform(Matrix4().setToTranslation(halfW - 0.18f, 0.56f, 0f))
                r2.box(0.24f, 0.24f, d)
                listOf(-halfD + 0.35f, 0f, halfD - 0.35f).forEachIndexed { idx, pz ->
                    val pier = builder.part("pier$idx", GL20.GL_TRIANGLES, attrs, pierMat)
                    pier.setVertexTransform(Matrix4().setToTranslation(0f, -3.35f, pz))
                    pier.box(w - 0.4f, 6.1f, 0.56f)
                }
                listOf(-halfD + 0.25f, halfD - 0.25f).forEachIndexed { idx, pz ->
                    val pA = builder.part("pa$idx", GL20.GL_TRIANGLES, attrs, goldTrim)
                    pA.setVertexTransform(Matrix4().setToTranslation(-halfW + 0.18f, 0.62f, pz))
                    pA.box(0.32f, 1.15f, 0.32f)
                    val pB = builder.part("pb$idx", GL20.GL_TRIANGLES, attrs, goldTrim)
                    pB.setVertexTransform(Matrix4().setToTranslation(halfW - 0.18f, 0.62f, pz))
                    pB.box(0.32f, 1.15f, 0.32f)
                }
            }
        } else {
            val ghost = builder.part(
                "ghost",
                GL20.GL_TRIANGLES,
                attrs,
                mat(0xFFFFB703, emissiveHex = 0xFFB36B00, alpha = 0.42f, specularStrength = 0.8f)
            )
            ghost.setVertexTransform(Matrix4().setToTranslation(0f, -0.06f, 0f))
            ghost.box(w * 0.94f, 0.18f, d * 0.94f)
        }
        return builder.end()
    }

    fun createCreature(calmed: Boolean): Model {
        builder.begin()
        val bodyHex = if (calmed) 0xFF2EC4B6 else 0xFF475569
        val coreHex = if (calmed) 0xFF52F7B0 else 0xFFFF595E
        val body = builder.part("body", GL20.GL_TRIANGLES, attrs, mat(bodyHex, specularStrength = 0.55f, shininess = 32f))
        body.setVertexTransform(Matrix4().setToTranslation(0f, 1.05f, 0f))
        body.sphere(1.65f, 1.45f, 1.55f, 10, 8)

        val core = builder.part("core", GL20.GL_TRIANGLES, attrs, mat(coreHex, emissiveHex = coreHex, specularStrength = 0.9f, shininess = 64f))
        core.setVertexTransform(Matrix4().setToTranslation(0f, 1.02f, 0.72f))
        core.sphere(0.46f, 0.46f, 0.25f, 8, 6)

        val hornMat = mat(if (calmed) 0xFFE2E8F0 else 0xFFFFB703, specularStrength = 0.75f, shininess = 48f)
        val hL = builder.part("hL", GL20.GL_TRIANGLES, attrs, hornMat)
        hL.setVertexTransform(Matrix4().setToTranslation(-0.62f, 1.78f, 0f).rotate(Vector3.Z, 28f))
        hL.cone(0.35f, 0.78f, 0.35f, 6)
        val hR = builder.part("hR", GL20.GL_TRIANGLES, attrs, hornMat)
        hR.setVertexTransform(Matrix4().setToTranslation(0.62f, 1.78f, 0f).rotate(Vector3.Z, -28f))
        hR.cone(0.35f, 0.78f, 0.35f, 6)

        val aura = builder.part(
            "aura",
            GL20.GL_TRIANGLES,
            attrs,
            mat(coreHex, emissiveHex = coreHex, alpha = 0.45f)
        )
        aura.setVertexTransform(Matrix4().setToTranslation(0f, 0.1f, 0f))
        aura.cylinder(2.6f, 0.12f, 2.6f, 18)
        return builder.end()
    }

    fun createPuzzleObelisk(solved: Boolean): Model {
        builder.begin()
        val base = builder.part(
            "base",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFC0BCB0, specularStrength = 0.35f, texture = textures?.stone, uvScale = 1.5f)
        )
        base.setVertexTransform(Matrix4().setToTranslation(0f, 0.26f, 0f))
        base.cylinder(2.4f, 0.52f, 2.4f, 8)

        val stone = builder.part(
            "stone",
            GL20.GL_TRIANGLES,
            attrs,
            mat(
                if (solved) 0xFF8AA2D6 else 0xFF6B778D,
                specularStrength = 0.5f,
                shininess = 28f,
                texture = textures?.stone,
                uvScale = 1.8f
            )
        )
        stone.setVertexTransform(Matrix4().setToTranslation(0f, 2.0f, 0f))
        stone.box(1.35f, 3.3f, 1.35f)

        val runeColor = if (solved) 0xFF2ECC71 else 0xFFA855F7
        val rMat = mat(runeColor, emissiveHex = runeColor, specularStrength = 0.95f, shininess = 64f)
        val runeF = builder.part("runeF", GL20.GL_TRIANGLES, attrs, rMat)
        runeF.setVertexTransform(Matrix4().setToTranslation(0f, 2.05f, 0.72f))
        runeF.box(0.45f, 1.65f, 0.12f)
        val runeB = builder.part("runeB", GL20.GL_TRIANGLES, attrs, rMat)
        runeB.setVertexTransform(Matrix4().setToTranslation(0f, 2.05f, -0.72f))
        runeB.box(0.45f, 1.65f, 0.12f)

        val cap = builder.part("cap", GL20.GL_TRIANGLES, attrs, rMat)
        cap.setVertexTransform(Matrix4().setToTranslation(0f, 4.15f, 0f))
        cap.sphere(0.65f, 0.9f, 0.65f, 6, 4)
        return builder.end()
    }

    fun createPressurePlate(pressed: Boolean): Model {
        builder.begin()
        val hex = if (pressed) 0xFF2ECC71 else 0xFFFFB703
        val rim = builder.part(
            "rim",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFB5B0A4, specularStrength = 0.45f, texture = textures?.stone, uvScale = 1.4f)
        )
        rim.setVertexTransform(Matrix4().setToTranslation(0f, 0.06f, 0f))
        rim.cylinder(3.3f, 0.18f, 3.3f, 12)

        val pad = builder.part("pad", GL20.GL_TRIANGLES, attrs, mat(hex, emissiveHex = hex, specularStrength = 0.85f, shininess = 48f))
        pad.setVertexTransform(Matrix4().setToTranslation(0f, if (pressed) 0.1f else 0.18f, 0f))
        pad.cylinder(2.5f, 0.24f, 2.5f, 12)
        return builder.end()
    }

    fun createSunGate(): Model {
        builder.begin()
        val stoneMat = mat(
            0xFFD0CBBF,
            specularStrength = 0.35f,
            shininess = 24f,
            texture = textures?.stone,
            uvScale = 2.2f
        )
        val goldMat = mat(0xFFF5B700, emissiveHex = 0xFF7A5200, specularStrength = 0.85f, shininess = 56f)

        val pL = builder.part("pL", GL20.GL_TRIANGLES, attrs, stoneMat)
        pL.setVertexTransform(Matrix4().setToTranslation(-3.0f, 2.6f, 0f))
        pL.box(1.35f, 5.2f, 1.35f)
        val pR = builder.part("pR", GL20.GL_TRIANGLES, attrs, stoneMat)
        pR.setVertexTransform(Matrix4().setToTranslation(3.0f, 2.6f, 0f))
        pR.box(1.35f, 5.2f, 1.35f)

        val arch = builder.part("arch", GL20.GL_TRIANGLES, attrs, stoneMat)
        arch.setVertexTransform(Matrix4().setToTranslation(0f, 5.35f, 0f))
        arch.box(7.9f, 1.2f, 1.55f)

        val crest = builder.part("crest", GL20.GL_TRIANGLES, attrs, goldMat)
        crest.setVertexTransform(Matrix4().setToTranslation(0f, 6.0f, 0f))
        crest.sphere(1.6f, 1.6f, 0.5f, 12, 8)
        return builder.end()
    }

    fun createSunGateDoor(): Model =
        builder.createBox(
            4.8f,
            4.4f,
            0.5f,
            mat(0xFFFF9F1C, emissiveHex = 0xFFBA5800, alpha = 0.62f, specularStrength = 0.9f, shininess = 60f),
            attrs
        )

    fun createCloud(): Model {
        builder.begin()
        val m = mat(0xFFF8FAFC, emissiveHex = 0xFF283747, alpha = 0.86f, specularStrength = 0.05f)
        val c1 = builder.part("c1", GL20.GL_TRIANGLES, attrs, m)
        c1.sphere(4.8f, 2.0f, 3.2f, 10, 7)
        val c2 = builder.part("c2", GL20.GL_TRIANGLES, attrs, m)
        c2.setVertexTransform(Matrix4().setToTranslation(2.4f, -0.3f, 0.2f))
        c2.sphere(3.4f, 1.6f, 2.5f, 9, 6)
        val c3 = builder.part("c3", GL20.GL_TRIANGLES, attrs, m)
        c3.setVertexTransform(Matrix4().setToTranslation(-2.4f, -0.35f, -0.2f))
        c3.sphere(3.1f, 1.5f, 2.3f, 9, 6)
        return builder.end()
    }

    fun createCentralBeacon(): Model {
        builder.begin()
        val stone = builder.part(
            "ped",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFC5C0B5, specularStrength = 0.45f, shininess = 28f, texture = textures?.stone, uvScale = 2.0f)
        )
        stone.setVertexTransform(Matrix4().setToTranslation(0f, 0.14f, 0f))
        stone.cylinder(4.4f, 0.36f, 4.4f, 12)
        val ring = builder.part(
            "ring",
            GL20.GL_TRIANGLES,
            attrs,
            mat(0xFFFFB703, emissiveHex = 0xFF8C5B00, specularStrength = 0.9f, shininess = 60f)
        )
        ring.setVertexTransform(Matrix4().setToTranslation(0f, 0.28f, 0f))
        ring.cylinder(2.7f, 0.38f, 2.7f, 12)
        return builder.end()
    }

    /**
     * Bright glowing 3D directional guide arrow pointing along +Z so players can follow
     * objectives intuitively without reading hint text.
     */
    fun createGuideArrow(): Model {
        builder.begin()
        val arrowMat = mat(
            0xFFFFCA3A,
            emissiveHex = 0xFFFFB703,
            specularStrength = 0.95f,
            shininess = 64f
        )
        val shaft = builder.part("arrowShaft", GL20.GL_TRIANGLES, attrs, arrowMat)
        shaft.setVertexTransform(Matrix4().setToTranslation(0f, 0f, -0.35f))
        shaft.box(0.42f, 0.16f, 0.95f)
        val head = builder.part("arrowHead", GL20.GL_TRIANGLES, attrs, arrowMat)
        head.setVertexTransform(Matrix4().setToTranslation(0f, 0f, 0.45f).rotate(Vector3.X, 90f))
        head.cone(1.05f, 0.95f, 0.28f, 4)
        return builder.end()
    }

    /**
     * Scenic striped coastal lighthouse landmark giving the enlarged island an unmistakable silhouette.
     */
    fun createLighthouse(): Model {
        builder.begin()
        val stoneMat = mat(0xFFD5D0C5, specularStrength = 0.28f, shininess = 20f, texture = textures?.stone, uvScale = 2.0f)
        val whiteMat = mat(0xFFF8FAFC, specularStrength = 0.35f, shininess = 24f)
        val coralMat = mat(0xFFE05A47, specularStrength = 0.35f, shininess = 26f)
        val darkMat = mat(0xFF1E293B, specularStrength = 0.65f, shininess = 42f)
        val beaconMat = mat(0xFFFFE066, emissiveHex = 0xFFFFB703, specularStrength = 1.0f, shininess = 72f)

        val foundation = builder.part("lhFound", GL20.GL_TRIANGLES, attrs, stoneMat)
        foundation.setVertexTransform(Matrix4().setToTranslation(0f, 0.55f, 0f))
        foundation.cylinder(5.2f, 1.1f, 5.8f, 12)

        val tier1 = builder.part("lhT1", GL20.GL_TRIANGLES, attrs, whiteMat)
        tier1.setVertexTransform(Matrix4().setToTranslation(0f, 2.35f, 0f))
        tier1.cylinder(3.4f, 2.5f, 4.0f, 12)

        val tier2 = builder.part("lhT2", GL20.GL_TRIANGLES, attrs, coralMat)
        tier2.setVertexTransform(Matrix4().setToTranslation(0f, 4.65f, 0f))
        tier2.cylinder(2.9f, 2.1f, 3.4f, 12)

        val tier3 = builder.part("lhT3", GL20.GL_TRIANGLES, attrs, whiteMat)
        tier3.setVertexTransform(Matrix4().setToTranslation(0f, 6.75f, 0f))
        tier3.cylinder(2.45f, 2.1f, 2.9f, 12)

        val tier4 = builder.part("lhT4", GL20.GL_TRIANGLES, attrs, coralMat)
        tier4.setVertexTransform(Matrix4().setToTranslation(0f, 8.75f, 0f))
        tier4.cylinder(2.15f, 1.9f, 2.45f, 12)

        val deck = builder.part("lhDeck", GL20.GL_TRIANGLES, attrs, darkMat)
        deck.setVertexTransform(Matrix4().setToTranslation(0f, 9.85f, 0f))
        deck.cylinder(3.15f, 0.36f, 3.15f, 12)

        val glass = builder.part("lhBeacon", GL20.GL_TRIANGLES, attrs, beaconMat)
        glass.setVertexTransform(Matrix4().setToTranslation(0f, 10.95f, 0f))
        glass.cylinder(1.65f, 1.85f, 1.65f, 12)

        val roof = builder.part("lhRoof", GL20.GL_TRIANGLES, attrs, coralMat)
        roof.setVertexTransform(Matrix4().setToTranslation(0f, 12.65f, 0f))
        roof.cone(2.6f, 1.75f, 2.6f, 12)

        val spire = builder.part("lhSpire", GL20.GL_TRIANGLES, attrs, darkMat)
        spire.setVertexTransform(Matrix4().setToTranslation(0f, 13.95f, 0f))
        spire.cylinder(0.14f, 1.0f, 0.22f, 8)

        return builder.end()
    }

    /**
     * Lush multi-canopy broadleaf oak tree giving natural silhouette variety alongside pines.
     */
    fun createOakTree(foliageHex: Long = 0xFF3DA35D): Model {
        builder.begin()
        val trunkMat = mat(0xFF9C6D46, specularStrength = 0.08f, texture = textures?.bark, uvScale = 1.6f)
        val leafMain = mat(foliageHex, specularStrength = 0.14f, texture = textures?.foliage, uvScale = 1.8f)
        val leafLight = mat(foliageHex, emissiveHex = 0xFF0E2916, specularStrength = 0.18f, texture = textures?.foliage, uvScale = 1.5f)

        val trunk = builder.part("oakTrunk", GL20.GL_TRIANGLES, attrs, trunkMat)
        trunk.setVertexTransform(Matrix4().setToTranslation(0f, 1.45f, 0f))
        trunk.cylinder(0.62f, 2.9f, 0.85f, 8)

        val root = builder.part("oakRoot", GL20.GL_TRIANGLES, attrs, trunkMat)
        root.setVertexTransform(Matrix4().setToTranslation(0f, 0.25f, 0f))
        root.cone(1.65f, 0.55f, 1.65f, 7)

        val cMain = builder.part("oakC1", GL20.GL_TRIANGLES, attrs, leafMain)
        cMain.setVertexTransform(Matrix4().setToTranslation(0f, 3.6f, 0f))
        cMain.sphere(3.6f, 2.8f, 3.4f, 9, 7)

        val cLeft = builder.part("oakC2", GL20.GL_TRIANGLES, attrs, leafLight)
        cLeft.setVertexTransform(Matrix4().setToTranslation(-1.15f, 3.1f, 0.6f))
        cLeft.sphere(2.3f, 2.0f, 2.2f, 8, 6)

        val cRight = builder.part("oakC3", GL20.GL_TRIANGLES, attrs, leafMain)
        cRight.setVertexTransform(Matrix4().setToTranslation(1.1f, 3.25f, -0.5f))
        cRight.sphere(2.2f, 1.95f, 2.3f, 8, 6)

        val cTop = builder.part("oakC4", GL20.GL_TRIANGLES, attrs, leafLight)
        cTop.setVertexTransform(Matrix4().setToTranslation(0.15f, 4.7f, 0.1f))
        cTop.sphere(2.2f, 1.65f, 2.1f, 8, 6)

        return builder.end()
    }

    /**
     * Cozy Mediterranean coastal cottage with plaster walls, stone base, timber framing,
     * pitched tiled roof, chimney, arched wooden door, and glowing warm windows.
     */
    fun createCottage(roofHex: Long = 0xFFD95D39): Model {
        builder.begin()
        val stoneMat = mat(0xFFC8C2B5, specularStrength = 0.22f, texture = textures?.stone, uvScale = 2.0f)
        val wallMat = mat(0xFFFFF8E8, specularStrength = 0.14f, shininess = 8f)
        val timberMat = mat(0xFF7A5033, specularStrength = 0.16f, texture = textures?.bark, uvScale = 1.6f)
        val roofMat = mat(roofHex, specularStrength = 0.25f, shininess = 18f)
        val windowMat = mat(0xFFFFDE7A, emissiveHex = 0xFFFF9F1C, specularStrength = 0.9f, shininess = 60f)
        val doorMat = mat(0xFF8C5A3C, specularStrength = 0.2f, texture = textures?.wood, uvScale = 1.5f)

        val base = builder.part("ctBase", GL20.GL_TRIANGLES, attrs, stoneMat)
        base.setVertexTransform(Matrix4().setToTranslation(0f, 0.35f, 0f))
        base.box(4.6f, 0.7f, 3.8f)

        val walls = builder.part("ctWall", GL20.GL_TRIANGLES, attrs, wallMat)
        walls.setVertexTransform(Matrix4().setToTranslation(0f, 1.85f, 0f))
        walls.box(4.2f, 2.4f, 3.4f)

        // Timber corner posts
        listOf(-2.12f to -1.72f, 2.12f to -1.72f, -2.12f to 1.72f, 2.12f to 1.72f).forEachIndexed { i, (px, pz) ->
            val post = builder.part("ctPost$i", GL20.GL_TRIANGLES, attrs, timberMat)
            post.setVertexTransform(Matrix4().setToTranslation(px, 1.85f, pz))
            post.box(0.28f, 2.48f, 0.28f)
        }

        // Pitched gabled roof built from two angled slopes + ridge beam
        val roofL = builder.part("ctRoofL", GL20.GL_TRIANGLES, attrs, roofMat)
        roofL.setVertexTransform(Matrix4().setToTranslation(0f, 3.85f, -1.05f).rotate(Vector3.X, -34f))
        roofL.box(5.0f, 0.32f, 2.95f)

        val roofR = builder.part("ctRoofR", GL20.GL_TRIANGLES, attrs, roofMat)
        roofR.setVertexTransform(Matrix4().setToTranslation(0f, 3.85f, 1.05f).rotate(Vector3.X, 34f))
        roofR.box(5.0f, 0.32f, 2.95f)

        val ridge = builder.part("ctRidge", GL20.GL_TRIANGLES, attrs, timberMat)
        ridge.setVertexTransform(Matrix4().setToTranslation(0f, 4.72f, 0f))
        ridge.box(5.12f, 0.28f, 0.34f)

        // Stone chimney
        val chimney = builder.part("ctChimney", GL20.GL_TRIANGLES, attrs, stoneMat)
        chimney.setVertexTransform(Matrix4().setToTranslation(1.25f, 4.45f, -0.75f))
        chimney.box(0.75f, 1.9f, 0.75f)
        val chimCap = builder.part("ctChimCap", GL20.GL_TRIANGLES, attrs, roofMat)
        chimCap.setVertexTransform(Matrix4().setToTranslation(1.25f, 5.45f, -0.75f))
        chimCap.box(0.95f, 0.22f, 0.95f)

        // Door & porch canopy
        val door = builder.part("ctDoor", GL20.GL_TRIANGLES, attrs, doorMat)
        door.setVertexTransform(Matrix4().setToTranslation(0f, 1.38f, 1.73f))
        door.box(1.05f, 1.72f, 0.14f)
        val canopy = builder.part("ctCanopy", GL20.GL_TRIANGLES, attrs, timberMat)
        canopy.setVertexTransform(Matrix4().setToTranslation(0f, 2.38f, 2.02f).rotate(Vector3.X, 16f))
        canopy.box(1.45f, 0.14f, 0.72f)

        // Warm glowing windows on front, sides, and back
        listOf(
            Triple(-1.35f, 1.85f, 1.74f) to Triple(0.72f, 0.78f, 0.1f),
            Triple(1.35f, 1.85f, 1.74f) to Triple(0.72f, 0.78f, 0.1f),
            Triple(-2.14f, 1.85f, 0f) to Triple(0.1f, 0.78f, 0.85f),
            Triple(2.14f, 1.85f, 0f) to Triple(0.1f, 0.78f, 0.85f)
        ).forEachIndexed { i, (pos, sz) ->
            val win = builder.part("ctWin$i", GL20.GL_TRIANGLES, attrs, windowMat)
            win.setVertexTransform(Matrix4().setToTranslation(pos.first, pos.second, pos.third))
            win.box(sz.first, sz.second, sz.third)
        }

        return builder.end()
    }

    /**
     * Tapered stone-and-plaster coastal windmill tower (pairs with animated createWindmillBlades()).
     */
    fun createWindmillTower(): Model {
        builder.begin()
        val stoneMat = mat(0xFFBEB7AA, specularStrength = 0.24f, texture = textures?.stone, uvScale = 2.2f)
        val plasterMat = mat(0xFFFAF3E0, specularStrength = 0.16f)
        val roofMat = mat(0xFF2B6CB0, specularStrength = 0.3f, shininess = 22f)
        val timberMat = mat(0xFF6F4E37, specularStrength = 0.15f, texture = textures?.bark, uvScale = 1.6f)
        val windowMat = mat(0xFFFFDE7A, emissiveHex = 0xFFFF9F1C, specularStrength = 0.9f)

        val base = builder.part("wmBase", GL20.GL_TRIANGLES, attrs, stoneMat)
        base.setVertexTransform(Matrix4().setToTranslation(0f, 1.25f, 0f))
        base.cylinder(3.9f, 2.5f, 4.6f, 10)

        val body = builder.part("wmBody", GL20.GL_TRIANGLES, attrs, plasterMat)
        body.setVertexTransform(Matrix4().setToTranslation(0f, 4.8f, 0f))
        body.cylinder(2.6f, 4.8f, 3.8f, 10)

        val trim = builder.part("wmTrim", GL20.GL_TRIANGLES, attrs, timberMat)
        trim.setVertexTransform(Matrix4().setToTranslation(0f, 7.2f, 0f))
        trim.cylinder(3.05f, 0.32f, 3.05f, 10)

        val roof = builder.part("wmRoof", GL20.GL_TRIANGLES, attrs, roofMat)
        roof.setVertexTransform(Matrix4().setToTranslation(0f, 8.6f, 0f))
        roof.cone(3.35f, 2.7f, 3.35f, 10)

        val door = builder.part("wmDoor", GL20.GL_TRIANGLES, attrs, timberMat)
        door.setVertexTransform(Matrix4().setToTranslation(0f, 1.0f, 2.15f))
        door.box(0.95f, 1.8f, 0.25f)

        val win = builder.part("wmWin", GL20.GL_TRIANGLES, attrs, windowMat)
        win.setVertexTransform(Matrix4().setToTranslation(0f, 4.5f, 1.65f))
        win.box(0.65f, 0.85f, 0.22f)

        return builder.end()
    }

    /**
     * Four rotating wooden-and-canvas windmill sails spinning around local Z axis.
     */
    fun createWindmillBlades(): Model {
        builder.begin()
        val woodMat = mat(0xFF7A5033, specularStrength = 0.2f, texture = textures?.wood, uvScale = 1.6f)
        val sailMat = mat(0xFFFFF8E7, specularStrength = 0.14f, shininess = 8f)

        val hub = builder.part("wmHub", GL20.GL_TRIANGLES, attrs, woodMat)
        hub.setVertexTransform(Matrix4().setToRotation(Vector3.X, 90f))
        hub.cylinder(0.68f, 0.72f, 0.68f, 8)

        for (i in 0 until 4) {
            val angle = i * 90f
            val arm = builder.part("wmArm$i", GL20.GL_TRIANGLES, attrs, woodMat)
            arm.setVertexTransform(Matrix4().setToRotation(Vector3.Z, angle).translate(0f, 2.15f, 0.12f))
            arm.box(0.22f, 4.3f, 0.16f)

            val sail = builder.part("wmSail$i", GL20.GL_TRIANGLES, attrs, sailMat)
            sail.setVertexTransform(Matrix4().setToRotation(Vector3.Z, angle).translate(0.55f, 2.55f, 0.18f))
            sail.box(0.95f, 3.0f, 0.06f)
        }

        return builder.end()
    }

    /**
     * Sturdy timber boat dock pier projecting into the turquoise lagoon.
     */
    fun createDockPier(): Model {
        builder.begin()
        val deckMat = mat(0xFFCFA072, specularStrength = 0.16f, texture = textures?.wood, uvScale = 2.2f)
        val postMat = mat(0xFF7A5033, specularStrength = 0.12f, texture = textures?.bark, uvScale = 1.5f)
        val capMat = mat(0xFFE0B450, specularStrength = 0.65f, shininess = 36f)

        val deck = builder.part("dkDeck", GL20.GL_TRIANGLES, attrs, deckMat)
        deck.setVertexTransform(Matrix4().setToTranslation(0f, -0.78f, 0f))
        deck.box(6.6f, 0.34f, 3.0f)

        listOf(-2.8f, 0f, 2.8f).forEachIndexed { idx, px ->
            listOf(-1.25f, 1.25f).forEachIndexed { j, pz ->
                val post = builder.part("dkP${idx}_$j", GL20.GL_TRIANGLES, attrs, postMat)
                post.setVertexTransform(Matrix4().setToTranslation(px, -2.5f, pz))
                post.cylinder(0.36f, 5.4f, 0.42f, 7)
                if (idx == 0 || idx == 2) {
                    val cap = builder.part("dkC${idx}_$j", GL20.GL_TRIANGLES, attrs, capMat)
                    cap.setVertexTransform(Matrix4().setToTranslation(px, 0.22f, pz))
                    cap.sphere(0.42f, 0.28f, 0.42f, 6, 4)
                }
            }
        }
        return builder.end()
    }

    /**
     * Charming wooden sailboat with striped billowing sail floating in the turquoise lagoon.
     */
    fun createSailboat(sailStripeHex: Long = 0xFFE05A47): Model {
        builder.begin()
        val hullMat = mat(0xFF8C5A3C, specularStrength = 0.22f, texture = textures?.wood, uvScale = 1.8f)
        val trimMat = mat(0xFFFFF8E8, specularStrength = 0.25f)
        val mastMat = mat(0xFF6B4423, specularStrength = 0.14f, texture = textures?.bark, uvScale = 1.2f)
        val sailMat = mat(0xFFFFFBF2, specularStrength = 0.16f)
        val stripeMat = mat(sailStripeHex, specularStrength = 0.22f)

        val hull = builder.part("sbHull", GL20.GL_TRIANGLES, attrs, hullMat)
        hull.setVertexTransform(Matrix4().setToTranslation(0f, 0.3f, 0f))
        hull.box(2.1f, 0.88f, 4.4f)

        val bow = builder.part("sbBow", GL20.GL_TRIANGLES, attrs, hullMat)
        bow.setVertexTransform(Matrix4().setToTranslation(0f, 0.38f, 2.75f).rotate(Vector3.X, 90f))
        bow.cone(2.1f, 1.55f, 0.92f, 4)

        val gunwale = builder.part("sbTrim", GL20.GL_TRIANGLES, attrs, trimMat)
        gunwale.setVertexTransform(Matrix4().setToTranslation(0f, 0.78f, 0f))
        gunwale.box(2.26f, 0.16f, 4.5f)

        val mast = builder.part("sbMast", GL20.GL_TRIANGLES, attrs, mastMat)
        mast.setVertexTransform(Matrix4().setToTranslation(0f, 2.85f, 0.15f))
        mast.cylinder(0.18f, 4.8f, 0.24f, 7)

        val mainSail = builder.part("sbSail", GL20.GL_TRIANGLES, attrs, sailMat)
        mainSail.setVertexTransform(Matrix4().setToTranslation(0f, 3.2f, -0.35f).rotate(Vector3.Y, 90f))
        mainSail.box(0.16f, 3.35f, 2.65f)

        val stripe = builder.part("sbStripe", GL20.GL_TRIANGLES, attrs, stripeMat)
        stripe.setVertexTransform(Matrix4().setToTranslation(0f, 3.2f, -0.35f).rotate(Vector3.Y, 90f))
        stripe.box(0.22f, 0.68f, 2.68f)

        val pennant = builder.part("sbFlag", GL20.GL_TRIANGLES, attrs, stripeMat)
        pennant.setVertexTransform(Matrix4().setToTranslation(0f, 5.2f, -0.32f).rotate(Vector3.X, -90f))
        pennant.cone(0.32f, 0.95f, 0.12f, 4)

        return builder.end()
    }

    /**
     * Cozy stone-ring campfire with warm glowing embers in the central plaza.
     */
    fun createCampfire(): Model {
        builder.begin()
        val rockMat = mat(0xFF9A9288, specularStrength = 0.2f, texture = textures?.cliff, uvScale = 1.4f)
        val logMat = mat(0xFF6B4423, specularStrength = 0.1f, texture = textures?.bark, uvScale = 1.2f)
        val flameOut = mat(0xFFFF6B35, emissiveHex = 0xFFFF5500, specularStrength = 0.9f)
        val flameIn = mat(0xFFFFE066, emissiveHex = 0xFFFFB703, specularStrength = 1.0f)

        for (i in 0 until 8) {
            val ang = i * 45.0 * Math.PI / 180.0
            val r = 0.92f
            val st = builder.part("cfR$i", GL20.GL_TRIANGLES, attrs, rockMat)
            st.setVertexTransform(Matrix4().setToTranslation(Math.cos(ang).toFloat() * r, 0.16f, Math.sin(ang).toFloat() * r))
            st.sphere(0.46f, 0.34f, 0.44f, 6, 4)
        }
        val l1 = builder.part("cfL1", GL20.GL_TRIANGLES, attrs, logMat)
        l1.setVertexTransform(Matrix4().setToTranslation(0f, 0.22f, 0f).rotate(Vector3.Y, 30f).rotate(Vector3.Z, 78f))
        l1.cylinder(0.22f, 1.35f, 0.22f, 6)
        val l2 = builder.part("cfL2", GL20.GL_TRIANGLES, attrs, logMat)
        l2.setVertexTransform(Matrix4().setToTranslation(0f, 0.22f, 0f).rotate(Vector3.Y, -35f).rotate(Vector3.Z, -78f))
        l2.cylinder(0.22f, 1.35f, 0.22f, 6)

        val f1 = builder.part("cfF1", GL20.GL_TRIANGLES, attrs, flameOut)
        f1.setVertexTransform(Matrix4().setToTranslation(0f, 0.72f, 0f))
        f1.cone(0.88f, 1.15f, 0.88f, 6)
        val f2 = builder.part("cfF2", GL20.GL_TRIANGLES, attrs, flameIn)
        f2.setVertexTransform(Matrix4().setToTranslation(0f, 0.9f, 0f))
        f2.cone(0.48f, 0.92f, 0.48f, 6)

        return builder.end()
    }

    /**
     * Wooden crossroads signpost pointing toward the 4 crystal islands.
     */
    fun createSignpost(): Model {
        builder.begin()
        val woodMat = mat(0xFF7A5033, specularStrength = 0.14f, texture = textures?.bark, uvScale = 1.5f)
        val boardMat = mat(0xFFD9B382, specularStrength = 0.16f, texture = textures?.wood, uvScale = 1.6f)

        val pole = builder.part("spPole", GL20.GL_TRIANGLES, attrs, woodMat)
        pole.setVertexTransform(Matrix4().setToTranslation(0f, 1.25f, 0f))
        pole.cylinder(0.24f, 2.5f, 0.28f, 7)

        val b1 = builder.part("spB1", GL20.GL_TRIANGLES, attrs, boardMat)
        b1.setVertexTransform(Matrix4().setToTranslation(-0.48f, 2.05f, 0f))
        b1.box(1.15f, 0.34f, 0.1f)
        val b2 = builder.part("spB2", GL20.GL_TRIANGLES, attrs, boardMat)
        b2.setVertexTransform(Matrix4().setToTranslation(0.48f, 1.65f, 0.06f).rotate(Vector3.Y, 15f))
        b2.box(1.15f, 0.34f, 0.1f)

        return builder.end()
    }

    /**
     * Lightweight stylized white seagull soaring high above the lagoon.
     */
    fun createSeagull(): Model {
        builder.begin()
        val whiteMat = mat(0xFFFFFFFF, emissiveHex = 0xFF334155, specularStrength = 0.2f)
        val wL = builder.part("sgL", GL20.GL_TRIANGLES, attrs, whiteMat)
        wL.setVertexTransform(Matrix4().setToTranslation(-0.55f, 0.08f, 0f).rotate(Vector3.Z, 18f))
        wL.box(1.25f, 0.08f, 0.36f)
        val wR = builder.part("sgR", GL20.GL_TRIANGLES, attrs, whiteMat)
        wR.setVertexTransform(Matrix4().setToTranslation(0.55f, 0.08f, 0f).rotate(Vector3.Z, -18f))
        wR.box(1.25f, 0.08f, 0.36f)
        return builder.end()
    }
}
