package es.enylrad.nearbyrooms

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

/**
 * [NearbyLink] for iPhone and iPad over Google Nearby Connections, by Bluetooth and by the Wi-Fi network the devices
 * share. It reaches the phones that `AndroidNearbyLink` reaches when [radio] has the service ID they use. The app
 * calls [requestPermission] before creating or joining a room.
 *
 * Create it and call [refreshStatus] on the main thread: that is where iOS tells about Bluetooth. A radio serves one
 * link, which sets its [NearbyRadio.listener].
 */
public class IosNearbyLink internal constructor(
    private val radio: NearbyRadio,
    private val bluetooth: BluetoothAccess,
) : NearbyLink {
    /** A link that works through [radio]. */
    public constructor(radio: NearbyRadio) : this(radio, SystemBluetooth)

    private val sharedEvents = MutableSharedFlow<LinkEvent>(extraBufferCapacity = Channel.UNLIMITED)
    private val linkStatus = MutableStateFlow(bluetooth.status())

    /**
     * The endpoints this device is connected to, or on its way to, and hasn't let go of. Nearby can't take a request
     * back, so one that nobody waits for any more is refused when its answer comes. Otherwise it would hold a
     * connection that makes the next request to the same device fail.
     */
    private val wantedEndpoints = MutableStateFlow(emptySet<String>())

    override val status: StateFlow<LinkStatus> = linkStatus.asStateFlow()
    override val events: Flow<LinkEvent> = sharedEvents.asSharedFlow()

    init {
        radio.listener = RadioListener()
        bluetooth.onChange = ::refreshStatus
    }

    override fun refreshStatus() {
        linkStatus.value = bluetooth.status()
    }

    override fun startAdvertising(name: String) {
        radio.startAdvertising(name)
    }

    override fun stopAdvertising() {
        radio.stopAdvertising()
    }

    override fun startDiscovery() {
        radio.startDiscovery()
    }

    override fun stopDiscovery() {
        radio.stopDiscovery()
    }

    override fun connect(endpointId: String) {
        wantedEndpoints.update { it + endpointId }
        radio.requestConnection(endpointId)
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        radio.send(endpointId, bytes.toNSData())
    }

    override fun disconnect(endpointId: String) {
        wantedEndpoints.update { it - endpointId }
        radio.disconnect(endpointId)
    }

    private fun emit(event: LinkEvent) {
        sharedEvents.tryEmit(event)
    }

    private inner class RadioListener : NearbyRadioListener {
        override fun onEndpointFound(
            endpointId: String,
            name: String,
        ) = emit(LinkEvent.Found(endpointId, name))

        override fun onEndpointLost(endpointId: String) = emit(LinkEvent.Lost(endpointId))

        /** The host accepts every connection: who may stay in the room is up to the room itself. */
        override fun onConnectionRequested(endpointId: String) = wantedEndpoints.update { it + endpointId }

        override fun acceptsConnection(endpointId: String): Boolean = endpointId in wantedEndpoints.value

        override fun onConnected(endpointId: String) {
            if (endpointId in wantedEndpoints.value) {
                emit(LinkEvent.Connected(endpointId))
            } else {
                radio.disconnect(endpointId)
            }
        }

        /** Says nothing of an endpoint this device let go of itself: only the other side has to know. */
        override fun onDisconnected(endpointId: String) {
            val wasWanted = endpointId in wantedEndpoints.getAndUpdate { it - endpointId }
            if (wasWanted) emit(LinkEvent.Disconnected(endpointId))
        }

        override fun onReceived(
            endpointId: String,
            bytes: NSData,
        ) = emit(LinkEvent.Received(endpointId, bytes.toByteArray()))

        /**
         * A missing permission or a radio that is off says more than the failure they cause. A radio that was doing it
         * already has not failed, and says nothing of another start that did: its answer leaves the status as it is.
         */
        override fun onStartFailed(isAlreadyRunning: Boolean) {
            if (isAlreadyRunning) return
            val status = bluetooth.status()
            linkStatus.value = if (status == LinkStatus.READY) LinkStatus.START_FAILED else status
        }
    }

    public companion object {
        /**
         * Asks the user to let the app use Bluetooth, and calls [onAnswered] after they answer. iOS asks only once:
         * after a no, this opens the app's settings, the one place where it can still be allowed. Call it on the main
         * thread, which is also where [onAnswered] is called.
         */
        public fun requestPermission(onAnswered: () -> Unit) {
            SystemBluetooth.request(onAnswered)
        }
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.convert()) }

@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { copy ->
    if (copy.isNotEmpty()) copy.usePinned { memcpy(it.addressOf(0), bytes, length) }
}
