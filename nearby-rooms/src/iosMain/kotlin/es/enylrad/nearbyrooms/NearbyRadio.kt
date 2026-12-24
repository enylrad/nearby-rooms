package es.enylrad.nearbyrooms

import platform.Foundation.NSData

/**
 * The part of the radio of iPhone and iPad that the app writes in Swift, because Google Nearby Connections comes
 * there as a Swift package that Kotlin can't call. It decides nothing: [IosNearbyLink] tells it what to do, and it
 * tells [listener] what happens, always on the main queue.
 */
public interface NearbyRadio {
    public var listener: NearbyRadioListener?

    public fun startAdvertising(name: String)

    public fun stopAdvertising()

    public fun startDiscovery()

    public fun stopDiscovery()

    /** Asks an advertising endpoint for a connection. [NearbyRadioListener.onDisconnected] says it failed. */
    public fun requestConnection(endpointId: String)

    public fun send(
        endpointId: String,
        data: NSData,
    )

    public fun disconnect(endpointId: String)
}

/** What a [NearbyRadio] tells whoever uses it. */
public interface NearbyRadioListener {
    public fun onEndpointFound(
        endpointId: String,
        name: String,
    )

    public fun onEndpointLost(endpointId: String)

    /** An endpoint that found this device advertising asks it for a connection. */
    public fun onConnectionRequested(endpointId: String)

    /** Whether to go on with a connection that is about to be made, whoever asked for it. */
    public fun acceptsConnection(endpointId: String): Boolean

    public fun onConnected(endpointId: String)

    /** A connection ended, or one that was asked for was never made. */
    public fun onDisconnected(endpointId: String)

    public fun onReceived(
        endpointId: String,
        bytes: NSData,
    )

    /** The system refused to advertise or to look for others. [isAlreadyRunning] says it was doing so already. */
    public fun onStartFailed(isAlreadyRunning: Boolean)
}
