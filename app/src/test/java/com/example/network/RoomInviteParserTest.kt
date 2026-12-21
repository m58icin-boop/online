package com.example.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomInviteParserTest {

    @Test
    fun parsesThreeDigitRoomCode() {
        assertEquals("042", parseRoomInviteCode("kesifadasi://join?code=042"))
    }

    @Test
    fun rejectsInvalidInvites() {
        assertNull(parseRoomInviteCode(null))
        assertNull(parseRoomInviteCode("kesifadasi://join?code=42"))
        assertNull(parseRoomInviteCode("kesifadasi://join?code=1234"))
        assertNull(parseRoomInviteCode("https://join?code=123"))
        assertNull(parseRoomInviteCode("kesifadasi://rooms?code=123"))
    }
}
