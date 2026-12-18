package com.example.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom GLSL atmospheric Sky Dome with sunlit horizon disc, soft scattering haze,
 * and stylized drifting high-altitude cloud bands.
 */
class AtmosphericSkyDome {

    private val shader: ShaderProgram
    private val mesh: Mesh
    private val sunDir = Vector3(-0.52f, 0.40f, -0.75f).nor()

    init {
        val vertexShader = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            attribute vec3 a_position;
            uniform mat4 u_projView;
            uniform vec3 u_camPos;
            varying vec3 v_dir;
            void main() {
                v_dir = normalize(a_position);
                vec3 worldPos = a_position * 150.0 + u_camPos;
                gl_Position = u_projView * vec4(worldPos, 1.0);
            }
        """.trimIndent()

        val fragmentShader = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec3 v_dir;
            uniform vec3 u_sunDir;
            uniform vec3 u_zenith;
            uniform vec3 u_horizon;
            uniform vec3 u_ground;
            uniform float u_time;

            void main() {
                vec3 dir = normalize(v_dir);
                float h = clamp(dir.y, -1.0, 1.0);
                vec3 skyCol = mix(u_horizon, u_zenith, pow(clamp(h, 0.0, 1.0), 0.52));
                skyCol = mix(skyCol, u_ground, smoothstep(0.0, -0.26, h));

                // Soft atmospheric scattering haze band near horizon
                float haze = exp(-abs(h) * 7.5) * 0.48;
                skyCol += vec3(1.0, 0.90, 0.72) * haze;

                // Subtle sunlit distant cumulus veil on upper sky
                if (h > 0.04) {
                    vec2 skyUv = dir.xz / (h + 0.35);
                    float c1 = sin(skyUv.x * 1.4 + u_time * 0.04) * cos(skyUv.y * 1.2 - u_time * 0.03);
                    float c2 = sin(skyUv.x * 2.9 - skyUv.y * 2.2 + u_time * 0.05) * 0.5;
                    float cloud = smoothstep(0.28, 0.85, c1 + c2) * smoothstep(0.04, 0.25, h) * (1.0 - smoothstep(0.55, 0.95, h));
                    skyCol = mix(skyCol, vec3(0.99, 0.98, 0.96), cloud * 0.32);
                }

                // Crisp sun disc + soft volumetric halo
                float sunDot = max(dot(dir, normalize(u_sunDir)), 0.0);
                float sunHalo = pow(sunDot, 12.0) * 0.42 + pow(sunDot, 96.0) * 0.72;
                float sunDisc = smoothstep(0.9968, 0.9992, sunDot) * 1.5;
                skyCol += vec3(1.0, 0.93, 0.74) * (sunHalo + sunDisc);

                gl_FragColor = vec4(skyCol, 1.0);
            }
        """.trimIndent()

        ShaderProgram.pedantic = false
        shader = ShaderProgram(vertexShader, fragmentShader)
        if (!shader.isCompiled) {
            Gdx.app.error("SkyDome", "Shader compile error: ${shader.log}")
        }
        mesh = buildSphereMesh(24, 16)
    }

    fun render(camera: Camera, elapsed: Float) {
        if (!shader.isCompiled) return
        val wrappedTime = elapsed % 628.3185f
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(false)
        shader.bind()
        shader.setUniformMatrix("u_projView", camera.combined)
        shader.setUniformf("u_camPos", camera.position)
        shader.setUniformf("u_sunDir", sunDir)
        shader.setUniformf("u_zenith", 0.07f, 0.28f, 0.56f)
        shader.setUniformf("u_horizon", 0.56f, 0.82f, 0.94f)
        shader.setUniformf("u_ground", 0.06f, 0.30f, 0.44f)
        shader.setUniformf("u_time", wrappedTime)
        mesh.render(shader, GL20.GL_TRIANGLES)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glEnable(GL20.GL_CULL_FACE)
    }

    fun dispose() {
        shader.dispose()
        mesh.dispose()
    }

    private fun buildSphereMesh(slices: Int, stacks: Int): Mesh {
        val verts = FloatArray((slices + 1) * (stacks + 1) * 3)
        var vi = 0
        for (st in 0..stacks) {
            val phi = Math.PI * st / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (sl in 0..slices) {
                val theta = 2.0 * Math.PI * sl / slices
                verts[vi++] = sinP * cos(theta).toFloat()
                verts[vi++] = cosP
                verts[vi++] = sinP * sin(theta).toFloat()
            }
        }
        val indices = ShortArray(slices * stacks * 6)
        var ii = 0
        val stride = slices + 1
        for (st in 0 until stacks) {
            for (sl in 0 until slices) {
                val a = (st * stride + sl).toShort()
                val b = ((st + 1) * stride + sl).toShort()
                val c = ((st + 1) * stride + sl + 1).toShort()
                val d = (st * stride + sl + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = c
                indices[ii++] = a; indices[ii++] = c; indices[ii++] = d
            }
        }
        return Mesh(
            true,
            verts.size / 3,
            indices.size,
            VertexAttribute(VertexAttributes.Usage.Position, 3, ShaderProgram.POSITION_ATTRIBUTE)
        ).apply {
            setVertices(verts)
            setIndices(indices)
        }
    }
}

/**
 * Animated GLSL 3D Ocean Water Shader sitting strictly below all island beaches (y = -2.9,
 * calm wave crests max -2.56 so islands and bridges are NEVER flooded).
 * Features Fresnel sky reflection, dual-layer wave normals, sun glints, crisp shoreline surf rings
 * around ALL 5 islands, and seamless atmospheric horizon fog.
 */
class OceanWaterShader {

    private val shader: ShaderProgram
    private val mesh: Mesh
    private val sunDir = Vector3(-0.52f, 0.40f, -0.75f).nor()
    private val fogColor = Color(0.56f, 0.82f, 0.94f, 1f)

    init {
        val vertexShader = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            attribute vec3 a_position;
            uniform mat4 u_projView;
            uniform float u_time;
            varying vec3 v_worldPos;
            varying vec3 v_normal;
            varying float v_waveH;

            void main() {
                vec3 pos = a_position;
                float w1 = sin(pos.x * 0.22 + u_time * 1.25) * cos(pos.z * 0.18 + u_time * 0.95);
                float w2 = sin((pos.x * 0.16 - pos.z * 0.25) + u_time * 1.55);
                float w3 = cos(pos.x * 0.46 + pos.z * 0.40 - u_time * 1.95) * 0.35;
                // Calm controlled amplitude (±0.34 max) so waves never clip island beaches
                float h = (w1 * 0.16 + w2 * 0.11 + w3 * 0.07);
                pos.y += h;

                float dx = cos(pos.x * 0.22 + u_time * 1.25) * 0.08 + cos(pos.x * 0.16 - pos.z * 0.25 + u_time * 1.55) * 0.06;
                float dz = -sin(pos.z * 0.18 + u_time * 0.95) * 0.07 - cos(pos.x * 0.16 - pos.z * 0.25 + u_time * 1.55) * 0.07;
                v_normal = normalize(vec3(-dx, 1.0, -dz));
                v_worldPos = pos;
                v_waveH = h;
                gl_Position = u_projView * vec4(pos, 1.0);
            }
        """.trimIndent()

        val fragmentShader = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec3 v_worldPos;
            varying vec3 v_normal;
            varying float v_waveH;
            uniform vec3 u_camPos;
            uniform vec3 u_sunDir;
            uniform vec3 u_fogColor;
            uniform float u_time;

            float rectDist(vec2 p, vec2 center, vec2 halfExt) {
                vec2 d = abs(p - center) - halfExt;
                return length(max(d, vec2(0.0)));
            }

            void main() {
                // High-frequency micro-ripple normal perturbation for crisp 4K water shimmer
                float r1 = sin(v_worldPos.x * 1.8 + v_worldPos.z * 1.3 + u_time * 2.2);
                float r2 = cos(v_worldPos.x * 2.4 - v_worldPos.z * 1.9 - u_time * 1.8);
                vec3 N = normalize(v_normal + vec3(r1 * 0.045, 0.0, r2 * 0.045));
                vec3 V = normalize(u_camPos - v_worldPos);
                vec3 L = normalize(u_sunDir);
                vec3 H = normalize(L + V);

                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.4);
                vec3 deepCol = vec3(0.02, 0.24, 0.42);
                vec3 shallowCol = vec3(0.06, 0.64, 0.74);
                vec3 skyRefl = vec3(0.56, 0.84, 0.96);

                // Signed distance to all 5 islands for accurate shallow turquoise lagoons & surf foam
                float dHub = rectDist(v_worldPos.xz, vec2(0.0, 0.0), vec2(11.8, 11.8));
                float dW = rectDist(v_worldPos.xz, vec2(-22.0, 0.0), vec2(6.5, 6.5));
                float dN = rectDist(v_worldPos.xz, vec2(0.0, -22.0), vec2(6.7, 6.5));
                float dE = rectDist(v_worldPos.xz, vec2(22.0, 0.0), vec2(6.5, 6.7));
                float dS = rectDist(v_worldPos.xz, vec2(0.0, 22.0), vec2(7.1, 6.5));
                float shoreDist = min(dHub, min(min(dW, dN), min(dE, dS)));

                float shallowFactor = 1.0 - smoothstep(0.0, 14.0, shoreDist);
                vec3 baseWater = mix(deepCol, shallowCol, clamp(shallowFactor * 0.9 + v_waveH * 0.85, 0.0, 1.0));
                vec3 col = mix(baseWater, skyRefl, clamp(fresnel * 0.82, 0.0, 0.78));

                // Shimmering sunlight glints on wave facets
                float spec = pow(max(dot(N, H), 0.0), 110.0) * 1.65;
                float broadSpec = pow(max(dot(N, H), 0.0), 20.0) * 0.26;
                col += vec3(1.0, 0.95, 0.82) * (spec + broadSpec);

                // Animated shoreline surf foam around every island
                float waveRing = 0.55 + 0.45 * sin(shoreDist * 2.5 - u_time * 2.6 + r1 * 0.5);
                float shoreFoam = (1.0 - smoothstep(0.0, 2.2, shoreDist)) * waveRing * 0.85;
                float crestFoam = smoothstep(0.18, 0.34, v_waveH) * 0.32;
                col = mix(col, vec3(0.95, 0.99, 1.0), clamp(shoreFoam + crestFoam, 0.0, 0.82));

                // Atmospheric distance fog matching SkyDome horizon
                float camDist = length(u_camPos - v_worldPos);
                float fogAmount = smoothstep(38.0, 118.0, camDist);
                col = mix(col, u_fogColor, fogAmount);

                gl_FragColor = vec4(col, 0.93);
            }
        """.trimIndent()

        ShaderProgram.pedantic = false
        shader = ShaderProgram(vertexShader, fragmentShader)
        if (!shader.isCompiled) {
            Gdx.app.error("OceanShader", "Shader compile error: ${shader.log}")
        }
        // Lower ocean strictly beneath beaches (-1.56f) so islands never flood or z-fight
        mesh = buildOceanGrid(gridSize = 72, span = 220f, yLevel = OCEAN_Y_LEVEL)
    }

    fun render(camera: Camera, elapsed: Float) {
        if (!shader.isCompiled) return
        val wrappedTime = elapsed % 628.3185f
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_projView", camera.combined)
        shader.setUniformf("u_time", wrappedTime)
        shader.setUniformf("u_camPos", camera.position)
        shader.setUniformf("u_sunDir", sunDir)
        shader.setUniformf("u_fogColor", fogColor.r, fogColor.g, fogColor.b)
        mesh.render(shader, GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        Gdx.gl.glDepthMask(true)
    }

    fun dispose() {
        shader.dispose()
        mesh.dispose()
    }

    private fun buildOceanGrid(gridSize: Int, span: Float, yLevel: Float): Mesh {
        val count = gridSize + 1
        val verts = FloatArray(count * count * 3)
        val half = span * 0.5f
        val step = span / gridSize
        var vi = 0
        for (z in 0..gridSize) {
            for (x in 0..gridSize) {
                verts[vi++] = -half + x * step
                verts[vi++] = yLevel
                verts[vi++] = -half + z * step
            }
        }
        val indices = ShortArray(gridSize * gridSize * 6)
        var ii = 0
        for (z in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val a = (z * count + x).toShort()
                val b = ((z + 1) * count + x).toShort()
                val c = ((z + 1) * count + x + 1).toShort()
                val d = (z * count + x + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = c
                indices[ii++] = a; indices[ii++] = c; indices[ii++] = d
            }
        }
        return Mesh(
            true,
            verts.size / 3,
            indices.size,
            VertexAttribute(VertexAttributes.Usage.Position, 3, ShaderProgram.POSITION_ATTRIBUTE)
        ).apply {
            setVertices(verts)
            setIndices(indices)
        }
    }

    companion object {
        const val OCEAN_Y_LEVEL = -2.9f
    }
}
