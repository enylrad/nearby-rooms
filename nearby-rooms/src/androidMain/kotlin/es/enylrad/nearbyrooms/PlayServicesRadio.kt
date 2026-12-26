package es.enylrad.nearbyrooms

import android.content.Context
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

/** The [AndroidRadio] of a phone: Google Nearby Connections, by Bluetooth and Wi-Fi with no internet. */
internal class PlayServicesRadio(
    appContext: Context,
    private val serviceId: String,
) : AndroidRadio {
    private val client = Nearby.getConnectionsClient(appContext)

    override var listener: AndroidRadioListener? = null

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

    override fun requestConnection(endpointId: String) {
        client.requestConnection(CONNECTION_NAME, endpointId, requestedConnections)
            .addOnFailureListener { listener?.onRequestedEnded(endpointId) }
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        client.sendPayload(endpointId, Payload.fromBytes(bytes))
    }

    override fun disconnect(endpointId: String) {
        client.disconnectFromEndpoint(endpointId)
    }

    private fun onStartFailed(failure: Exception) {
        val isAlreadyRunning = (failure as? ApiException)?.statusCode in ALREADY_RUNNING
        listener?.onStartFailed(isAlreadyRunning)
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(
            endpointId: String,
            info: DiscoveredEndpointInfo,
        ) {
            listener?.onEndpointFound(endpointId, info.endpointName)
        }

        override fun onEndpointLost(endpointId: String) {
            listener?.onEndpointLost(endpointId)
        }
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(
            endpointId: String,
            payload: Payload,
        ) {
            val bytes = payload.asBytes()
            // Rooms only talk in bytes. Anything else is not theirs, and Nearby would go on receiving it to the end.
            if (bytes == null) client.cancelPayload(payload.id) else listener?.onReceived(endpointId, bytes)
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
        ) {
            listener?.onIncomingResult(endpointId, isMade = resolution.status.isSuccess)
        }

        override fun onDisconnected(endpointId: String) {
            listener?.onIncomingEnded(endpointId)
        }
    }

    private val requestedConnections = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(
            endpointId: String,
            info: ConnectionInfo,
        ) {
            if (listener?.acceptsRequested(endpointId) == true) {
                client.acceptConnection(endpointId, payloads)
            } else {
                client.rejectConnection(endpointId)
            }
        }

        override fun onConnectionResult(
            endpointId: String,
            resolution: ConnectionResolution,
        ) {
            listener?.onRequestedResult(endpointId, isMade = resolution.status.isSuccess)
        }

        override fun onDisconnected(endpointId: String) {
            listener?.onRequestedEnded(endpointId)
        }
    }

    private companion object {
        /** One host and up to several guests, over Bluetooth first and Wi-Fi when both phones can. */
        val STRATEGY: Strategy = Strategy.P2P_STAR

        /** Rooms name the guest themselves, so the name Nearby shows the host doesn't matter. */
        const val CONNECTION_NAME = "guest"
        val ALREADY_RUNNING = setOf(
            ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING,
            ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING,
        )
    }
}
