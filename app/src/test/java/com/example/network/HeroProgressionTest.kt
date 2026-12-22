package com.example.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroProgressionTest {

    @Test
    fun playableClassesUseDistinctReplacementRpgModels() {
        val modelPaths = AvatarStyle.ALL.map { it.modelFile }

        assertEquals(7, modelPaths.toSet().size)
        assertTrue(modelPaths.all { it.startsWith("models/") })
        assertEquals("models/enemies/q-toonshooter-b-demon.glb", AvatarStyle.byId(5).modelFile)
        assertEquals("models/enemies/q-toonshooter-b-yeti.glb", AvatarStyle.byId(6).modelFile)
    }

    @Test
    fun experienceCarriesAcrossLevelsAndRaisesCombatStats() {
        val style = AvatarStyle.byId(0)
        val start = HeroGear()
        val atThreshold = start.gainExperience(100)

        assertEquals(2, atThreshold.heroLevel)
        assertEquals(0, atThreshold.heroXp)
        assertEquals(start.totalAttack(style) + 2, atThreshold.totalAttack(style))
        assertEquals(start.totalMaxHp(style) + 8, atThreshold.totalMaxHp(style))

        val carried = atThreshold.gainExperience(250)
        assertEquals(3, carried.heroLevel)
        assertEquals(50, carried.heroXp)
        assertTrue(carried.xpProgress in 0f..1f)
    }

    @Test
    fun experienceAndLevelAreCappedAtNinetyNine() {
        val capped = HeroGear(heroLevel = 98, heroXp = 9_900).gainExperience(1_000)

        assertEquals(99, capped.heroLevel)
        assertEquals(0, capped.heroXp)
    }
}
