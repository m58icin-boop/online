package com.example.world

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates crisp, seamless, mipmapped procedural textures in memory so island grass,
 * carved cobblestone paths, sandy beaches, basalt cliffs, timber planks, pine foliage,
 * and bark look richly detailed at 4K-like clarity without external downloads.
 */
class ProceduralTextures {

    val grass: Texture
    val stone: Texture
    val sand: Texture
    val cliff: Texture
    val wood: Texture
    val foliage: Texture
    val bark: Texture

    private val all = mutableListOf<Texture>()

    init {
        grass = createTiled(buildGrassPixmap(512))
        stone = createTiled(buildStonePixmap(512))
        sand = createTiled(buildSandPixmap(512))
        cliff = createTiled(buildCliffPixmap(512))
        wood = createTiled(buildWoodPixmap(512))
        foliage = createTiled(buildFoliagePixmap(256))
        bark = createTiled(buildBarkPixmap(256))
    }

    private fun createTiled(pixmap: Pixmap): Texture {
        val tex = Texture(pixmap, true)
        pixmap.dispose()
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
        all.add(tex)
        return tex
    }

    fun dispose() {
        all.forEach { runCatching { it.dispose() } }
        all.clear()
    }

    // Fast tileable hash in [0, 1]
    private fun hash(x: Int, y: Int, period: Int, seed: Int): Float {
        val wx = ((x % period) + period) % period
        val wy = ((y % period) + period) % period
        var n = wx * 374761393 + wy * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0x7FFFFFFF).toFloat() / 2147483647f
    }

    private fun smoothNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val x = u * period
        val y = v * period
        val x0 = x.toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        val n00 = hash(x0, y0, period, seed)
        val n10 = hash(x0 + 1, y0, period, seed)
        val n01 = hash(x0, y0 + 1, period, seed)
        val n11 = hash(x0 + 1, y0 + 1, period, seed)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun fbm(u: Float, v: Float, basePeriod: Int, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var p = basePeriod
        for (i in 0 until 4) {
            sum += smoothNoise(u, v, p, seed + i * 31) * amp
            norm += amp
            amp *= 0.5f
            p *= 2
        }
        return sum / norm
    }

    private fun packRgba(r: Float, g: Float, b: Float): Int {
        val ri = (r.coerceIn(0f, 1f) * 255f).toInt()
        val gi = (g.coerceIn(0f, 1f) * 255f).toInt()
        val bi = (b.coerceIn(0f, 1f) * 255f).toInt()
        return Color.rgba8888(ri / 255f, gi / 255f, bi / 255f, 1f)
    }

    private fun buildGrassPixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val macro = fbm(u, v, 6, 11)
                val micro = smoothNoise(u, v, 48, 29)
                val blades = smoothNoise(u * 1.0f, v * 2.5f, 64, 73)
                val shade = 0.72f + macro * 0.28f + (micro - 0.5f) * 0.14f + (blades - 0.5f) * 0.12f
                // Keep albedo near neutral-warm bright so platform tint colors multiply cleanly!
                val r = shade * (0.86f + macro * 0.08f)
                val g = shade * (0.98f + (1f - macro) * 0.05f)
                val b = shade * 0.78f
                pm.drawPixel(x, y, packRgba(r, g, b))
            }
        }
        // Subtle clover & tiny highlight grass flecks
        for (i in 0 until 420) {
            val fx = (hash(i, 3, 997, 5) * size).toInt()
            val fy = (hash(i, 7, 997, 17) * size).toInt()
            val bright = hash(i, 11, 997, 23) > 0.45f
            val col = if (bright) packRgba(0.95f, 1.0f, 0.76f) else packRgba(0.56f, 0.78f, 0.48f)
            pm.setColor(col)
            pm.drawPixel(fx, fy)
            pm.drawPixel((fx + 1) % size, (fy + 1) % size)
        }
        return pm
    }

    private fun buildStonePixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        val rows = 6
        val cols = 4
        val rowH = size / rows
        val colW = size / cols
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = y / rowH
            val ly = y % rowH
            val stagger = if (row % 2 == 0) 0 else colW / 2
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val sx = (x + stagger) % size
                val col = sx / colW
                val lx = sx % colW
                val grain = fbm(u, v, 10, 41)
                val speck = smoothNoise(u, v, 56, 53)
                val mortarDist = minOf(lx, colW - 1 - lx, ly, rowH - 1 - ly)
                val isMortar = mortarDist < 4
                val blockVar = 0.88f + hash(col, row, 16, 101) * 0.2f
                val bevel = if (mortarDist in 4..9) 0.9f + (mortarDist - 4) * 0.02f else 1f
                if (isMortar) {
                    val m = 0.40f + grain * 0.14f
                    pm.drawPixel(x, y, packRgba(m * 0.96f, m * 0.94f, m * 0.88f))
                } else {
                    val base = (0.64f + grain * 0.22f + (speck - 0.5f) * 0.10f) * blockVar * bevel
                    pm.drawPixel(x, y, packRgba(base * 1.02f, base * 0.99f, base * 0.92f))
                }
            }
        }
        return pm
    }

    private fun buildSandPixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n = fbm(u, v, 8, 67)
                val ripple = sin((v * 12f + n * 1.8f) * (2f * PI.toFloat())) * 0.5f + 0.5f
                val sparkle = smoothNoise(u, v, 64, 89)
                val base = 0.78f + ripple * 0.11f + (n - 0.5f) * 0.12f + if (sparkle > 0.92f) 0.08f else 0f
                pm.drawPixel(x, y, packRgba(base * 1.02f, base * 0.89f, base * 0.63f))
            }
        }
        return pm
    }

    private fun buildCliffPixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val warp = fbm(u, v, 6, 131) * 0.14f
                val strata = sin((v * 14f + warp * 8f) * (2f * PI.toFloat())) * 0.5f + 0.5f
                val detail = fbm(u, v, 14, 157)
                val crack = if (smoothNoise(u * 2f, v * 0.8f, 16, 193) < 0.09f) 0.76f else 1f
                val shade = (0.36f + strata * 0.20f + detail * 0.18f) * crack
                val r = shade * 1.15f
                val g = shade * 0.95f
                val b = shade * 0.82f
                pm.drawPixel(x, y, packRgba(r, g, b))
            }
        }
        return pm
    }

    private fun buildWoodPixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        val planks = 8
        val plankH = size / planks
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val pIdx = y / plankH
            val ly = y % plankH
            val isSeam = ly < 3 || ly >= plankH - 2
            val pVar = 0.85f + hash(pIdx, 2, 32, 211) * 0.26f
            for (x in 0 until size) {
                val u = x.toFloat() / size
                if (isSeam) {
                    pm.drawPixel(x, y, packRgba(0.24f, 0.15f, 0.09f))
                } else {
                    val grain = sin((ly * 0.45f + fbm(u, v, 6, 223 + pIdx * 7) * 9f)) * 0.5f + 0.5f
                    val micro = smoothNoise(u * 0.5f, v * 3f, 24, 241)
                    val s = (0.48f + grain * 0.16f + micro * 0.10f) * pVar
                    pm.drawPixel(x, y, packRgba(s * 1.18f, s * 0.78f, s * 0.48f))
                }
            }
        }
        // Subtle dark iron nails near plank edges
        for (p in 0 until planks) {
            val py = p * plankH + plankH / 2
            for (nx in listOf(size / 8, size * 7 / 8)) {
                pm.setColor(packRgba(0.18f, 0.16f, 0.16f))
                pm.fillCircle(nx, py - plankH / 4, 3)
                pm.fillCircle(nx, py + plankH / 4, 3)
            }
        }
        return pm
    }

    private fun buildFoliagePixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val cluster = fbm(u, v, 8, 307)
                val needle = cos((u * 26f + v * 14f) * (2f * PI.toFloat())) * 0.06f
                val s = 0.72f + cluster * 0.28f + needle
                pm.drawPixel(x, y, packRgba(s * 0.85f, s * 1.0f, s * 0.86f))
            }
        }
        return pm
    }

    private fun buildBarkPixmap(size: Int): Pixmap {
        val pm = Pixmap(size, size, Pixmap.Format.RGBA8888)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val ridge = fbm(u * 2.5f, v * 0.5f, 10, 353)
                val s = 0.34f + ridge * 0.34f
                pm.drawPixel(x, y, packRgba(s * 1.15f, s * 0.76f, s * 0.52f))
            }
        }
        return pm
    }
}
