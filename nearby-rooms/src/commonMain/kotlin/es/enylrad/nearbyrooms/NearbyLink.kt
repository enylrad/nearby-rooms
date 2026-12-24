package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The radio under [NearbyRooms]: one for each platform, plus [InMemoryNetwork] for tests. Endpoints are the other
 * phones, named as the platform names them. The calls don't wait: what happens comes later through [events].
 */
interface NearbyLink {
    val status: StateFlow<LinkStatus>

    /** Reads [status] again, such as after the user answers a permission request. */
    fun refreshStatus() = Unit

    /** What happens on the link. A collector only gets the events sent after it starts collecting. */
    val events: Flow<LinkEvent>

    fun startAdvertising(name: String)

    fun stopAdvertising()

    fun startDiscovery()

    fun stopDiscovery()

    /** Connects to an advertising endpoint. [LinkEvent.Disconnected] says it failed. */
    fun connect(endpointId: String)

    fun send(
        endpointId: String,
        bytes: ByteArray,
    )

    /** Ends a connection, or gives up on one still being made. Only the other side gets [LinkEvent.Disconnected]. */
    fun disconnect(endpointId: String)
}

enum class LinkStatus {
    READY,
    MISSING_PERMISSION,
    RADIO_OFF,

    /** Everything is on and allowed, yet the system refused to advertise or to look for others. */
    START_FAILED,
}

sealed interface LinkEvent {
    val endpointId: String

    data class Found(
        override val endpointId: String,
        val name: String,
    ) : LinkEvent

    data class Lost(
        override val endpointId: String,
    ) : LinkEvent

    data class Connected(
        override val endpointId: String,
    ) : LinkEvent

    data class Disconnected(
        override val endpointId: String,
    ) : LinkEvent

    class Received(
        override val endpointId: String,
        val bytes: ByteArray,
    ) : LinkEvent
}
