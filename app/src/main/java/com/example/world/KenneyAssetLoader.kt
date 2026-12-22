package com.example.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.model.Node
import com.example.game.resolveGameAsset
import com.example.network.AvatarStyle
import com.example.network.DebugLogBuffer
import net.mgsx.gltf.loaders.glb.GLBLoader
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute
import net.mgsx.gltf.scene3d.scene.SceneAsset

data class LoadedModel(
    val model: Model,
    val isGltf: Boolean
)

/**
 * Loads CC0 Quaternius RPG characters and environment models from game assets using gdx-gltf.
 *
 * Adapts glTF PBR baseColor textures to libGDX DefaultShader Diffuse attributes so characters render
 * vividly with zero extra PBR shader cost, and trims duplicate hand-slot weapon meshes so each hero
 * wields a clean signature loadout.
 */
class KenneyAssetLoader(
    private val fallback: LowPolyModelFactory,
    private val contentRootPath: () -> String = { "" }
) {

    private val loadedSceneAssets = mutableListOf<SceneAsset>()
    private val characterCache = mutableMapOf<Int, LoadedModel>()
    private val environmentCache = mutableMapOf<String, Model>()

    fun loadCharacterOrFallback(style: AvatarStyle): LoadedModel {
        characterCache[style.id]?.let { return it }

        val gltfModel = tryLoadGlb(style.modelFile)
        val loaded = if (gltfModel != null) {
            adaptPbrMaterialsForDefaultShader(gltfModel)
            pruneHandSlotProps(gltfModel, "handslot.l", style.keepLeftItems)
            pruneHandSlotProps(gltfModel, "handslot.r", style.keepRightItems)
            DebugLogBuffer.log("GFX", "3B Kahraman yüklendi: ${style.labelTr} (${style.modelFile}, anim=${gltfModel.animations.size})")
            LoadedModel(gltfModel, isGltf = true)
        } else {
            DebugLogBuffer.log("GFX", "GLB yok, fallback kullanıldı: ${style.modelFile}")
            LoadedModel(
                fallback.createCharacter(style.bodyColorHex, style.hatColorHex),
                isGltf = false
            )
        }
        characterCache[style.id] = loaded
        return loaded
    }

    private val bossCache = mutableMapOf<String, LoadedModel>()

    fun loadBossOrFallback(wave: Int, mapId: Int): LoadedModel {
        val visual = BossVisual.forWave(wave, mapId)
        bossCache[visual.modelPath]?.let { return it }

        var gltfModel = tryLoadGlb(visual.modelPath)
        if (gltfModel == null && visual.modelPath != DEFAULT_BOSS_MODEL_PATH) {
            gltfModel = bossCache[DEFAULT_BOSS_MODEL_PATH]?.takeIf { it.isGltf }?.model
                ?: tryLoadGlb(DEFAULT_BOSS_MODEL_PATH)
            if (gltfModel != null && bossCache[DEFAULT_BOSS_MODEL_PATH] == null) {
                bossCache[DEFAULT_BOSS_MODEL_PATH] = LoadedModel(gltfModel, isGltf = true)
            }
        }
        val loaded = if (gltfModel != null) {
            adaptPbrMaterialsForDefaultShader(gltfModel)
            DebugLogBuffer.log(
                "GFX",
                "Boss yüklendi: ${visual.modelPath} (anim=${gltfModel.animations.size})"
            )
            LoadedModel(gltfModel, isGltf = true)
        } else {
            DebugLogBuffer.log("GFX", "Boss fallback kullanıldı: ${visual.modelPath}")
            LoadedModel(fallback.createCreature(false), isGltf = false)
        }
        bossCache[visual.modelPath] = loaded
        if (visual.modelPath == DEFAULT_BOSS_MODEL_PATH) {
            bossCache[DEFAULT_BOSS_MODEL_PATH] = loaded
        }
        return loaded
    }

    fun loadTreeOrFallback(mapId: Int): LoadedModel {
        val treePath = when (mapId) {
            3 -> "models/nature/q-nature150-pinetree-autumn-2.glb"
            else -> "models/BirchTree_1.glb"
        }
        val model = tryLoadGlb(treePath)
        if (model == null) {
            return LoadedModel(fallback.createPineTree(), isGltf = false)
        }
        adaptPbrMaterialsForDefaultShader(model)
        val foliageTint = when (mapId) {
            1 -> floatArrayOf(0.7f, 0.9f, 1f)
            2 -> floatArrayOf(1f, 0.58f, 0.38f)
            3 -> floatArrayOf(0.74f, 0.88f, 0.67f)
            else -> null
        }
        if (foliageTint != null) {
            model.materials.forEach { material ->
                val tint = if (material.id.contains("Leaves", ignoreCase = true)) {
                    foliageTint
                } else {
                    floatArrayOf(0.86f, 0.76f, 0.65f)
                }
                material.set(
                    ColorAttribute.createDiffuse(tint[0], tint[1], tint[2], 1f)
                )
            }
        }
        DebugLogBuffer.log("GFX", "Quaternius çevre modeli yüklendi: $treePath")
        return LoadedModel(model, isGltf = true)
    }

    fun loadVillageModel(path: String, mapId: Int): Model =
        environmentCache.getOrPut(path) {
            val model = requireNotNull(tryLoadGlb(path)) { "Required map model failed to load: $path" }
            adaptPbrMaterialsForDefaultShader(model)
            tintVillageMaterials(model, mapId)
            model
        }

    private fun tintVillageMaterials(model: Model, mapId: Int) {
        val tint = when (mapId) {
            1 -> com.badlogic.gdx.graphics.Color(0.55f, 0.72f, 0.9f, 1f)
            2 -> com.badlogic.gdx.graphics.Color(0.86f, 0.42f, 0.28f, 1f)
            3 -> com.badlogic.gdx.graphics.Color(0.58f, 0.75f, 0.53f, 1f)
            else -> return
        }
        val amount = when (mapId) {
            1 -> 0.18f
            2 -> 0.12f
            else -> 0.16f
        }
        model.materials.forEach { material ->
            (material.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color?.lerp(tint, amount)
        }
    }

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

    private fun adaptPbrMaterialsForDefaultShader(model: Model) {
        model.materials.forEach { mat ->
            val baseTex = mat.get(PBRTextureAttribute.BaseColorTexture) as? PBRTextureAttribute
            if (baseTex != null && !mat.has(TextureAttribute.Diffuse)) {
                mat.set(TextureAttribute(TextureAttribute.Diffuse, baseTex.textureDescription))
            }
            val baseColor = mat.get(PBRColorAttribute.BaseColorFactor) as? PBRColorAttribute
            if (baseColor != null && !mat.has(ColorAttribute.Diffuse)) {
                mat.set(ColorAttribute.createDiffuse(baseColor.color))
            } else if (!mat.has(ColorAttribute.Diffuse)) {
                mat.set(ColorAttribute.createDiffuse(1f, 1f, 1f, 1f))
            }
            if (!mat.has(ColorAttribute.Specular)) {
                mat.set(ColorAttribute.createSpecular(0.24f, 0.24f, 0.24f, 1f))
            }
            if (!mat.has(FloatAttribute.Shininess)) {
                mat.set(FloatAttribute.createShininess(18f))
            }
        }
    }

    /**
     * Keep only the requested weapon meshes on assets that expose KayKit hand-slot nodes.
     */
    private fun pruneHandSlotProps(model: Model, slotName: String, keepNames: Set<String>) {
        val slotNode = model.getNode(slotName, true) ?: return
        for (child in slotNode.children) {
            if (!keepNames.contains(child.id)) {
                clearPartsRecursive(child)
            }
        }
    }

    private fun clearPartsRecursive(node: Node) {
        node.parts.clear()
        for (child in node.children) {
            clearPartsRecursive(child)
        }
    }

    private fun tryLoadGlb(internalPath: String): Model? {
        return try {
            val handle = resolveGameAsset(internalPath, contentRootPath())
            if (!handle.exists()) return null
            val asset = GLBLoader().load(handle)
            loadedSceneAssets.add(asset)
            asset.scene?.model
        } catch (error: Exception) {
            Gdx.app.log("KenneyLoader", "Using procedural fallback for $internalPath (${error.message})")
            DebugLogBuffer.log("GFX", "GLB yükleme hatası ($internalPath): ${error.message}")
            null
        }
    }

    fun dispose() {
        characterCache.values
            .filter { !it.isGltf }
            .forEach { runCatching { it.model.dispose() } }
        characterCache.clear()
        bossCache.values
            .filter { !it.isGltf }
            .forEach { runCatching { it.model.dispose() } }
        bossCache.clear()
        loadedSceneAssets.forEach { runCatching { it.dispose() } }
        loadedSceneAssets.clear()
    }

    companion object {
        private const val DEFAULT_BOSS_MODEL_PATH = "models/rpg/Warrior.glb"
    }
}
