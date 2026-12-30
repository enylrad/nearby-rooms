package es.enylrad.nearbyrooms.sample

import kotlin.test.Test
import kotlin.test.assertEquals

/** What a platform hears of a room to go on with the app behind: whether there is one, and what happens in it. */
class RoomNewsTest {
    @Test
    fun whatOthersSayIsNewsAndWhatThisPhoneSaysIsNot() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")
        val news = heardFrom(host.news)

        host.inRoom().send("hi all")
        guest.inRoom().send("hi Ana")
        runCurrent()

        assertEquals(listOf(RoomNews(title = "Leo", text = "hi Ana")), news)
    }

    @Test
    fun aRoomThatClosesIsNewsForWhoWasInItAndNotForWhoLeft() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = guest("Leo")
        val hostNews = heardFrom(host.news)
        val guestNews = heardFrom(guest.news)

        host.inRoom().leave()
        runCurrent()

        val closed = RoomNews(title = "Room", text = "The host left, and the room closed for everyone.")
        assertEquals(listOf(closed), guestNews)
        assertEquals(emptyList(), hostNews)
    }

    @Test
    fun aRoomIsOpenFromTheTimeThisPhoneIsInUntilItCloses() = phonesTest {
        val host = hosting(RoomDraft(name = "Room"))
        val guest = phone("Leo")
        val openRooms = heardFrom(guest.openRoom)

        joinTheRoomAround(guest)
        host.inRoom().leave()
        runCurrent()
        guest.backToStart()
        runCurrent()

        assertEquals(listOf(null, "Room", null), openRooms)
    }
}
