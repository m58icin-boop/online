package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GameControlsTest {

    @Test
    fun skillCooldownRingFillsAsTheCooldownExpires() {
        assertEquals(0f, skillCooldownProgress(10f, 10f), 0.001f)
        assertEquals(0.5f, skillCooldownProgress(5f, 10f), 0.001f)
        assertEquals(1f, skillCooldownProgress(0f, 10f), 0.001f)
    }

    @Test
    fun skillCooldownRingClampsInvalidRangeValues() {
        assertEquals(0f, skillCooldownProgress(12f, 10f), 0.001f)
        assertEquals(1f, skillCooldownProgress(-1f, 10f), 0.001f)
        assertEquals(1f, skillCooldownProgress(3f, 0f), 0.001f)
    }
}
