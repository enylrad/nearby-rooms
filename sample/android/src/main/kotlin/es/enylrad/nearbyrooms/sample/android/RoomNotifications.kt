package es.enylrad.nearbyrooms.sample.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.PendingIntentCompat
import androidx.core.content.getSystemService
import es.enylrad.nearbyrooms.sample.RoomNews

/** What the sample shows outside its screen: the room this phone is in, and what happens in it. */
internal class RoomNotifications(
    private val context: Context,
) {
    private val manager = checkNotNull(context.getSystemService<NotificationManager>())
    private var lastNewsId = FIRST_NEWS_ID

    /** While the person looks at the app its screen already says what happens, and what was told is taken away. */
    var isAppInFront = false
        set(value) {
            field = value
            if (value) for (id in FIRST_NEWS_ID..lastNewsId) manager.cancel(id)
        }

    init {
        createChannel(ROOM_CHANNEL, NotificationManager.IMPORTANCE_LOW, R.string.room_channel)
        createChannel(NEWS_CHANNEL, NotificationManager.IMPORTANCE_HIGH, R.string.news_channel)
    }

    /** The one that stays for as long as this phone is in [room], which is what Android asks of [RoomService]. */
    fun ofRoom(room: String): Notification = builder(ROOM_CHANNEL, room, context.getString(R.string.room_text))
        .setOngoing(true)
        .build()

    /**
     * Each one stays apart, with the time it came: that is what a trial with the phone locked is after. Android drops
     * them when the person did not allow them.
     */
    fun tell(news: RoomNews) {
        if (isAppInFront) return
        lastNewsId++
        manager.notify(lastNewsId, builder(NEWS_CHANNEL, news.title, news.text).setAutoCancel(true).build())
    }

    private fun builder(
        channel: String,
        title: String,
        text: String,
    ) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openTheApp())

    /** The intent of the launcher, which brings back the screen there is in place of opening another. */
    private fun openTheApp(): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntentCompat.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT, false)
    }

    private fun createChannel(
        id: String,
        importance: Int,
        name: Int,
    ) {
        manager.createNotificationChannel(NotificationChannel(id, context.getString(name), importance))
    }

    companion object {
        /** The id of [ofRoom]. The ones of the news come after it. */
        const val ROOM_ID = 1
        private const val FIRST_NEWS_ID = ROOM_ID + 1
        private const val ROOM_CHANNEL = "room"
        private const val NEWS_CHANNEL = "news"
    }
}
