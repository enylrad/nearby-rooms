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
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** What was asked of a radio that was not ready is done once it is, without the app asking again. */
class FailedStartTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")

    @Test
    fun aRoomCreatedBeforeTheRadioWasReadyIsFoundOnceItIs() = runTest {
        val hostLink = network.newLink()
        val hostRooms = NearbyRooms(hostLink, APP_VERSION, backgroundScope)
        network.refuseStarts(hostLink, isRefusing = true)
        hostRooms.create(name = "Room", me = ana, maxMembers = 4)
        runCurrent()
        assertEquals(LinkStatus.START_FAILED, hostRooms.status.value)

        network.refuseStarts(hostLink, isRefusing = false)
        hostRooms.refreshStatus()
        runCurrent()

        assertEquals(listOf("Room"), phone().roomsFound())
    }

    @Test
    fun aSearchBegunBeforeTheRadioWasReadyFindsTheRoomsOnceItIs() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val seekerLink = network.newLink()
        val seeker = NearbyRooms(seekerLink, APP_VERSION, backgroundScope)
        network.refuseStarts(seekerLink, isRefusing = true)
        var found = emptyList<FoundRoom>()
        backgroundScope.launch { seeker.nearby.collect { found = it } }
        runCurrent()
        assertEquals(LinkStatus.START_FAILED, seeker.status.value)

        network.refuseStarts(seekerLink, isRefusing = false)
        seeker.refreshStatus()
        runCurrent()

        assertEquals(listOf("Room"), found.map { it.name })
    }

    @Test
    fun aRoomThatWasLeftIsNotOpenedAgain() = runTest {
        val link = network.newLink()
        val rooms = NearbyRooms(link, APP_VERSION, backgroundScope)
        rooms.create(name = "Room", me = ana, maxMembers = 4).leave()
        runCurrent()
        network.refuseStarts(link, isRefusing = true)
        backgroundScope.launch { rooms.nearby.collect {} }
        runCurrent()

        network.refuseStarts(link, isRefusing = false)
        rooms.refreshStatus()
        runCurrent()

        assertNull(phone().roomsFound())
    }

    private fun TestScope.phone(): NearbyRooms = NearbyRooms(network.newLink(), APP_VERSION, backgroundScope)

    /** The names of the rooms this phone finds, or null when it finds none for long enough. */
    private suspend fun NearbyRooms.roomsFound(): List<String>? =
        withTimeoutOrNull(LONG_ENOUGH_TO_FIND) { nearby.first { it.isNotEmpty() } }?.map { it.name }

    private companion object {
        const val APP_VERSION = 7
        val LONG_ENOUGH_TO_FIND = 1.seconds
    }
}
