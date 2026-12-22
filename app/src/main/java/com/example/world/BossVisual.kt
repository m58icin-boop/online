package com.example.world

data class BossVisual(
    val titleTr: String,
    val modelPath: String
) {
    companion object {
        private val roster = listOf(
            BossVisual("Kadim Savaşçı", "models/rpg/Warrior.glb"),
            BossVisual("Rün Büyücüsü", "models/rpg/Wizard.glb"),
            BossVisual("Gölge Düellocu", "models/rpg/Rogue.glb"),
            BossVisual("Kutsal Muhafız", "models/rpg/Cleric.glb")
        )
        private val regionalTitles = mapOf(
            1 to listOf("Buzul Muhafızı", "Ayaz Kâhini", "Donmuş Cellat", "Kristal Şifacı"),
            2 to listOf("Kül Savaşçısı", "Magma Kâhini", "Lav Celladı", "Alev Rahibi")
        )

        fun forWave(wave: Int, mapId: Int = 0): BossVisual {
            val index = (wave.coerceAtLeast(1) - 1) % roster.size
            val visualIndex = (index + mapId.coerceIn(0, 2)) % roster.size
            val title = regionalTitles[mapId]?.get(index) ?: roster[index].titleTr
            return roster[visualIndex].copy(titleTr = title)
        }
    }
}
