package es.enylrad.nearbyrooms.sample.ios

import androidx.compose.ui.window.ComposeUIViewController
import es.enylrad.nearbyrooms.IosNearbyLink
import es.enylrad.nearbyrooms.iosradio.nearbyConnectionsLink
import es.enylrad.nearbyrooms.sample.App
import es.enylrad.nearbyrooms.sample.SampleSession
import kotlinx.coroutines.MainScope
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIViewController

/** Kept while the app lives. Made when the first screen asks for it, which is on the main thread, as the link needs. */
private val session: SampleSession by lazy {
    val appScope = MainScope()
    SampleSession(nearbyConnectionsLink(serviceId()), keptProfile(), NameOnDevice, appScope).also { made ->
        refreshOnReturn(made)
        tellItsNews(made, appScope)
    }
}

/** The only screen of iOS: everything in it is drawn by the shared code. Xcode's side of the app shows it. */
fun mainViewController(): UIViewController = ComposeUIViewController {
    App(session, onAllow = { IosNearbyLink.requestPermission { session.refreshStatus() } })
}

/** The identifier of the app, as on Android: the two have the same one, and that is why their rooms meet. */
private fun serviceId(): String = checkNotNull(NSBundle.mainBundle.bundleIdentifier) { "An app has an identifier" }

/** While the app was behind, the person may have turned Bluetooth on or allowed the app in its settings. */
private fun refreshOnReturn(session: SampleSession) {
    // Nobody stops listening: the session lives as long as the app.
    NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationDidBecomeActiveNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) { session.refreshStatus() }
}
