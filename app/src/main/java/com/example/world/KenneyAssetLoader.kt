package com.example.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g3d.Model
import net.mgsx.gltf.loaders.glb.GLBLoader
import net.mgsx.gltf.scene3d.scene.SceneAsset

/**
 * Uses gdx-gltf (GLBLoader) to load optional CC0 Kenney 3D models dropped into
 * app/src/main/assets/models/ (character.glb, tree_pine.glb, crystal.glb, bridge.glb, creature.glb).
 * Safely falls back to LowPolyModelFactory if any .glb asset is missing.
 */
class KenneyAssetLoader(private val fallback: LowPolyModelFactory) {

    private val loadedSceneAssets = mutableListOf<SceneAsset>()

    fun loadTreeOrFallback(): Model =
        tryLoadGlb("models/tree_pine.glb") ?: fallback.createPineTree()

    fun loadCrystalOrFallback(colorHex: Long, lit: Boolean): Model =
        if (lit) {
            tryLoadGlb("models/crystal.glb") ?: fallback.createCrystal(colorHex, true)
        } else {
            fallback.createCrystal(colorHex, false)
        }

    fun loadCreatureOrFallback(calmed: Boolean): Model =
        if (calmed) {
            fallback.createCreature(true)
        } else {
            tryLoadGlb("models/creature.glb") ?: fallback.createCreature(false)
        }

    private fun tryLoadGlb(internalPath: String): Model? {
        return try {
            val handle = Gdx.files.internal(internalPath)
            if (!handle.exists()) return null
            val asset = GLBLoader().load(handle)
            loadedSceneAssets.add(asset)
            asset.scene?.model
        } catch (t: Throwable) {
            Gdx.app.log("KenneyLoader", "Using procedural fallback for $internalPath (${t.message})")
            null
        }
    }

    fun dispose() {
        loadedSceneAssets.forEach { runCatching { it.dispose() } }
        loadedSceneAssets.clear()
    }
}
