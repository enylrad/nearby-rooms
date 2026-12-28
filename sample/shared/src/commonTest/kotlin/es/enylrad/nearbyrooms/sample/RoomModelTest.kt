package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.GuestsReach
import es.enylrad.nearbyrooms.JoinRefusal
import es.enylrad.nearbyrooms.Member
import es.enylrad.nearbyrooms.Message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration

/** What a person does in a room of the sample, and what each rule of a room does to it. */
class RoomModelTest {
    private val ana = Member(id = "ana", name = "Ana", isHost = true)
    private val leo = Member(id = "leo", name = "Leo", isHost = false)

    @Test
    fun aRoomKeepsWhatWasSentAmongWhatCameAndAMessageForOneReachesOnlyThem() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")
        val other = guest("Eva")

        host.inRoom().send("hi all")
        runCurrent()
        guest.inRoom().send("hi Ana", toId = "ana")
        runCurrent()

        val talk = listOf(Message(senderId = "ana", text = "hi all"), Message(senderId = "leo", text = "hi Ana"))
        assertEquals(talk, host.shownRoom?.messages)
        assertEquals(talk, guest.shownRoom?.messages)
        assertEquals(listOf(Message(senderId = "ana", text = "hi all")), other.shownRoom?.messages)
    }

    @Test
    fun inARoomWhereGuestsReachTheHostOnlyTheirMessagesStopThere() = phonesTest {
        val host = hosting(RoomDraft(name = "Room", guestsReach = GuestsReach.HOST_ONLY))
        val guest = guest("Leo")
        val other = guest("Eva")

        other.inRoom().send("my answer")
        runCurrent()

        assertEquals(listOf(Message(senderId = "eva", text = "my answer")), host.shownRoom?.messages)
        assertEquals(emptyList(), guest.shownRoom?.messages)
    }

    @Test
    fun aSeatThatWaitsShowsItsMemberAsNotConnected() = phonesTest {
        val host = hosting(RoomDraft(name = "Room", seatHoldWhileOpen = Duration.INFINITE))
        val guestLink = network.newLink()
        guest("Leo", guestLink)

        network.cut(guestLink)
        runCurrent()

        assertEquals(listOf(ana, leo.copy(isConnected = false)), host.shownRoom?.members)
    }

    @Test
    fun aDoorTheHostClosedTakesNobodyNew() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = phone("Leo")
        assertEquals(false, host.shownRoom?.isLocked)

        host.inRoom().lock()
        joinTheRoomAround(guest)

        assertEquals(true, host.shownRoom?.isLocked)
        assertEquals(JoinRefusal.LOCKED, guest.state.value.refusal)
    }

    @Test
    fun aGuestWhoLeftDoesNotReturnWhenTheRulesSaySo() = phonesTest {
        val host = hosting(RoomDraft(name = "Room", leaversMayReturn = false))
        val guest = guest("Leo")
        host.inRoom().lock()

        guest.backToStart()
        runCurrent()
        joinTheRoomAround(guest)

        assertEquals(JoinRefusal.LOCKED, guest.state.value.refusal)
    }

    @Test
    fun aGuestWhoLeftDoesNotReturnOnceTheHostForgotWhoLeft() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")
        host.inRoom().lock()
        guest.backToStart()
        runCurrent()

        host.inRoom().forgetLeavers()
        joinTheRoomAround(guest)

        assertEquals(JoinRefusal.LOCKED, guest.state.value.refusal)
    }

    @Test
    fun aMemberSentAwayIsListedUntilPardoned() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")

        host.inRoom().kick(leo)
        runCurrent()
        assertEquals(listOf(leo), host.shownRoom?.sentAway)
        assertEquals(listOf(ana), host.shownRoom?.members)
        assertEquals(ClosedReason.KICKED, guest.shownRoom?.closedReason)
        guest.backToStart()
        runCurrent()
        joinTheRoomAround(guest)
        assertEquals(JoinRefusal.KICKED, guest.state.value.refusal)

        host.inRoom().pardon(leo)
        joinTheRoomAround(guest)
        assertEquals(emptyList(), host.shownRoom?.sentAway)
        assertEquals(listOf(ana, leo), host.shownRoom?.members)
    }

    @Test
    fun whatTheLibraryRefusesInARoomIsSaidThereUntilTheNextTry() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))

        host.inRoom().kick(ana)
        assertEquals("The host can't send itself away: leave() closes the room", host.shownRoom?.problem)
        assertEquals(emptyList(), host.shownRoom?.sentAway)

        host.inRoom().send("still here")
        assertNull(host.shownRoom?.problem)
    }

    @Test
    fun whatOnlyAHostCanDoDoesNothingForAGuest() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")

        guest.inRoom().lock()
        guest.inRoom().kick(ana)
        runCurrent()

        assertEquals(false, guest.shownRoom?.isLocked)
        assertEquals(emptyList(), guest.shownRoom?.sentAway)
        assertEquals(listOf(ana, leo), host.shownRoom?.members)
    }
}
