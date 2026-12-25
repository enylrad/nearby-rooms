package es.enylrad.nearbyrooms

/**
 * The door of a room and the seats behind it: who is connected to the host, who has a seat, and what to answer a phone
 * that asks for one. It talks to no phone: [HostSession] does what it says.
 */
internal class Door(
    private val host: Profile,
    private val maxMembers: Int,
    private val appVersion: Int,
    private val rules: RoomRules,
) {
    private val memberIds = mutableMapOf<String, String>()

    /** The key of everyone with a seat to come back to, by their id: the members, and who left and may return. */
    private val memberKeys = mutableMapOf<String, String>()

    /** Every phone connected to the host, let into the room or not. */
    private val connectedEndpoints = mutableSetOf<String>()

    /** The connections that have been given a seat. One that connects again is another connection. */
    private val greetedEndpoints = mutableSetOf<String>()
    private val kickedIds = mutableSetOf<String>()
    private var isLocked = false

    val hostId = host.id

    /** Who is in the room, the host first. */
    var members = listOf(Member(host.id, host.name, isHost = true))
        private set

    /** The id of the member each endpoint with a seat belongs to. */
    val seats: Map<String, String> get() = memberIds

    /** Every phone connected to the host, let into the room or not. */
    val connections: Set<String> get() = connectedEndpoints

    fun lock() {
        isLocked = true
    }

    /**
     * Counts a phone that has just connected. False when it takes more room than it could be given: any phone nearby
     * can connect.
     */
    fun connect(endpointId: String): Boolean {
        greetedEndpoints -= endpointId
        if (connectedEndpoints.size >= maxMembers + SPARE_CONNECTIONS) return false
        connectedEndpoints += endpointId
        return true
    }

    fun isSeatless(endpointId: String): Boolean = endpointId in connectedEndpoints && endpointId !in memberIds

    /** Stops counting a connection that the host hangs up on, since nothing tells it that such a one is gone. */
    fun forget(endpointId: String) {
        connectedEndpoints -= endpointId
        greetedEndpoints -= endpointId
    }

    /** A connection is gone. True when that changes who is in the room. */
    fun disconnect(endpointId: String): Boolean {
        forget(endpointId)
        val memberId = memberIds.remove(endpointId) ?: return false
        // Before the door closes a member who drops just leaves; after, their place waits for them.
        members = if (isLocked) {
            members.map { if (it.id == memberId) it.copy(isConnected = false) else it }
        } else {
            memberKeys -= memberId
            members.filterNot { it.id == memberId }
        }
        return true
    }

    /**
     * A member who leaves on purpose is off the list at once, even with the door closed, so that nobody waits for
     * them. True when the phone had a seat.
     */
    fun leave(endpointId: String): Boolean {
        val memberId = memberIds.remove(endpointId) ?: return false
        // With the door open they come in again as anybody would, so there is nothing to keep for them.
        val mayReturn = isLocked && rules.leaversMayReturn
        if (!mayReturn) memberKeys -= memberId
        members = members.filterNot { it.id == memberId }
        return true
    }

    /** From now on, who left is a newcomer: with the door closed, they stay out. */
    fun forgetLeavers() {
        memberKeys.keys.retainAll(members.map { it.id }.toSet())
    }

    /** Takes the seat of [memberId] for good. Returns the endpoint they were at, if they were connected. */
    fun kick(memberId: String): String? {
        kickedIds += memberId
        memberKeys -= memberId
        val endpointId = memberIds.entries.firstOrNull { it.value == memberId }?.key
        endpointId?.let(memberIds::remove)
        members = members.filterNot { it.id == memberId }
        return endpointId
    }

    /** What to do with a phone that says [hello]. When it is given a seat, [members] already has it. */
    fun answer(
        endpointId: String,
        hello: Envelope.Hello,
    ): Answer {
        val profile = hello.profile
        // One connection, one seat, taken once: a second hello is somebody making members up, or making the host
        // send the list to everyone again.
        if (endpointId in greetedEndpoints) return Answer.Ignore
        val isReturning = profile.id in memberKeys
        // Every member knows the ids of the others, so only the key says that a phone is the one that left.
        val isImpostor = profile.id == host.id || (isReturning && memberKeys[profile.id] != profile.key)
        if (isImpostor || !profile.fitsInARoom()) return Answer.HangUp
        val refusal = refusalOf(hello, isReturning) ?: return seat(endpointId, profile)
        return Answer.Refuse(refusal)
    }

    /** Null when there is a seat for who says [hello]. */
    private fun refusalOf(
        hello: Envelope.Hello,
        isReturning: Boolean,
    ): JoinRefusal? = when {
        hello.protocol != Envelope.PROTOCOL || hello.appVersion != appVersion -> JoinRefusal.VERSION_MISMATCH
        hello.profile.id in kickedIds -> JoinRefusal.KICKED
        isReturning -> null
        isLocked -> JoinRefusal.LOCKED
        members.size >= maxMembers -> JoinRefusal.FULL
        else -> null
    }

    private fun seat(
        endpointId: String,
        profile: Profile,
    ): Answer.Seat {
        // They may be back before the host notices the drop. Forgetting the old endpoint keeps its late goodbye from
        // counting as a new drop.
        val oldEndpointIds = memberIds.filterValues { it == profile.id }.keys - endpointId
        oldEndpointIds.forEach(memberIds::remove)
        memberIds[endpointId] = profile.id
        greetedEndpoints += endpointId
        memberKeys[profile.id] = profile.key
        val member = Member(profile.id, profile.name, isHost = false)
        // Who dropped is still on the list, and takes their place in it. Who left is not, and goes last.
        val isOnTheList = members.any { it.id == profile.id }
        members = if (isOnTheList) members.map { if (it.id == profile.id) member else it } else members + member
        return Answer.Seat(oldEndpointIds)
    }

    sealed interface Answer {
        /** Nothing at all, not even hanging up. */
        data object Ignore : Answer

        data object HangUp : Answer

        data class Refuse(
            val reason: JoinRefusal,
        ) : Answer

        /** The phone has its seat. [oldEndpointIds] are the connections the same member had, to hang up on. */
        data class Seat(
            val oldEndpointIds: Set<String>,
        ) : Answer
    }

    private companion object {
        /** For members who come back before their old connection is gone, and for phones on their way out. */
        const val SPARE_CONNECTIONS = 2
    }
}
