package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The radio under [NearbyRooms]: one for each platform, plus the ones of
 * [InMemoryNetwork][es.enylrad.nearbyrooms.testing.InMemoryNetwork] for tests. Endpoints are the other phones, named
 * as the platform names them. The calls don't wait: what happens comes later through [events].
 */
public interface NearbyLink {
    /** Whether the radio can be used now, and what is missing when it can't. */
    public val status: StateFlow<LinkStatus>

    /** Reads [status] again, such as after the user answers a permission request. */
    public fun refreshStatus(): Unit = Unit

    /** What happens on the link. A collector only gets the events sent after it starts collecting. */
    public val events: Flow<LinkEvent>

    /** Lets the phones that are looking find this one, as [name]. A refusal of the system shows in [status]. */
    public fun startAdvertising(name: String)

    /** Stops being found. The connections already made stay. */
    public fun stopAdvertising()

    /** Looks for the phones that advertise: each one comes as a [LinkEvent.Found]. A refusal shows in [status]. */
    public fun startDiscovery()

    /** Stops looking for them. */
    public fun stopDiscovery()

    /** Connects to an advertising endpoint. [LinkEvent.Disconnected] says it failed. */
    public fun connect(endpointId: String)

    /** Sends [bytes] to a connected endpoint. Nothing says whether they arrived. */
    public fun send(
        endpointId: String,
        bytes: ByteArray,
    )

    /** Ends a connection, or gives up on one still being made. Only the other side gets [LinkEvent.Disconnected]. */
    public fun disconnect(endpointId: String)
}

/** Whether a [NearbyLink] can be used, and what to tell the user when it can't. */
public enum class LinkStatus {
    /** Nothing is missing. */
    READY,

    /** The user hasn't let the app use what the radio needs. */
    MISSING_PERMISSION,

    /** Bluetooth is off. */
    RADIO_OFF,

    /**
     * Everything is on and allowed, yet the system refused to advertise or to look for others. It stays so until
     * [NearbyLink.refreshStatus].
     */
    START_FAILED,
}

/** Something that happened on a [NearbyLink]. */
public sealed interface LinkEvent {
    /** The phone it is about, as the platform names it. */
    public val endpointId: String

    /** A phone advertising as [name] is within reach. */
    public data class Found(
        override val endpointId: String,
        val name: String,
    ) : LinkEvent

    /** A phone that was found stopped advertising, or is no longer within reach. */
    public data class Lost(
        override val endpointId: String,
    ) : LinkEvent

    /** A connection is made, whichever side asked for it. From now on bytes go both ways. */
    public data class Connected(
        override val endpointId: String,
    ) : LinkEvent

    /** A connection ended, or one that was asked for was never made. */
    public data class Disconnected(
        override val endpointId: String,
    ) : LinkEvent

    /** A connected phone sent [bytes]. */
    public class Received(
        override val endpointId: String,
        public val bytes: ByteArray,
    ) : LinkEvent
}
