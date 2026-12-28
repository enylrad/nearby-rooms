package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RoomHeartbeatTest {
    private val network = InMemoryNetwork()
    private val guestLink = network.newLink()

    @Test
    fun aPhoneThatGoesSilentIsGoneForBothSidesInSeconds() = runTest {
        val (host, guest) = roomOfTwo()

        network.mute(guestLink)
        advanceTimeBy(10.seconds)
        assertEquals(true, host.members.value.last().isConnected)
        advanceTimeBy(15.seconds)

        assertEquals(false, host.members.value.last().isConnected)
        assertEquals(ClosedReason.CONNECTION_LOST, guest.closedReason.value)
    }

    @Test
    fun aQuietRoomStaysTogether() = runTest {
        val (host, guest) = roomOfTwo()

        advanceTimeBy(10.minutes)
        runCurrent()

        assertEquals(listOf(true, true), host.members.value.map { it.isConnected })
        assertNull(guest.closedReason.value)
    }

    private suspend fun TestScope.roomOfTwo(): Pair<HostedRoom, Room> {
        val hostRooms = NearbyRooms(network.newLink(), appVersion = 1, scope = backgroundScope)
        val host = hostRooms.create(name = "Room", me = Profile("ana", "Ana"), maxMembers = 2)
        val guestRooms = NearbyRooms(guestLink, appVersion = 1, scope = backgroundScope)
        val found = guestRooms.nearby.first { it.isNotEmpty() }.single()
        val leo = Profile("leo", "Leo", key = "only Leo's phone knows")
        val guest = assertIs<JoinResult.Joined>(guestRooms.join(found, leo)).room
        host.lock()
        runCurrent()
        return host to guest
    }
}
