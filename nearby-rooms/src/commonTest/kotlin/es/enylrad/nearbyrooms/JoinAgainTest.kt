package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryLink
import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Joining again a room this phone has just hung up on, with a radio that takes a while to hang up, as Google's. */
class JoinAgainTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "leo-key")

    @Test
    fun theRightCodeRightAfterAWrongOneGetsIn() = runTest {
        hostARoom(RoomRules { entryCode = "1234" })
        val rooms = NearbyRooms(SlowToHangUp(network.newLink(), backgroundScope), APP_VERSION, backgroundScope)
        val room = rooms.nearby.first { it.isNotEmpty() }.single()

        val first = rooms.join(room, leo, JoinOptions { entryCode = "4321" })
        val second = rooms.join(room, leo, JoinOptions { entryCode = "1234" })

        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), first)
        assertIs<JoinResult.Joined>(second)
    }

    @Test
    fun whoLeavesARoomCanComeBackAtOnce() = runTest {
        hostARoom()
        val rooms = NearbyRooms(SlowToHangUp(network.newLink(), backgroundScope), APP_VERSION, backgroundScope)
        val room = rooms.nearby.first { it.isNotEmpty() }.single()

        assertIs<JoinResult.Joined>(rooms.join(room, leo)).room.leave()

        assertIs<JoinResult.Joined>(rooms.join(room, leo))
    }

    @Test
    fun aCallToJoinCancelledBeforeItConnectsNeverDoes() = runTest {
        hostARoom(RoomRules { entryCode = "1234" })
        val radio = SlowToHangUp(network.newLink(), backgroundScope)
        val rooms = NearbyRooms(radio, APP_VERSION, backgroundScope)
        val room = rooms.nearby.first { it.isNotEmpty() }.single()
        rooms.join(room, leo)

        val joining = backgroundScope.launch { rooms.join(room, leo) }
        runCurrent()
        joining.cancel()
        advanceTimeBy(LONG_AFTER)

        assertEquals(1, radio.connectionsAsked)
    }

    @Test
    fun whoeverGivesUpWhileWaitingCanStillJoinAfterwards() = runTest {
        hostARoom(RoomRules { entryCode = "1234" })
        val rooms = NearbyRooms(SlowToHangUp(network.newLink(), backgroundScope), APP_VERSION, backgroundScope)
        val room = rooms.nearby.first { it.isNotEmpty() }.single()
        rooms.join(room, leo)
        val joining = backgroundScope.launch { rooms.join(room, leo) }
        runCurrent()
        joining.cancel()
        runCurrent()

        val last = rooms.join(room, leo, JoinOptions { entryCode = "1234" })

        assertIs<JoinResult.Joined>(last)
    }

    private fun TestScope.hostARoom(rules: RoomRules = RoomRules()) {
        NearbyRooms(network.newLink(), APP_VERSION, backgroundScope).create("Room", ana, maxMembers = 4, rules)
        runCurrent()
    }

    /**
     * Google's library can take 1.3 seconds to hang up. A connection asked of the same phone meanwhile is never made,
     * and the end of the one before is told as if it were its own.
     */
    private class SlowToHangUp(
        private val link: NearbyLink,
        private val scope: CoroutineScope,
    ) : NearbyLink by link {
        private val hangingUp = mutableSetOf<String>()
        var connectionsAsked = 0
            private set

        override fun connect(endpointId: String) {
            connectionsAsked++
            if (endpointId !in hangingUp) return link.connect(endpointId)
            (link as InMemoryLink).emit(LinkEvent.Disconnected(endpointId))
        }

        override fun disconnect(endpointId: String) {
            link.disconnect(endpointId)
            hangingUp += endpointId
            scope.launch {
                delay(HANG_UP_TIME)
                hangingUp -= endpointId
            }
        }
    }

    private companion object {
        const val APP_VERSION = 7
        val HANG_UP_TIME = 1300.milliseconds
        val LONG_AFTER = 30.seconds
    }
}
