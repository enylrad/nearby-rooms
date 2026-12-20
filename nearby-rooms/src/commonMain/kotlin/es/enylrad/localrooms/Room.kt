package es.enylrad.localrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Who you are in a room. Keep the same [id] across sessions, so that you can come back after a drop. */
@Serializable
data class Profile(
    val id: String,
    val name: String,
)

@Serializable
data class Member(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val isConnected: Boolean = true,
)

data class Message(
    val senderId: String,
    val text: String,
)

/** A room you are in, as host or as guest. Every phone talks to the host, which passes messages on. */
interface Room {
    val name: String
    val myId: String
    val members: StateFlow<List<Member>>

    /**
     * Messages for you, in the order they were sent, without your own. Collect it in one place only: each message goes
     * to one collector.
     */
    val messages: Flow<Message>

    /** Null while you are in the room. */
    val closedReason: StateFlow<ClosedReason?>

    /**
     * Sends [text] to everyone, or only to the member [to]. Keep it small: over Bluetooth alone, a few kilobytes a
     * second at most.
     */
    fun send(
        text: String,
        to: String? = null,
    )

    fun leave()
}

/** The room you created. */
interface HostedRoom : Room {
    /** Closes the door: from now on only members who were already in can come back. */
    fun lock()

    /** Sends a member away. They can't come back to this room. */
    fun kick(memberId: String)
}

enum class ClosedReason {
    LEFT,
    HOST_LEFT,
    KICKED,
    CONNECTION_LOST,
}
