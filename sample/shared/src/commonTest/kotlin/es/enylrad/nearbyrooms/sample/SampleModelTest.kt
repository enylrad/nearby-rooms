package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.JoinRefusal
import es.enylrad.nearbyrooms.LinkStatus
import es.enylrad.nearbyrooms.Member
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a person does at the start of the sample: finding, creating and joining rooms. */
class SampleModelTest {
    private val ana = Member(id = "ana", name = "Ana", isHost = true)
    private val leo = Member(id = "leo", name = "Leo", isHost = false)

    @Test
    fun aPhoneInNoRoomSeesTheRoomsAround() = phonesTest {
        val host = phone("Ana")
        val guest = phone("Leo")
        assertEquals(emptyList(), guest.state.value.nearby)

        host.create(RoomDraft(name = "Ana's room"))
        runCurrent()

        assertEquals(listOf("Ana's room"), guest.state.value.nearby.map { it.name })
    }

    @Test
    fun theRoomsAroundShowUpOnceARadioThatDidNotStartIsReady() = phonesTest {
        hosting(RoomDraft(name = "Ana's room"))
        val link = network.newLink()
        network.refuseStarts(link, isRefusing = true)
        val guest = phone("Leo", link)
        assertEquals(LinkStatus.START_FAILED, guest.state.value.status)
        assertEquals(emptyList(), guest.state.value.nearby)

        network.refuseStarts(link, isRefusing = false)
        guest.refreshStatus()
        runCurrent()

        assertEquals(LinkStatus.READY, guest.state.value.status)
        assertEquals(listOf("Ana's room"), guest.state.value.nearby.map { it.name })
    }

    @Test
    fun aRoomJustCreatedHasItsHostAlone() = phonesTest {
        val host = hosting(RoomDraft(name = "Ana's room"))

        val expected = RoomState(name = "Ana's room", myId = "ana", isHost = true, members = listOf(ana))
        assertEquals(expected, host.shownRoom)
    }

    @Test
    fun aGuestWaitsForTheAnswerAndThenIsInTheRoomAndLooksNoMore() = phonesTest {
        val host = hosting(RoomDraft(name = "Ana's room"))
        val guest = phone("Leo")
        val found = guest.state.value.nearby.single()

        guest.join(found)
        assertEquals(found, guest.state.value.joining)
        runCurrent()

        val expected = RoomState(name = "Ana's room", myId = "leo", isHost = false, members = listOf(ana, leo))
        assertEquals(expected, guest.shownRoom)
        assertNull(guest.state.value.joining)
        assertEquals(emptyList(), guest.state.value.nearby)
        assertEquals(listOf(ana, leo), host.shownRoom?.members)
    }

    @Test
    fun theNameAGuestWroteIsTheOneTheOthersSee() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = phone("Leo")

        guest.rename("Leonardo")
        joinTheRoomAround(guest)

        assertEquals(listOf("Ana", "Leonardo"), host.shownRoom?.members?.map { it.name })
    }

    @Test
    fun aNameThatWasChangedIsThereWhenTheAppOpensAgain() = phonesTest {
        val keptName = NameInMemory()
        phone("Leo", keptName = keptName).rename("Leonardo")

        val openedAgain = phone("Leo", keptName = keptName)

        assertEquals("Leonardo", openedAgain.state.value.myName)
    }

    @Test
    fun aNameLeftEmptyIsNotTheOneToStartWith() = phonesTest {
        val keptName = NameInMemory()
        phone("Leo", keptName = keptName).rename("  ")

        val openedAgain = phone("Leo", keptName = keptName)

        assertEquals("Leo", openedAgain.state.value.myName)
    }

    @Test
    fun aRoomWithACodeTakesOnlyWhoBringsIt() = phonesTest {
        hosting(RoomDraft(name = "Room", entryCode = "blue door"))
        val guest = phone("Leo")

        joinTheRoomAround(guest, entryCode = "red door")
        assertEquals(JoinRefusal.LOCKED, guest.state.value.refusal)
        assertNull(guest.room.value)

        joinTheRoomAround(guest, entryCode = "blue door")
        assertNull(guest.state.value.refusal)
        assertEquals("leo", guest.shownRoom?.myId)
    }

    @Test
    fun whatTheLibraryRefusesIsSaidInItsWordsUntilTheNextTry() = phonesTest {
        val host = phone("Ana")

        host.create(RoomDraft(name = "Room", maxMembers = 1))
        assertEquals("A room has room for 2 to 48 members, not 1", host.state.value.problem)
        assertNull(host.room.value)

        host.create(RoomDraft(name = "Room", maxMembers = 2))
        assertNull(host.state.value.problem)
        assertEquals("Room", host.shownRoom?.name)
    }

    @Test
    fun askingAgainWhileAnAnswerIsAwaitedChangesNothing() = phonesTest {
        val hostLink = network.newLink()
        phone("Ana", hostLink).create(RoomDraft(name = "Silent room"))
        val guest = phone("Leo")
        network.mute(hostLink)
        val found = guest.state.value.nearby.single()

        guest.join(found)
        runCurrent()
        guest.join(found)
        runCurrent()

        assertEquals(found, guest.state.value.joining)
        assertNull(guest.state.value.problem)
    }

    @Test
    fun aGuestWhoStopsWaitingIsFreeForAnotherRoom() = phonesTest {
        val hostLink = network.newLink()
        phone("Ana", hostLink).create(RoomDraft(name = "Silent room"))
        val guest = phone("Leo")
        network.mute(hostLink)

        guest.join(guest.state.value.nearby.single())
        runCurrent()
        assertEquals("Silent room", guest.state.value.joining?.name)
        guest.cancelJoin()
        runCurrent()
        guest.create(RoomDraft(name = "Leo's room"))

        assertNull(guest.state.value.joining)
        assertNull(guest.state.value.problem)
        assertEquals("Leo's room", guest.shownRoom?.name)
    }

    @Test
    fun aGuestWhoLeftSeesWhyUntilBackAtTheStartAndCanReturn() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")

        guest.inRoom().leave()
        runCurrent()
        assertEquals(ClosedReason.LEFT, guest.shownRoom?.closedReason)
        assertEquals(listOf(ana), host.shownRoom?.members)

        guest.backToStart()
        runCurrent()
        assertNull(guest.room.value)
        joinTheRoomAround(guest)
        assertEquals(listOf(ana, leo), guest.shownRoom?.members)
    }

    @Test
    fun aRoomWhoseHostWentBackToTheStartClosesForItsGuests() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")

        host.backToStart()
        runCurrent()

        assertNull(host.room.value)
        assertEquals(ClosedReason.HOST_LEFT, guest.shownRoom?.closedReason)
    }

    @Test
    fun theStatusIsTheOneOfTheRadio() = phonesTest {
        val link = network.newLink()
        network.refuseStarts(link, isRefusing = true)
        val model = phone("Ana", link)
        assertEquals(LinkStatus.START_FAILED, model.state.value.status)

        network.refuseStarts(link, isRefusing = false)
        model.refreshStatus()
        runCurrent()

        assertEquals(LinkStatus.READY, model.state.value.status)
    }
}
