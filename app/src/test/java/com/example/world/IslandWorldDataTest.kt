package com.example.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
                defaultPlatforms.first().halfWidth * IslandWorldData.mapOption(1).scaleX,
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
}
