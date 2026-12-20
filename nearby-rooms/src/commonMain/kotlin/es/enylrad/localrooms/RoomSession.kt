package es.enylrad.localrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * One room on this phone. Link events and the calls of the app go through one queue, handled one at a time, so the
 * state of the room never needs a lock.
 */
internal abstract class RoomSession(
    protected val link: NearbyLink,
    protected val scope: CoroutineScope,
) : Room {
    private val queue = Channel<() -> Unit>(Channel.UNLIMITED)
    private val incoming = Channel<Message>(Channel.UNLIMITED)
    private val jobs = mutableListOf<Job>()
    protected val memberList = MutableStateFlow(emptyList<Member>())
    private val closed = MutableStateFlow<ClosedReason?>(null)

    override val members: StateFlow<List<Member>> = memberList.asStateFlow()
    override val messages: Flow<Message> = incoming.receiveAsFlow()
    override val closedReason: StateFlow<ClosedReason?> = closed.asStateFlow()

    fun start() {
        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            link.events.collect { event -> queue.send { onLinkEvent(event) } }
        }
        jobs += scope.launch { for (action in queue) action() }
        queue.trySend(::onStart)
    }

    protected abstract fun onStart()

    protected abstract fun onLinkEvent(event: LinkEvent)

    /** Runs [action] in the queue, after everything that came before it. */
    protected fun post(action: () -> Unit) {
        queue.trySend(action)
    }

    protected fun deliver(message: Message) {
        incoming.trySend(message)
    }

    protected fun finish(reason: ClosedReason) {
        if (closed.value != null) return
        closed.value = reason
        incoming.close()
        queue.close()
        jobs.forEach { it.cancel() }
    }
}
