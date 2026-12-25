package es.enylrad.nearbyrooms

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
     *
     * A guest who only loses the connection comes back whatever this says, and so does one whose phone has version
     * 0.1.0 of the library, which says no goodbye.
     */
    public val leaversMayReturn: Boolean,
) {
    /** The rules of a room being written. Each one starts as in a room created without rules. */
    public class Builder {
        /** See [RoomRules.leaversMayReturn]. */
        public var leaversMayReturn: Boolean = true

        /** The rules as they are now. */
        public fun build(): RoomRules = RoomRules(leaversMayReturn)
    }
}

/** The rules of a room: the ones [configure] sets, and every other as in a room created without rules. */
public fun RoomRules(configure: RoomRules.Builder.() -> Unit = {}): RoomRules =
    RoomRules.Builder().apply(configure).build()
