package es.enylrad.nearbyrooms

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * Who you are in a room, where the others see you as [name]. Keep the same [id] across sessions, so that you can come
 * back after a drop. Everyone in the room gets to know it, so what proves that a phone coming back is yours is [key]:
 * only the host ever sees it. Keep it across sessions too, and make it impossible to guess. An empty one proves
 * nothing: a host gives no seat back for it, and [NearbyRooms.join] refuses a guest without one. The host of a room
 * needs none: nobody takes its place.
 *
 * A room takes an [id] of 1 to 64 characters, a [key] of 64 at most and a [name] of 40 at most: [NearbyRooms.create]
 * and [NearbyRooms.join] refuse any other, and a host hangs up on a phone that says one anyway.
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
 * created the room. [isConnected] is false for a member who dropped and whose place waits for them: after the door
 * closed, or before it if [RoomRules.seatHoldWhileOpen] says so.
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

/**
 * Marks what only the library implements: [Room] and [HostedRoom]. Each version may ask more of them, which would
 * break a class of an app that did. An app that needs a room of its own for a test opts in, and takes that on.
 */
@RequiresOptIn(
    message = "Only nearby-rooms implements this: a later version may add to it. Test with InMemoryNetwork instead.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS)
public annotation class ImplementedByNearbyRooms

/** A room you are in, as host or as guest. Every phone talks to the host, which passes messages on. */
@SubclassOptInRequired(ImplementedByNearbyRooms::class)
public interface Room {
    /** The name the host gave the room. */
    public val name: String

    /** Your [Member.id] here: the [Profile.id] you came in with. */
    public val myId: String

    /**
     * Everyone in the room, you included, in the order they came in. The host is the first, and is on the list of
     * its room from the moment it creates it.
     */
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
     * few kilobytes a second at most. Nothing says whether it arrived.
     *
     * In a room whose rules say [GuestsReach.HOST_ONLY], what a guest sends reaches the host or nobody.
     *
     * @throws IllegalArgumentException if [text] takes more than 32 kilobytes with its envelope, which is some hundred
     * bytes: no phone would read it.
     */
    public fun send(
        text: String,
        to: String? = null,
    )

    /**
     * Leaves on purpose. The room closes for everyone when its host leaves. A guest is off the list of members at once,
     * while one who only loses the connection stays on it. Whether they can come back once the door is closed is up to
     * the host: see [RoomRules.leaversMayReturn].
     */
    public fun leave()
}

/** The room you created. */
@SubclassOptInRequired(ImplementedByNearbyRooms::class)
public interface HostedRoom : Room {
    /**
     * Closes the door: from now on nobody new comes in. Who is in can come back after a drop, and after leaving too
     * unless [RoomRules.leaversMayReturn] says otherwise. So can who had dropped and whose seat was still waiting
     * ([RoomRules.seatHoldWhileOpen]). Closing it again does nothing.
     */
    public fun lock()

    /**
     * Forgets everyone who has left: with the door closed, they can't come back. For starting over with who is still
     * there. It does nothing to who is in, connected or not, nor to who leaves later.
     */
    public fun forgetLeavers()

    /**
     * Sends a member away. They can't come back to this room, unless [pardon] lets them.
     *
     * @throws IllegalArgumentException for the host's own id: a host leaves its room with [leave].
     */
    public fun kick(memberId: String)

    /**
     * Undoes a [kick]: the member can join again. It doesn't bring them back, nor tell them. With the door closed they
     * come back as who they were, if they were in the room when they were sent away and it has a seat free: the one
     * they had may be somebody else's by then. It does nothing for an id that was not sent away.
     */
    public fun pardon(memberId: String)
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
