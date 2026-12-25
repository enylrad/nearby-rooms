package es.enylrad.nearbyrooms

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoomRulesTest {
    @Test
    fun rulesNobodySetAreTheOnesOfARoomWithoutRules() {
        assertTrue(RoomRules().leaversMayReturn)
        assertTrue(RoomRules.Builder().build().leaversMayReturn)
    }

    @Test
    fun aRuleIsWhatItWasSetTo() {
        assertFalse(RoomRules { leaversMayReturn = false }.leaversMayReturn)
        assertFalse(RoomRules.Builder().apply { leaversMayReturn = false }.build().leaversMayReturn)
    }
}
