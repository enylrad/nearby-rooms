package es.enylrad.nearbyrooms

import kotlin.time.Duration

/**
 * The door of a room and the seats behind it: who is connected to the host, who has a seat, and what to answer a phone
 * that asks for one. It talks to no phone: [HostSession] does what it says.
 */
internal class Door(
    private val host: Profile,
    private val maxMembers: Int,
    private val appVersion: Int,
    val rules: RoomRules,
) {
    private val memberIds = mutableMapOf<String, String>()

    /** The key of everyone with a seat to come back to, by their id: the members, and who left and may return. */
    private val memberKeys = mutableMapOf<String, String>()

    /** Who was sent away, by their id, with the key they had if they were in the room then. */
    private val kickedKeys = mutableMapOf<String, String?>()

    /**
     * The number of the hold on each seat that waits, for a time, for a member who dropped with the door open. The one
     * that has waited longest is the first.
     */
    private val holdNumbers = linkedMapOf<String, Int>()
    private var lastHoldNumber = 0
    private var isLocked = false
    private val asksForACode = rules.entryCode.isNotEmpty()

    val hostId = host.id

    /** Who is in the room, the host first. */
    var members = listOf(Member(host.id, host.name, isHost = true))
        private set

    /** The id of the member each endpoint with a seat belongs to. */
    val seats: Map<String, String> get() = memberIds

    /** For members who come back before their old connection is gone, and for phones on their way out. */
    val connections = Connections(most = maxMembers + SPARE_CONNECTIONS)

    /** The seats that were waiting for a time wait from now on as any seat does behind a closed door. */
    fun lock() {
        isLocked = true
        holdNumbers.clear()
    }

    /** A connection is gone. Null when that changes nothing in who is in the room. */
    fun disconnect(endpointId: String): Drop? {
        connections.forget(endpointId)
        val memberId = memberIds.remove(endpointId) ?: return null
        val holdTime = rules.seatHoldWhileOpen
        // After the door closes the place of a member who drops waits for them, with no end. Before, it does for as
        // long as the rules say, which is no time unless they say one.
        val hasATime = !isLocked && holdTime > Duration.ZERO
        if (isLocked || hasATime) {
            members = members.map { if (it.id == memberId) it.copy(isConnected = false) else it }
        } else {
            vacate(memberId)
        }
        val hold = if (hasATime) Hold(memberId, number = ++lastHoldNumber, holdTime) else null
        // Put again, so that it goes last: it is the seat that has waited least.
        holdNumbers -= memberId
        hold?.let { holdNumbers[memberId] = it.number }
        return Drop(hold)
    }

    /** The time of [hold] is over. True when its seat was still waiting, and so is free now. */
    fun giveUp(hold: Hold): Boolean {
        // The member may have come back and dropped again since: that is another hold, with its own time.
        if (holdNumbers[hold.memberId] != hold.number) return false
        vacate(hold.memberId)
        return true
    }

    private fun vacate(memberId: String) {
        holdNumbers -= memberId
        memberKeys -= memberId
        members = members.filterNot { it.id == memberId }
    }

    /**
     * A member who leaves on purpose is off the list at once, even with the door closed, so that nobody waits for
     * them. True when the phone had a seat.
     */
    fun leave(endpointId: String): Boolean {
        val memberId = memberIds.remove(endpointId) ?: return false
        val key = memberKeys[memberId]
        vacate(memberId)
        // With the door open they come in again as anybody would, so there is nothing to keep for them.
        if (isLocked && rules.leaversMayReturn && key != null) memberKeys[memberId] = key
        return true
    }

    /** From now on, who left is a newcomer: with the door closed, they stay out. */
    fun forgetLeavers() {
        memberKeys.keys.retainAll(members.map { it.id }.toSet())
    }

    /** Takes the seat of [memberId] for good. Returns the endpoint they were at, if they were connected. */
    fun kick(memberId: String): String? {
        // Who is already out has no key here any more: the one they were sent away with stays.
        kickedKeys[memberId] = memberKeys[memberId] ?: kickedKeys[memberId]
        val endpointId = memberIds.entries.firstOrNull { it.value == memberId }?.key
        endpointId?.let(memberIds::remove)
        vacate(memberId)
        return endpointId
    }

    /**
     * Undoes a [kick]. Behind a closed door, who had a seat when they were sent away can take one again, as who left
     * and may return; otherwise they come in as anybody would.
     */
    fun pardon(memberId: String) {
        val key = kickedKeys.remove(memberId) ?: return
        if (isLocked) memberKeys[memberId] = key
    }

    /** What to do with a phone that says [hello]. When it is given a seat, [members] already has it. */
    fun answer(
        endpointId: String,
        hello: Envelope.Hello,
    ): Answer {
        val profile = hello.profile
        // One connection, one seat, taken once: a second hello is somebody making members up, or making the host
        // send the list to everyone again.
        if (connections.isGreeted(endpointId)) return Answer.Ignore
        val isReturning = profile.id in memberKeys
        // Every member knows the ids of the others, so only the key says that a phone is the one that left. An empty
        // one says nothing: any phone can bring none.
        val provesTheSeatIsTheirs = profile.key.isNotEmpty() && memberKeys[profile.id] == profile.key
        val isImpostor = profile.id == host.id || (isReturning && !provesTheSeatIsTheirs)
        if (isImpostor || !profile.fitsInARoom()) return Answer.HangUp
        val refusal = refusalOf(hello, isReturning) ?: return seat(endpointId, profile)
        return Answer.Refuse(refusal)
    }

    /**
     * Null when there is a seat for who says [hello]. A wrong code is answered as a closed door, which every version
     * of the library reads.
     *
     * Who dropped is still on the list, and comes back to the seat they have. Who left, or was let back, has none
     * kept: theirs may be somebody else's by now, so a full room is full for them too. In a full room there is a seat
     * while one waits for who dropped with the door open: it is given to who comes.
     */
    private fun refusalOf(
        hello: Envelope.Hello,
        isReturning: Boolean,
    ): JoinRefusal? {
        val isANewcomer = !isReturning
        val bringsTheCode = !asksForACode || hello.entryCode == rules.entryCode
        return when {
            hello.protocol != Envelope.PROTOCOL || hello.appVersion != appVersion -> JoinRefusal.VERSION_MISMATCH
            hello.profile.id in kickedKeys -> JoinRefusal.KICKED
            members.any { it.id == hello.profile.id } -> null
            isANewcomer && (isLocked || !bringsTheCode) -> JoinRefusal.LOCKED
            members.size >= maxMembers && holdNumbers.isEmpty() -> JoinRefusal.FULL
            else -> null
        }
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
        connections.greet(endpointId)
        holdNumbers -= profile.id
        // Who dropped is still on the list, and takes their place in it. Who left is not, and goes last.
        val isOnTheList = members.any { it.id == profile.id }
        val isFull = members.size >= maxMembers
        if (!isOnTheList && isFull) holdNumbers.keys.firstOrNull()?.let(::vacate)
        memberKeys[profile.id] = profile.key
        val member = Member(profile.id, profile.name, isHost = false)
        members = if (isOnTheList) members.map { if (it.id == profile.id) member else it } else members + member
        return Answer.Seat(oldEndpointIds)
    }

    /** A member lost their connection. Their seat waits for them with no end, or is free, unless there is a [hold]. */
    data class Drop(
        val hold: Hold?,
    )

    /** The seat of [memberId] waits for them for [time]: then it is time to [giveUp]. */
    data class Hold(
        val memberId: String,
        val number: Int,
        val time: Duration,
    )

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
        const val SPARE_CONNECTIONS = 2
    }
}
