package com.example.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameContentUpdateManagerTest {

    @Test
    fun allowsOnlyGameAssetPaths() {
        assertTrue(GameContentUpdateManager.isSafeAssetPath("models/Knight.glb"))
        assertTrue(GameContentUpdateManager.isSafeAssetPath("audio/SunsetWalk.ogg"))
        assertTrue(GameContentUpdateManager.isSafeAssetPath("models/KAYKIT_LICENSE.txt"))

        assertFalse(GameContentUpdateManager.isSafeAssetPath("../private.txt"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models/../../private.txt"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models\\Knight.glb"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models/Updater.apk"))
        assertFalse(GameContentUpdateManager.isSafeAssetPath("models"))
    }
}
