package es.enylrad.nearbyrooms

import platform.Foundation.NSData

/**
 * The part of the radio of iPhone and iPad that the app writes in Swift, because Google Nearby Connections comes
 * there as a Swift package that Kotlin can't call. It decides nothing: [IosNearbyLink] tells it what to do, and it
 * tells [listener] what happens, always on the main queue.
 */
interface NearbyRadio {
    var listener: NearbyRadioListener?

    fun startAdvertising(name: String)

    fun stopAdvertising()

    fun startDiscovery()

    fun stopDiscovery()

    /** Asks an advertising endpoint for a connection. [NearbyRadioListener.onDisconnected] says it failed. */
    fun requestConnection(endpointId: String)

    fun send(
        endpointId: String,
        data: NSData,
    )

    fun disconnect(endpointId: String)
}

/** What a [NearbyRadio] tells whoever uses it. */
interface NearbyRadioListener {
    fun onEndpointFound(
        endpointId: String,
        name: String,
    )

    fun onEndpointLost(endpointId: String)

    /** An endpoint that found this device advertising asks it for a connection. */
    fun onConnectionRequested(endpointId: String)

    /** Whether to go on with a connection that is about to be made, whoever asked for it. */
    fun acceptsConnection(endpointId: String): Boolean

    fun onConnected(endpointId: String)

    /** A connection ended, or one that was asked for was never made. */
    fun onDisconnected(endpointId: String)

    fun onReceived(
        endpointId: String,
        bytes: NSData,
    )

    /** The system refused to advertise or to look for others. [isAlreadyRunning] says it was doing so already. */
    fun onStartFailed(isAlreadyRunning: Boolean)
}
