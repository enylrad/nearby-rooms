package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * A [link] that can hang up on a phone some time after sending it a last message, since hanging up at once could lose
 * that message, and that lets a connection end before it asks the same phone for another. Both times outlive the room
 * they come from, so every room of this phone shares one of these: by then this phone may be in another.
 *
 * It is used from [scope] alone, which does one thing at a time.
 */
internal class LingeringLink(
    private val link: NearbyLink,
    private val scope: CoroutineScope,
) : NearbyLink by link {
    private val pendingEndpoints = MutableStateFlow(emptySet<String>())

    /** The phones this one has just hung up on, each with the wait until it can be asked for another connection. */
    private val hangUps = mutableMapOf<String, Job>()

    /** Those of [hangUps] to connect to when their wait ends. */
    private val endpointsToConnect = mutableSetOf<String>()

    /**
     * Connects anew, also to a phone this one was about to hang up on: it may be back in the room it has just left.
     * Right after hanging up it waits a little, unless [disconnect] says before that nobody wants it any more.
     */
    override fun connect(endpointId: String) {
        hangUpIfPending(endpointId)
        if (endpointId in hangUps) endpointsToConnect += endpointId else link.connect(endpointId)
    }

    override fun disconnect(endpointId: String) {
        endpointsToConnect -= endpointId
        link.disconnect(endpointId)
        hangUps.remove(endpointId)?.cancel()
        hangUps[endpointId] = scope.launch {
            delay(HANG_UP_TIME)
            hangUps -= endpointId
            if (endpointsToConnect.remove(endpointId)) link.connect(endpointId)
        }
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
        if (wasPending) disconnect(endpointId)
    }

    private companion object {
        val GOODBYE_TIME = 2.seconds

        /**
         * Google's library takes from 0.3 to 1.3 seconds to hang up, by whichever radio it is connected, and a
         * connection asked of the same phone meanwhile fails. A [NearbyLink] doesn't tell when it is done, so this is
         * long enough for a slow one.
         */
        val HANG_UP_TIME = 2.seconds
    }
}
