package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.NearbyLink
import es.enylrad.nearbyrooms.NearbyRooms
import es.enylrad.nearbyrooms.Profile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

/**
 * What the sample keeps while the app lives: its rooms, and the one this phone is in. Each platform makes it once,
 * where it keeps what outlives a screen, and gives it to [App].
 *
 * @param link The radio of the platform.
 * @param me Who this phone is in a room. Its id and its key are the same every time the app opens, and its name is
 * the one to start with until the person gives another.
 * @param keptName Where the platform keeps the name the person gives.
 * @param scope One that lives as long as the app and runs on the thread that draws: the screens call into it.
 */
class SampleSession(
    link: NearbyLink,
    me: Profile,
    keptName: KeptName,
    scope: CoroutineScope,
) {
    private val rooms = NearbyRooms(link, appVersion = APP_VERSION, scope = scope)
    internal val model = SampleModel(rooms, me, keptName, scope)

    /**
     * The name of the room this phone is in, and null while it is in none. While there is one, the platform does what
     * keeps the app working once the person goes to another or locks the phone.
     */
    val openRoom: Flow<String?> get() = model.openRoom

    /** What happens in the room, as it happens: what the platform tells the person who is not looking at the app. */
    val news: SharedFlow<RoomNews> get() = model.news

    /** Reads the status of the radio again: after the answer to a permission request, and when the app comes back. */
    fun refreshStatus() = model.refreshStatus()

    private companion object {
        /** Phones only meet with the same one. The sample has had a single shape of what it says in a room. */
        const val APP_VERSION = 1
    }
}
