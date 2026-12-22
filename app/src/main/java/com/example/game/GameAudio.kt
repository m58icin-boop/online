package com.example.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.example.network.ActionKind

class GameAudio(private val inputState: GameInputState) {

    private val sounds = listOf(
        "footstep00",
        "footstep05",
        "drawKnife1",
        "knifeSlice",
        "chop",
        "handleCoins",
        "bookFlip1",
        "metalClick",
        "doorOpen_1",
        "metalLatch",
        "beltHandle1"
    ).associateWith { name ->
        Gdx.audio.newSound(resolveGameAsset("$KENNEY_AUDIO_PATH/$name.ogg", inputState.contentRootPath))
    }

    private val music: Music =
        Gdx.audio.newMusic(resolveGameAsset("audio/SunsetWalk.ogg", inputState.contentRootPath)).apply {
            setLooping(true)
            setVolume(MUSIC_VOLUME)
        }

    private var lastAudioEnabled = false
    private var nextFootstep = 0

    fun update() {
        if (inputState.audioEnabled != lastAudioEnabled) {
            lastAudioEnabled = inputState.audioEnabled
            if (lastAudioEnabled) {
                music.play()
            } else {
                music.pause()
            }
        }
        if (inputState.consumeUiClick()) play("metalClick", 0.28f)
    }

    fun playFootstep() {
        val name = if (nextFootstep++ % 2 == 0) "footstep00" else "footstep05"
        play(name, 0.30f)
    }

    fun playAttack(avatarId: Int) {
        val sound = when (avatarId) {
            1 -> "chop"
            2 -> "beltHandle1"
            3 -> "knifeSlice"
            4 -> "drawKnife1"
            5 -> "bookFlip1"
            6 -> "chop"
            else -> "drawKnife1"
        }
        play(sound, 0.55f)
    }

    fun playAction(kind: ActionKind) {
        when (kind) {
            ActionKind.BRIDGE -> play("metalLatch", 0.48f)
            ActionKind.CALM, ActionKind.PUZZLE -> play("bookFlip1", 0.45f)
            ActionKind.CRYSTAL -> play("handleCoins", 0.42f)
            ActionKind.PLATE -> play("metalClick", 0.42f)
            ActionKind.ATTACK -> Unit
        }
    }

    fun playBossSpawn() {
        play("doorOpen_1", 0.62f)
    }

    fun playGateOpen() {
        play("doorOpen_1", 0.52f)
    }

    fun playHit() {
        play("chop", 0.62f)
    }

    fun playLoot() {
        play("handleCoins", 0.62f)
    }

    fun pause() {
        if (music.isPlaying) music.pause()
    }

    fun resume() {
        if (inputState.audioEnabled && !music.isPlaying) music.play()
    }

    fun dispose() {
        music.dispose()
        sounds.values.forEach { it.dispose() }
    }

    private fun play(name: String, volume: Float) {
        if (inputState.audioEnabled) sounds[name]?.play(volume)
    }

    companion object {
        private const val KENNEY_AUDIO_PATH = "audio/kenney"
        private const val MUSIC_VOLUME = 0.22f
    }
}
