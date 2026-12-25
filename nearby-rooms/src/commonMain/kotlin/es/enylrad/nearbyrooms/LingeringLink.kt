package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * A [link] that can hang up on a phone some time after sending it a last message. Hanging up at once could lose that
 * message. The time outlives the room it was sent from, so every room of this phone shares one of these: by then this
 * phone may be in another.
 */
internal class LingeringLink(
    private val link: NearbyLink,
    private val scope: CoroutineScope,
) : NearbyLink by link {
    private val pendingEndpoints = MutableStateFlow(emptySet<String>())

    /** Connects anew, also to a phone this one was about to hang up on: it may be back in the room it has just left. */
    override fun connect(endpointId: String) {
        hangUpIfPending(endpointId)
        link.connect(endpointId)
    }

    /** Hangs up on [endpointId] in a while, unless it does it first: it may be back by then. */
    fun disconnectSoon(endpointId: String) {
        pendingEndpoints.update { it + endpointId }
        // Undispatched, so that it hears a hang-up from now on.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(GOODBYE_TIME) {
                link.events.first { it is LinkEvent.Disconnected && it.endpointId == endpointId }
                pendingEndpoints.update { it - endpointId }
            }
            hangUpIfPending(endpointId)
        }
    }

    private fun hangUpIfPending(endpointId: String) {
        val wasPending = endpointId in pendingEndpoints.getAndUpdate { it - endpointId }
        if (wasPending) link.disconnect(endpointId)
    }

    private companion object {
        val GOODBYE_TIME = 2.seconds
    }
}
