package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * Who you are in a room, where the others see you as [name]. Keep the same [id] across sessions, so that you can come
 * back after a drop. Everyone in the room gets to know it, so what proves that a phone coming back is yours is [key]:
 * only the host ever sees it. Keep it across sessions too, and make it impossible to guess.
 *
 * A host hangs up on an empty [id], on an [id] or a [key] of more than 64 characters, and on a [name] of more than 40.
 */
@Serializable
// A host reads it before it knows which version wrote it: see `Envelope.Hello`.
@JsonIgnoreUnknownKeys
public data class Profile(
    val id: String,
    val name: String,
    val key: String = "",
)

/**
 * Someone in a room, as every phone in it sees them: the [id] and the [name] of their [Profile]. [isHost] marks who
 * created the room. [isConnected] is false for a member who dropped after the door closed, whose place waits for them.
 */
@Serializable
public data class Member(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val isConnected: Boolean = true,
)

/**
 * A [text] sent by the member whose [Member.id] is [senderId]. The host fills that in, so no guest writes in the name
 * of another.
 */
public data class Message(
    val senderId: String,
    val text: String,
)

/** A room you are in, as host or as guest. Every phone talks to the host, which passes messages on. */
public interface Room {
    /** The name the host gave the room. */
    public val name: String

    /** Your [Member.id] here: the [Profile.id] you came in with. */
    public val myId: String

    /** Everyone in the room, you included, in the order they came in. The host is the first. */
    public val members: StateFlow<List<Member>>

    /**
     * Messages for you, in the order they were sent, without your own. Collect it in one place only: each message goes
     * to one collector.
     */
    public val messages: Flow<Message>

    /** Why you are no longer in the room, and null while you are in it. A room that closed doesn't open again. */
    public val closedReason: StateFlow<ClosedReason?>

    /**
     * Sends [text] to everyone, or only to the member whose [Member.id] is [to]. Keep it small: over Bluetooth alone, a
     * few kilobytes a second at most, and the phones drop a message of more than some 32 kilobytes. Nothing says
     * whether it arrived.
     */
    public fun send(
        text: String,
        to: String? = null,
    )

    /**
     * Leaves for good. The room closes for everyone when its host leaves. A guest gives up their seat, so they can't
     * come back once the door is closed; one who only loses the connection keeps it.
     */
    public fun leave()
}

/** The room you created. */
public interface HostedRoom : Room {
    /** Closes the door: from now on only members who were already in, and haven't left, can come back. */
    public fun lock()

    /**
     * Sends a member away. They can't come back to this room.
     *
     * @throws IllegalArgumentException for the host's own id: a host leaves its room with [leave].
     */
    public fun kick(memberId: String)
}

/** Why you are no longer in a room. */
public enum class ClosedReason {
    /** You left it. */
    LEFT,

    /** The host left, which closes the room for everyone. */
    HOST_LEFT,

    /** The host sent you away. */
    KICKED,

    /** The host is out of reach, or has been silent for too long. */
    CONNECTION_LOST,
}
