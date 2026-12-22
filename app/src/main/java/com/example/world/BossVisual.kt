package com.example.world

data class BossVisual(
    val titleTr: String,
    val modelPath: String
) {
    companion object {
        @Volatile
        private var roster = listOf(
            BossVisual("Göktaşı İblisi", "models/enemies/q-toonshooter-b-demon.glb"),
            BossVisual("Ork Savaş Beyi", "models/enemies/q-toonshooter-b-orc.glb"),
            BossVisual("Buz Devi", "models/enemies/q-toonshooter-b-yeti.glb"),
            BossVisual("Gölge Ninja", "models/enemies/q-toonshooter-b-ninja.glb"),
            BossVisual("Yıldız Kâhini", "models/enemies/q-toonshooter-b-alien.glb")
        )
        @Volatile
        private var regionalTitles = mapOf(
            1 to listOf("Buzul Muhafızı", "Ayaz Kâhini", "Donmuş Cellat", "Kristal Şifacı", "Kar Fırtınası"),
            2 to listOf("Kül Savaşçısı", "Magma Kâhini", "Lav Celladı", "Alev Rahibi", "Kızıl Felaket"),
            3 to listOf("Karaçam Avcısı", "Sisli Ork", "Yosun Devi", "Yitik Cellat", "Sonbahar Kâhini")
        )

        internal fun install(bosses: List<BossVisual>, titles: Map<Int, List<String>>) {
            require(bosses.isNotEmpty()) { "En az bir boss tanımı gerekli." }
            roster = bosses.toList()
            regionalTitles = titles.mapValues { (_, names) -> names.toList() }
        }

        fun forWave(wave: Int, mapId: Int = 0): BossVisual {
            val index = (wave.coerceAtLeast(1) - 1) % roster.size
            val safeMapId = IslandWorldData.mapOption(mapId).id
            val visualIndex = (index + safeMapId) % roster.size
            val title = regionalTitles[safeMapId]?.get(index) ?: roster[index].titleTr
            return roster[visualIndex].copy(titleTr = title)
        }
    }
}
