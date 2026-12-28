package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A room that closed is over: it does nothing more with the radio, and leaves nothing running. */
class ClosedRoomTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")

    @Test
    fun aHostThatLeftSaysNothingMoreToItsGuests() = runTest {
        val host = NearbyRooms(network.newLink(), APP_VERSION, backgroundScope).create("Room", ana, maxMembers = 4)
        val guestLink = network.newLink()
        val heard = mutableListOf<Envelope?>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            guestLink.events.collect { event -> if (event is LinkEvent.Received) heard += Envelope.decode(event.bytes) }
        }
        runCurrent()
        guestLink.connect(HOST_PHONE)
        guestLink.send(HOST_PHONE, Envelope.Hello(Envelope.PROTOCOL, APP_VERSION, leo).encode())
        runCurrent()
        heard.clear()

        host.leave()
        host.send("too late")
        host.kick("leo")
        runCurrent()

        assertEquals(listOf<Envelope?>(Envelope.Closed(ClosedReason.HOST_LEFT)), heard)
    }

    @Test
    fun aRoomThatClosedLeavesNothingRunningInTheScopeOfTheApp() = runTest {
        val appScope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext.job))
        val rooms = NearbyRooms(network.newLink(), APP_VERSION, appScope)
        runCurrent()
        val runningBefore = appScope.running()
        val rules = RoomRules { seatHoldWhileOpen = 10.minutes }
        val host = rooms.create("Room", ana, maxMembers = 4, rules = rules)
        // One phone whose seat waits for it, and another that connected and never said who it is.
        val leoPhone = phone().apply { joined(leo) }
        network.cut(leoPhone.link)
        network.newLink().connect(HOST_PHONE)
        runCurrent()

        host.leave()
        advanceTimeBy(AFTER_GOODBYE)

        assertEquals(ClosedReason.LEFT, host.closedReason.value)
        assertEquals(runningBefore, appScope.running())
    }

    private fun CoroutineScope.running(): Int = coroutineContext.job.children.count { it.isActive }

    private fun TestScope.phone(): Phone {
        val link = network.newLink()
        return Phone(link, NearbyRooms(link, APP_VERSION, backgroundScope))
    }

    private class Phone(
        val link: NearbyLink,
        val rooms: NearbyRooms,
    ) {
        suspend fun joined(me: Profile): Room {
            val found = rooms.nearby.first { it.isNotEmpty() }.single()
            return assertIs<JoinResult.Joined>(rooms.join(found, me)).room
        }
    }

    private companion object {
        const val APP_VERSION = 7

        /** The endpoint of the first link of the network, which is the one of the host in every test here. */
        const val HOST_PHONE = "phone-1"

        /** Past the time a phone gives a goodbye, and then its radio to hang up. Long before a seat stops waiting. */
        val AFTER_GOODBYE = 5.seconds
    }
}
