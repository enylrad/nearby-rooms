package es.enylrad.nearbyrooms

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * [NearbyLink] over Google Nearby Connections, by Bluetooth and Wi-Fi with no internet. [serviceId] keeps apart the
 * rooms of different apps: use the app's package name. The app asks for [requiredPermissions] before creating or
 * joining a room, and calls [refreshStatus] when it comes back to the front.
 *
 * @param context Any one will do: only the application's is kept.
 */
public class AndroidNearbyLink(
    context: Context,
    private val serviceId: String,
) : NearbyLink {
    private val appContext = context.applicationContext
    private val client = Nearby.getConnectionsClient(appContext)
    private val sharedEvents = MutableSharedFlow<LinkEvent>(extraBufferCapacity = Channel.UNLIMITED)
    private val linkStatus = MutableStateFlow(currentStatus())

    /**
     * The endpoints this phone has asked to connect to and hasn't let go of. Nearby can't take a request back, so one
     * that nobody waits for any more is refused when its answer comes. Otherwise it would hold a connection that
     * makes the next request to the same phone fail.
     */
    private val wantedEndpoints: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override val status: StateFlow<LinkStatus> = linkStatus.asStateFlow()
    override val events: Flow<LinkEvent> = sharedEvents.asSharedFlow()

    override fun refreshStatus() {
        linkStatus.value = currentStatus()
    }

    override fun startAdvertising(name: String) {
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        client.startAdvertising(name, serviceId, incomingConnections, options)
            .addOnFailureListener(::onStartFailed)
    }

    override fun stopAdvertising() {
        client.stopAdvertising()
    }

    override fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        client.startDiscovery(serviceId, discovery, options).addOnFailureListener(::onStartFailed)
    }

    override fun stopDiscovery() {
        client.stopDiscovery()
    }

    override fun connect(endpointId: String) {
        wantedEndpoints += endpointId
        client.requestConnection(CONNECTION_NAME, endpointId, requestedConnections)
            .addOnFailureListener { onRequestEnded(endpointId) }
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        client.sendPayload(endpointId, Payload.fromBytes(bytes))
    }

    override fun disconnect(endpointId: String) {
        wantedEndpoints -= endpointId
        client.disconnectFromEndpoint(endpointId)
    }

    private fun onRequestEnded(endpointId: String) {
        if (wantedEndpoints.remove(endpointId)) emit(LinkEvent.Disconnected(endpointId))
    }

    private fun emit(event: LinkEvent) {
        sharedEvents.tryEmit(event)
    }

    /**
     * A missing permission or a radio that is off says more than the failure they cause. A radio that was doing it
     * already has not failed, and says nothing of another start that did: its answer leaves the status as it is.
     */
    private fun onStartFailed(failure: Exception) {
        val isAlreadyRunning = (failure as? ApiException)?.statusCode in ALREADY_RUNNING
        if (isAlreadyRunning) return
        val status = currentStatus()
        linkStatus.value = if (status == LinkStatus.READY) LinkStatus.START_FAILED else status
    }

    private fun currentStatus(): LinkStatus {
        val isMissingPermission = requiredPermissions().any { permission ->
            appContext.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        }
        val isBluetoothOn = appContext.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        return when {
            isMissingPermission -> LinkStatus.MISSING_PERMISSION
            !isBluetoothOn -> LinkStatus.RADIO_OFF
            else -> LinkStatus.READY
        }
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(
            endpointId: String,
            info: DiscoveredEndpointInfo,
        ) = emit(LinkEvent.Found(endpointId, info.endpointName))

        override fun onEndpointLost(endpointId: String) = emit(LinkEvent.Lost(endpointId))
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(
            endpointId: String,
            payload: Payload,
        ) {
            val bytes = payload.asBytes()
            // Rooms only talk in bytes. Anything else is not theirs, and Nearby would go on receiving it to the end.
            if (bytes == null) client.cancelPayload(payload.id) else emit(LinkEvent.Received(endpointId, bytes))
        }

        override fun onPayloadTransferUpdate(
            endpointId: String,
            update: PayloadTransferUpdate,
        ) = Unit
    }

    /** The host accepts every connection: who may stay in the room is up to the room itself. */
    private val incomingConnections = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(
            endpointId: String,
            info: ConnectionInfo,
        ) {
            client.acceptConnection(endpointId, payloads)
        }

        override fun onConnectionResult(
            endpointId: String,
            resolution: ConnectionResolution,
        ) = emit(
            if (resolution.status.isSuccess) {
                LinkEvent.Connected(endpointId)
            } else {
                LinkEvent.Disconnected(endpointId)
            },
        )

        override fun onDisconnected(endpointId: String) = emit(LinkEvent.Disconnected(endpointId))
    }

    private val requestedConnections = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(
            endpointId: String,
            info: ConnectionInfo,
        ) {
            if (endpointId in wantedEndpoints) {
                client.acceptConnection(endpointId, payloads)
            } else {
                client.rejectConnection(endpointId)
            }
        }

        override fun onConnectionResult(
            endpointId: String,
            resolution: ConnectionResolution,
        ) = when {
            !resolution.status.isSuccess -> onRequestEnded(endpointId)
            endpointId in wantedEndpoints -> emit(LinkEvent.Connected(endpointId))
            else -> client.disconnectFromEndpoint(endpointId)
        }

        override fun onDisconnected(endpointId: String) = onRequestEnded(endpointId)
    }

    public companion object {
        /** One host and up to several guests, over Bluetooth first and Wi-Fi when both phones can. */
        private val STRATEGY = Strategy.P2P_STAR

        /** Rooms name the guest themselves, so the name Nearby shows the host doesn't matter. */
        private const val CONNECTION_NAME = "guest"
        private val ALREADY_RUNNING = setOf(
            ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING,
            ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING,
        )
        private const val ANDROID_17 = 37
        private const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

        /** Whether this phone can have rooms at all. Bluetooth is enough; Wi-Fi only makes them faster. */
        public fun isSupported(context: Context): Boolean =
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

        /**
         * The runtime permissions to ask for on this phone, all of them needed. Location is one of them only up to
         * Android 12, where a scan for phones nearby isn't allowed without it; since that version the system may
         * ignore a request for the precise location that doesn't come with the approximate one.
         */
        public fun requiredPermissions(): List<String> = buildList {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.NEARBY_WIFI_DEVICES)
            if (Build.VERSION.SDK_INT >= ANDROID_17) add(PERMISSION_ACCESS_LOCAL_NETWORK)
        }
    }
}
