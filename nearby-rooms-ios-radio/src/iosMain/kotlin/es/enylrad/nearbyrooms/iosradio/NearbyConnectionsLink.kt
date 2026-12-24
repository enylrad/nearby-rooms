package es.enylrad.nearbyrooms.iosradio

import es.enylrad.nearbyrooms.IosNearbyLink

/**
 * The link of iPhone and iPad over Google Nearby Connections, ready for `NearbyRooms`. Its radio is written in Kotlin,
 * so the app adds no Swift file: it still adds Google's package to its Xcode project, at the commit this version was
 * built for.
 *
 * [serviceId] keeps apart the rooms of different apps, and has to be the one the Android app gives
 * `AndroidNearbyLink`. Each one needs its Bonjour type in `Info.plist`.
 *
 * Call it on the main thread, and once: Google's library is one for the whole app, and every link made here would work
 * through it.
 */
public fun nearbyConnectionsLink(serviceId: String): IosNearbyLink = IosNearbyLink(NearbyConnectionsRadio(serviceId))
