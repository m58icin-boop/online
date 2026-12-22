package com.example.content

import android.content.Context
import com.example.network.AvatarStyle
import com.example.network.GameContentUpdateManager
import com.example.world.BossVisual
import com.example.world.IslandWorldData
import org.json.JSONArray
import org.json.JSONObject

object GameContentCatalog {
    private const val SCHEMA_VERSION = 1
    @Volatile
    private var initialized = false

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return

        val heroes = parseHeroes(readJson(context, "content/heroes.json"))
        val maps = parseMaps(readJson(context, "content/maps.json"))
        val (bosses, regionalTitles) = parseBosses(
            readJson(context, "content/bosses.json"),
            maps.map { it.id }.toSet()
        )

        AvatarStyle.install(heroes)
        IslandWorldData.installMaps(maps)
        BossVisual.install(bosses, regionalTitles)
        initialized = true
    }

    private fun readJson(context: Context, path: String): JSONObject =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }

    private fun parseHeroes(json: JSONObject): List<AvatarStyle> {
        requireSchema(json)
        val entries = json.getJSONArray("heroes")
        val heroes = entries.mapObjects { item ->
            val style = AvatarStyle(
                id = item.int("id"),
                labelTr = item.nonBlankString("labelTr"),
                roleLabelTr = item.nonBlankString("roleLabelTr"),
                skillNameTr = item.nonBlankString("skillNameTr"),
                emoji = item.nonBlankString("emoji"),
                bodyColorHex = item.color("bodyColorHex"),
                hatColorHex = item.color("hatColorHex"),
                modelFile = item.nonBlankString("modelFile"),
                baseHp = item.int("baseHp"),
                baseArmor = item.int("baseArmor"),
                baseAttack = item.int("baseAttack"),
                attackRange = item.float("attackRange"),
                attackCooldownSec = item.float("attackCooldownSec"),
                critChance = item.float("critChance"),
                healOnAttack = item.optionalInt("healOnAttack"),
                damageMitigation = item.optionalFloat("damageMitigation"),
                activeSkillNameTr = item.nonBlankString("activeSkillNameTr"),
                activeSkillCooldownSec = item.float("activeSkillCooldownSec"),
                activeSkillDamageMultiplier = item.float("activeSkillDamageMultiplier"),
                activeSkillRange = item.float("activeSkillRange"),
                activeSkillHeal = item.optionalInt("activeSkillHeal"),
                activeSkillShieldSec = item.optionalFloat("activeSkillShieldSec"),
                activeSkillDashSec = item.optionalFloat("activeSkillDashSec")
            )
            require(GameContentUpdateManager.isSafeAssetPath(style.modelFile)) {
                "Kahraman modeli için izin verilmeyen dosya yolu: ${style.modelFile}"
            }
            require(style.baseHp > 0 && style.baseArmor >= 0 && style.baseAttack > 0)
            require(style.attackRange > 0f && style.attackCooldownSec > 0f)
            require(style.critChance in 0f..1f && style.damageMitigation in 0f..1f)
            require(style.healOnAttack >= 0 && style.activeSkillHeal >= 0)
            require(
                style.activeSkillCooldownSec > 0f &&
                    style.activeSkillDamageMultiplier > 0f &&
                    style.activeSkillRange > 0f &&
                    style.activeSkillShieldSec >= 0f &&
                    style.activeSkillDashSec >= 0f
            )
            style
        }.sortedBy { it.id }

        require(heroes.isNotEmpty())
        require(heroes.map { it.id } == heroes.indices.toList()) {
            "Kahraman kimlikleri sıfırdan başlayan kesintisiz bir sıra olmalı."
        }
        require(heroes.map { it.modelFile }.toSet().size == heroes.size) {
            "Kahraman model yolları benzersiz olmalı."
        }
        return heroes
    }

    private fun parseMaps(json: JSONObject): List<IslandWorldData.MapOption> {
        requireSchema(json)
        val entries = json.getJSONArray("maps")
        val maps = entries.mapObjects { item ->
            IslandWorldData.MapOption(
                id = item.int("id"),
                nameTr = item.nonBlankString("nameTr"),
                descriptionTr = item.nonBlankString("descriptionTr"),
                accentHex = item.color("accentHex"),
                scaleX = item.float("scaleX"),
                scaleZ = item.float("scaleZ"),
                tintHex = item.color("tintHex"),
                tintAmount = item.float("tintAmount"),
                campaignTitleTr = item.nonBlankString("campaignTitleTr")
            ).also { map ->
                require(map.scaleX > 0f && map.scaleZ > 0f)
                require(map.tintAmount in 0f..1f)
            }
        }.sortedBy { it.id }

        require(maps.isNotEmpty())
        require(maps.map { it.id } == maps.indices.toList()) {
            "Harita kimlikleri sıfırdan başlayan kesintisiz bir sıra olmalı."
        }
        return maps
    }

    private fun parseBosses(
        json: JSONObject,
        mapIds: Set<Int>
    ): Pair<List<BossVisual>, Map<Int, List<String>>> {
        requireSchema(json)
        val entries = json.getJSONArray("roster")
        val bosses = entries.mapObjects { item ->
            BossVisual(
                titleTr = item.nonBlankString("titleTr"),
                modelPath = item.nonBlankString("modelPath")
            ).also { boss ->
                require(GameContentUpdateManager.isSafeAssetPath(boss.modelPath)) {
                    "Boss modeli için izin verilmeyen dosya yolu: ${boss.modelPath}"
                }
            }
        }
        require(bosses.isNotEmpty())
        require(bosses.map { it.modelPath }.toSet().size == bosses.size) {
            "Boss model yolları benzersiz olmalı."
        }

        val titlesJson = json.getJSONObject("regionalTitles")
        val titles = buildMap {
            val keys = titlesJson.keys()
            while (keys.hasNext()) {
                val mapId = keys.next().toIntOrNull()
                    ?: throw IllegalArgumentException("Bölgesel boss harita kimliği geçersiz.")
                require(mapId in mapIds) { "Bölgesel boss başlığı bilinmeyen haritaya bağlı." }
                val names = titlesJson.getJSONArray(mapId.toString())
                    .mapStrings { it.trim().also { name -> require(name.isNotEmpty()) } }
                require(names.size == bosses.size) {
                    "Her harita için boss sayısıyla eşleşen bölgesel başlık sayısı gerekli."
                }
                put(mapId, names)
            }
        }
        return bosses to titles
    }

    private fun requireSchema(json: JSONObject) {
        require(json.int("schemaVersion") == SCHEMA_VERSION) {
            "Oyun içerik şeması desteklenmiyor."
        }
    }

    private fun JSONObject.nonBlankString(key: String): String =
        getString(key).also { require(it.isNotBlank()) { "$key boş olamaz." } }

    private fun JSONObject.int(key: String): Int {
        val number = get(key) as? Number ?: throw IllegalArgumentException("$key tam sayı olmalı.")
        val value = number.toDouble()
        require(value.isFinite() && value % 1.0 == 0.0 && value in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) {
            "$key tam sayı aralığında olmalı."
        }
        return value.toInt()
    }

    private fun JSONObject.optionalInt(key: String): Int =
        if (has(key)) int(key) else 0

    private fun JSONObject.float(key: String): Float {
        val number = get(key) as? Number ?: throw IllegalArgumentException("$key sayı olmalı.")
        val value = number.toDouble()
        require(value.isFinite() && value in -Float.MAX_VALUE.toDouble()..Float.MAX_VALUE.toDouble()) {
            "$key sonlu bir sayı olmalı."
        }
        return value.toFloat()
    }

    private fun JSONObject.optionalFloat(key: String): Float =
        if (has(key)) float(key) else 0f

    private fun JSONObject.color(key: String): Long {
        val value = nonBlankString(key)
        require(value.matches(Regex("[A-Fa-f0-9]{8}"))) { "$key sekiz haneli renk olmalı." }
        return value.toULong(16).toLong()
    }

    private inline fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        List(length()) { index ->
            transform(getJSONObject(index))
        }

    private inline fun <T> JSONArray.mapStrings(transform: (String) -> T): List<T> =
        List(length()) { index ->
            transform(getString(index))
        }
}
