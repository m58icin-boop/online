package com.example.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.files.FileHandle
import java.io.File

fun resolveGameAsset(path: String, contentRootPath: String): FileHandle {
    if (contentRootPath.isNotBlank()) {
        val downloadedFile = File(contentRootPath, path)
        if (downloadedFile.isFile) {
            return Gdx.files.absolute(downloadedFile.absolutePath)
        }
    }
    return Gdx.files.internal(path)
}
