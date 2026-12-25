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
    }

    @Test
    fun aRuleIsWhatItWasSetTo() {
        assertFalse(RoomRules { leaversMayReturn = false }.leaversMayReturn)
        assertFalse(RoomRules.Builder().apply { leaversMayReturn = false }.build().leaversMayReturn)
        assertEquals(90.seconds, RoomRules { seatHoldWhileOpen = 90.seconds }.seatHoldWhileOpen)
        assertEquals(Duration.INFINITE, RoomRules { seatHoldWhileOpen = Duration.INFINITE }.seatHoldWhileOpen)
        assertEquals(GuestsReach.HOST_ONLY, RoomRules { guestsReach = GuestsReach.HOST_ONLY }.guestsReach)
    }

    @Test
    fun aSeatCanNotWaitForLessThanNoTime() {
        assertFailsWith<IllegalArgumentException> { RoomRules { seatHoldWhileOpen = (-1).seconds } }
    }
}
