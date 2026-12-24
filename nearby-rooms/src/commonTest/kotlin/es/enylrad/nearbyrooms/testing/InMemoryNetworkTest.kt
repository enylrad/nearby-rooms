package es.enylrad.nearbyrooms.testing

import es.enylrad.nearbyrooms.LinkEvent
import es.enylrad.nearbyrooms.NearbyLink
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InMemoryNetworkTest {
    private val network = InMemoryNetwork()
    private val host = network.newLink()
    private val guest = network.newLink()

    @Test
    fun aDiscoveringLinkFindsTheAdvertisingOneConnectsAndReceives() = runTest {
        val hostEvents = recordEvents(host)
        val guestEvents = recordEvents(guest)

        host.startAdvertising("Room")
        guest.startDiscovery()
        guest.connect("phone-1")
        guest.send("phone-1", "hello".encodeToByteArray())
        runCurrent()

        assertEquals(listOf("found phone-1 Room", "connected phone-1"), guestEvents)
        assertEquals(listOf("connected phone-2", "received phone-2 hello"), hostEvents)
    }

    @Test
    fun aCutReachesBothSidesButAHangUpOnlyTheOther() = runTest {
        val hostEvents = recordEvents(host)
        val guestEvents = recordEvents(guest)
        host.startAdvertising("Room")
        guest.connect("phone-1")

        network.cut(guest)
        guest.connect("phone-1")
        guest.disconnect("phone-1")
        runCurrent()

        assertEquals(listOf("connected phone-1", "disconnected phone-1", "connected phone-1"), guestEvents)
        assertEquals(
            listOf("connected phone-2", "disconnected phone-2", "connected phone-2", "disconnected phone-2"),
            hostEvents,
        )
    }

    @Test
    fun aLinkThatIsNotItsOwnIsRefusedSayingWhy() {
        val ofAnotherNetwork = InMemoryNetwork().newLink()
        val ofAnotherKind = object : NearbyLink by host {}

        val failures = listOf(
            assertFailsWith<IllegalArgumentException> { network.cut(ofAnotherNetwork) },
            assertFailsWith<IllegalArgumentException> { network.mute(ofAnotherKind) },
            assertFailsWith<IllegalArgumentException> { network.refuseStarts(ofAnotherNetwork, isRefusing = true) },
        )

        val reason = "This network did not make that link: pass one that its newLink() returned"
        assertEquals(listOf(reason, reason, reason), failures.map { it.message })
    }

    private fun TestScope.recordEvents(link: NearbyLink): List<String> {
        val events = mutableListOf<String>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            link.events.collect { event -> events += event.describe() }
        }
        return events
    }

    private fun LinkEvent.describe(): String = when (this) {
        is LinkEvent.Found -> "found $endpointId $name"
        is LinkEvent.Lost -> "lost $endpointId"
        is LinkEvent.Connected -> "connected $endpointId"
        is LinkEvent.Disconnected -> "disconnected $endpointId"
        is LinkEvent.Received -> "received $endpointId ${bytes.decodeToString()}"
    }
}
