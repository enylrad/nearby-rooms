package es.enylrad.nearbyrooms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class RoomRulesTest {
    @Test
    fun rulesNobodySetAreTheOnesOfARoomWithoutRules() {
        assertTrue(RoomRules().leaversMayReturn)
        assertTrue(RoomRules.Builder().build().leaversMayReturn)
        assertEquals(Duration.ZERO, RoomRules().seatHoldWhileOpen)
        assertEquals(GuestsReach.EVERYONE, RoomRules().guestsReach)
        assertEquals("", RoomRules().entryCode)
        assertEquals("", JoinOptions().entryCode)
    }

    @Test
    fun aRuleIsWhatItWasSetTo() {
        assertFalse(RoomRules { leaversMayReturn = false }.leaversMayReturn)
        assertFalse(RoomRules.Builder().apply { leaversMayReturn = false }.build().leaversMayReturn)
        assertEquals(90.seconds, RoomRules { seatHoldWhileOpen = 90.seconds }.seatHoldWhileOpen)
        assertEquals(Duration.INFINITE, RoomRules { seatHoldWhileOpen = Duration.INFINITE }.seatHoldWhileOpen)
        assertEquals(GuestsReach.HOST_ONLY, RoomRules { guestsReach = GuestsReach.HOST_ONLY }.guestsReach)
        assertEquals("blue fox", RoomRules { entryCode = "blue fox" }.entryCode)
        assertEquals("blue fox", JoinOptions { entryCode = "blue fox" }.entryCode)
        assertEquals("blue fox", JoinOptions.Builder().apply { entryCode = "blue fox" }.build().entryCode)
    }

    @Test
    fun aCodeHasSixtyFourCharactersAtMost() {
        val longest = "c".repeat(64)

        assertEquals(longest, RoomRules { entryCode = longest }.entryCode)
        assertEquals(longest, JoinOptions { entryCode = longest }.entryCode)
        assertFailsWith<IllegalArgumentException> { RoomRules { entryCode = longest + "c" } }
        assertFailsWith<IllegalArgumentException> { JoinOptions { entryCode = longest + "c" } }
    }

    @Test
    fun aSeatCanNotWaitForLessThanNoTime() {
        assertFailsWith<IllegalArgumentException> { RoomRules { seatHoldWhileOpen = (-1).seconds } }
    }
}
