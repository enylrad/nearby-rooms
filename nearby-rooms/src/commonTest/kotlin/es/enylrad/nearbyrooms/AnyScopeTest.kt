package es.enylrad.nearbyrooms

import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** The scope is the app's: whatever runs its coroutines, a room does what it is asked in the order it was asked. */
class AnyScopeTest {
    private val network = InMemoryNetwork()
    private val ana = Profile(id = "ana", name = "Ana")

    @Test
    fun aRoomCreatedRightAfterLeavingAnotherIsFound() = runTest {
        val racingThreads = LastFirstDispatcher()
        val appScope = CoroutineScope(racingThreads)
        val rooms = NearbyRooms(network.newLink(), APP_VERSION, appScope)
        val first = rooms.create(name = "First", me = ana, maxMembers = 4)
        racingThreads.runAll()

        first.leave()
        rooms.create(name = "Second", me = ana, maxMembers = 4)
        racingThreads.runAll()

        val seeker = NearbyRooms(network.newLink(), APP_VERSION, backgroundScope)
        val found = withTimeoutOrNull(LONG_ENOUGH_TO_FIND) { seeker.nearby.first { it.isNotEmpty() } }
        assertEquals(listOf("Second"), found?.map { it.name })
        appScope.cancel()
    }

    /**
     * Runs last what it was given first, as two threads can: the one that takes what a room does on leaving may get to
     * it after the one that starts the next room.
     */
    private class LastFirstDispatcher : CoroutineDispatcher() {
        private val waiting = mutableListOf<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            waiting += block
        }

        fun runAll() {
            while (waiting.isNotEmpty()) waiting.removeAt(waiting.lastIndex).run()
        }
    }

    private companion object {
        const val APP_VERSION = 7
        val LONG_ENOUGH_TO_FIND = 1.seconds
    }
}
