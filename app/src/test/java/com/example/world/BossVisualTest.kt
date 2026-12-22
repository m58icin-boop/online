package com.example.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BossVisualTest {

    @Test
    fun bossModelsRotateThroughTheThreeWaveRoster() {
        val firstWave = BossVisual.forWave(1)

        assertEquals("models/enemies/q-toonshooter-b-demon.glb", firstWave.modelPath)
        assertNotEquals(firstWave, BossVisual.forWave(2))
        assertNotEquals(firstWave, BossVisual.forWave(3))
        assertNotEquals(firstWave, BossVisual.forWave(4))
        assertNotEquals(firstWave, BossVisual.forWave(5))
        assertEquals(firstWave, BossVisual.forWave(6))
    }

    @Test
    fun invalidWaveUsesTheFirstBoss() {
        assertEquals(BossVisual.forWave(1), BossVisual.forWave(0))
        assertEquals(BossVisual.forWave(1), BossVisual.forWave(-5))
    }

    @Test
    fun bossModelsAndTitlesMatchTheSelectedMap() {
        val islandBoss = BossVisual.forWave(1, mapId = 0)
        val glacierBoss = BossVisual.forWave(1, mapId = 1)
        val calderaBoss = BossVisual.forWave(1, mapId = 2)
        val forestBoss = BossVisual.forWave(1, mapId = 3)

        assertNotEquals(islandBoss.modelPath, glacierBoss.modelPath)
        assertNotEquals(glacierBoss.modelPath, calderaBoss.modelPath)
        assertNotEquals(calderaBoss.modelPath, forestBoss.modelPath)
        assertEquals("Buzul Muhafızı", glacierBoss.titleTr)
        assertEquals("Kül Savaşçısı", calderaBoss.titleTr)
        assertEquals("Karaçam Avcısı", forestBoss.titleTr)
    }
}
