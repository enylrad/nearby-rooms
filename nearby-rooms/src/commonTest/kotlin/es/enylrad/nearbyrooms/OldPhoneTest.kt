package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import kotlin.time.Duration.Companion.seconds

/**
 * A phone with version 0.1.0 of the library in a room with this one. It is played by hand: it says what 0.1.0 wrote,
 * letter by letter, and everything it hears has to be what 0.1.0 read. A test that fails here means that the phones
 * of an app's users stop meeting while some of them have not updated it.
 *
 * Whatever changes how a room behaves adds its case here.
 */
class OldPhoneTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "secret")
    private val eva = Profile(id = "eva", name = "Eva", key = "only Eva's phone knows")

    @Test
    fun anOldGuestJoinsTalksAndSeesWhoComesIn() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val oldGuest = oldGuest()

        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        assertEquals(WELCOME_AND_LIST, oldGuest.heard())

        phone().joined(eva)
        host.send("hi")
        host.send("only for you", to = "leo")
        runCurrent()
        assertEquals(
            listOf(
                """{"type":"members","members":[$ANA,$LEO,$EVA]}""",
                """{"type":"text","from":"ana","to":null,"text":"hi"}""",
                """{"type":"text","from":"ana","to":"leo","text":"only for you"}""",
            ),
            oldGuest.heard(),
        )

        oldGuest.say("""{"type":"text","from":"leo","to":null,"text":"hello"}""")
        assertEquals(Message("leo", "hello"), host.messages.first())
    }

    @Test
    fun anOldGuestStaysInWhileItSaysItIsThere() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_WITHOUT_A_KEY)
        runCurrent()
        oldGuest.heard()

        repeat(MANY_BEATS) {
            advanceTimeBy(BEAT_OF_0_1_0)
            oldGuest.say("""{"type":"ping"}""")
        }
        runCurrent()

        val heard = oldGuest.heard()
        assertTrue(heard.isNotEmpty())
        assertEquals(setOf("""{"type":"ping"}"""), heard.toSet())
        assertEquals(listOf("ana", "leo"), host.members.value.filter { it.isConnected }.map { it.id })
    }

    @Test
    fun anOldGuestThatDropsKeepsItsSeatAndComesBack() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        host.lock()
        oldGuest.heard()

        // A phone with 0.1.0 says no goodbye, whether it drops or leaves.
        network.cut(oldGuest.link)
        runCurrent()
        assertEquals(listOf(true, false), host.members.value.map { it.isConnected })

        oldGuest.connectTo(FIRST_PHONE)
        runCurrent()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        assertEquals(WELCOME_AND_LIST, oldGuest.heard())
    }

    @Test
    fun anOldGuestComesBackAlsoWhereWhoLeavesCanNot() = runTest {
        val rules = RoomRules { leaversMayReturn = false }
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules).also { runCurrent() }
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        host.lock()

        // 0.1.0 leaves a room by hanging up, which a host can't tell from a drop.
        network.cut(oldGuest.link)
        runCurrent()
        host.forgetLeavers()
        oldGuest.heard()

        oldGuest.connectTo(FIRST_PHONE)
        runCurrent()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        assertEquals(WELCOME_AND_LIST, oldGuest.heard())
    }

    @Test
    fun anOldGuestSeesASeatWaitWithTheDoorOpenAndComesBackToItsOwn() = runTest {
        val rules = RoomRules { seatHoldWhileOpen = 1.minutes }
        phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules).also { runCurrent() }
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        val evaPhone = phone().apply { joined(eva) }
        oldGuest.heard()

        // What 0.1.0 already read of a member who dropped after the door closed.
        network.cut(evaPhone.link)
        runCurrent()
        val evaDropped = """{"id":"eva","name":"Eva","isHost":false,"isConnected":false}"""
        assertEquals(listOf("""{"type":"members","members":[$ANA,$LEO,$evaDropped]}"""), oldGuest.heard())

        network.cut(oldGuest.link)
        runCurrent()
        oldGuest.connectTo(FIRST_PHONE)
        runCurrent()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        assertEquals(
            listOf(
                """{"type":"welcome","members":[$ANA,$LEO,$evaDropped]}""",
                """{"type":"members","members":[$ANA,$LEO,$evaDropped]}""",
            ),
            oldGuest.heard(),
        )
    }

    @Test
    fun anOldGuestReachesOnlyTheHostWhereTheRulesSaySo() = runTest {
        val rules = RoomRules { guestsReach = GuestsReach.HOST_ONLY }
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules).also { runCurrent() }
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        val otherOldGuest = oldGuest()
        otherOldGuest.say(HELLO_OF_EVA)
        runCurrent()
        oldGuest.heard()
        otherOldGuest.heard()

        oldGuest.say("""{"type":"text","from":"leo","to":null,"text":"to all"}""")
        oldGuest.say("""{"type":"text","from":"leo","to":"eva","text":"to another guest"}""")
        host.send("from the host")
        runCurrent()

        assertEquals(Message("leo", "to all"), host.messages.first())
        val fromTheHost = listOf("""{"type":"text","from":"ana","to":null,"text":"from the host"}""")
        assertEquals(fromTheHost, otherOldGuest.heard())
        assertEquals(fromTheHost, oldGuest.heard())
    }

    @Test
    fun anOldGuestIsToldWhyItCanNotJoinOrStay() = runTest {
        val host = hostedRoom(maxMembers = 2)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_WITHOUT_A_KEY)
        val late = oldGuest()
        late.say(HELLO_OF_EVA)
        runCurrent()
        assertEquals(listOf("""{"type":"refused","reason":"FULL"}"""), late.heard())

        host.kick("leo")
        runCurrent()
        assertEquals(
            WELCOME_AND_LIST + KICKED,
            oldGuest.heard(),
        )
    }

    @Test
    fun anOldGuestThatIsPardonedJoinsAgain() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        host.kick("leo")
        runCurrent()
        network.cut(oldGuest.link)
        oldGuest.heard()

        host.pardon("leo")
        oldGuest.connectTo(FIRST_PHONE)
        runCurrent()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()

        assertEquals(WELCOME_AND_LIST, oldGuest.heard())
    }

    @Test
    fun anOldGuestThatIsPardonedIsToldTheRoomIsFullWhileItsSeatIsTaken() = runTest {
        val host = hostedRoom(maxMembers = 2)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()
        host.kick("leo")
        runCurrent()
        network.cut(oldGuest.link)
        oldGuest.heard()
        oldGuest().say(HELLO_OF_EVA)
        runCurrent()
        host.lock()

        host.pardon("leo")
        oldGuest.connectTo(FIRST_PHONE)
        runCurrent()
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()

        assertEquals(listOf("""{"type":"refused","reason":"FULL"}"""), oldGuest.heard())
    }

    @Test
    fun anOldGuestIsToldTheDoorIsClosedWhereACodeIsAskedFor() = runTest {
        val rules = RoomRules { entryCode = "blue fox" }
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules).also { runCurrent() }
        val oldGuest = oldGuest()

        // 0.1.0 has no way of bringing a code.
        oldGuest.say(HELLO_OF_LEO)
        runCurrent()

        assertEquals(listOf("""{"type":"refused","reason":"LOCKED"}"""), oldGuest.heard())
        assertEquals(listOf("ana"), host.members.value.map { it.id })
    }

    @Test
    fun aGuestBringsAnOldHostACodeItTakesNoNoticeOf() = runTest {
        val oldHost = oldPhone().apply { link.startAdvertising("Room") }
        val guestPhone = phone()
        val found = guestPhone.rooms.nearby.first { it.isNotEmpty() }.single()
        val joining = async { guestPhone.rooms.join(found, leo, JoinOptions { entryCode = "blue fox" }) }
        runCurrent()

        // One field more in the only message 0.1.0 reads without minding what it doesn't know.
        val hello = HELLO_OF_LEO.dropLast(1) + ""","entryCode":"blue fox"}"""
        assertEquals(listOf(hello), oldHost.heard())
        oldHost.say("""{"type":"welcome","members":[$ANA,$LEO]}""", to = SECOND_PHONE)
        assertIs<JoinResult.Joined>(joining.await())
    }

    @Test
    fun anOldGuestIsToldThatTheHostLeaves() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val oldGuest = oldGuest()
        oldGuest.say(HELLO_WITHOUT_A_KEY)
        runCurrent()
        oldGuest.heard()

        host.leave()
        runCurrent()

        assertEquals(listOf("""{"type":"closed","reason":"HOST_LEFT"}"""), oldGuest.heard())
    }

    @Test
    fun aGuestJoinsAnOldHostAndTalks() = runTest {
        val oldHost = oldPhone().apply { link.startAdvertising("Room") }
        val guestPhone = phone()
        val joining = async { guestPhone.joinFirst(leo) }
        runCurrent()
        assertEquals(
            listOf(HELLO_OF_LEO),
            oldHost.heard(),
        )

        oldHost.say("""{"type":"welcome","members":[$ANA,$LEO]}""", to = SECOND_PHONE)
        val room = assertIs<JoinResult.Joined>(joining.await()).room
        oldHost.say("""{"type":"members","members":[$ANA,$LEO,$EVA]}""", to = SECOND_PHONE)
        oldHost.say("""{"type":"text","from":"eva","to":null,"text":"hi"}""", to = SECOND_PHONE)
        assertEquals(Message("eva", "hi"), room.messages.first())
        assertEquals(listOf("ana", "leo", "eva"), room.members.value.map { it.id })

        room.send("hello")
        room.send("only for you", to = "eva")
        runCurrent()
        assertEquals(
            listOf(
                """{"type":"text","from":"leo","to":null,"text":"hello"}""",
                """{"type":"text","from":"leo","to":"eva","text":"only for you"}""",
            ),
            oldHost.heard(),
        )
    }

    @Test
    fun aGuestOfAnOldHostSaysNothingItCanNotRead() = runTest {
        val oldHost = oldPhone().apply { link.startAdvertising("Room") }
        val guestPhone = phone()
        val joining = async { guestPhone.joinFirst(leo) }
        runCurrent()
        oldHost.say("""{"type":"welcome","members":[$ANA,$LEO]}""", to = SECOND_PHONE)
        val room = assertIs<JoinResult.Joined>(joining.await()).room
        oldHost.heard()

        repeat(MANY_BEATS) {
            advanceTimeBy(BEAT_OF_0_1_0)
            oldHost.say("""{"type":"ping"}""", to = SECOND_PHONE)
        }
        runCurrent()
        assertNull(room.closedReason.value)
        assertEquals(setOf("""{"type":"ping"}"""), oldHost.heard().toSet())

        // 0.1.0 knows the message, from a host. It does nothing with one from a guest, who then counts as dropped.
        room.leave()
        runCurrent()
        assertEquals(listOf("""{"type":"closed","reason":"LEFT"}"""), oldHost.heard())
    }

    @Test
    fun aGuestIsToldByAnOldHostWhyItCanNotJoinOrStay() = runTest {
        val oldHost = oldPhone().apply { link.startAdvertising("Room") }
        val refusedPhone = phone()
        val refused = async { refusedPhone.joinFirst(eva) }
        runCurrent()
        oldHost.say("""{"type":"refused","reason":"LOCKED"}""", to = SECOND_PHONE)
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), refused.await())

        val guestPhone = phone()
        val joining = async { guestPhone.joinFirst(leo) }
        runCurrent()
        oldHost.say("""{"type":"welcome","members":[$ANA,$LEO]}""", to = THIRD_PHONE)
        val room = assertIs<JoinResult.Joined>(joining.await()).room

        oldHost.say("""{"type":"closed","reason":"HOST_LEFT"}""", to = THIRD_PHONE)
        runCurrent()
        assertEquals(ClosedReason.HOST_LEFT, room.closedReason.value)
    }

    private fun TestScope.hostedRoom(maxMembers: Int): HostedRoom =
        phone().rooms.create(name = "Room", me = ana, maxMembers = maxMembers).also { runCurrent() }

    /** An old phone already connected to the host, which has said nothing yet. */
    private fun TestScope.oldGuest(): OldPhone = oldPhone().apply {
        connectTo(FIRST_PHONE)
        runCurrent()
    }

    private fun TestScope.phone(): Phone {
        val link = network.newLink()
        return Phone(link, NearbyRooms(link, APP_VERSION, backgroundScope))
    }

    private fun TestScope.oldPhone(): OldPhone {
        val oldPhone = OldPhone(network.newLink())
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            oldPhone.link.events.collect { event ->
                if (event is LinkEvent.Received) oldPhone.received += event.bytes.decodeToString()
            }
        }
        return oldPhone
    }

    /** It only does what the test tells it to. */
    private class OldPhone(
        val link: NearbyLink,
    ) {
        val received = mutableListOf<String>()
        private var talksTo = FIRST_PHONE

        fun connectTo(endpointId: String) {
            talksTo = endpointId
            link.connect(endpointId)
        }

        fun say(
            json: String,
            to: String = talksTo,
        ) = link.send(to, json.encodeToByteArray())

        /** What it has been sent since the last time this was asked. */
        fun heard(): List<String> = received.toList().also { received.clear() }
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

        /** [InMemoryNetwork] names its links in the order they are made. */
        const val FIRST_PHONE = "phone-1"
        const val SECOND_PHONE = "phone-2"
        const val THIRD_PHONE = "phone-3"

        /** What a guest with 0.1.0 says first. The key is left out when it is empty. */
        const val HELLO_OF_LEO =
            """{"type":"hello","protocol":2,"appVersion":7,"profile":{"id":"leo","name":"Leo","key":"secret"}}"""
        const val HELLO_WITHOUT_A_KEY =
            """{"type":"hello","protocol":2,"appVersion":7,"profile":{"id":"leo","name":"Leo"}}"""
        const val HELLO_OF_EVA = """{"type":"hello","protocol":2,"appVersion":7,"profile":{"id":"eva","name":"Eva"}}"""
        const val KICKED = """{"type":"closed","reason":"KICKED"}"""

        /** Members as 0.1.0 writes and reads them: it leaves out `isConnected` while it is true. */
        const val ANA = """{"id":"ana","name":"Ana","isHost":true}"""
        const val LEO = """{"id":"leo","name":"Leo","isHost":false}"""
        const val EVA = """{"id":"eva","name":"Eva","isHost":false}"""

        /** What a host tells a guest it lets in: who is in, and then the same list it sends to everyone. */
        val WELCOME_AND_LIST = listOf(
            """{"type":"welcome","members":[$ANA,$LEO]}""",
            """{"type":"members","members":[$ANA,$LEO]}""",
        )

        /** How often a phone with 0.1.0 says it is there. */
        val BEAT_OF_0_1_0 = 4.seconds

        /** More beats than a phone forgives in silence. */
        const val MANY_BEATS = 10
    }
}
