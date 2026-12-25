package es.enylrad.nearbyrooms

/**
 * The phones connected to a host, let into its room or not: any phone nearby can connect, so no more than [most] are
 * taken. Nothing tells a host that a connection it hung up on itself is gone, so it has to [forget] each of those.
 */
internal class Connections(
    private val most: Int,
) {
    private val connected = mutableSetOf<String>()

    /** The connections that have been given a seat. One that connects again is another connection. */
    private val greeted = mutableSetOf<String>()

    val endpoints: Set<String> get() = connected

    /** Counts a phone that has just connected. False when it takes more room than it could be given. */
    fun add(endpointId: String): Boolean {
        greeted -= endpointId
        if (connected.size >= most) return false
        connected += endpointId
        return true
    }

    operator fun contains(endpointId: String): Boolean = endpointId in connected

    /** Stops counting a connection that is gone, or that the host hangs up on. */
    fun forget(endpointId: String) {
        connected -= endpointId
        greeted -= endpointId
    }

    /** From now on [endpointId] has had its seat: whatever else it asks for is not a guest asking. */
    fun greet(endpointId: String) {
        greeted += endpointId
    }

    fun isGreeted(endpointId: String): Boolean = endpointId in greeted
}
