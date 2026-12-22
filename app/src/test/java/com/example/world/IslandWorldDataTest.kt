package com.example.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandWorldDataTest {

    @Test
    fun mapSelectionChangesGeometryAndCanRestoreDefault() {
        try {
            IslandWorldData.selectMap(0)
            val defaultPlatforms = IslandWorldData.platforms

            IslandWorldData.selectMap(1)
            assertEquals(1, IslandWorldData.activeMap.id)
            assertNotEquals(defaultPlatforms, IslandWorldData.platforms)
            assertEquals(
                defaultPlatforms.first().halfWidth *
                    (IslandWorldData.mapOption(1).scaleX / IslandWorldData.mapOption(0).scaleX),
                IslandWorldData.platforms.first().halfWidth,
                0.001f
            )

            IslandWorldData.selectMap(2)
            assertEquals(2, IslandWorldData.activeMap.id)

            IslandWorldData.selectMap(0)
            assertEquals(defaultPlatforms, IslandWorldData.platforms)
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun unknownMapIdFallsBackToDefault() {
        try {
            IslandWorldData.selectMap(2)
            IslandWorldData.selectMap(99)
            assertEquals(0, IslandWorldData.activeMap.id)
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun everyMapKeepsAtLeastOneHundredTwentyUnitsOfPlayableSpan() {
        try {
            IslandWorldData.maps.forEach { map ->
                IslandWorldData.selectMap(map.id)
                val minX = IslandWorldData.platforms.minOf { it.centerX - it.halfWidth }
                val maxX = IslandWorldData.platforms.maxOf { it.centerX + it.halfWidth }
                val minZ = IslandWorldData.platforms.minOf { it.centerZ - it.halfDepth }
                val maxZ = IslandWorldData.platforms.maxOf { it.centerZ + it.halfDepth }

                assertTrue("${map.nameTr} X span is too small", maxX - minX >= 120f)
                assertTrue("${map.nameTr} Z span is too small", maxZ - minZ >= 120f)
            }
        } finally {
            IslandWorldData.selectMap(0)
        }
    }
}
