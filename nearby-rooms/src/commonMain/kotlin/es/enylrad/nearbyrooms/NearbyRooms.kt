package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.seconds

/**
 * Rooms between phones close to each other, with no internet. Create one, or find the ones around and join one.
 * Only apps with the same [appVersion] meet in a room, so that they all understand the same messages.
 */
public class NearbyRooms(
    private val link: NearbyLink,
    private val appVersion: Int,
    private val scope: CoroutineScope,
) {
    public val status: StateFlow<LinkStatus> = link.status

    public fun refreshStatus() {
        link.refreshStatus()
    }

    /** The rooms around, kept up to date while collected. */
    public val nearby: Flow<List<FoundRoom>> = channelFlow {
        val rooms = linkedMapOf<String, FoundRoom>()
        launch(start = CoroutineStart.UNDISPATCHED) {
            link.events.collect { event ->
                when (event) {
                    is LinkEvent.Found -> rooms[event.endpointId] = FoundRoom(event.endpointId, event.name)
                    is LinkEvent.Lost -> rooms.remove(event.endpointId)
                    else -> return@collect
                }
                send(rooms.values.toList())
            }
        }
        send(emptyList())
        link.startDiscovery()
        awaitClose { link.stopDiscovery() }
    }

    public fun create(
        name: String,
        me: Profile,
        maxMembers: Int,
    ): HostedRoom {
        require(maxMembers >= MIN_MEMBERS) { "A room needs room for $MIN_MEMBERS members at least" }
        return HostSession(link, scope, name, me, maxMembers, appVersion).also { it.start() }
    }

    public suspend fun join(
        room: FoundRoom,
        me: Profile,
    ): JoinResult {
        val session = GuestSession(link, scope, room, me, appVersion).also { it.start() }
        var answer: JoinResult? = null
        try {
            answer = withTimeoutOrNull(JOIN_TIMEOUT) { session.awaitAnswer() }
        } finally {
            // Nobody waits for the answer any more, so this phone must not stay in the room.
            if (answer == null) session.leave()
        }
        return answer ?: JoinResult.Refused(JoinRefusal.UNREACHABLE)
    }

    private companion object {
        const val MIN_MEMBERS = 2

        /** A host still hanging up the old connection of a phone that comes back takes over ten seconds to answer. */
        val JOIN_TIMEOUT = 25.seconds
    }
}

public data class FoundRoom(
    val endpointId: String,
    val name: String,
)

public sealed interface JoinResult {
    public data class Joined(
        val room: Room,
    ) : JoinResult

    public data class Refused(
        val reason: JoinRefusal,
    ) : JoinResult
}

@Serializable
public enum class JoinRefusal {
    FULL,
    LOCKED,
    KICKED,
    VERSION_MISMATCH,
    UNREACHABLE,
}
