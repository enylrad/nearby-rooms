package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/** The rooms around, when more than one part of an app looks at them: a list on a screen and a call that joins. */
class SearchTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "leo-key")

    @Test
    fun theSearchGoesOnWhileSomebodyStillLooks() = runTest {
        val rooms = phone()
        val whoStops = backgroundScope.launch { rooms.nearby.collect {} }
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch { rooms.nearby.collect { found -> seen += found.map { it.name } } }
        runCurrent()

        whoStops.cancel()
        runCurrent()
        phone().create(name = "Room", me = ana, maxMembers = 4)
        runCurrent()

        assertEquals(listOf("Room"), seen.last())
    }

    @Test
    fun whoLooksLaterSeesTheRoomsAlreadyFound() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val rooms = NearbyRooms(radioThatLooksOnce(), APP_VERSION, backgroundScope)
        backgroundScope.launch { rooms.nearby.collect {} }
        runCurrent()

        val found = withTimeoutOrNull(LONG_ENOUGH) { rooms.nearby.first { it.isNotEmpty() } }

        assertEquals(listOf("Room"), found?.map { it.name })
    }

    @Test
    fun aSearchBegunAgainForgetsTheRoomsOfTheOneBefore() = runTest {
        val host = phone().create(name = "Room", me = ana, maxMembers = 4)
        val rooms = phone()
        assertEquals(listOf("Room"), rooms.nearby.first { it.isNotEmpty() }.map { it.name })
        runCurrent()
        host.leave()
        runCurrent()

        val seen = mutableListOf<List<String>>()
        backgroundScope.launch { rooms.nearby.collect { found -> seen += found.map { it.name } } }
        runCurrent()

        assertEquals(listOf(emptyList()), seen)
    }

    @Test
    fun theSearchStopsBeforeConnectingAndGoesOnOnceIn() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val asked = mutableListOf<String>()
        val rooms = NearbyRooms(radioThatWritesDown(asked), APP_VERSION, backgroundScope)
        backgroundScope.launch { rooms.nearby.collect {} }
        val room = rooms.nearby.first { it.isNotEmpty() }.single()

        assertIs<JoinResult.Joined>(rooms.join(room, leo))
        runCurrent()

        assertEquals(listOf("look", "stop looking", "connect", "look"), asked)
    }

    @Test
    fun theSearchGoesOnAfterACallToJoinThatIsRefused() = runTest {
        val host = phone().create(name = "Room", me = ana, maxMembers = 4)
        val rooms = phone()
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch { rooms.nearby.collect { found -> seen += found.map { it.name } } }
        val room = rooms.nearby.first { it.isNotEmpty() }.single()
        host.lock()
        runCurrent()

        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), rooms.join(room, leo))
        phone().create(name = "Another", me = ana, maxMembers = 4)
        runCurrent()

        assertEquals(listOf("Room", "Another"), seen.last())
    }

    @Test
    fun theSearchGoesOnAfterACallToJoinThatIsCancelled() = runTest {
        val hostLink = network.newLink()
        NearbyRooms(hostLink, APP_VERSION, backgroundScope).create(name = "Room", me = ana, maxMembers = 4)
        val asked = mutableListOf<String>()
        val rooms = NearbyRooms(radioThatWritesDown(asked), APP_VERSION, backgroundScope)
        backgroundScope.launch { rooms.nearby.collect {} }
        val room = rooms.nearby.first { it.isNotEmpty() }.single()
        network.mute(hostLink)

        val joining = backgroundScope.launch { rooms.join(room, leo) }
        runCurrent()
        assertEquals("connect", asked.last())
        joining.cancel()
        runCurrent()

        assertEquals("look", asked.last())
    }

    @Test
    fun aRoomThatClosedWhileThisPhoneWasJoiningIsNotOnTheListAfterwards() = runTest {
        val hostLink = network.newLink()
        val hostRooms = NearbyRooms(hostLink, APP_VERSION, backgroundScope)
        hostRooms.create(name = "Room", me = ana, maxMembers = 4)
        val other = phone().create(name = "Another", me = ana, maxMembers = 4)
        val rooms = phone()
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch { rooms.nearby.collect { found -> seen += found.map { it.name } } }
        val room = rooms.nearby.first { it.size == 2 }.first { it.name == "Room" }
        network.mute(hostLink)

        val joining = backgroundScope.launch { rooms.join(room, leo) }
        runCurrent()
        other.leave()
        runCurrent()
        assertEquals(listOf("Room", "Another"), seen.last())
        joining.cancel()
        runCurrent()

        assertEquals(listOf("Room"), seen.last())
    }

    @Test
    fun joiningStartsNoSearchWhenNobodyLooks() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val asked = mutableListOf<String>()
        val rooms = NearbyRooms(radioThatWritesDown(asked), APP_VERSION, backgroundScope)
        val room = rooms.nearby.first { it.isNotEmpty() }.single()
        runCurrent()
        asked.clear()

        assertIs<JoinResult.Joined>(rooms.join(room, leo))
        runCurrent()

        assertEquals(listOf("connect"), asked)
    }

    /** A radio that writes in [asked], in order, when it is told to look for others and to connect. */
    private fun radioThatWritesDown(asked: MutableList<String>): NearbyLink {
        val link = network.newLink()
        return object : NearbyLink by link {
            override fun startDiscovery() {
                asked += "look"
                link.startDiscovery()
            }

            override fun stopDiscovery() {
                asked += "stop looking"
                link.stopDiscovery()
            }

            override fun connect(endpointId: String) {
                asked += "connect"
                link.connect(endpointId)
            }
        }
    }

    /** As a radio does: asked to look while it is looking already, it finds nothing a second time. */
    private fun radioThatLooksOnce(): NearbyLink {
        val link = network.newLink()
        return object : NearbyLink by link {
            private var isLooking = false

            override fun startDiscovery() {
                if (!isLooking) link.startDiscovery()
                isLooking = true
            }

            override fun stopDiscovery() {
                isLooking = false
                link.stopDiscovery()
            }
        }
    }

    private fun TestScope.phone(): NearbyRooms = NearbyRooms(network.newLink(), APP_VERSION, backgroundScope)

    private companion object {
        const val APP_VERSION = 7

        /** Far longer than a room that was already found takes to show. */
        val LONG_ENOUGH = 1.seconds
    }
}
