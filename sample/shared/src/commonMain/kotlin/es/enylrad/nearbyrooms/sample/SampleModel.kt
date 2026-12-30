package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.FoundRoom
import es.enylrad.nearbyrooms.JoinOptions
import es.enylrad.nearbyrooms.JoinResult
import es.enylrad.nearbyrooms.NearbyRooms
import es.enylrad.nearbyrooms.Profile
import es.enylrad.nearbyrooms.Room
import es.enylrad.nearbyrooms.RoomRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/** What a person asks for at the start of the sample. */
internal interface StartActions {
    /** Reads the status of the radio again: after the answer to a permission request, and when the app comes back. */
    fun refreshStatus()

    /** The name the others will see this phone by, in the next room it creates or joins. It is kept. */
    fun rename(name: String)

    /** Opens the room of [draft] with this phone as its host, or says in [SampleState.problem] why it can't. */
    fun create(draft: RoomDraft)

    /** Asks the host of [found] to let this phone in. Asking again while an answer is awaited does nothing. */
    fun join(
        found: FoundRoom,
        entryCode: String = "",
    )

    /** Stops waiting for the answer of the room this phone asked to come into. */
    fun cancelJoin()
}

/**
 * What the sample does with the library, with no screen: it keeps [state] and [room] up to date, and each of its
 * functions is something a person asks for. A screen shows the ones and calls the others.
 *
 * It looks for rooms whenever this phone is in none, and stops while it is in one.
 *
 * @param me Who this phone is. The [Profile.id] and the [Profile.key] are made once and kept; the name is the one to
 * start with when [keptName] has none.
 * @param keptName Where the name that [rename] gives is kept. One with nothing in it is not a name to start with.
 * @param scope Where it works. Call its functions, and the ones of [room], from the thread of this scope, which has
 * one.
 */
internal class SampleModel(
    private val rooms: NearbyRooms,
    private val me: Profile,
    private val keptName: KeptName,
    private val scope: CoroutineScope,
) : StartActions {
    private val nameToStartWith = keptName.read()?.takeUnless { it.isBlank() } ?: me.name
    private val mutableState = MutableStateFlow(SampleState(status = rooms.status.value, myName = nameToStartWith))
    val state: StateFlow<SampleState> = mutableState.asStateFlow()

    private val mutableRoom = MutableStateFlow<RoomModel?>(null)

    /** The room this phone is in, or the one it was in until [backToStart]. */
    val room: StateFlow<RoomModel?> = mutableRoom.asStateFlow()

    /** The name of the room this phone is in, and null while it is in none or in one that closed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val openRoom: Flow<String?> = room
        .flatMapLatest { it?.state ?: flowOf(null) }
        .map { state -> state?.name?.takeIf { state.closedReason == null } }
        .distinctUntilChanged()

    private val mutableNews = MutableSharedFlow<RoomNews>(extraBufferCapacity = NEWS_THAT_WAIT)

    /** What happens in the rooms this phone is in, as it happens: who listens later does not hear it. */
    val news: SharedFlow<RoomNews> = mutableNews.asSharedFlow()

    private var joining: Job? = null
    private var followingTheRoom: Job? = null

    init {
        scope.launch { rooms.status.collect { status -> mutableState.update { it.copy(status = status) } } }
        scope.launch {
            room.map { it == null }.distinctUntilChanged().collectLatest { isInNoRoom ->
                if (isInNoRoom) {
                    rooms.nearby.collect { found -> mutableState.update { it.copy(nearby = found) } }
                } else {
                    mutableState.update { it.copy(nearby = emptyList()) }
                }
            }
        }
    }

    override fun refreshStatus() {
        rooms.refreshStatus()
    }

    override fun rename(name: String) {
        mutableState.update { it.copy(myName = name) }
        keptName.write(name)
    }

    override fun create(draft: RoomDraft) {
        val created = orProblem(::tellProblem) {
            val rules = RoomRules {
                leaversMayReturn = draft.leaversMayReturn
                seatHoldWhileOpen = draft.seatHoldWhileOpen
                guestsReach = draft.guestsReach
                entryCode = draft.entryCode
            }
            rooms.create(draft.name, profile(), draft.maxMembers, rules)
        }
        created?.let(::enter)
    }

    override fun join(
        found: FoundRoom,
        entryCode: String,
    ) {
        if (joining?.isActive == true) return
        mutableState.update { it.copy(joining = found, refusal = null) }
        joining = scope.launch {
            val options = JoinOptions { this.entryCode = entryCode }
            val result = orProblem(::tellProblem) { rooms.join(found, profile(), options) }
            mutableState.update { it.copy(joining = null, refusal = (result as? JoinResult.Refused)?.reason) }
            (result as? JoinResult.Joined)?.let { enter(it.room) }
        }
    }

    override fun cancelJoin() {
        joining?.cancel()
        mutableState.update { it.copy(joining = null) }
    }

    /** Puts the room away, leaving it first when this phone is still in. */
    fun backToStart() {
        room.value?.leave()
        followingTheRoom?.cancel()
        mutableRoom.value = null
    }

    private fun enter(entered: Room) {
        val following = Job(parent = scope.coroutineContext[Job])
        followingTheRoom = following
        mutableRoom.value = RoomModel(entered, scope + following, tell = mutableNews::tryEmit)
    }

    private fun profile(): Profile = me.copy(name = state.value.myName)

    private fun tellProblem(problem: String?) {
        mutableState.update { it.copy(problem = problem) }
    }

    private companion object {
        /** More than come while a platform shows one. A room never waits for its news to be told. */
        const val NEWS_THAT_WAIT = 64
    }
}
