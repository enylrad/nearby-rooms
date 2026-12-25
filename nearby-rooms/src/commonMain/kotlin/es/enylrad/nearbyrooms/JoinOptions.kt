package es.enylrad.nearbyrooms

/**
 * What a guest brings to a room besides who it is: see [NearbyRooms.join]. Make one with the function of the same
 * name, which leaves out everything it is not told:
 *
 * ```kotlin
 * val options = JoinOptions { entryCode = codeTheUserTyped }
 * ```
 */
public class JoinOptions private constructor(
    /**
     * The code of the room, for one that asks newcomers for it: see [RoomRules.entryCode]. A room that asks for none
     * takes no notice of it. It is none unless said.
     */
    public val entryCode: String,
) {
    /** What a guest brings to a room, being written. */
    public class Builder {
        /** See [JoinOptions.entryCode]. */
        public var entryCode: String = ""

        /**
         * The options as they are now.
         *
         * @throws IllegalArgumentException if [entryCode] has more than 64 characters, which no room asks for.
         */
        public fun build(): JoinOptions {
            requireFitsInAHello(entryCode)
            return JoinOptions(entryCode)
        }
    }
}

/** What a guest brings to a room: what [configure] sets, and nothing else. */
public fun JoinOptions(configure: JoinOptions.Builder.() -> Unit = {}): JoinOptions =
    JoinOptions.Builder().apply(configure).build()
