package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.HostedRoom
import es.enylrad.nearbyrooms.Member
import es.enylrad.nearbyrooms.Message
import es.enylrad.nearbyrooms.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a person asks for in a room. What only a host can do does nothing for a guest. */
internal interface RoomActions {
    /** Sends [text] to everyone in the room, or only to the member whose id is [toId]. */
    fun send(
        text: String,
        toId: String? = null,
    )

    /** Closes the door. */
    fun lock()

    /** Forgets everyone who has left the room. */
    fun forgetLeavers()

    /** Sends [member] away. */
    fun kick(member: Member)

    /** Lets [member], who was sent away, join again. */
    fun pardon(member: Member)
}

/**
 * A room this phone is in, with no screen: it keeps [state] up to date, and each of its functions is something a
 * person asks for in it. What only a host can do does nothing for a guest. Once the room closes it stays as it was,
 * with why in [RoomState.closedReason], until [SampleModel.backToStart] puts it away.
 *
 * @param scope Where it follows the room. Cancelling it stops that.
 * @param tell Hears what somebody says in the room, and that it closed, unless this phone left by itself.
 */
internal class RoomModel(
    private val room: Room,
    scope: CoroutineScope,
    private val tell: (RoomNews) -> Unit,
) : RoomActions {
    private val mutableState = MutableStateFlow(
        RoomState(name = room.name, myId = room.myId, isHost = room is HostedRoom, members = room.members.value),
    )
    val state: StateFlow<RoomState> = mutableState.asStateFlow()

    init {
        scope.launch { room.members.collect { members -> mutableState.update { it.copy(members = members) } } }
        scope.launch {
            room.messages.collect { message ->
                mutableState.update { it.copy(messages = it.messages + message) }
                tell(RoomNews(title = state.value.senderOf(message), text = message.text))
            }
        }
        scope.launch {
            room.closedReason.collect { reason ->
                mutableState.update { it.copy(closedReason = reason) }
                if (reason != null && reason != ClosedReason.LEFT) tell(RoomNews(title = room.name, text = reason.text))
            }
        }
    }

    override fun send(
        text: String,
        toId: String?,
    ) {
        orProblem(::tellProblem) { room.send(text, toId) } ?: return
        val sent = Message(senderId = room.myId, text = text)
        mutableState.update { it.copy(messages = it.messages + sent) }
    }

    override fun lock() = asHost {
        lock()
        mutableState.update { it.copy(isLocked = true) }
    }

    override fun forgetLeavers() = asHost { forgetLeavers() }

    override fun kick(member: Member) = asHost {
        kick(member.id)
        mutableState.update { it.copy(sentAway = it.sentAway.without(member) + member) }
    }

    override fun pardon(member: Member) = asHost {
        pardon(member.id)
        mutableState.update { it.copy(sentAway = it.sentAway.without(member)) }
    }

    /** Leaves the room, which closes it when this phone is its host. */
    fun leave() {
        room.leave()
    }

    private fun asHost(action: HostedRoom.() -> Unit) {
        val hosted = room as? HostedRoom ?: return
        orProblem(::tellProblem) { hosted.action() }
    }

    private fun tellProblem(problem: String?) {
        mutableState.update { it.copy(problem = problem) }
    }
}

private fun List<Member>.without(member: Member): List<Member> = filterNot { it.id == member.id }
