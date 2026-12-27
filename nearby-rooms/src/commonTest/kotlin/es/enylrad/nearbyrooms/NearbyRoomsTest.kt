package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryLink
import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class NearbyRoomsTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")
    private val eva = Profile(id = "eva", name = "Eva", key = "only Eva's phone knows")
    private val max = Profile(id = "max", name = "Max", key = "only Max's phone knows")

    @Test
    fun aGuestFindsTheRoomJoinsAndTalksWithTheHost() = runTest {
        val host = phone().rooms.create(name = "Ana's room", me = ana, maxMembers = 4)
        val guestPhone = phone()

        val found = guestPhone.rooms.nearby.first { it.isNotEmpty() }.single()
        val guest = assertIs<JoinResult.Joined>(guestPhone.rooms.join(found, leo)).room
        host.send("hi Leo")
        guest.send("hi Ana")

        assertEquals("Ana's room", found.name)
        assertEquals(listOf("ana", "leo"), guest.members.value.map { it.id })
        assertEquals(Message(senderId = "ana", text = "hi Leo"), guest.messages.first())
        assertEquals(Message(senderId = "leo", text = "hi Ana"), host.messages.first())
    }

    @Test
    fun theHostIsInItsRoomFromTheMomentItCreatesIt() = runTest {
        val host = phone().rooms.create(name = "Ana's room", me = ana, maxMembers = 4)

        assertEquals(listOf(Member(id = "ana", name = "Ana", isHost = true)), host.members.value)
    }

    @Test
    fun aMessageForOneMemberReachesOnlyThem() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoRoom = phone().joined(leo)
        val evaRoom = phone().joined(eva)

        leoRoom.send("only for Eva", to = "eva")
        leoRoom.send("for everyone")

        assertEquals(Message("leo", "only for Eva"), evaRoom.messages.first())
        assertEquals(Message("leo", "for everyone"), evaRoom.messages.first())
        assertEquals(Message("leo", "for everyone"), host.messages.first())
    }

    @Test
    fun aFullOrLockedRoomRefusesNewcomers() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 2)
        phone().joined(leo)

        assertEquals(JoinResult.Refused(JoinRefusal.FULL), phone().joinFirst(eva))

        host.kick("leo")
        host.lock()
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().joinFirst(eva))
    }

    @Test
    fun aMemberWhoDropsAfterTheDoorClosesKeepsTheirPlaceAndComesBack() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 2)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        host.lock()

        network.cut(leoPhone.link)
        runCurrent()
        assertEquals(ClosedReason.CONNECTION_LOST, leoRoom.closedReason.value)
        assertEquals(false, host.members.value.single { it.id == "leo" }.isConnected)

        val back = leoPhone.joined(leo)
        assertEquals(listOf(true, true), back.members.value.map { it.isConnected })
    }

    @Test
    fun aMemberWhoDropsBeforeTheDoorClosesLeavesTheRoom() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }

        network.cut(leoPhone.link)
        runCurrent()

        assertEquals(listOf("ana"), host.members.value.map { it.id })
    }

    @Test
    fun aMemberWhoIsBackBeforeTheHostNoticesTheDropStaysIn() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val lostPhone = phone().apply { joined(leo) }
        host.lock()

        // The same member from another endpoint: what the radio gives a phone that connects again.
        val back = phone().joined(leo)
        network.cut(lostPhone.link)
        runCurrent()
        host.send("welcome back")

        assertEquals(listOf(true, true), host.members.value.map { it.isConnected })
        assertEquals(Message("ana", "welcome back"), back.messages.first())
    }

    @Test
    fun aKickedMemberIsSentAwayAndCantComeBack() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoRoom = phone().joined(leo)

        host.kick("leo")
        runCurrent()

        assertEquals(ClosedReason.KICKED, leoRoom.closedReason.value)
        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), phone().joinFirst(leo))
    }

    @Test
    fun whereGuestsReachOnlyTheHostTheirMessagesGoNoFurther() = runTest {
        val rules = RoomRules { guestsReach = GuestsReach.HOST_ONLY }
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules)
        val leoRoom = phone().joined(leo)
        val evaRoom = phone().joined(eva)

        leoRoom.send("to all")
        leoRoom.send("to the host", to = "ana")
        leoRoom.send("to another guest", to = "eva")
        // So that what the host says is the last to be sent.
        runCurrent()
        host.send("from the host")
        host.send("only for Leo", to = "leo")

        assertEquals(listOf(Message("leo", "to all"), Message("leo", "to the host")), host.messages.take(2).toList())
        assertEquals(Message("ana", "from the host"), evaRoom.messages.first())
        assertEquals(
            listOf(Message("ana", "from the host"), Message("ana", "only for Leo")),
            leoRoom.messages.take(2).toList(),
        )
        assertEquals(listOf("ana", "leo", "eva"), evaRoom.members.value.map { it.id })
    }

    @Test
    fun aMemberPardonedWithTheDoorOpenComesInAsAnybodyWould() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 2)
        val leoPhone = phone().apply { joined(leo) }
        host.kick("leo")
        runCurrent()

        host.pardon("leo")
        host.pardon("eva")

        // As anybody would: the seat they had is somebody else's by now.
        phone().joined(eva)
        assertEquals(JoinResult.Refused(JoinRefusal.FULL), leoPhone.joinFirst(leo))
    }

    @Test
    fun aMemberPardonedBehindAClosedDoorComesBackAsWhoTheyWere() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }
        host.lock()
        host.kick("leo")
        host.kick("max")
        runCurrent()
        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), leoPhone.joinFirst(leo))
        // Sending away again who is already out changes nothing.
        host.kick("leo")

        host.pardon("leo")
        host.pardon("max")

        leoPhone.joined(leo)
        runCurrent()
        assertEquals(listOf("ana", "leo"), host.members.value.map { it.id })
        // Who was never in has no seat to come back to, and the door is closed.
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().joinFirst(max))
    }

    @Test
    fun aMemberPardonedBehindAClosedDoorStaysOutWhileTheirSeatIsTaken() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 2)
        val leoPhone = phone().apply { joined(leo) }
        host.kick("leo")
        runCurrent()
        val evaRoom = phone().joined(eva)
        host.lock()

        host.pardon("leo")

        assertEquals(JoinResult.Refused(JoinRefusal.FULL), leoPhone.joinFirst(leo))
        assertEquals(listOf("ana", "eva"), host.members.value.map { it.id })
        // Once there is a seat, it is theirs before it is of who left it.
        evaRoom.leave()
        runCurrent()
        leoPhone.joined(leo)
        assertEquals(JoinResult.Refused(JoinRefusal.FULL), phone().joinFirst(eva))
        assertEquals(listOf("ana", "leo"), host.members.value.map { it.id })
    }

    @Test
    fun theHostCanNotSendItselfAway() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoRoom = phone().joined(leo)

        assertFailsWith<IllegalArgumentException> { host.kick("ana") }
        runCurrent()

        assertEquals(listOf("ana", "leo"), host.members.value.map { it.id })
        assertEquals(listOf("ana", "leo"), leoRoom.members.value.map { it.id })
        assertNull(host.closedReason.value)
    }

    @Test
    fun anotherVersionOfTheAppCantJoin() = runTest {
        phone(appVersion = 1).rooms.create(name = "Room", me = ana, maxMembers = 4)

        assertEquals(JoinResult.Refused(JoinRefusal.VERSION_MISMATCH), phone(appVersion = 2).joinFirst(leo))
    }

    @Test
    fun aGuestWithALaterVersionOfTheLibraryIsToldWhyItCantJoin() = runTest {
        phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val guest = phone()
        val hostEndpoint = guest.rooms.nearby.first { it.isNotEmpty() }.single().endpointId
        val answers = mutableListOf<String>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            guest.link.events.collect { event ->
                if (event is LinkEvent.Received) answers += event.bytes.decodeToString()
            }
        }
        val laterHello = """{"type":"hello","protocol":99,"appVersion":7,"device":"tablet",""" +
            """"profile":{"id":"leo","name":"Leo","avatar":"fox"}}"""

        guest.link.connect(hostEndpoint)
        runCurrent()
        guest.link.send(hostEndpoint, laterHello.encodeToByteArray())
        runCurrent()

        assertEquals(listOf("""{"type":"refused","reason":"VERSION_MISMATCH"}"""), answers)
    }

    @Test
    fun theRoomClosesForEveryoneWhenTheHostLeaves() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoRoom = phone().joined(leo)

        host.leave()
        runCurrent()

        assertEquals(ClosedReason.LEFT, host.closedReason.value)
        assertEquals(ClosedReason.HOST_LEFT, leoRoom.closedReason.value)
    }

    @Test
    fun leavingARoomDoesNotTakeDownTheNextOne() = runTest {
        val hostPhone = phone()
        val leoPhone = phone()
        val firstRoom = hostPhone.rooms.create(name = "First room", me = ana, maxMembers = 4)
        leoPhone.joined(leo)

        firstRoom.leave()
        val secondRoom = hostPhone.rooms.create(name = "Second room", me = ana, maxMembers = 4)
        runCurrent()
        val leoRoom = leoPhone.joined(leo)
        advanceTimeBy(AFTER_GOODBYE)
        runCurrent()

        assertEquals(listOf(true, true), secondRoom.members.value.map { it.isConnected })
        assertNull(leoRoom.closedReason.value)
        assertIs<JoinResult.Joined>(phone().joinFirst(eva))
    }

    @Test
    fun aRoomOpenedAgainIsFoundByAGuestOfTheOneBefore() = runTest {
        val hostPhone = phone()
        val leoPhone = phone()
        val firstRoom = hostPhone.rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoRoom = leoPhone.joined(leo)

        firstRoom.leave()
        runCurrent()
        assertEquals(ClosedReason.HOST_LEFT, leoRoom.closedReason.value)
        val openedAgain = hostPhone.rooms.create(name = "Room", me = ana, maxMembers = 4)
        runCurrent()

        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
        assertEquals(listOf("ana", "leo"), openedAgain.members.value.map { it.id })
    }

    @Test
    fun aGuestWhoLeavesAfterTheDoorClosesIsOffTheListAndCanComeBack() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 3)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        val evaRoom = phone().joined(eva)
        host.lock()

        leoRoom.leave()
        runCurrent()
        assertEquals(ClosedReason.LEFT, leoRoom.closedReason.value)
        assertEquals(listOf("ana", "eva"), host.members.value.map { it.id })
        assertEquals(listOf("ana", "eva"), evaRoom.members.value.map { it.id })
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().joinFirst(max))

        // Closing a closed door forgets nobody.
        host.lock()
        leoPhone.joined(leo.copy(name = "Leo again"))
        runCurrent()
        assertEquals(listOf("Ana", "Eva", "Leo again"), host.members.value.map { it.name })
        assertEquals(listOf("ana", "eva", "leo"), evaRoom.members.value.map { it.id })
    }

    @Test
    fun aGuestWhoLeavesBeforeTheDoorClosesIsANewcomer() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)

        leoRoom.leave()
        runCurrent()
        host.lock()

        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), leoPhone.joinFirst(leo))
    }

    @Test
    fun aGuestWhoLeavesCanNotComeBackWhenTheRulesSaySo() = runTest {
        val rules = RoomRules { leaversMayReturn = false }
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        val evaPhone = phone().apply { joined(eva) }
        host.lock()

        leoRoom.leave()
        runCurrent()

        assertEquals(listOf("ana", "eva"), host.members.value.map { it.id })
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), leoPhone.joinFirst(leo))

        // One who only drops still can.
        network.cut(evaPhone.link)
        runCurrent()
        assertIs<JoinResult.Joined>(evaPhone.joinFirst(eva))
    }

    @Test
    fun forgettingWhoLeftKeepsThemOutAndNobodyElse() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        val evaPhone = phone().apply { joined(eva) }
        val maxPhone = phone()
        val maxRoom = maxPhone.joined(max)
        host.lock()
        leoRoom.leave()
        network.cut(evaPhone.link)
        runCurrent()

        host.forgetLeavers()

        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), leoPhone.joinFirst(leo))
        assertIs<JoinResult.Joined>(evaPhone.joinFirst(eva))

        // Who leaves after that is not forgotten.
        maxRoom.leave()
        runCurrent()
        assertIs<JoinResult.Joined>(maxPhone.joinFirst(max))
    }

    @Test
    fun theHostCanKeepOutAGuestWhoHasLeft() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        host.lock()
        leoRoom.leave()
        runCurrent()

        host.kick("leo")

        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), leoPhone.joinFirst(leo))
    }

    @Test
    fun aGuestWhoLeavesAndComesBackAtOnceStaysIn() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 2)
        val leoPhone = phone()
        val found = leoPhone.rooms.nearby.first { it.isNotEmpty() }.single()
        val firstTime = assertIs<JoinResult.Joined>(leoPhone.rooms.join(found, leo)).room

        // With the room already found there is no search in between, so the old connection is still there.
        firstTime.leave()
        val back = assertIs<JoinResult.Joined>(leoPhone.rooms.join(found, leo)).room
        advanceTimeBy(AFTER_GOODBYE)
        runCurrent()

        assertNull(back.closedReason.value)
        assertEquals(listOf(true, true), host.members.value.map { it.isConnected })
    }

    @Test
    fun aGuestWhoLeavesHangsUpEvenIfTheHostHearsNothing() = runTest {
        val hostPhone = phone().apply { rooms.create(name = "Room", me = ana, maxMembers = 4) }
        val leoPhone = phone()
        val leoRoom = leoPhone.joined(leo)
        network.mute(hostPhone.link)

        leoRoom.leave()
        advanceTimeBy(AFTER_GOODBYE)

        assertTrue((leoPhone.link as InMemoryLink).connections.isEmpty())
    }

    @Test
    fun aMemberWhoGivesUpOnComingBackKeepsTheirSeat() = runTest {
        val host = phone().rooms.create(name = "Room", me = ana, maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }
        host.lock()
        network.cut(leoPhone.link)
        val found = leoPhone.rooms.nearby.first { it.isNotEmpty() }.single()

        // The host lets them in, but its answer never arrives.
        val deafLink = object : NearbyLink by leoPhone.link {
            override val events = leoPhone.link.events.filterNot { it is LinkEvent.Received }
        }
        val comingBack = launch { NearbyRooms(deafLink, APP_VERSION, backgroundScope).join(found, leo) }
        runCurrent()
        assertEquals(listOf(true, true), host.members.value.map { it.isConnected })
        comingBack.cancel()
        runCurrent()

        assertEquals(listOf(true, false), host.members.value.map { it.isConnected })
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
    }

    private fun TestScope.phone(appVersion: Int = APP_VERSION): Phone {
        val link = network.newLink()
        return Phone(link, NearbyRooms(link, appVersion, backgroundScope))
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

        /** Well past the time a phone gives the ones it said goodbye to, to hang up. */
        val AFTER_GOODBYE = 10.seconds
    }
}
