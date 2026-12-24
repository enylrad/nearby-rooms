package es.enylrad.nearbyrooms.iosradio

import es.enylrad.nearbyrooms.internal.gnc.GNCAdvertisingOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCBytesPayload
import es.enylrad.nearbyrooms.internal.gnc.GNCConnectionOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCCoreAdapter
import es.enylrad.nearbyrooms.internal.gnc.GNCDiscoveryOptions
import es.enylrad.nearbyrooms.internal.gnc.GNCSupportedMediums
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSSelectorFromString
import platform.darwin.NSObjectMeta

/**
 * Whether Google's library, as the app linked it, has every method the radio calls on its objects. The radio was built
 * against the headers of one commit, and the app chooses the commit it links: calling a method that is not there ends
 * the app.
 *
 * It says nothing of a method that is there and now does something else. Asking the classes wakes nothing up.
 */
@OptIn(ExperimentalForeignApi::class)
internal val isLinkedLibraryTheExpectedOne: Boolean by lazy {
    calledMethods.all { (type, selectors) ->
        selectors.all { type.instancesRespondToSelector(NSSelectorFromString(it)) }
    }
}

/** What [NearbyConnectionsRadio] calls on each class, as Objective-C names it. A call added there is added here. */
@OptIn(ExperimentalForeignApi::class)
private val calledMethods: List<Pair<NSObjectMeta, List<String>>> = listOf(
    GNCCoreAdapter to listOf(
        "startAdvertisingAsService:endpointInfo:options:delegate:withCompletionHandler:",
        "stopAdvertisingWithCompletionHandler:",
        "startDiscoveryAsService:options:delegate:withCompletionHandler:",
        "stopDiscoveryWithCompletionHandler:",
        "requestConnectionToEndpoint:endpointInfo:options:delegate:withCompletionHandler:",
        "acceptConnectionRequestFromEndpoint:delegate:withCompletionHandler:",
        "rejectConnectionRequestFromEndpoint:withCompletionHandler:",
        "sendPayload:toEndpoints:withCompletionHandler:",
        "cancelPayload:withCompletionHandler:",
        "disconnectFromEndpoint:withCompletionHandler:",
    ),
    GNCAdvertisingOptions to listOf("initWithStrategy:", "setMediums:"),
    GNCDiscoveryOptions to listOf("initWithStrategy:", "setMediums:"),
    GNCConnectionOptions to listOf("setMediums:"),
    GNCSupportedMediums to listOf(
        "initWithAllMediumsEnabled",
        "setBluetooth:",
        "setBle:",
        "setWebRTC:",
        "setWifiLAN:",
        "setWifiAware:",
        "setWifiHotspot:",
        "setWifiDirect:",
        "setAwdl:",
    ),
    GNCBytesPayload to listOf("initWithData:", "data", "identifier"),
)
