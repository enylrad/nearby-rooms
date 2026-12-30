package es.enylrad.nearbyrooms.sample.ios

import es.enylrad.nearbyrooms.sample.RoomNews
import es.enylrad.nearbyrooms.sample.SampleSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import platform.Foundation.NSUUID
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

/**
 * Tells as notifications what happens in the rooms of [session]. iOS shows none while the app is in front, where its
 * screen already says it. The person is asked for them with the first room: with a no, the room goes on all the same.
 */
internal fun tellItsNews(
    session: SampleSession,
    scope: CoroutineScope,
) {
    val center = UNUserNotificationCenter.currentNotificationCenter()
    scope.launch {
        session.openRoom.filterNotNull().collect {
            val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound
            center.requestAuthorizationWithOptions(options) { _, _ -> }
        }
    }
    scope.launch {
        session.news.collect { news -> center.addNotificationRequest(requestOf(news), withCompletionHandler = null) }
    }
}

/** With no trigger, iOS shows it at once. Each has its own identifier: two with the same one would be one. */
private fun requestOf(news: RoomNews): UNNotificationRequest {
    val content = UNMutableNotificationContent().apply {
        setTitle(news.title)
        setBody(news.text)
        setSound(UNNotificationSound.defaultSound)
    }
    return UNNotificationRequest.requestWithIdentifier(NSUUID().UUIDString, content, trigger = null)
}
