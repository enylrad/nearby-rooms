package es.enylrad.nearbyrooms.sample.android

import android.app.Service
import android.content.Intent
import android.os.IBinder
import es.enylrad.nearbyrooms.sample.android.RoomNotifications.Companion.ROOM_ID
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the app working while this phone is in a room. Without it Android stops an app some seconds after it goes
 * behind, and the others see its phone drop. It holds no room: it only lasts as long as the one the session is in.
 */
class RoomService : Service() {
    private val scope = MainScope()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val sample = application as SampleApplication
        scope.launch {
            sample.session.openRoom.collect { room ->
                if (room == null) stopSelf() else startForeground(ROOM_ID, sample.notifications.ofRoom(room))
            }
        }
    }

    /** Started again by itself it would find no room: the rooms end with the app. */
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int = START_NOT_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
