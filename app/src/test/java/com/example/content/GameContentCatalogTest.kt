package com.example.content

import com.example.network.AvatarStyle
import com.example.world.BossVisual
import com.example.world.IslandWorldData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GameContentCatalogTest {

    @Test
    fun bundledContentLoadsHeroesMapsSkillsAndBossRoster() {
        GameContentCatalog.initialize(RuntimeEnvironment.getApplication())

        assertEquals(7, AvatarStyle.ALL.size)
        assertEquals("Yaban Devi", AvatarStyle.byId(6).labelTr)
        assertEquals("Buzul Çarpması", AvatarStyle.byId(6).activeSkillNameTr)
        assertEquals(4, IslandWorldData.maps.size)
        assertEquals("Sisli Karaçamlar", IslandWorldData.mapOption(3).nameTr)
        assertEquals("Göktaşı İblisi", BossVisual.forWave(1, 0).titleTr)
        assertEquals("Karaçam Avcısı", BossVisual.forWave(1, 3).titleTr)
        assertTrue(AvatarStyle.ALL.all { it.modelFile.startsWith("models/") })
    }
}
