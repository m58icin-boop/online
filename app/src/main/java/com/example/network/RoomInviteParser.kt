package com.example.network

import android.net.Uri

fun normalizeRoomCode(value: String?): String? =
    value?.trim()?.takeIf(ROOM_CODE_PATTERN::matches)

fun parseRoomInviteCode(uriString: String?): String? {
    val uri = uriString?.let(Uri::parse) ?: return null
    if (uri.scheme != "kesifadasi" || uri.host != "join") return null
    return normalizeRoomCode(uri.getQueryParameter("code"))
}

private val ROOM_CODE_PATTERN = Regex("[0-9]{3}")
