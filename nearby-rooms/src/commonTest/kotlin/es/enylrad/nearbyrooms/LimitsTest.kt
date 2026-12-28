package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A call that could never work is refused when it is made, and not by silence later. */
class LimitsTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")

    @Test
    fun aRoomTakesFromTwoToFortyEightMembers() = runTest {
        val rooms = phone()

        assertFailsWith<IllegalArgumentException> { rooms.create(name = "Room", me = ana, maxMembers = 1) }
        assertFailsWith<IllegalArgumentException> { rooms.create(name = "Room", me = ana, maxMembers = 49) }
        rooms.create(name = "Room", me = ana, maxMembers = 2).leave()
        rooms.create(name = "Room", me = ana, maxMembers = 48).leave()
    }

    @Test
    fun aRoomWithoutANameIsRefused() = runTest {
        val rooms = phone()

        assertFailsWith<IllegalArgumentException> { rooms.create(name = "", me = ana, maxMembers = 4) }
        assertFailsWith<IllegalArgumentException> { rooms.create(name = "  ", me = ana, maxMembers = 4) }
        assertFailsWith<IllegalArgumentException> { rooms.create(name = "", me = ana, maxMembers = 4, RoomRules()) }
        // A refusal leaves this phone in no room: the next one opens.
        rooms.create(name = "R", me = ana, maxMembers = 4)
    }

    @Test
    fun theListOfAFullRoomFitsInAMessageHoweverItsMembersAreCalled() {
        // A character JSON writes with six: the longest way there is.
        val longest = "\u0001"
        val members = List(48) { index ->
            val id = longest.repeat(64 - 2) + index.toString().padStart(2, '0')
            Member(id, name = longest.repeat(40), isHost = index == 0, isConnected = index == 0)
        }

        assertTrue(Envelope.Members(members).encode().size <= 32 * 1024)
        assertTrue(Envelope.Welcome(members).encode().size <= 32 * 1024)
        // And one more would not: the limit is not a guess.
        val oneMore = members + Member(longest.repeat(64), longest.repeat(40), isHost = false, isConnected = false)
        assertTrue(Envelope.Members(oneMore).encode().size > 32 * 1024)
    }

    @Test
    fun aProfileNoRoomTakesCanNotCreateOne() = runTest {
        val rooms = phone()

        unfitProfiles.forEach { profile ->
            assertFailsWith<IllegalArgumentException>(profile.toString()) { rooms.create("Room", profile, 4) }
        }
        rooms.create("Room", longestProfile, maxMembers = 4)
    }

    @Test
    fun aProfileNoRoomTakesIsRefusedAtOnceAndNotByAHostThatNeverAnswers() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val guest = phone()
        val found = guest.nearby.first { it.isNotEmpty() }.single()

        unfitProfiles.forEach { profile ->
            assertFailsWith<IllegalArgumentException>(profile.toString()) { guest.join(found, profile) }
        }
        assertEquals(0, currentTime)
        assertIs<JoinResult.Joined>(guest.join(found, longestProfile))
    }

    @Test
    fun aGuestWithoutAKeyIsRefusedWhenItJoins() = runTest {
        phone().create(name = "Room", me = ana, maxMembers = 4)
        val guest = phone()
        val found = guest.nearby.first { it.isNotEmpty() }.single()

        assertFailsWith<IllegalArgumentException> { guest.join(found, Profile(id = "leo", name = "Leo")) }

        assertEquals(0, currentTime)
        assertIs<JoinResult.Joined>(guest.join(found, leo))
    }

    @Test
    fun aMessageThatNoPhoneWouldReadIsRefusedWhenItIsSent() = runTest {
        val host = phone().create(name = "Room", me = ana, maxMembers = 4)
        val guestPhone = phone()
        val found = guestPhone.nearby.first { it.isNotEmpty() }.single()
        val guest = assertIs<JoinResult.Joined>(guestPhone.join(found, leo)).room
        // What goes around a text from Ana or Leo to everyone: {"type":"text","from":"ana","to":null,"text":""}
        val envelopeBytes = 48
        val longestText = "x".repeat(32 * 1024 - envelopeBytes)

        assertFailsWith<IllegalArgumentException> { host.send(longestText + "x") }
        assertFailsWith<IllegalArgumentException> { guest.send(longestText + "x") }
        // Two bytes each in UTF-8, so half as many fit.
        assertFailsWith<IllegalArgumentException> { guest.send("ñ".repeat(longestText.length / 2 + 1)) }

        host.send(longestText)
        guest.send(longestText)
        assertEquals(Message("ana", longestText), guest.messages.first())
        assertEquals(Message("leo", longestText), host.messages.first())
    }

    @Test
    fun aPhoneIsInOneRoomAtATime() = runTest {
        phone().create(name = "Another room", me = ana, maxMembers = 4)
        val rooms = phone()
        val found = rooms.nearby.first { it.isNotEmpty() }.single()
        val mine = rooms.create(name = "Room", me = leo, maxMembers = 4)

        assertFailsWith<IllegalStateException> { rooms.create(name = "Room", me = leo, maxMembers = 4) }
        assertFailsWith<IllegalStateException> { rooms.join(found, leo) }

        // Free from the moment it leaves, without waiting for the room to say it is closed.
        mine.leave()
        val joined = assertIs<JoinResult.Joined>(rooms.join(found, leo)).room
        assertFailsWith<IllegalStateException> { rooms.create(name = "Room", me = leo, maxMembers = 4) }
        joined.leave()
        rooms.create(name = "Room", me = leo, maxMembers = 4)
    }

    @Test
    fun aPhoneThatIsJoiningARoomIsFreeOnceItStopsOrIsRefused() = runTest {
        val hostLink = network.newLink()
        val host = NearbyRooms(hostLink, APP_VERSION, backgroundScope).create(name = "Room", me = ana, maxMembers = 4)
        host.kick("leo")
        val rooms = phone()
        val found = rooms.nearby.first { it.isNotEmpty() }.single()

        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), rooms.join(found, leo))
        network.mute(hostLink)
        val joining = launch { rooms.join(found, leo.copy(id = "eva")) }
        runCurrent()
        assertFailsWith<IllegalStateException> { rooms.create(name = "Room", me = leo, maxMembers = 4) }

        joining.cancel()
        runCurrent()
        rooms.create(name = "Mine", me = leo, maxMembers = 4)
    }

    @Test
    fun aPhoneIsFreeTheMomentItIsRefused() = runTest {
        val rules = RoomRules { entryCode = "blue fox" }
        phone().create(name = "Room", me = ana, maxMembers = 4, rules = rules)
        val rooms = phone()
        val found = rooms.nearby.first { it.isNotEmpty() }.single()

        // A screen on `Dispatchers.Main.immediate` goes on like this: at once, inside the call that brings the answer.
        val secondTry = async(UnconfinedTestDispatcher(testScheduler)) {
            assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), rooms.join(found, leo))
            rooms.join(found, leo, JoinOptions { entryCode = "blue fox" })
        }

        assertIs<JoinResult.Joined>(secondTry.await())
    }

    @Test
    fun aPhoneWhoseRoomClosedIsFree() = runTest {
        val host = phone().create(name = "Room", me = ana, maxMembers = 4)
        val rooms = phone()
        val found = rooms.nearby.first { it.isNotEmpty() }.single()
        val room = assertIs<JoinResult.Joined>(rooms.join(found, leo)).room

        host.leave()
        runCurrent()

        assertEquals(ClosedReason.HOST_LEFT, room.closedReason.value)
        rooms.create(name = "Mine", me = leo, maxMembers = 4)
    }

    private fun TestScope.phone(): NearbyRooms = NearbyRooms(network.newLink(), APP_VERSION, backgroundScope)

    private companion object {
        const val APP_VERSION = 7

        val longestProfile = Profile(id = "i".repeat(64), name = "n".repeat(40), key = "k".repeat(64))

        val unfitProfiles = listOf(
            Profile(id = "", name = "Nobody"),
            Profile(id = "i".repeat(65), name = "Leo"),
            Profile(id = "leo", name = "n".repeat(41)),
            Profile(id = "leo", name = "Leo", key = "k".repeat(65)),
        )
    }
}
