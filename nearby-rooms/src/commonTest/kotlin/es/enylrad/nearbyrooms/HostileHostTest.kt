package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryLink
import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A phone that advertises a room and writes its own messages can't make a guest believe in an impossible room. */
class HostileHostTest {
    private val network = InMemoryNetwork()
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")

    private val hostAna = Member(id = "ana", name = "Ana", isHost = true)
    private val guestLeo = Member(id = "leo", name = "Leo", isHost = false)
    private val guestEva = Member(id = "eva", name = "Eva", isHost = false)

    private val impossibleRooms = mapOf(
        "nobody" to emptyList(),
        "no host" to listOf(guestLeo, guestEva),
        "two hosts" to listOf(hostAna, guestLeo, guestEva.copy(isHost = true)),
        "without this phone" to listOf(hostAna, guestEva),
        "this phone as the host" to listOf(guestLeo.copy(isHost = true), guestEva),
        "somebody twice" to listOf(hostAna, guestLeo, guestEva, guestEva.copy(name = "Eve")),
    )

    @Test
    fun aGuestHangsUpOnAHostThatWelcomesItToAnImpossibleRoom() = runTest {
        val host = fakeHost()

        impossibleRooms.forEach { (lie, members) ->
            val answer = async { joinFirst() }
            runCurrent()
            host.sendToGuest(Envelope.Welcome(members))
            runCurrent()

            assertTrue(host.connections.isEmpty(), lie)
            assertEquals(JoinResult.Refused(JoinRefusal.UNREACHABLE), answer.await(), lie)
        }
    }

    @Test
    fun aGuestKeepsItsMembersWhenTheNextListIsImpossible() = runTest {
        val host = fakeHost()
        val answer = async { joinFirst() }
        runCurrent()
        host.sendToGuest(Envelope.Welcome(listOf(hostAna, guestLeo)))
        val room = assertIs<JoinResult.Joined>(answer.await()).room

        impossibleRooms.forEach { (lie, members) ->
            host.sendToGuest(Envelope.Members(members))
            runCurrent()

            assertEquals(listOf(hostAna, guestLeo), room.members.value, lie)
        }
        assertNull(room.closedReason.value)

        host.sendToGuest(Envelope.Members(listOf(hostAna, guestLeo, guestEva)))
        runCurrent()

        assertEquals(listOf(hostAna, guestLeo, guestEva), room.members.value)
    }

    /** A link that advertises a room, and answers only what the test makes it say. */
    private fun fakeHost(): InMemoryLink = (network.newLink() as InMemoryLink).apply { startAdvertising("Room") }

    private fun InMemoryLink.sendToGuest(envelope: Envelope) = send(connections.single(), envelope.encode())

    private suspend fun TestScope.joinFirst(): JoinResult {
        val rooms = NearbyRooms(network.newLink(), appVersion = 7, backgroundScope)
        return rooms.join(rooms.nearby.first { it.isNotEmpty() }.single(), leo)
    }
}
