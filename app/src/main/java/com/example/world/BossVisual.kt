package com.example.world

data class BossVisual(
    val titleTr: String,
    val modelPath: String
) {
    companion object {
        private val roster = listOf(
            BossVisual("İskelet Lordu", "models/Skeleton_Warrior.glb"),
            BossVisual("Kemik Büyücüsü", "models/Skeleton_Mage.glb"),
            BossVisual("Gölge Celladı", "models/Skeleton_Rogue.glb")
        )
        private val regionalTitles = mapOf(
            1 to listOf("Buzul Muhafızı", "Ayaz Büyücüsü", "Donmuş Cellat"),
            2 to listOf("Kül Savaşçısı", "Magma Kâhini", "Lav Celladı")
        )

        fun forWave(wave: Int, mapId: Int = 0): BossVisual {
            val index = (wave.coerceAtLeast(1) - 1) % roster.size
            val visualIndex = (index + mapId.coerceIn(0, 2)) % roster.size
            val title = regionalTitles[mapId]?.get(index) ?: roster[index].titleTr
            return roster[visualIndex].copy(titleTr = title)
        }
    }
}
