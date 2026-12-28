package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/**
 * One room on this phone. Link events and the calls of the app go through one queue, handled one at a time, so the
 * state of the room never needs a lock.
 *
 * [firstMembers] are who is in it before the queue has done anything: its host in the room a phone creates, so the
 * app that lists the members at once finds it there, and nobody in the room a guest is still on its way into.
 */
@OptIn(ImplementedByNearbyRooms::class)
internal abstract class RoomSession(
    protected val link: LingeringLink,
    scope: CoroutineScope,
    firstMembers: List<Member>,
) : Room {
    /** Where this room does its work: all of it ends with the room, and so does whatever was still to come. */
    protected val scope = CoroutineScope(scope.coroutineContext + Job(parent = scope.coroutineContext[Job]))
    private val queue = Channel<() -> Unit>(Channel.UNLIMITED)
    private val incoming = Channel<Message>(Channel.UNLIMITED)

    /** Beats since each phone was last heard. */
    private val silentBeats = mutableMapOf<String, Int>()
    protected val memberList = MutableStateFlow(firstMembers)
    private val closed = MutableStateFlow<ClosedReason?>(null)
    private val isLeaving = MutableStateFlow(false)

    /**
     * Whether this phone is in the room, or on its way in. No longer from the moment it is told to leave, though the
     * queue takes a while to get there: by then this phone may be in another room.
     */
    val isOpen: Boolean get() = !isLeaving.value && closed.value == null

    override val members: StateFlow<List<Member>> = memberList.asStateFlow()
    override val messages: Flow<Message> = incoming.receiveAsFlow()
    override val closedReason: StateFlow<ClosedReason?> = closed.asStateFlow()

    fun start() {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            link.events.collect { event ->
                if (event is LinkEvent.Received && event.bytes.size > MAX_MESSAGE_BYTES) return@collect
                // Never waits, and says nothing when the room has just closed: the queue is closed with it.
                queue.trySend {
                    silentBeats.remove(event.endpointId)
                    onLinkEvent(event)
                }
            }
        }
        scope.launch {
            while (true) {
                delay(BEAT_TIME)
                post(::beat)
            }
        }
        scope.launch { for (action in queue) action() }
        queue.trySend(::onStart)
    }

    /** The endpoints of the phones this one talks to. */
    protected abstract fun peers(): List<String>

    protected abstract fun onStart()

    protected abstract fun onLinkEvent(event: LinkEvent)

    /**
     * The radio can take the best part of a minute to notice that a phone went out of range, so the phones call each
     * other all the time and one that has been silent for too long counts as gone.
     */
    private fun beat() {
        peers().forEach { endpointId ->
            val beats = (silentBeats[endpointId] ?: 0) + 1
            silentBeats[endpointId] = beats
            if (beats <= MAX_SILENT_BEATS) {
                link.send(endpointId, Envelope.Ping.encode())
            } else {
                silentBeats.remove(endpointId)
                link.disconnect(endpointId)
                onLinkEvent(LinkEvent.Disconnected(endpointId))
            }
        }
    }

    /** Runs [action] in the queue, after everything that came before it. */
    protected fun post(action: () -> Unit) {
        queue.trySend(action)
    }

    /** Runs in the queue the [action] that takes this phone out of the room, which is over for it from now. */
    protected fun postLeaving(action: () -> Unit) {
        isLeaving.value = true
        post(action)
    }

    protected fun deliver(message: Message) {
        incoming.trySend(message)
    }

    protected fun finish(reason: ClosedReason) {
        if (closed.value != null) return
        closed.value = reason
        incoming.close()
        // What was asked of this room and not done yet is not done: by now this phone may be in another one.
        queue.cancel()
        scope.cancel()
    }

    private companion object {
        val BEAT_TIME = 4.seconds

        /** With Bluetooth alone, messages can stop for some six seconds without anyone having left. */
        const val MAX_SILENT_BEATS = 4
    }
}
