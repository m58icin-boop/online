package com.example.network

import android.net.Uri

fun parseRoomInviteCode(uriString: String?): String? {
    val uri = uriString?.let(Uri::parse) ?: return null
    if (uri.scheme != "kesifadasi" || uri.host != "join") return null
    return uri.getQueryParameter("code")
        ?.trim()
        ?.takeIf { it.matches(Regex("[0-9]{3}")) }
}
