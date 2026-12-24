package es.enylrad.nearbyrooms

import platform.Foundation.NSData

/**
 * The part of the radio of iPhone and iPad that reaches Google Nearby Connections. An app writes it in Swift, over
 * the Swift package Google gives that library in, or takes the one the module `nearby-rooms-ios-radio` has in Kotlin.
 * It decides nothing: [IosNearbyLink] tells it what to do, and it tells [listener] what happens.
 *
 * What a radio keeps to:
 * - **The main queue.** Every call to [listener] is made on the main queue, whichever queue Nearby answers on. The
 *   link calls the radio on the thread it is called on itself, which for a room is the one of the scope that
 *   `NearbyRooms` was given. A radio that is not safe to call from several threads needs that scope to be on the main
 *   thread.
 * - **No waiting.** Every function returns at once. What comes of it is told to [listener] later.
 * - **Nothing before it is needed.** Nearby is first touched by [startAdvertising], [startDiscovery] or
 *   [requestConnection]: that is what makes iOS ask the user about Bluetooth and the local network. Until then the
 *   other functions do nothing.
 * - **The service of the Android app.** It advertises and looks for others with the service ID that the Android app
 *   gives `AndroidNearbyLink`, and with the star strategy: one host and several guests.
 * - **Only bytes.** What arrives as a stream or as a file is cancelled, and never told to [listener].
 */
public interface NearbyRadio {
    /**
     * Who is told what happens. [IosNearbyLink] sets it when it is created, before it calls anything else, and never
     * changes it. The radio keeps a strong reference to it: nothing else does.
     */
    public var listener: NearbyRadioListener?

    /**
     * Lets the devices that are looking find this one. [name] travels as UTF-8 in what Nearby calls the endpoint info,
     * where an Android phone reads the name of an endpoint. A refusal is told with
     * [NearbyRadioListener.onStartFailed].
     */
    public fun startAdvertising(name: String)

    /** Stops being found. The connections already made stay. */
    public fun stopAdvertising()

    /**
     * Looks for the devices that advertise, and tells [NearbyRadioListener.onEndpointFound] and
     * [NearbyRadioListener.onEndpointLost] about each one. A refusal is told with
     * [NearbyRadioListener.onStartFailed].
     */
    public fun startDiscovery()

    /** Stops looking for them. */
    public fun stopDiscovery()

    /**
     * Asks an advertising endpoint for a connection. [NearbyRadioListener.onConnected] says it was made, and
     * [NearbyRadioListener.onDisconnected] that it wasn't, also when Nearby refuses the request itself.
     */
    public fun requestConnection(endpointId: String)

    /** Sends [data] to a connected endpoint, as bytes. Nothing says whether they arrived. */
    public fun send(
        endpointId: String,
        data: NSData,
    )

    /**
     * Ends a connection, or gives up on one still being made. Telling [NearbyRadioListener.onDisconnected] about it
     * afterwards does no harm: the link no longer waits for that endpoint.
     */
    public fun disconnect(endpointId: String)
}

/** What a [NearbyRadio] tells whoever uses it. Every function is called on the main queue. */
public interface NearbyRadioListener {
    /** A device advertising as [name] is within reach. */
    public fun onEndpointFound(
        endpointId: String,
        name: String,
    )

    /** A device that was found stopped advertising, or is no longer within reach. */
    public fun onEndpointLost(endpointId: String)

    /**
     * An endpoint that found this device advertising asks it for a connection. The radio tells this first and then
     * lets Nearby go on with the request: whether it ends in a connection is asked with [acceptsConnection].
     */
    public fun onConnectionRequested(endpointId: String)

    /**
     * Whether to go on with a connection that is about to be made, whoever asked for it. The radio asks for every
     * connection, at the step where Nearby has both sides confirm it, and refuses the ones that get a no.
     */
    public fun acceptsConnection(endpointId: String): Boolean

    /** A connection is made, whichever side asked for it. From now on bytes go both ways. */
    public fun onConnected(endpointId: String)

    /** A connection ended, or one that was asked for was never made. Telling it twice does no harm. */
    public fun onDisconnected(endpointId: String)

    /** A connected endpoint sent [bytes]. */
    public fun onReceived(
        endpointId: String,
        bytes: NSData,
    )

    /**
     * Nearby refused to advertise or to look for others. [isAlreadyRunning] says it was doing so already, which is no
     * failure.
     */
    public fun onStartFailed(isAlreadyRunning: Boolean)
}
