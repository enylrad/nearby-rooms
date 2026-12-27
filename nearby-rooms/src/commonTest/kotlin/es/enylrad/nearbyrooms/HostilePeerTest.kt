package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryLink
import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A phone that writes its own messages, instead of the ones the app would send, can't break a room. */
class HostilePeerTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")
    private val eva = Profile(id = "eva", name = "Eva", key = "only Eva's phone knows")

    /** What a phone says whose app gives it no key, as an app with an older version of the library can. */
    private val keyless = Profile(id = "max", name = "Max")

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
    fun nobodyTakesTheSeatOfAGuestWhoBroughtNoKey() = runTest {
        val host = hostedRoom()
        val keylessPhone = stranger().apply { sendHello(keyless) }
        runCurrent()

        val impostor = stranger().apply { sendHello(keyless) }
        runCurrent()

        assertFalse(impostor.isConnected())
        assertTrue(keylessPhone.isConnected())
        assertEquals(listOf("ana", "max"), host.members.value.map { it.id })
    }

    @Test
    fun aSeatThatWaitsForAGuestWhoBroughtNoKeyIsGivenToNobody() = runTest {
        val host = hostedRoom()
        val keylessPhone = stranger().apply { sendHello(keyless) }
        runCurrent()
        host.lock()
        network.cut(keylessPhone)
        runCurrent()

        val comer = stranger().apply { sendHello(keyless) }
        runCurrent()

        assertFalse(comer.isConnected())
        assertEquals(listOf(Member("max", "Max", isHost = false, isConnected = false)), host.members.value.drop(1))
    }

    @Test
    fun nobodyTakesASeatThatWaitsWithTheDoorOpenWithoutItsKey() = runTest {
        val rules = RoomRules { seatHoldWhileOpen = 1.minutes }
        val hostPhone = phone()
        val host = hostPhone.rooms.create(name = "Room", me = ana, maxMembers = MAX_MEMBERS, rules = rules)
        val leoPhone = phone().apply { joined(leo) }
        network.cut(leoPhone.link)
        runCurrent()

        val impostor = stranger().apply { sendHello(leo.copy(key = "a guess")) }
        runCurrent()

        assertFalse(impostor.isConnected())
        assertEquals(listOf(Member("leo", "Leo", isHost = false, isConnected = false)), host.members.value.drop(1))
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
    }

    @Test
    fun nobodyComesBackInTheNameOfWhoWasPardonedWithoutTheirKey() = runTest {
        val host = hostedRoom()
        val leoPhone = phone().apply { joined(leo) }
        host.lock()
        host.kick("leo")
        host.pardon("leo")
        runCurrent()

        val impostor = stranger().apply { sendHello(leo.copy(key = "a guess")) }
        runCurrent()

        assertFalse(impostor.isConnected())
        assertEquals(listOf("ana"), host.members.value.map { it.id })
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
    }

    @Test
    fun nobodyComesBackInTheNameOfWhoLeftWithoutTheirKey() = runTest {
        val host = hostedRoom()
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        host.lock()
        leoRoom.leave()
        runCurrent()

        val impostor = stranger().apply { sendHello(leo.copy(key = "a guess")) }
        runCurrent()

        assertFalse(impostor.isConnected())
        assertEquals(listOf("ana"), host.members.value.map { it.id })
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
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
    fun whoDoesNotFitInARoomIsHungUpOn() = runTest {
        val host = hostedRoom()
        val misfits = mapOf(
            "an empty id" to leo.copy(id = ""),
            "a long id" to leo.copy(id = "i".repeat(LONGEST_ID + 1)),
            "a long key" to leo.copy(key = "k".repeat(LONGEST_KEY + 1)),
            "a long name" to leo.copy(name = "n".repeat(LONGEST_NAME + 1)),
        )

        misfits.forEach { (misfit, profile) ->
            val stranger = stranger()
            stranger.sendHello(profile)
            runCurrent()

            assertFalse(stranger.isConnected(), misfit)
            assertEquals(listOf("ana"), host.members.value.map { it.id }, misfit)
        }
    }

    @Test
    fun theLongestProfileThatFitsIsLetIn() = runTest {
        val host = hostedRoom()
        val longest = Profile("i".repeat(LONGEST_ID), "n".repeat(LONGEST_NAME), "k".repeat(LONGEST_KEY))

        phone().joined(longest)

        assertEquals(listOf("ana", longest.id), host.members.value.map { it.id })
    }

    @Test
    fun strangersCanNotTakeEveryConnection() = runTest {
        hostedRoom()
        val strangers = List(MOST_CONNECTIONS) { stranger() }

        assertFalse(stranger().isConnected())
        assertTrue(strangers.all { it.isConnected() })

        strangers.first().disconnect(HOST_ENDPOINT)
        runCurrent()

        assertIs<JoinResult.Joined>(phone().joinFirst(leo))
    }

    @Test
    fun aMessageFarTooLongIsNotPassedOn() = runTest {
        val host = hostedRoom()
        val leoLink = stranger().apply { sendHello(leo) }
        val evaRoom = phone().joined(eva)

        leoLink.sendText("x".repeat(OVERSIZED_MESSAGE_LENGTH))
        leoLink.sendText("hi")

        assertEquals(Message("leo", "hi"), evaRoom.messages.first())
        assertEquals(Message("leo", "hi"), host.messages.first())
    }

    @Test
    fun nobodyWritesInTheNameOfAnother() = runTest {
        val host = hostedRoom()
        val evaRoom = phone().joined(eva)
        val leoLink = stranger().apply { sendHello(leo) }
        val heardByTheHost = mutableListOf<Message>()
        val heardByEva = mutableListOf<Message>()
        backgroundScope.launch { host.messages.collect { heardByTheHost += it } }
        backgroundScope.launch { evaRoom.messages.collect { heardByEva += it } }
        runCurrent()

        leoLink.sendText("I am Eva", from = "eva")
        leoLink.sendText("I am Ana", from = "ana")
        runCurrent()

        val saidByLeo = listOf(Message("leo", "I am Eva"), Message("leo", "I am Ana"))
        assertEquals(saidByLeo, heardByTheHost)
        assertEquals(saidByLeo, heardByEva)
    }

    @Test
    fun aConnectionThatNeverSaysWhoItIsIsDropped() = runTest {
        hostedRoom()
        val stranger = stranger()

        advanceTimeBy(LONG_SILENCE)

        assertFalse(stranger.isConnected())
    }

    @Test
    fun aGoodbyeOnlyFreesTheSeatOfWhoSaysIt() = runTest {
        val host = hostedRoom()
        phone().joined(leo)
        val evaPhone = phone().apply { joined(eva) }

        stranger().sendGoodbye(ClosedReason.LEFT)
        evaPhone.link.sendGoodbye(ClosedReason.KICKED)
        runCurrent()

        assertEquals(listOf("ana", "leo"), host.members.value.map { it.id })

        // It never hangs up by itself, and it no longer has a seat to stay for.
        advanceTimeBy(LONG_SILENCE)
        assertFalse(evaPhone.link.isConnected())
    }

    @Test
    fun aMemberBackFromAnotherConnectionTakesNoMoreRoom() = runTest {
        hostedRoom()
        phone().joined(leo)

        // Leo's phone, each time from a connection the host has not seen, while the one before is still there.
        repeat(MOST_CONNECTIONS) {
            stranger().sendHello(leo)
            runCurrent()
        }

        assertIs<JoinResult.Joined>(phone().joinFirst(eva))
    }

    @Test
    fun aMemberSentAwayWhoDoesNotHangUpTakesNoMoreRoom() = runTest {
        val host = hostedRoom()

        repeat(MOST_CONNECTIONS) { index ->
            stranger().sendHello(Profile(id = "ghost-$index", name = "Ghost"))
            // Later than the check every new connection gets, which would hide it.
            advanceTimeBy(PAST_THE_HELLO_TIME)
            host.kick("ghost-$index")
            advanceTimeBy(LONG_SILENCE)
        }

        assertIs<JoinResult.Joined>(phone().joinFirst(leo))
    }

    @Test
    fun aSeatedPhoneCanNotSayHelloAgain() = runTest {
        val host = hostedRoom()
        val evaRoom = phone().joined(eva)
        val leoLink = stranger().apply { sendHello(leo) }
        runCurrent()
        val listsBefore = evaRoom.members.value

        leoLink.sendHello(leo.copy(name = "Mallory"))
        runCurrent()

        assertEquals(listOf("Ana", "Eva", "Leo"), host.members.value.map { it.name })
        // The same list, and not one like it: the host sent nothing to the others.
        assertSame(listsBefore, evaRoom.members.value)
    }

    private fun TestScope.hostedRoom(): HostedRoom =
        phone().rooms.create(name = "Room", me = ana, maxMembers = MAX_MEMBERS).also { runCurrent() }

    /** A link nobody drives but the test, already connected to the host. */
    private fun TestScope.stranger(): NearbyLink = network.newLink().also { link ->
        link.connect(HOST_ENDPOINT)
        runCurrent()
    }

    private fun NearbyLink.isConnected(): Boolean = (this as InMemoryLink).connections.isNotEmpty()

    private fun NearbyLink.sendHello(profile: Profile) =
        send(HOST_ENDPOINT, Envelope.Hello(Envelope.PROTOCOL, APP_VERSION, profile).encode())

    /** [from] is whoever the phone says it is: the host takes no notice of it. */
    private fun NearbyLink.sendText(
        text: String,
        from: String = "leo",
    ) = send(HOST_ENDPOINT, Envelope.Text(from = from, to = null, text = text).encode())

    private fun NearbyLink.sendGoodbye(reason: ClosedReason) = send(HOST_ENDPOINT, Envelope.Closed(reason).encode())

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

        const val MAX_MEMBERS = 4

        /** One for each of [MAX_MEMBERS], and the two to spare. */
        const val MOST_CONNECTIONS = 6

        /** The limits that [Profile] tells an app about. */
        const val LONGEST_ID = 64
        const val LONGEST_KEY = 64
        const val LONGEST_NAME = 40

        /** A message Nearby would deliver, many times longer than any a room is meant for. */
        const val OVERSIZED_MESSAGE_LENGTH = 100_000

        /** After the time a host gives a connection to say hello, and before the silence that makes it hang up. */
        val PAST_THE_HELLO_TIME = 12.seconds

        /** Longer than a phone would take to say hello after connecting. */
        val LONG_SILENCE = 1.minutes
    }
}
