package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The radio under [NearbyRooms]: one for each platform, plus [InMemoryNetwork] for tests. Endpoints are the other
 * phones, named as the platform names them. The calls don't wait: what happens comes later through [events].
 */
public interface NearbyLink {
    public val status: StateFlow<LinkStatus>

    /** Reads [status] again, such as after the user answers a permission request. */
    public fun refreshStatus(): Unit = Unit

    /** What happens on the link. A collector only gets the events sent after it starts collecting. */
    public val events: Flow<LinkEvent>

    public fun startAdvertising(name: String)

    public fun stopAdvertising()

    public fun startDiscovery()

    public fun stopDiscovery()

    /** Connects to an advertising endpoint. [LinkEvent.Disconnected] says it failed. */
    public fun connect(endpointId: String)

    public fun send(
        endpointId: String,
        bytes: ByteArray,
    )

    /** Ends a connection, or gives up on one still being made. Only the other side gets [LinkEvent.Disconnected]. */
    public fun disconnect(endpointId: String)
}

public enum class LinkStatus {
    READY,
    MISSING_PERMISSION,
    RADIO_OFF,

    /** Everything is on and allowed, yet the system refused to advertise or to look for others. */
    START_FAILED,
}

public sealed interface LinkEvent {
    public val endpointId: String

    public data class Found(
        override val endpointId: String,
        val name: String,
    ) : LinkEvent

    public data class Lost(
        override val endpointId: String,
    ) : LinkEvent

    public data class Connected(
        override val endpointId: String,
    ) : LinkEvent

    public data class Disconnected(
        override val endpointId: String,
    ) : LinkEvent

    public class Received(
        override val endpointId: String,
        public val bytes: ByteArray,
    ) : LinkEvent
}
