package com.example.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameContentUpdateManagerTest {

    @Test
    fun allowsOnlyGameAssetPaths() {
        assertTrue(GameContentUpdateManager.isSafeAssetPath("models/rpg/Warrior.glb"))
        assertTrue(GameContentUpdateManager.isSafeAssetPath("models/village/House_1.glb"))
        assertTrue(GameContentUpdateManager.isSafeAssetPath("audio/SunsetWalk.ogg"))
        assertTrue(GameContentUpdateManager.isSafeAssetPath("models/village/LICENSE.txt"))

        assertFalse(GameContentUpdateManager.isSafeAssetPath("../private.txt"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models/../../private.txt"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models\\Knight.glb"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models/Updater.apk"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models"))
    }

    @Test
    fun downloadsOnlyAssetsThatDifferFromBothInstalledSources() {
        val bundledModel = GameContentFile(
            path = "models/rpg/Warrior.glb",
            sha256 = "a".repeat(64),
            size = 100L
        )
        val changedModel = bundledModel.copy(sha256 = "b".repeat(64), size = 120L)

        assertTrue(shouldDownloadGameContentFile(changedModel, bundledModel, overlayMatchesRemote = false))
        assertTrue(shouldDownloadGameContentFile(changedModel, null, overlayMatchesRemote = false))
        assertFalse(shouldDownloadGameContentFile(bundledModel, bundledModel, overlayMatchesRemote = false))
        assertFalse(shouldDownloadGameContentFile(changedModel, bundledModel, overlayMatchesRemote = true))
    }
}
