package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * Who you are in a room. Keep the same [id] across sessions, so that you can come back after a drop. Everyone in the
 * room gets to know it, so what proves that a phone coming back is yours is [key]: only the host ever sees it. Keep
 * it across sessions too, and make it impossible to guess.
 */
@Serializable
public data class Profile(
    val id: String,
    val name: String,
    val key: String = "",
)

@Serializable
public data class Member(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val isConnected: Boolean = true,
)

public data class Message(
    val senderId: String,
    val text: String,
)

/** A room you are in, as host or as guest. Every phone talks to the host, which passes messages on. */
public interface Room {
    public val name: String
    public val myId: String
    public val members: StateFlow<List<Member>>

    /**
     * Messages for you, in the order they were sent, without your own. Collect it in one place only: each message goes
     * to one collector.
     */
    public val messages: Flow<Message>

    /** Null while you are in the room. */
    public val closedReason: StateFlow<ClosedReason?>

    /**
     * Sends [text] to everyone, or only to the member [to]. Keep it small: over Bluetooth alone, a few kilobytes a
     * second at most.
     */
    public fun send(
        text: String,
        to: String? = null,
    )

    public fun leave()
}

/** The room you created. */
public interface HostedRoom : Room {
    /** Closes the door: from now on only members who were already in can come back. */
    public fun lock()

    /** Sends a member away. They can't come back to this room. */
    public fun kick(memberId: String)
}

public enum class ClosedReason {
    LEFT,
    HOST_LEFT,
    KICKED,
    CONNECTION_LOST,
}
