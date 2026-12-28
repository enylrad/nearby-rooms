package es.enylrad.nearbyrooms.sample.android

import android.app.Application
import android.os.Build
import androidx.core.content.edit
import es.enylrad.nearbyrooms.AndroidNearbyLink
import es.enylrad.nearbyrooms.Profile
import es.enylrad.nearbyrooms.sample.KeptName
import es.enylrad.nearbyrooms.sample.SampleSession
import kotlinx.coroutines.MainScope
import java.util.UUID

/** Keeps the rooms of the sample while the app lives, so that turning the phone does not leave a room. */
class SampleApplication : Application() {
    /** Made when the first screen asks for it: an app has no context before that. */
    val session: SampleSession by lazy {
        SampleSession(AndroidNearbyLink(this, serviceId = packageName), keptProfile(), keptName(), MainScope())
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
