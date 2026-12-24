package es.enylrad.nearbyrooms.iosradio

import es.enylrad.nearbyrooms.NearbyRadio
import es.enylrad.nearbyrooms.NearbyRadioListener
import es.enylrad.nearbyrooms.internal.gnc.GNCAdvertisingOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCBytesPayload
import es.enylrad.nearbyrooms.internal.gnc.GNCConnectionDelegateProtocol
import es.enylrad.nearbyrooms.internal.gnc.GNCConnectionOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCCoreAdapter
import es.enylrad.nearbyrooms.internal.gnc.GNCDiscoveryDelegateProtocol
import es.enylrad.nearbyrooms.internal.gnc.GNCDiscoveryOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCErrorAlreadyAdvertising
import es.enylrad.nearbyrooms.internal.gnc.GNCErrorAlreadyDiscovering
import es.enylrad.nearbyrooms.internal.gnc.GNCPayload
import es.enylrad.nearbyrooms.internal.gnc.GNCPayloadDelegateProtocol
import es.enylrad.nearbyrooms.internal.gnc.GNCPayloadStatus
import es.enylrad.nearbyrooms.internal.gnc.GNCStatus
import es.enylrad.nearbyrooms.internal.gnc.GNCStrategyStar
import es.enylrad.nearbyrooms.internal.gnc.GNCSupportedMediums
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Google Nearby Connections under the rooms: the [NearbyRadio] of [nearbyConnectionsLink]. It decides nothing. It
 * passes on to Google's library what the link asks for, and to [listener] what that library says.
 *
 * It calls the Objective-C layer of that library, which Kotlin can, and does itself what Google's Swift layer does
 * over it: one delegate for the connections others ask of this device and another for the ones it asks for, and every
 * answer taken to the main queue.
 */
@OptIn(ExperimentalForeignApi::class)
internal class NearbyConnectionsRadio(private val serviceId: String) : NearbyRadio {
    override var listener: NearbyRadioListener? = null

    /**
     * Whether Nearby has been asked for anything. Reaching [adapter] is what brings up the system's questions about
     * Bluetooth and the local network, which belong to the moment the user opens a room.
     */
    private var isUsed = false

    private val adapter: GNCCoreAdapter get() = GNCCoreAdapter.shared

    private val hostConnections = connections(tellsRequests = true)
    private val guestConnections = connections(tellsRequests = false)

    private val discoveries = object : NSObject(), GNCDiscoveryDelegateProtocol {
        override fun foundEndpoint(endpointID: String, withEndpointInfo: NSData) = onMainQueue {
            listener?.onEndpointFound(endpointID, withEndpointInfo.utf8Text())
        }

        override fun lostEndpoint(endpointID: String) = onMainQueue { listener?.onEndpointLost(endpointID) }
    }

    private val payloads = object : NSObject(), GNCPayloadDelegateProtocol {
        override fun receivedPayload(payload: GNCPayload, fromEndpoint: String) = onMainQueue {
            if (payload is GNCBytesPayload) {
                listener?.onReceived(fromEndpoint, payload.data)
            } else {
                // Rooms only talk in bytes. A stream or a file is not theirs, and Nearby would receive it to the end.
                adapter.cancelPayload(payload.identifier, withCompletionHandler = null)
            }
        }

        override fun receivedProgressUpdateForPayload(
            payloadID: Long,
            withStatus: GNCPayloadStatus,
            fromEndpoint: String,
            bytesTransfered: Long,
            totalBytes: Long,
        ) = Unit
    }

    override fun startAdvertising(name: String) = onFirstUse(otherwise = ::tellStartFailed) {
        val options = GNCAdvertisingOptions(strategy = GNCStrategyStar).apply { mediums = roomMediums() }
        adapter.startAdvertisingAsService(
            serviceId,
            endpointInfo = name.utf8Data(),
            options = options,
            delegate = hostConnections,
            withCompletionHandler = ::tellStartFailure,
        )
    }

    // Google's header promises an error to whoever waits for the answer to a stop, and gives none when it goes well.
    override fun stopAdvertising() = whileUsed { adapter.stopAdvertisingWithCompletionHandler(null) }

    override fun startDiscovery() = onFirstUse(otherwise = ::tellStartFailed) {
        val options = GNCDiscoveryOptions(strategy = GNCStrategyStar).apply { mediums = roomMediums() }
        adapter.startDiscoveryAsService(
            serviceId,
            options = options,
            delegate = discoveries,
            withCompletionHandler = ::tellStartFailure,
        )
    }

    override fun stopDiscovery() = whileUsed { adapter.stopDiscoveryWithCompletionHandler(null) }

    override fun requestConnection(endpointId: String) = onFirstUse(otherwise = { tellGone(endpointId) }) {
        val options = GNCConnectionOptions().apply { mediums = roomMediums() }
        adapter.requestConnectionToEndpoint(
            endpointId,
            endpointInfo = CONNECTION_NAME.utf8Data(),
            options = options,
            delegate = guestConnections,
        ) { error ->
            if (error != null) onMainQueue { tellGone(endpointId) }
        }
    }

    override fun send(endpointId: String, data: NSData) = whileUsed {
        adapter.sendPayload(
            GNCBytesPayload(data = data),
            toEndpoints = listOf(endpointId),
            withCompletionHandler = null,
        )
    }

    override fun disconnect(endpointId: String) = whileUsed {
        adapter.disconnectFromEndpoint(endpointId, withCompletionHandler = null)
    }

    /**
     * The first step of everything that wakes Nearby up. Google's library is the one the app linked: when it is not
     * the one this radio was built for, nothing of it is called, and [otherwise] tells the failure.
     */
    private fun onFirstUse(otherwise: () -> Unit, action: () -> Unit) = onMainQueue {
        if (isLinkedLibraryTheExpectedOne) {
            isUsed = true
            action()
        } else {
            otherwise()
        }
    }

    private fun whileUsed(action: () -> Unit) = onMainQueue { if (isUsed) action() }

    private fun connections(tellsRequests: Boolean): GNCConnectionDelegateProtocol =
        object : NSObject(), GNCConnectionDelegateProtocol {
            /** Both sides of a connection confirm it here, whoever asked for it. */
            override fun connectedToEndpoint(
                endpointID: String,
                withEndpointInfo: NSData,
                authenticationToken: String,
            ) = onMainQueue {
                if (tellsRequests) listener?.onConnectionRequested(endpointID)
                if (listener?.acceptsConnection(endpointID) == true) {
                    adapter.acceptConnectionRequestFromEndpoint(
                        endpointID,
                        delegate = payloads,
                        withCompletionHandler = null,
                    )
                } else {
                    adapter.rejectConnectionRequestFromEndpoint(endpointID, withCompletionHandler = null)
                }
            }

            override fun acceptedConnectionToEndpoint(endpointID: String) = onMainQueue {
                listener?.onConnected(endpointID)
            }

            override fun rejectedConnectionToEndpoint(endpointID: String, withStatus: GNCStatus) = onMainQueue {
                tellGone(endpointID)
            }

            override fun disconnectedFromEndpoint(endpointID: String) = onMainQueue { tellGone(endpointID) }
        }

    private fun tellGone(endpointId: String) {
        listener?.onDisconnected(endpointId)
    }

    private fun tellStartFailed() {
        listener?.onStartFailed(isAlreadyRunning = false)
    }

    /** The answer to a start, on a thread of Google's. No error means it started. */
    private fun tellStartFailure(error: NSError?) {
        if (error == null) return
        val isAlreadyRunning = error.code == GNCErrorAlreadyAdvertising || error.code == GNCErrorAlreadyDiscovering
        onMainQueue { listener?.onStartFailed(isAlreadyRunning) }
    }

    private companion object {
        /** Rooms name the guest themselves, so the name Nearby shows the host doesn't matter. */
        const val CONNECTION_NAME = "guest"
    }
}

/**
 * Where everything of the radio happens. Google's library answers on threads of its own and a room may call from any,
 * and neither that library nor the listener is asked to bear two threads at once.
 */
private fun onMainQueue(action: () -> Unit) = dispatch_async(dispatch_get_main_queue(), action)

/**
 * Bluetooth, which always reaches, and the Wi-Fi network both devices are on, which is faster. Google's library knows
 * more ways, but they are for other pairs of devices: offered to an Android phone, it keeps trying to move the
 * connection to a Wi-Fi hotspot that iOS doesn't let the app join.
 *
 * Each one is set by its name. The initializer that takes them all in a row has grown twice, and a call written for
 * one length ends the app with a library of the other.
 */
@OptIn(ExperimentalForeignApi::class)
private fun roomMediums() = GNCSupportedMediums(allMediumsEnabled = Unit).apply {
    bluetooth = false
    ble = hasBluetooth
    webRTC = false
    wifiLAN = true
    wifiAware = false
    wifiHotspot = false
    wifiDirect = false
    awdl = false
}

@OptIn(BetaInteropApi::class)
private fun String.utf8Data(): NSData =
    NSString.create(string = this).dataUsingEncoding(NSUTF8StringEncoding) ?: NSData()

/** Empty when the bytes are no text: they come from whoever advertises, which may be anyone nearby. */
@OptIn(BetaInteropApi::class)
private fun NSData.utf8Text(): String = NSString.create(
    data = this,
    encoding = NSUTF8StringEncoding,
)?.toString().orEmpty()
