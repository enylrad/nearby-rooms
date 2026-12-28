package es.enylrad.nearbyrooms

/**
 * What [AndroidNearbyLink] asks of Google Nearby Connections, and no more. The link decides and the radio does, so the
 * decisions are tested with a radio made for the test: only [PlayServicesRadio] needs a phone.
 */
internal interface AndroidRadio {
    /** Whoever is told what happens on the radio. It is set before any other call. */
    var listener: AndroidRadioListener?

    fun startAdvertising(name: String)

    fun stopAdvertising()

    fun startDiscovery()

    fun stopDiscovery()

    /** Asks [endpointId], which advertises, for a connection. Nearby can't take the request back. */
    fun requestConnection(endpointId: String)

    fun send(
        endpointId: String,
        bytes: ByteArray,
    )

    fun disconnect(endpointId: String)
}

/** What an [AndroidRadio] tells the link. */
internal interface AndroidRadioListener {
    fun onEndpointFound(
        endpointId: String,
        name: String,
    )

    fun onEndpointLost(endpointId: String)

    /** Whether this phone still wants the connection it asked [endpointId] for, now that both sides can take it. */
    fun acceptsRequested(endpointId: String): Boolean

    /** The connection this phone asked for is made, or it never will be. */
    fun onRequestedResult(
        endpointId: String,
        isMade: Boolean,
    )

    /** A connection this phone asked for ended, or its request could not be sent. */
    fun onRequestedEnded(endpointId: String)

    /** The connection another phone asked this one for is made, or it never will be. */
    fun onIncomingResult(
        endpointId: String,
        isMade: Boolean,
    )

    /** A connection another phone asked this one for ended. */
    fun onIncomingEnded(endpointId: String)

    fun onReceived(
        endpointId: String,
        bytes: ByteArray,
    )

    /** Nearby refused to advertise or to look for others. [isAlreadyRunning] says it was doing so already. */
    fun onStartFailed(isAlreadyRunning: Boolean)
}
