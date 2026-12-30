package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.NearbyLink
import es.enylrad.nearbyrooms.NearbyRooms
import es.enylrad.nearbyrooms.Profile
import es.enylrad.nearbyrooms.testing.InMemoryNetwork
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

/** A test with [Phones] that always reach each other. */
internal fun phonesTest(body: Phones.() -> Unit): TestResult = runTest { Phones(this).body() }

/** The phones of one test, each with the sample on it, and the [network] they are in. */
internal class Phones(
    private val scope: TestScope,
) {
    val network = InMemoryNetwork()

    /** Lets every phone do what it was asked and hear what the others did. */
    fun runCurrent() {
        scope.runCurrent()
    }

    /**
     * A phone whose person is [name], with the id that name gives in small letters, already looking for rooms. Two
     * that share [keptName] are the same phone, with the app opened twice.
     */
    fun phone(
        name: String,
        link: NearbyLink = network.newLink(),
        keptName: KeptName = NameInMemory(),
    ): SampleModel {
        val me = Profile(id = name.lowercase(), name = name, key = "only the phone of $name knows")
        val rooms = NearbyRooms(link, APP_VERSION, scope.backgroundScope)
        return SampleModel(rooms, me, keptName, scope.backgroundScope).also { runCurrent() }
    }

    /** A phone that hosts the room of [draft]. */
    fun hosting(
        draft: RoomDraft,
        name: String = "Ana",
    ): SampleModel = phone(name).also { host ->
        host.create(draft)
        runCurrent()
    }

    /** A phone that is already in the only room it finds. */
    fun guest(
        name: String,
        link: NearbyLink = network.newLink(),
    ): SampleModel = phone(name, link).also { joinTheRoomAround(it) }

    /** Asks to come into the only room [model] finds, and waits for the answer. */
    fun joinTheRoomAround(
        model: SampleModel,
        entryCode: String = "",
    ) {
        model.join(model.state.value.nearby.single(), entryCode)
        scope.advanceTimeBy(ANSWER_TIME)
        runCurrent()
    }

    /** Everything [flow] says from now on, in a list that grows as it says it. */
    fun <T> heardFrom(flow: Flow<T>): List<T> {
        val heard = mutableListOf<T>()
        scope.backgroundScope.launch { flow.collect { heard += it } }
        runCurrent()
        return heard
    }

    private companion object {
        const val APP_VERSION = 1

        /** An answer comes at once, or some two seconds later for a phone that has just hung up on the same host. */
        val ANSWER_TIME = 3.seconds
    }
}

/** Keeps a name as a phone does, for as long as the test. */
internal class NameInMemory : KeptName {
    private var kept: String? = null

    override fun read(): String? = kept

    override fun write(name: String) {
        kept = name
    }
}

/** The room this phone is in, which it has to be in. */
internal fun SampleModel.inRoom(): RoomModel = assertNotNull(room.value, "This phone is in no room")

/** What the room this phone is in shows, or null when it is in none. */
internal val SampleModel.shownRoom: RoomState? get() = room.value?.state?.value
