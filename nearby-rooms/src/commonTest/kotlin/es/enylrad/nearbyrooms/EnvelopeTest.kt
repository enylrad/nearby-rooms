package es.enylrad.nearbyrooms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What travels between phones, letter by letter. Phones with other versions of the library read it, so a test that
 * fails here means that they stop understanding each other: [Envelope.PROTOCOL] has to go up.
 */
class EnvelopeTest {
    private val ana = Member(id = "ana", name = "Ana", isHost = true)
    private val leo = Member(id = "leo", name = "Leo", isHost = false, isConnected = false)

    @Test
    fun aGuestIntroducesItself() {
        assertTravelsAs(
            """{"type":"hello","protocol":2,"appVersion":3,"profile":{"id":"leo","name":"Leo","key":"secret"}}""",
            Envelope.Hello(protocol = 2, appVersion = 3, Profile(id = "leo", name = "Leo", key = "secret")),
        )
    }

    @Test
    fun aGuestWithoutAKeyDoesNotMentionIt() {
        assertTravelsAs(
            """{"type":"hello","protocol":2,"appVersion":3,"profile":{"id":"leo","name":"Leo"}}""",
            Envelope.Hello(protocol = 2, appVersion = 3, Profile(id = "leo", name = "Leo")),
        )
    }

    @Test
    fun aGuestBringsTheCodeOfTheRoomOnlyWhenItHasOne() {
        assertTravelsAs(
            """{"type":"hello","protocol":2,"appVersion":3,"profile":{"id":"leo","name":"Leo"},""" +
                """"entryCode":"blue fox"}""",
            Envelope.Hello(protocol = 2, appVersion = 3, Profile(id = "leo", name = "Leo"), entryCode = "blue fox"),
        )
    }

    @Test
    fun anIntroductionFromALaterVersionIsStillRead() {
        val hello = """{"type":"hello","protocol":99,"appVersion":3,"device":"tablet",""" +
            """"profile":{"id":"leo","name":"Leo","key":"secret","avatar":{"shape":"fox"}}}"""

        assertEquals(
            Envelope.Hello(protocol = 99, appVersion = 3, Profile(id = "leo", name = "Leo", key = "secret")),
            Envelope.decode(hello.encodeToByteArray()),
        )
    }

    @Test
    fun theHostTellsWhoIsIn() {
        val members = """[{"id":"ana","name":"Ana","isHost":true},""" +
            """{"id":"leo","name":"Leo","isHost":false,"isConnected":false}]"""

        assertTravelsAs("""{"type":"welcome","members":$members}""", Envelope.Welcome(listOf(ana, leo)))
        assertTravelsAs("""{"type":"members","members":$members}""", Envelope.Members(listOf(ana, leo)))
    }

    @Test
    fun aMessageGoesToOneMemberOrToAll() {
        assertTravelsAs(
            """{"type":"text","from":"leo","to":"ana","text":"hi"}""",
            Envelope.Text(from = "leo", to = "ana", text = "hi"),
        )
        assertTravelsAs(
            """{"type":"text","from":"leo","to":null,"text":"hi"}""",
            Envelope.Text(from = "leo", to = null, text = "hi"),
        )
    }

    @Test
    fun aPhoneSaysItIsStillThere() {
        assertTravelsAs("""{"type":"ping"}""", Envelope.Ping)
    }

    @Test
    fun aRefusalSaysWhy() {
        val names = listOf("FULL", "LOCKED", "KICKED", "VERSION_MISMATCH", "UNREACHABLE")

        assertEquals(names.size, JoinRefusal.entries.size)
        JoinRefusal.entries.zip(names).forEach { (reason, name) ->
            assertTravelsAs("""{"type":"refused","reason":"$name"}""", Envelope.Refused(reason))
        }
    }

    @Test
    fun aRoomThatClosesSaysWhy() {
        val names = listOf("LEFT", "HOST_LEFT", "KICKED", "CONNECTION_LOST")

        assertEquals(names.size, ClosedReason.entries.size)
        ClosedReason.entries.zip(names).forEach { (reason, name) ->
            assertTravelsAs("""{"type":"closed","reason":"$name"}""", Envelope.Closed(reason))
        }
    }

    @Test
    fun whatIsNotAnEnvelopeIsIgnored() {
        listOf("", "hello", "{}", """{"type":"other"}""", """{"type":"hello"}""").forEach { text ->
            assertNull(Envelope.decode(text.encodeToByteArray()), "read as an envelope: $text")
        }
    }

    @Test
    fun onlyAnIntroductionMayBringWhatIsNotKnown() {
        listOf(
            """{"type":"welcome","members":[],"extra":1}""",
            """{"type":"members","members":[{"id":"ana","name":"Ana","isHost":true,"extra":1}]}""",
            """{"type":"text","from":"leo","to":null,"text":"hi","extra":1}""",
            """{"type":"refused","reason":"FULL","extra":1}""",
            """{"type":"closed","reason":"LEFT","extra":1}""",
            """{"type":"ping","extra":1}""",
        ).forEach { text ->
            assertNull(Envelope.decode(text.encodeToByteArray()), "read as an envelope: $text")
        }
    }

    private fun assertTravelsAs(
        json: String,
        envelope: Envelope,
    ) {
        assertEquals(json, envelope.encode().decodeToString())
        assertEquals(envelope, Envelope.decode(json.encodeToByteArray()))
    }
}
