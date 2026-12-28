package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Rooms between phones close to each other, with no internet. Create one, or find the ones around and join one.
 * A phone is in one room at a time: leave it, or cancel the call that is joining it, before another.
 * Only apps with the same [appVersion] meet in a room, so that they all understand the same messages.
 *
 * @param link The radio of this platform.
 * @param appVersion The version of the messages the app sends. Raise it when an older app wouldn't understand them.
 * @param scope Where the rooms do their work. It has to outlive them: cancelling it stops a room without telling the
 * other phones. Any dispatcher will do: the rooms do one thing at a time on it, in the order they were asked.
 * @throws UnsupportedOperationException for a [scope] on `Dispatchers.Unconfined`, which can not be made to do that.
 */
public class NearbyRooms(
    link: NearbyLink,
    private val appVersion: Int,
    scope: CoroutineScope,
) {
    /**
     * The rooms of this phone share one radio, so what one does on leaving has to come before what the next does on
     * starting. On a dispatcher with several threads nothing else keeps that order.
     */
    private val scope = CoroutineScope(scope.coroutineContext + scope.oneAtATime())
    private val link = LingeringLink(RestartingLink(link, this.scope), this.scope)

    /** The room this phone is in or joining, or the last it was in. */
    private val lastSession = MutableStateFlow<RoomSession?>(null)

    /** How many calls to [join] wait for an answer: one that has just been refused can still be ending. */
    private val callsToJoin = MutableStateFlow(0)

    /**
     * Whether rooms can be used now, and what is missing when they can't. A room created while something was missing,
     * and a search begun then, start by themselves when it goes back to [LinkStatus.READY].
     */
    public val status: StateFlow<LinkStatus> = link.status

    /** Reads [status] again. Call it after the user answers a permission request, and when the app comes back. */
    public fun refreshStatus() {
        link.refreshStatus()
    }

    /**
     * The rooms around, kept up to date while collected. This phone only looks for them while somebody collects, and
     * looks once however many do: who starts later gets at once the rooms found so far, and the search goes on until
     * the last one stops. It never ends by itself.
     *
     * The search waits while a call to [join] does, and the list stays as it was: a phone that looks for others while
     * it connects may not get through. Then it looks anew, starting with no room.
     */
    public val nearby: Flow<List<FoundRoom>> = roomsAround()

    /**
     * One search for everyone who collects. A search of their own for each would end the one of the others when it
     * stopped, and a radio asked to look while it is looking finds nothing a second time. The list found is forgotten
     * when nobody looks: the next search starts with no room, and not with the ones of the search before.
     *
     * A function, so that `link` and `scope` are the ones of this class. Where a property is given its value they are
     * the ones this class was made with: a link that starts nothing again, and a scope that may have several threads.
     */
    private fun roomsAround(): Flow<List<FoundRoom>> {
        val whileSomebodyLooks = SharingStarted.WhileSubscribed(replayExpiration = Duration.ZERO)
        return search().shareIn(scope, whileSomebodyLooks, replay = 1)
    }

    private fun search(): Flow<List<FoundRoom>> = channelFlow<List<FoundRoom>> {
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
        try {
            // A search begun in the middle of a call to join starts when that call ends.
            isJoining().dropWhile { it }.collect { isJoining ->
                if (isJoining) {
                    link.stopDiscovery()
                } else {
                    // Nobody tells of the rooms that closed while this phone wasn't looking.
                    rooms.clear()
                    send(emptyList())
                    link.startDiscovery()
                }
            }
        } finally {
            link.stopDiscovery()
        }
    }.distinctUntilChanged()

    private fun isJoining(): Flow<Boolean> = callsToJoin.map { it > 0 }.distinctUntilChanged()

    /**
     * Opens a room that the phones around find as [name], with this phone as its host. It behaves as a room of
     * version 0.1.0 of the library did, except that a guest who leaves is off the list of members at once.
     *
     * @param maxMembers How many fit in the room, the host included: from 2 to 48.
     * @throws IllegalArgumentException if [name] is blank, [maxMembers] is out of that range, or [me] is not a
     * [Profile] a room takes.
     * @throws IllegalStateException if this phone is in a room, or joining one: it is in one at a time.
     */
    public fun create(
        name: String,
        me: Profile,
        maxMembers: Int,
    ): HostedRoom = create(name, me, maxMembers, RoomRules())

    /**
     * Opens a room that the phones around find as [name], with this phone as its host, which behaves as [rules] say.
     *
     * @param maxMembers How many fit in the room, the host included: from 2 to 48.
     * @throws IllegalArgumentException if [name] is blank, [maxMembers] is out of that range, or [me] is not a
     * [Profile] a room takes.
     * @throws IllegalStateException if this phone is in a room, or joining one: it is in one at a time.
     */
    public fun create(
        name: String,
        me: Profile,
        maxMembers: Int,
        rules: RoomRules,
    ): HostedRoom {
        requireAName(name)
        require(maxMembers in MIN_MEMBERS..MAX_ROOM_MEMBERS) {
            "A room has room for $MIN_MEMBERS to $MAX_ROOM_MEMBERS members, not $maxMembers"
        }
        requireFitsInARoom(me)
        val session = HostSession(link, scope, name, Door(me, maxMembers, appVersion, rules))
        takeThePhone(session)
        session.start()
        return session
    }

    /**
     * Asks the host of [room] to let this phone in, and waits for its answer. A host that takes too long counts as
     * [JoinRefusal.UNREACHABLE]. Cancelling the call stops trying; a member who was coming back after a drop keeps
     * their seat.
     *
     * @throws IllegalArgumentException if [me] is not a [Profile] a room takes, which no host would answer, or has no
     * [Profile.key].
     * @throws IllegalStateException if this phone is in a room, or joining one: it is in one at a time.
     */
    public suspend fun join(
        room: FoundRoom,
        me: Profile,
    ): JoinResult = join(room, me, JoinOptions())

    /**
     * Asks the host of [room] to let this phone in with what [options] bring, and waits for its answer, as the call
     * without them does.
     *
     * @throws IllegalArgumentException if [me] is not a [Profile] a room takes, which no host would answer, or has no
     * [Profile.key].
     * @throws IllegalStateException if this phone is in a room, or joining one: it is in one at a time.
     */
    public suspend fun join(
        room: FoundRoom,
        me: Profile,
        options: JoinOptions,
    ): JoinResult {
        requireFitsInARoom(me)
        requireAKey(me)
        val session = GuestSession(link, scope, room, me, appVersion, options)
        takeThePhone(session)
        var answer: JoinResult? = null
        // Before the session starts, so that the search has stopped by the time it connects.
        callsToJoin.update { it + 1 }
        try {
            session.start()
            answer = withTimeoutOrNull(JOIN_TIMEOUT) { session.awaitAnswer() }
        } finally {
            // Nobody waits for the answer any more, so this phone must not stay in the room.
            if (answer == null) session.giveUp()
            callsToJoin.update { it - 1 }
        }
        return answer ?: JoinResult.Refused(JoinRefusal.UNREACHABLE)
    }

    /** One radio is in one room: two would each take the messages of the other for its own. */
    private fun takeThePhone(session: RoomSession) {
        val previous = lastSession.value
        val isFree = previous == null || !previous.isOpen
        check(isFree && lastSession.compareAndSet(previous, session)) {
            "This phone is already in a room, or joining one: leave it, or cancel the call to join, before another"
        }
    }

    /** The dispatcher of this scope, or [whenItHasNone], made to run one thing at a time. */
    private fun CoroutineScope.oneAtATime(
        whenItHasNone: CoroutineDispatcher = Dispatchers.Default,
    ): CoroutineDispatcher {
        val dispatcher = coroutineContext[ContinuationInterceptor] as? CoroutineDispatcher ?: whenItHasNone
        return dispatcher.limitedParallelism(ONE_THREAD)
    }

    private companion object {
        const val MIN_MEMBERS = 2
        const val ONE_THREAD = 1

        /** A host still hanging up the old connection of a phone that comes back takes over ten seconds to answer. */
        val JOIN_TIMEOUT = 25.seconds
    }
}

/** A room that [NearbyRooms.nearby] found: the [name] its host gave it, and the [endpointId] of the host's phone. */
public data class FoundRoom(
    val endpointId: String,
    val name: String,
)

/** What came of [NearbyRooms.join]. */
public sealed interface JoinResult {
    /** The host let this phone in. [room] already has its members. */
    public data class Joined(
        val room: Room,
    ) : JoinResult

    /** This phone is not in the room, for [reason]. */
    public data class Refused(
        val reason: JoinRefusal,
    ) : JoinResult
}

/** Why a phone could not join a room. */
@Serializable
public enum class JoinRefusal {
    /**
     * The room already has all the members it was created for. Also for who left a room with the door closed, or
     * was let back into it, when their seat is somebody else's by now.
     */
    FULL,

    /**
     * The host closed the door, and this phone was not in the room before. Or the room asks newcomers for a code, and
     * this phone brought none or another: see [RoomRules.entryCode].
     */
    LOCKED,

    /** The host sent this member away from the room. */
    KICKED,

    /** The host has another version of the app or of this library, so they would not understand each other. */
    VERSION_MISMATCH,

    /** No answer came: the host is gone or out of reach, or it hung up. */
    UNREACHABLE,
}
