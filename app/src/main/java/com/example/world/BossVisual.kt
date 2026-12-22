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

        fun forWave(wave: Int): BossVisual =
            roster[(wave.coerceAtLeast(1) - 1) % roster.size]
    }
}
