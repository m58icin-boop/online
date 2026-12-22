package com.example.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.network.RoomMeta
import kotlin.math.abs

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

            IslandWorldData.selectMap(3)
            assertEquals(3, IslandWorldData.activeMap.id)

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
    fun everyMapProvidesAtLeastTwoHundredEightyUnitsOfPlayableSpan() {
        try {
            IslandWorldData.maps.forEach { map ->
                IslandWorldData.selectMap(map.id)
                val minX = IslandWorldData.platforms.minOf { it.centerX - it.halfWidth }
                val maxX = IslandWorldData.platforms.maxOf { it.centerX + it.halfWidth }
                val minZ = IslandWorldData.platforms.minOf { it.centerZ - it.halfDepth }
                val maxZ = IslandWorldData.platforms.maxOf { it.centerZ + it.halfDepth }

                assertTrue("${map.nameTr} X span is too small", maxX - minX >= 280f)
                assertTrue("${map.nameTr} Z span is too small", maxZ - minZ >= 280f)
                assertTrue("${map.nameTr} exceeds Firebase's world bounds", maxOf(
                    abs(minX), abs(maxX), abs(minZ), abs(maxZ)
                ) <= 250f)
            }
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun allMapsKeepEveryBridgeAndTheSunGatePathConnected() {
        try {
            IslandWorldData.maps.forEach { map ->
                IslandWorldData.selectMap(map.id)
                val hub = IslandWorldData.platforms.first { it.id == "hub" }
                val outposts = listOf("west_emerald", "north_sapphire", "east_ruby")
                IslandWorldData.bridges.forEachIndexed { index, bridge ->
                    val outpost = IslandWorldData.platforms.first { it.id == outposts[index] }
                    assertTrue("${map.nameTr} bridge ${bridge.id} misses the hub", overlaps(bridge, hub))
                    assertTrue("${map.nameTr} bridge ${bridge.id} misses its island", overlaps(bridge, outpost))
                }
                val southernIsland = IslandWorldData.platforms.first { it.id == "south_gold" }
                assertTrue(overlaps(IslandWorldData.southWalkway, hub))
                assertTrue(overlaps(IslandWorldData.southWalkway, southernIsland))
                IslandWorldData.crystals.forEach { crystal ->
                    assertTrue(
                        "${map.nameTr} crystal ${crystal.id} is outside walkable land",
                        IslandWorldData.platforms.any {
                            abs(crystal.x - it.centerX) <= it.halfWidth &&
                                abs(crystal.z - it.centerZ) <= it.halfDepth
                        }
                    )
                }
                val finalCrystal = IslandWorldData.crystals.last()
                assertTrue(
                    "${map.nameTr} boss arena is not near the final crystal",
                    abs(finalCrystal.x - IslandWorldData.bossArena.centerX) <= map.scaleX * 5f &&
                        abs(finalCrystal.z - IslandWorldData.bossArena.centerZ) <= map.scaleZ * 5f
                )
                IslandWorldData.platforms.filter { it.id !in setOf(
                    "hub", "west_emerald", "north_sapphire", "east_ruby", "south_gold"
                ) }.forEach { extension ->
                    assertTrue(
                        "${map.nameTr} extension ${extension.id} is disconnected",
                        IslandWorldData.platforms.any {
                            it.id != extension.id && overlaps(extension, it)
                        }
                    )
                }
            }
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun mapsUseDifferentRouteLayoutsAndTheGuideTracksScaledObjectives() {
        try {
            val layouts = IslandWorldData.maps.map { map ->
                IslandWorldData.selectMap(map.id)
                val firstBridge = IslandWorldData.bridges.first()
                val target = IslandWorldData.findNextGuideTarget(RoomMeta())
                    ?: error("${map.nameTr} has no opening objective marker")
                assertEquals(firstBridge.centerX, target.x, 0.001f)
                assertEquals(firstBridge.centerZ, target.z, 0.001f)
                IslandWorldData.platforms.map { it.centerX to it.centerZ }
            }

            assertNotEquals(layouts[0], layouts[1])
            assertNotEquals(layouts[1], layouts[2])
            assertNotEquals(layouts[0], layouts[2])
            assertNotEquals(layouts[0], layouts[3])
            assertNotEquals(layouts[1], layouts[3])
            assertNotEquals(layouts[2], layouts[3])
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun mapLandmarksUseDistinctLayoutsAndStayOnTheHub() {
        try {
            val landmarkLayouts = IslandWorldData.maps.map { map ->
                IslandWorldData.selectMap(map.id)
                val hub = IslandWorldData.platforms.first { it.id == "hub" }
                assertEquals(5, IslandWorldData.villageLandmarks.size)
                IslandWorldData.villageLandmarks.forEach { landmark ->
                    assertTrue(
                        "${map.nameTr} landmark is outside the hub",
                        abs(landmark.x - hub.centerX) < hub.halfWidth &&
                            abs(landmark.z - hub.centerZ) < hub.halfDepth
                    )
                }
                IslandWorldData.villageLandmarks.map { it.modelPath }
            }

            assertNotEquals(landmarkLayouts[0], landmarkLayouts[1])
            assertNotEquals(landmarkLayouts[1], landmarkLayouts[2])
            assertTrue(landmarkLayouts[3].all { it.startsWith("models/nature/") })
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun walkabilityFollowsTheNewOvalIslandEdges() {
        try {
            IslandWorldData.selectMap(0)
            val hub = IslandWorldData.platforms.first { it.id == "hub" }

            assertTrue(IslandWorldData.isWalkable(hub.centerX, hub.centerZ, 0, false))
            assertTrue(
                IslandWorldData.isWalkable(
                    hub.centerX + hub.halfWidth * 0.8f,
                    hub.centerZ,
                    0,
                    false
                )
            )
            assertTrue(
                !IslandWorldData.isWalkable(
                    hub.centerX + hub.halfWidth * 0.8f,
                    hub.centerZ + hub.halfDepth * 0.8f,
                    0,
                    false
                )
            )
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    @Test
    fun storyQuestProgressCompletesAllCooperativeObjectives() {
        try {
            IslandWorldData.selectMap(2)
            val opening = IslandWorldData.questProgress(RoomMeta())
            assertEquals("Kalderanın Kalbi", opening.titleTr)
            assertEquals(0, opening.completedCount)
            assertEquals(0, opening.nextStage)

            val complete = IslandWorldData.questProgress(
                RoomMeta(
                    bridgeMask = 0b111,
                    calmMask = 0b011,
                    crystalMask = 0b1111,
                    gateOpen = true,
                    bossWave = 1,
                    bossHp = 0
                )
            )
            assertEquals(11, complete.completedCount)
            assertTrue(complete.isComplete)
            assertEquals(11, complete.nextStage)
        } finally {
            IslandWorldData.selectMap(0)
        }
    }

    private fun overlaps(bridge: com.example.world.BridgeSpot, platform: IslandPlatform): Boolean =
        abs(bridge.centerX - platform.centerX) <= bridge.halfWidth + platform.halfWidth &&
            abs(bridge.centerZ - platform.centerZ) <= bridge.halfDepth + platform.halfDepth

    private fun overlaps(first: IslandPlatform, second: IslandPlatform): Boolean =
        abs(first.centerX - second.centerX) <= first.halfWidth + second.halfWidth &&
            abs(first.centerZ - second.centerZ) <= first.halfDepth + second.halfDepth
}
