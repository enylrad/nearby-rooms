package es.enylrad.nearbyrooms

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * [NearbyLink] over Google Nearby Connections, by Bluetooth and Wi-Fi with no internet. The app asks for
 * [requiredPermissions] before creating or joining a room, and calls [refreshStatus] when it comes back to the front.
 */
public class AndroidNearbyLink internal constructor(
    private val radio: AndroidRadio,
    private val access: AndroidAccess,
) : NearbyLink {
    private val sharedEvents = MutableSharedFlow<LinkEvent>(extraBufferCapacity = Channel.UNLIMITED)
    private val linkStatus = MutableStateFlow(access.status())

    /**
     * The endpoints this phone has asked to connect to and hasn't let go of. Nearby can't take a request back, so one
     * that nobody waits for any more is refused when its answer comes. Otherwise it would hold a connection that
     * makes the next request to the same phone fail.
     */
    private val wantedEndpoints: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override val status: StateFlow<LinkStatus> = linkStatus.asStateFlow()
    override val events: Flow<LinkEvent> = sharedEvents.asSharedFlow()

    /**
     * @param context Any one will do: only the application's is kept.
     * @param serviceId Keeps apart the rooms of different apps: use the app's package name.
     */
    public constructor(
        context: Context,
        serviceId: String,
    ) : this(PlayServicesRadio(context.applicationContext, serviceId), SystemAccess(context.applicationContext))

    init {
        radio.listener = RadioListener()
    }

    override fun refreshStatus() {
        linkStatus.value = access.status()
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
        wantedEndpoints += endpointId
        radio.requestConnection(endpointId)
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        radio.send(endpointId, bytes)
    }

    override fun disconnect(endpointId: String) {
        wantedEndpoints -= endpointId
        radio.disconnect(endpointId)
    }

    private fun emit(event: LinkEvent) {
        sharedEvents.tryEmit(event)
    }

    private inner class RadioListener : AndroidRadioListener {
        override fun onEndpointFound(
            endpointId: String,
            name: String,
        ) = emit(LinkEvent.Found(endpointId, name))

        override fun onEndpointLost(endpointId: String) = emit(LinkEvent.Lost(endpointId))

        override fun acceptsRequested(endpointId: String): Boolean = endpointId in wantedEndpoints

        override fun onRequestedResult(
            endpointId: String,
            isMade: Boolean,
        ) = when {
            !isMade -> onRequestedEnded(endpointId)
            endpointId in wantedEndpoints -> emit(LinkEvent.Connected(endpointId))
            else -> radio.disconnect(endpointId)
        }

        override fun onRequestedEnded(endpointId: String) {
            if (wantedEndpoints.remove(endpointId)) emit(LinkEvent.Disconnected(endpointId))
        }

        override fun onIncomingResult(
            endpointId: String,
            isMade: Boolean,
        ) = emit(if (isMade) LinkEvent.Connected(endpointId) else LinkEvent.Disconnected(endpointId))

        override fun onIncomingEnded(endpointId: String) = emit(LinkEvent.Disconnected(endpointId))

        override fun onReceived(
            endpointId: String,
            bytes: ByteArray,
        ) = emit(LinkEvent.Received(endpointId, bytes))

        /**
         * A missing permission or a radio that is off says more than the failure they cause. A radio that was doing it
         * already has not failed, and says nothing of another start that did: its answer leaves the status as it is.
         */
        override fun onStartFailed(isAlreadyRunning: Boolean) {
            if (isAlreadyRunning) return
            val status = access.status()
            linkStatus.value = if (status == LinkStatus.READY) LinkStatus.START_FAILED else status
        }
    }

    public companion object {
        /** Whether this phone can have rooms at all. Bluetooth is enough; Wi-Fi only makes them faster. */
        public fun isSupported(context: Context): Boolean =
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

        /**
         * The runtime permissions to ask for on this phone, all of them needed. Location is one of them only up to
         * Android 12, where a scan for phones nearby isn't allowed without it.
         */
        public fun requiredPermissions(): List<String> = permissionsFor(Build.VERSION.SDK_INT)
    }
}
