package es.enylrad.nearbyrooms.sample.android

import android.app.Application
import android.os.Build
import androidx.core.content.edit
import es.enylrad.nearbyrooms.AndroidNearbyLink
import es.enylrad.nearbyrooms.Profile
import es.enylrad.nearbyrooms.sample.KeptName
import es.enylrad.nearbyrooms.sample.SampleSession
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.util.UUID

/** Keeps the rooms of the sample while the app lives, so that turning the phone does not leave a room. */
class SampleApplication : Application() {
    private val appScope = MainScope()

    /** Made when the first screen asks for it: an app has no context before that. */
    val session: SampleSession by lazy {
        val link = AndroidNearbyLink(this, serviceId = packageName)
        SampleSession(link, keptProfile(), keptName(), appScope).also(::tellItsNews)
    }

    /** Made as late as [session], and for the same reason. */
    internal val notifications by lazy { RoomNotifications(this) }

    /** Here and not in [RoomService], which stops with the room and could not tell that it closed. */
    private fun tellItsNews(session: SampleSession) {
        appScope.launch { session.news.collect(notifications::tell) }
    }

    /**
     * Who this phone is in a room. Its id and its key are made up the first time and kept, since a room gives a seat
     * back only to the same ones. Until its person gives it a name, it has the one of the model of the phone, which
     * tells phones apart on a table.
     */
    private fun keptProfile(): Profile {
        val kept = getSharedPreferences(PROFILE_FILE, MODE_PRIVATE)
        val id = kept.getString(ID, null) ?: UUID.randomUUID().toString()
        val key = kept.getString(KEY, null) ?: UUID.randomUUID().toString()
        kept.edit {
            putString(ID, id)
            putString(KEY, key)
        }
        return Profile(id = id, name = Build.MODEL, key = key)
    }

    /** The name a person gave this phone at the start, kept beside its id. */
    private fun keptName(): KeptName = object : KeptName {
        private val kept = getSharedPreferences(PROFILE_FILE, MODE_PRIVATE)

        override fun read(): String? = kept.getString(NAME, null)

        override fun write(name: String) = kept.edit { putString(NAME, name) }
    }

    private companion object {
        const val PROFILE_FILE = "profile"
        const val ID = "id"
        const val KEY = "key"
        const val NAME = "name"
    }
}
