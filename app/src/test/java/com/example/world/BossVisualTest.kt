package com.example.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BossVisualTest {

    @Test
    fun bossModelsRotateThroughTheThreeWaveRoster() {
        val firstWave = BossVisual.forWave(1)

        assertEquals("models/Skeleton_Warrior.glb", firstWave.modelPath)
        assertNotEquals(firstWave, BossVisual.forWave(2))
        assertNotEquals(firstWave, BossVisual.forWave(3))
        assertEquals(firstWave, BossVisual.forWave(4))
    }

    @Test
    fun invalidWaveUsesTheFirstBoss() {
        assertEquals(BossVisual.forWave(1), BossVisual.forWave(0))
        assertEquals(BossVisual.forWave(1), BossVisual.forWave(-5))
    }
}
