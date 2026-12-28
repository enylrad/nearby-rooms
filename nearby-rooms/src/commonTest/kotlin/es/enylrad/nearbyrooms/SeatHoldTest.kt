package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A room whose rules keep, for a time, the seat of a member who drops while the door is open. */
class SeatHoldTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")
    private val eva = Profile(id = "eva", name = "Eva", key = "only Eva's phone knows")
    private val max = Profile(id = "max", name = "Max", key = "only Max's phone knows")
    private val zoe = Profile(id = "zoe", name = "Zoe", key = "only Zoe's phone knows")

    @Test
    fun aMemberWhoDropsWithTheDoorOpenComesBackToTheirSeat() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }
        val evaRoom = phone().joined(eva)

        network.cut(leoPhone.link)
        advanceTimeBy(ALMOST_THE_HOLD)
        val waiting = listOf(Member("ana", "Ana", isHost = true), Member("leo", "Leo", false, false), eva.asMember())
        assertEquals(waiting, host.members.value)
        assertEquals(waiting, evaRoom.members.value)

        leoPhone.joined(leo)
        advanceTimeBy(LONG_AFTER)
        assertEquals(listOf("ana" to true, "leo" to true, "eva" to true), host.whoIsIn())
        assertEquals(listOf("ana", "leo", "eva"), evaRoom.members.value.map { it.id })
    }

    @Test
    fun aSeatNobodyComesBackToIsFreeWhenItsTimeIsOver() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }
        val evaRoom = phone().joined(eva)

        network.cut(leoPhone.link)
        advanceTimeBy(ALMOST_THE_HOLD)
        advanceTimeBy(THE_REST_OF_THE_HOLD)

        assertEquals(listOf("ana" to true, "eva" to true), host.whoIsIn())
        assertEquals(listOf("ana", "eva"), evaRoom.members.value.map { it.id })

        // Whoever comes then is new, and goes last.
        leoPhone.joined(leo)
        runCurrent()
        assertEquals(listOf("ana", "eva", "leo"), host.members.value.map { it.id })
    }

    @Test
    fun aMemberWhoDropsAgainGetsTheWholeTimeAgain() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }

        network.cut(leoPhone.link)
        advanceTimeBy(ALMOST_THE_HOLD)
        leoPhone.joined(leo)
        network.cut(leoPhone.link)
        runCurrent()

        // The time of the first drop is over, and the second has only begun.
        advanceTimeBy(THE_REST_OF_THE_HOLD)
        assertEquals(listOf("ana" to true, "leo" to false), host.whoIsIn())

        advanceTimeBy(HOLD)
        assertEquals(listOf("ana" to true), host.whoIsIn())
    }

    @Test
    fun aFullRoomGivesANewcomerTheSeatThatHasWaitedLongest() = runTest {
        val host = hostedRoom(maxMembers = 3)
        val leoPhone = phone().apply { joined(leo) }
        val evaPhone = phone().apply { joined(eva) }
        network.cut(leoPhone.link)
        runCurrent()
        network.cut(evaPhone.link)
        runCurrent()

        phone().joined(max)
        runCurrent()
        assertEquals(listOf("ana" to true, "eva" to false, "max" to true), host.whoIsIn())

        // Who lost their seat that way is a newcomer like any other, and takes the next that waits.
        leoPhone.joined(leo)
        runCurrent()
        assertEquals(listOf("ana" to true, "max" to true, "leo" to true), host.whoIsIn())
        assertEquals(JoinResult.Refused(JoinRefusal.FULL), evaPhone.joinFirst(eva))
    }

    @Test
    fun aFullRoomStillHasTheSeatOfWhoComesBackToIt() = runTest {
        val host = hostedRoom(maxMembers = 3)
        val leoPhone = phone().apply { joined(leo) }
        phone().joined(eva)
        network.cut(leoPhone.link)
        runCurrent()

        leoPhone.joined(leo)

        assertEquals(JoinResult.Refused(JoinRefusal.FULL), phone().joinFirst(zoe))
        assertEquals(listOf("ana" to true, "leo" to true, "eva" to true), host.whoIsIn())
    }

    @Test
    fun theSeatsThatWaitWhenTheDoorClosesGoOnWaiting() = runTest {
        val host = hostedRoom(maxMembers = 4)
        val leoPhone = phone().apply { joined(leo) }
        network.cut(leoPhone.link)
        runCurrent()

        host.lock()
        advanceTimeBy(HOLD + LONG_AFTER)

        assertEquals(listOf("ana" to true, "leo" to false), host.whoIsIn())
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
    }

    @Test
    fun aMemberSentAwayWhileTheirSeatWaitsLeavesNoSeatBehind() = runTest {
        val host = hostedRoom(maxMembers = 2)
        val leoPhone = phone().apply { joined(leo) }
        network.cut(leoPhone.link)
        runCurrent()

        host.kick("leo")
        phone().joined(eva)

        assertEquals(JoinResult.Refused(JoinRefusal.FULL), phone().joinFirst(max))
        advanceTimeBy(HOLD + LONG_AFTER)
        assertEquals(listOf("ana" to true, "eva" to true), host.whoIsIn())
    }

    @Test
    fun aSeatCanWaitForAsLongAsTheRoomLasts() = runTest {
        val host = hostedRoom(maxMembers = 4, hold = Duration.INFINITE)
        val leoPhone = phone().apply { joined(leo) }

        network.cut(leoPhone.link)
        advanceTimeBy(HOLD + LONG_AFTER)

        assertEquals(listOf("ana" to true, "leo" to false), host.whoIsIn())
        assertIs<JoinResult.Joined>(leoPhone.joinFirst(leo))
    }

    private fun TestScope.hostedRoom(
        maxMembers: Int,
        hold: Duration = HOLD,
    ): HostedRoom {
        val rules = RoomRules { seatHoldWhileOpen = hold }
        return phone().rooms.create(name = "Room", me = ana, maxMembers = maxMembers, rules = rules)
    }

    private fun HostedRoom.whoIsIn(): List<Pair<String, Boolean>> = members.value.map { it.id to it.isConnected }

    private fun Profile.asMember() = Member(id, name, isHost = false)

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

        val HOLD = 30.seconds
        val ALMOST_THE_HOLD = 29.seconds
        val THE_REST_OF_THE_HOLD = 2.seconds
        val LONG_AFTER = 60.seconds
    }
}
