package es.enylrad.nearbyrooms

import kotlin.time.Duration

/**
 * How a room behaves, said once by its host when it creates it: see [NearbyRooms.create]. Only the host keeps the
 * rules, so they hold for every guest, whatever version of the library its phone has.
 *
 * Make one with the function of the same name, which leaves every rule it is not told about as in a room created
 * without rules:
 *
 * ```kotlin
 * val rules = RoomRules { leaversMayReturn = false }
 * ```
 */
public class RoomRules private constructor(
    /**
     * Whether a guest who left a room with the door closed can come back to it, as who they were. They are off the
     * list of members meanwhile, and [HostedRoom.forgetLeavers] ends it for those who are out. It is true unless said.
     * Their seat does not wait for them: if the room is full by then, they are told [JoinRefusal.FULL].
     *
     * A guest who only loses the connection comes back whatever this says, and so does one whose phone has version
     * 0.1.0 of the library, which says no goodbye.
     */
    public val leaversMayReturn: Boolean,
    /**
     * How long the seat of a member who drops while the door is open waits for them. Meanwhile they are on the list of
     * members as not connected, and come back to that seat with the [Profile.id] and the [Profile.key] they had. It is
     * no time at all unless said: they are off the list at once, and come in again as anybody would.
     *
     * A seat stops waiting before its time when the room is full and somebody new comes: they get the one that has
     * waited longest. Closing the door makes the seats that are waiting then wait with no end, as the ones of who
     * drops after it. [kotlin.time.Duration.INFINITE] is as long as the room lasts.
     */
    public val seatHoldWhileOpen: Duration,
    /**
     * Whom the messages of a guest reach. It is [GuestsReach.EVERYONE] unless said. What the host sends reaches whom
     * it is for, whatever this says.
     */
    public val guestsReach: GuestsReach,
    /**
     * A code that somebody new has to bring to come in, with [JoinOptions.entryCode]: any other is told
     * [JoinRefusal.LOCKED], as if the door were closed. It is for telling this room from the one next door, which a
     * person does by reading it off a screen or a board. None is asked for unless said.
     *
     * Who comes back to a seat they have needs no code. A phone with version 0.1.0 of the library can't bring one, so
     * it can't come into a room that asks for it.
     *
     * It is not a password: it travels as it is written, and a phone nearby can try one after another.
     */
    public val entryCode: String,
) {
    /** The rules of a room being written. Each one starts as in a room created without rules. */
    public class Builder {
        /** See [RoomRules.leaversMayReturn]. */
        public var leaversMayReturn: Boolean = true

        /** See [RoomRules.seatHoldWhileOpen]. */
        public var seatHoldWhileOpen: Duration = Duration.ZERO

        /** See [RoomRules.guestsReach]. */
        public var guestsReach: GuestsReach = GuestsReach.EVERYONE

        /** See [RoomRules.entryCode]. */
        public var entryCode: String = ""

        /**
         * The rules as they are now.
         *
         * @throws IllegalArgumentException if [seatHoldWhileOpen] is less than no time, or [entryCode] has more
         * than 64 characters.
         */
        public fun build(): RoomRules {
            require(!seatHoldWhileOpen.isNegative()) { "A seat can't wait for less than no time: $seatHoldWhileOpen" }
            requireFitsInAHello(entryCode)
            return RoomRules(leaversMayReturn, seatHoldWhileOpen, guestsReach, entryCode)
        }
    }
}

/** The rules of a room: the ones [configure] sets, and every other as in a room created without rules. */
public fun RoomRules(configure: RoomRules.Builder.() -> Unit = {}): RoomRules =
    RoomRules.Builder().apply(configure).build()

/** Whom the messages of a guest reach: see [RoomRules.guestsReach]. */
public enum class GuestsReach {
    /** Any member: all of them, or the one a message is for. */
    EVERYONE,

    /**
     * The host alone. What a guest sends to everyone reaches only the host, and what it sends to another guest reaches
     * nobody. For a room where many answer one: the host passes nothing on, so a message costs the same with thirty
     * guests as with two. The guests still see who is in.
     */
    HOST_ONLY,
}
