package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryLink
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
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A phone that writes its own messages, instead of the ones the app would send, can't break a room. */
class HostilePeerTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")
    private val eva = Profile(id = "eva", name = "Eva")

    @Test
    fun nobodyTakesTheHostsPlace() = runTest {
        val host = hostedRoom()
        val leoRoom = phone().joined(leo)

        stranger().sendHello(Profile(id = "ana", name = "Mallory"))
        runCurrent()

        assertEquals(Member("ana", "Ana", isHost = true), host.members.value.first())
        assertEquals("ana", leoRoom.members.value.single { it.isHost }.id)
    }

    @Test
    fun nobodyTakesAGuestsSeatWithoutItsKey() = runTest {
        val host = hostedRoom()
        val leoRoom = phone().joined(leo)
        val evaPhone = phone().apply { joined(eva) }
        host.lock()
        runCurrent()

        evaPhone.link.sendHello(leo)
        stranger().sendHello(leo.copy(key = "a guess"))
        runCurrent()

        assertNull(leoRoom.closedReason.value)
        assertEquals(listOf("ana", "leo", "eva"), host.members.value.filter { it.isConnected }.map { it.id })
    }

    @Test
    fun oneConnectionTakesOneSeat() = runTest {
        val host = hostedRoom()
        val stranger = stranger()

        listOf("ghost-1", "ghost-2", "ghost-3").forEach { id -> stranger.sendHello(Profile(id, name = "Ghost")) }
        runCurrent()

        assertEquals(2, host.members.value.size)
        assertIs<JoinResult.Joined>(phone().joinFirst(leo))
    }

    @Test
    fun aNameTooLongToShowIsNotLetIn() = runTest {
        val host = hostedRoom()

        stranger().sendHello(Profile(id = "mallory", name = "M".repeat(OVERSIZED_NAME_LENGTH)))
        runCurrent()

        assertEquals(listOf("ana"), host.members.value.map { it.id })
    }

    @Test
    fun aMessageFarTooLongIsNotPassedOn() = runTest {
        val host = hostedRoom()
        val leoRoom = phone().joined(leo)
        val evaRoom = phone().joined(eva)

        leoRoom.send("x".repeat(OVERSIZED_MESSAGE_LENGTH))
        leoRoom.send("hi")

        assertEquals(Message("leo", "hi"), evaRoom.messages.first())
        assertEquals(Message("leo", "hi"), host.messages.first())
    }

    @Test
    fun aConnectionThatNeverSaysWhoItIsIsDropped() = runTest {
        hostedRoom()
        val stranger = stranger()

        advanceTimeBy(LONG_SILENCE)

        assertTrue((stranger as InMemoryLink).connections.isEmpty())
    }

    private fun TestScope.hostedRoom(): HostedRoom =
        phone().rooms.create(name = "Room", me = ana, maxMembers = 4).also { runCurrent() }

    /** A link nobody drives but the test, already connected to the host. */
    private fun TestScope.stranger(): NearbyLink = network.newLink().also { link ->
        link.connect(HOST_ENDPOINT)
        runCurrent()
    }

    private fun NearbyLink.sendHello(profile: Profile) =
        send(HOST_ENDPOINT, Envelope.Hello(Envelope.PROTOCOL, APP_VERSION, profile).encode())

    private fun TestScope.phone(): Phone {
        val link = network.newLink()
        return Phone(link, NearbyRooms(link, APP_VERSION, backgroundScope))
    }

    private class Phone(
        val link: NearbyLink,
        val rooms: NearbyRooms,
    ) {
        suspend fun joinFirst(me: Profile): JoinResult = rooms.join(rooms.nearby.first { it.isNotEmpty() }.single(), me)

        suspend fun joined(me: Profile): Room = assertIs<JoinResult.Joined>(joinFirst(me)).room
    }

    private companion object {
        const val APP_VERSION = 7

        /** [InMemoryNetwork] names its links in the order they are made, and the host's is always the first. */
        const val HOST_ENDPOINT = "phone-1"

        /** Far beyond what the name field of an app lets through, and still a message Nearby would deliver. */
        const val OVERSIZED_NAME_LENGTH = 10_000

        /** A message Nearby would deliver, many times longer than any a room is meant for. */
        const val OVERSIZED_MESSAGE_LENGTH = 100_000

        /** Longer than a phone would take to say hello after connecting. */
        val LONG_SILENCE = 1.minutes
    }
}
