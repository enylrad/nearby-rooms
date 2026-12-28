package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** A room that asks newcomers for a code, so that the phones of the room next door stay out of it. */
class EntryCodeTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")
    private val leo = Profile(id = "leo", name = "Leo", key = "only Leo's phone knows")
    private val eva = Profile(id = "eva", name = "Eva", key = "only Eva's phone knows")

    @Test
    fun onlyWhoBringsTheCodeComesIn() = runTest {
        val host = hostedRoom(code = "blue fox")

        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().join(eva))
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().join(eva, code = "red fox"))
        assertEquals(JoinResult.Refused(JoinRefusal.LOCKED), phone().join(eva, code = "Blue Fox"))
        assertIs<JoinResult.Joined>(phone().join(leo, code = "blue fox"))
        runCurrent()

        assertEquals(listOf("ana", "leo"), host.members.value.map { it.id })
    }

    @Test
    fun aRoomThatAsksForNoCodeTakesWhoBringsOne() = runTest {
        hostedRoom(code = "")

        assertIs<JoinResult.Joined>(phone().join(leo, code = "blue fox"))
        assertIs<JoinResult.Joined>(phone().join(eva))
    }

    @Test
    fun whoComesBackToTheirSeatNeedsNoCode() = runTest {
        val host = hostedRoom(code = "blue fox")
        val leoPhone = phone()
        val leoRoom = assertIs<JoinResult.Joined>(leoPhone.join(leo, code = "blue fox")).room
        val evaPhone = phone().apply { join(eva, code = "blue fox") }
        host.lock()
        network.cut(evaPhone.link)
        leoRoom.leave()
        runCurrent()

        assertIs<JoinResult.Joined>(evaPhone.join(eva))
        assertIs<JoinResult.Joined>(leoPhone.join(leo))
    }

    @Test
    fun whoIsSentAwayIsNotToldWhetherTheirCodeIsRight() = runTest {
        val host = hostedRoom(code = "blue fox")
        val leoPhone = phone().apply { join(leo, code = "blue fox") }
        host.kick("leo")
        runCurrent()

        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), leoPhone.join(leo, code = "red fox"))
        assertEquals(JoinResult.Refused(JoinRefusal.KICKED), leoPhone.join(leo, code = "blue fox"))
    }

    private fun TestScope.hostedRoom(code: String): HostedRoom {
        val rules = RoomRules { entryCode = code }
        return phone().rooms.create(name = "Room", me = ana, maxMembers = 4, rules = rules)
    }

    private fun TestScope.phone(): Phone {
        val link = network.newLink()
        return Phone(link, NearbyRooms(link, APP_VERSION, backgroundScope))
    }

    private class Phone(
        val link: NearbyLink,
        val rooms: NearbyRooms,
    ) {
        suspend fun join(
            me: Profile,
            code: String? = null,
        ): JoinResult {
            val found = rooms.nearby.first { it.isNotEmpty() }.single()
            return if (code == null) rooms.join(found, me) else rooms.join(found, me, JoinOptions { entryCode = code })
        }
    }

    private companion object {
        const val APP_VERSION = 7
    }
}
