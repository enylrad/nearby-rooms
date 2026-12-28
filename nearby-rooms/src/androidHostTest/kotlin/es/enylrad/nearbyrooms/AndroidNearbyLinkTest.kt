package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** What the link decides on Android, with a radio made for the test in place of Google's. */
class AndroidNearbyLinkTest {
    private val radio = FakeRadio()
    private val access = FakeAccess()
    private val link = AndroidNearbyLink(radio, access)
    private val listener get() = checkNotNull(radio.listener)

    @Test
    fun aHostTellsOfEveryoneWhoConnectsAndWhoGoes() = runTest {
        val events = eventsOf(link)

        listener.onIncomingResult("guest", isMade = true)
        listener.onIncomingEnded("guest")
        listener.onIncomingResult("stranger", isMade = false)

        val expected = listOf(
            LinkEvent.Connected("guest"),
            LinkEvent.Disconnected("guest"),
            LinkEvent.Disconnected("stranger"),
        )
        assertEquals(expected, events)
    }

    @Test
    fun aGuestOnlyTakesTheHostItAskedFor() = runTest {
        val events = eventsOf(link)

        link.connect("host")
        val isAccepted = listener.acceptsRequested("host")
        val isStrangerAccepted = listener.acceptsRequested("stranger")
        listener.onRequestedResult("host", isMade = true)

        assertEquals(listOf("host"), radio.requested)
        assertTrue(isAccepted)
        assertFalse(isStrangerAccepted)
        assertEquals(listOf<LinkEvent>(LinkEvent.Connected("host")), events)
    }

    @Test
    fun aRequestNobodyWaitsForAnyMoreIsRefused() = runTest {
        val events = eventsOf(link)
        link.connect("host")
        link.disconnect("host")

        val isAccepted = listener.acceptsRequested("host")
        listener.onRequestedResult("host", isMade = true)

        assertFalse(isAccepted)
        // Once for giving up, and once more for the connection that was made all the same.
        assertEquals(listOf("host", "host"), radio.disconnected)
        assertEquals(emptyList(), events)
    }

    @Test
    fun aRequestThatFailsIsToldOnce() = runTest {
        val events = eventsOf(link)
        link.connect("host")

        listener.onRequestedResult("host", isMade = false)
        listener.onRequestedEnded("host")

        assertEquals(listOf<LinkEvent>(LinkEvent.Disconnected("host")), events)
    }

    @Test
    fun aHostThatGoesIsToldOfOnlyToWhoWasWithIt() = runTest {
        val events = eventsOf(link)
        link.connect("host")
        listener.onRequestedResult("host", isMade = true)

        listener.onRequestedEnded("host")
        listener.onRequestedEnded("stranger")

        assertEquals(listOf(LinkEvent.Connected("host"), LinkEvent.Disconnected("host")), events)
    }

    @Test
    fun whatIsFoundLostAndReceivedIsPassedOn() = runTest {
        val events = eventsOf(link)

        listener.onEndpointFound("host", "Ana's room")
        listener.onReceived("host", byteArrayOf(1, 2, 3))
        listener.onEndpointLost("host")

        assertEquals(LinkEvent.Found("host", "Ana's room"), events[0])
        assertContentEquals(byteArrayOf(1, 2, 3), assertIs<LinkEvent.Received>(events[1]).bytes)
        assertEquals(LinkEvent.Lost("host"), events[2])
    }

    @Test
    fun whatALinkIsAskedGoesToTheRadio() {
        link.startAdvertising("Ana's room")
        link.startDiscovery()
        link.send("guest", byteArrayOf(7))
        link.stopAdvertising()
        link.stopDiscovery()

        val expected = listOf(
            "advertise Ana's room",
            "discover",
            "send guest 1 bytes",
            "stop advertising",
            "stop discovery",
        )
        assertEquals(expected, radio.calls)
    }

    @Test
    fun theStatusIsReadWhenTheLinkIsMadeAndWhenItIsAskedAgain() {
        access.current = LinkStatus.RADIO_OFF
        val lateLink = AndroidNearbyLink(FakeRadio(), access)
        assertEquals(LinkStatus.RADIO_OFF, lateLink.status.value)

        access.current = LinkStatus.MISSING_PERMISSION
        assertEquals(LinkStatus.RADIO_OFF, lateLink.status.value)
        lateLink.refreshStatus()
        assertEquals(LinkStatus.MISSING_PERMISSION, lateLink.status.value)
    }

    @Test
    fun aRefusedStartIsAFailureOnlyWhenNothingElseExplainsIt() {
        listener.onStartFailed(isAlreadyRunning = true)
        assertEquals(LinkStatus.READY, link.status.value)

        listener.onStartFailed(isAlreadyRunning = false)
        assertEquals(LinkStatus.START_FAILED, link.status.value)

        access.current = LinkStatus.RADIO_OFF
        listener.onStartFailed(isAlreadyRunning = false)
        assertEquals(LinkStatus.RADIO_OFF, link.status.value)
    }

    @Test
    fun aStartThatWasRunningAlreadyDoesNotHideOneThatFailed() {
        listener.onStartFailed(isAlreadyRunning = false)

        listener.onStartFailed(isAlreadyRunning = true)

        assertEquals(LinkStatus.START_FAILED, link.status.value)
    }

    @Test
    fun askingAgainForTheStatusClearsAFailedStart() {
        listener.onStartFailed(isAlreadyRunning = false)

        link.refreshStatus()

        assertEquals(LinkStatus.READY, link.status.value)
    }

    private fun TestScope.eventsOf(link: NearbyLink): List<LinkEvent> = mutableListOf<LinkEvent>().also { events ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { link.events.toList(events) }
    }
}

private class FakeRadio : AndroidRadio {
    override var listener: AndroidRadioListener? = null
    val requested = mutableListOf<String>()
    val disconnected = mutableListOf<String>()
    val calls = mutableListOf<String>()

    override fun startAdvertising(name: String) {
        calls += "advertise $name"
    }

    override fun stopAdvertising() {
        calls += "stop advertising"
    }

    override fun startDiscovery() {
        calls += "discover"
    }

    override fun stopDiscovery() {
        calls += "stop discovery"
    }

    override fun requestConnection(endpointId: String) {
        requested += endpointId
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        calls += "send $endpointId ${bytes.size} bytes"
    }

    override fun disconnect(endpointId: String) {
        disconnected += endpointId
    }
}

private class FakeAccess : AndroidAccess {
    var current = LinkStatus.READY

    override fun status(): LinkStatus = current
}
