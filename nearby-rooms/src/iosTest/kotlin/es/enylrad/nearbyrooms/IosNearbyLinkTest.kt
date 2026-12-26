package es.enylrad.nearbyrooms

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSData
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The decisions [IosNearbyLink] takes on top of a radio that takes none. */
@OptIn(ExperimentalCoroutinesApi::class)
class IosNearbyLinkTest {
    private val radio = FakeRadio()
    private val bluetooth = FakeBluetooth()
    private val link = IosNearbyLink(radio, bluetooth)
    private val listener get() = checkNotNull(radio.listener)

    @Test
    fun aHostTakesEveryoneWhoAsks() = runTest {
        val events = eventsOf(link)

        listener.onConnectionRequested("guest")
        val isAccepted = listener.acceptsConnection("guest")
        listener.onConnected("guest")

        assertTrue(isAccepted)
        assertEquals(listOf<LinkEvent>(LinkEvent.Connected("guest")), events)
    }

    @Test
    fun aGuestOnlyTakesTheHostItAskedFor() = runTest {
        val events = eventsOf(link)

        link.connect("host")
        val isAccepted = listener.acceptsConnection("host")
        val isStrangerAccepted = listener.acceptsConnection("stranger")
        listener.onConnected("host")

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

        val isAccepted = listener.acceptsConnection("host")
        listener.onConnected("host")

        assertFalse(isAccepted)
        assertEquals(listOf("host", "host"), radio.disconnected)
        assertEquals(emptyList(), events)
    }

    @Test
    fun aRequestThatFailsSaysSoOnce() = runTest {
        val events = eventsOf(link)
        link.connect("host")

        listener.onDisconnected("host")
        listener.onDisconnected("host")

        assertEquals(listOf<LinkEvent>(LinkEvent.Disconnected("host")), events)
    }

    @Test
    fun lettingGoOfAnEndpointSaysNothingOnThisSide() = runTest {
        val events = eventsOf(link)
        listener.onConnectionRequested("guest")
        listener.onConnected("guest")

        link.disconnect("guest")
        listener.onDisconnected("guest")

        assertEquals(listOf<LinkEvent>(LinkEvent.Connected("guest")), events)
    }

    @Test
    fun whatTheRadioFindsAndLosesGoesOn() = runTest {
        val events = eventsOf(link)

        listener.onEndpointFound("host", "Ana's room")
        listener.onEndpointLost("host")

        assertEquals(listOf(LinkEvent.Found("host", "Ana's room"), LinkEvent.Lost("host")), events)
    }

    @Test
    fun bytesCrossUnchangedBothWays() = runTest {
        val events = eventsOf(link)
        val message = ByteArray(MESSAGE_SIZE) { it.toByte() }

        link.send("host", message)
        link.send("host", ByteArray(0))
        listener.onReceived("host", message.toNSData())
        listener.onReceived("host", NSData())

        assertEquals(listOf(MESSAGE_SIZE, 0), radio.sent.map { it.toByteArray().size })
        assertContentEquals(message, radio.sent.first().toByteArray())
        assertContentEquals(message, assertIs<LinkEvent.Received>(events[0]).bytes)
        assertEquals(0, assertIs<LinkEvent.Received>(events[1]).bytes.size)
    }

    @Test
    fun theStatusFollowsBluetooth() {
        assertEquals(LinkStatus.READY, link.status.value)

        bluetooth.change(LinkStatus.RADIO_OFF)
        assertEquals(LinkStatus.RADIO_OFF, link.status.value)

        bluetooth.current = LinkStatus.MISSING_PERMISSION
        assertEquals(LinkStatus.RADIO_OFF, link.status.value)
        link.refreshStatus()
        assertEquals(LinkStatus.MISSING_PERMISSION, link.status.value)
    }

    @Test
    fun aRefusedStartIsAFailureOnlyWhenNothingElseExplainsIt() {
        listener.onStartFailed(isAlreadyRunning = true)
        assertEquals(LinkStatus.READY, link.status.value)

        listener.onStartFailed(isAlreadyRunning = false)
        assertEquals(LinkStatus.START_FAILED, link.status.value)

        bluetooth.current = LinkStatus.RADIO_OFF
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

    private companion object {
        const val MESSAGE_SIZE = 4096
    }
}

private class FakeRadio : NearbyRadio {
    override var listener: NearbyRadioListener? = null
    val requested = mutableListOf<String>()
    val disconnected = mutableListOf<String>()
    val sent = mutableListOf<NSData>()

    override fun startAdvertising(name: String) = Unit

    override fun stopAdvertising() = Unit

    override fun startDiscovery() = Unit

    override fun stopDiscovery() = Unit

    override fun requestConnection(endpointId: String) {
        requested += endpointId
    }

    override fun send(
        endpointId: String,
        data: NSData,
    ) {
        sent += data
    }

    override fun disconnect(endpointId: String) {
        disconnected += endpointId
    }
}

private class FakeBluetooth : BluetoothAccess {
    override var onChange: () -> Unit = {}
    var current = LinkStatus.READY

    override fun status(): LinkStatus = current

    fun change(status: LinkStatus) {
        current = status
        onChange()
    }
}
