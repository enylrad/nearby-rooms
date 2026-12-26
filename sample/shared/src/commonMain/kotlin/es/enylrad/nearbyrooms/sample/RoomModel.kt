package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.HostedRoom
import es.enylrad.nearbyrooms.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A room this phone is in, with no screen: it keeps [state] up to date, and each of its functions is something a
 * person asks for in it. Once the room closes it stays as it was, with why in [RoomState.closedReason], until
 * [SampleModel.backToStart] puts it away.
 *
 * @param scope Where it follows the room. Cancelling it stops that.
 */
internal class RoomModel(
    private val room: Room,
    scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(
        RoomState(name = room.name, myId = room.myId, isHost = room is HostedRoom, members = room.members.value),
    )
    val state: StateFlow<RoomState> = mutableState.asStateFlow()

    init {
        scope.launch { room.members.collect { members -> mutableState.update { it.copy(members = members) } } }
        scope.launch { room.closedReason.collect { reason -> mutableState.update { it.copy(closedReason = reason) } } }
    }

    /** Leaves the room, which closes it when this phone is its host. */
    fun leave() {
        room.leave()
    }
}
