package com.example.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
    fun avatarIdsNormalizeToTheAvailableRoster() {
        assertEquals(0, AvatarStyle.normalizeId(-1))
        assertEquals(AvatarStyle.ALL.lastIndex, AvatarStyle.normalizeId(Int.MAX_VALUE))
    }

    @Test
    fun nicknameLimitDoesNotSplitUnicodeCharacters() {
        val supplementaryLetter = "\uD801\uDC00"

        assertEquals(
            "a" + supplementaryLetter.repeat(13),
            RoleDistributor.sanitizeNickname("a" + supplementaryLetter.repeat(14))
        )
    }

    @Test
    fun networkProgressAndCoordinatesStayWithinValidRanges() {
        assertEquals(0b1010, normalizeProgressMask(0b1_1010))
        assertEquals(0f, sanitizeWorldCoordinate(Float.NaN))
        assertEquals(0f, sanitizeWorldCoordinate(Float.POSITIVE_INFINITY))
        assertEquals(250f, sanitizeWorldCoordinate(500f))
        assertEquals(-250f, sanitizeWorldCoordinate(-500f))
    }

    @Test
    fun gameStartRequiresHostInAnActiveLobbyWithAValidParty() {
        val host = PlayerNetState(uid = "host")
        val snapshot = RoomSnapshot(
            meta = RoomMeta(hostUid = "host", status = RoomStatus.LOBBY, mapId = 3),
            players = mapOf("host" to host)
        )

        validateStartGameRequest("host", snapshot)
        assertThrows(IllegalArgumentException::class.java) {
            validateStartGameRequest("guest", snapshot)
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateStartGameRequest("host", snapshot.copy(meta = snapshot.meta.copy(status = RoomStatus.PLAYING)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateStartGameRequest("host", snapshot.copy(meta = snapshot.meta.copy(mapId = 4)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateStartGameRequest("host", snapshot.copy(players = emptyMap()))
        }
    }

    @Test
    fun joinRoomPreconditionsRejectClosedFullExpiredAndCompletedRooms() {
        val active = RoomMeta(status = RoomStatus.LOBBY, expiresAt = 20_000L)

        assertThrows(IllegalArgumentException::class.java) {
            validateJoinRoomRequest("u1", false, active, 0, false, 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateJoinRoomRequest("u1", true, active, 4, false, 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateJoinRoomRequest("u1", true, active.copy(expiresAt = 999L), 1, false, 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateJoinRoomRequest("u1", true, active.copy(status = RoomStatus.COMPLETED), 1, false, 1_000L)
        }
        validateJoinRoomRequest("u1", true, active, 1, true, 1_000L)
    }

    @Test
    fun defeatedBossAdvancesExactlyOncePerSection() {
        val sectionOne = RoomMeta(
            mapId = 0,
            crystalMask = 0b1111,
            bossWave = 1,
            bossHp = 0,
            bossMaxHp = 380
        )

        val sectionTwo = advanceToNextSection(sectionOne)

        assertEquals(1, sectionTwo?.mapId)
        assertEquals(0, sectionTwo?.crystalMask)
        assertEquals(0, sectionTwo?.bossWave)
        assertEquals(0, sectionTwo?.bossHp)
        assertEquals(RoomStatus.PLAYING, sectionTwo?.status)
    }

    @Test
    fun finalSectionHasNoNextSection() {
        val finalSection = RoomMeta(mapId = RoomMeta.MAX_MAP_ID, bossWave = 1, bossHp = 0)
        assertEquals(null, advanceToNextSection(finalSection))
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

    @Test
    fun veryLargeExperienceAmountsDoNotOverflow() {
        val capped = HeroGear().gainExperience(Int.MAX_VALUE)

        assertEquals(99, capped.heroLevel)
        assertEquals(0, capped.heroXp)
    }
}
