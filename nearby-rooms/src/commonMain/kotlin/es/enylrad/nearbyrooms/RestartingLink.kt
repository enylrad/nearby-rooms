package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * A [link] that does again what it was asked to start, once the radio is ready after not having been. A radio starts
 * nothing while a permission is missing or Bluetooth is off, and says so only in its status: without this, a room
 * created then would never be found, and a search would never find, though the status went back to ready.
 */
internal class RestartingLink(
    private val link: NearbyLink,
    scope: CoroutineScope,
) : NearbyLink by link {
    /** The name this phone is to be found by, and null when it is not to be found. */
    private val advertisedName = MutableStateFlow<String?>(null)
    private val isLooking = MutableStateFlow(false)

    init {
        scope.launch {
            var wasNotReady = false
            link.status.collect { status ->
                if (status != LinkStatus.READY) {
                    wasNotReady = true
                } else if (wasNotReady) {
                    wasNotReady = false
                    startAgain()
                }
            }
        }
    }

    override fun startAdvertising(name: String) {
        advertisedName.value = name
        link.startAdvertising(name)
    }

    override fun stopAdvertising() {
        advertisedName.value = null
        link.stopAdvertising()
    }

    override fun startDiscovery() {
        isLooking.value = true
        link.startDiscovery()
    }

    override fun stopDiscovery() {
        isLooking.value = false
        link.stopDiscovery()
    }

    /** A radio that was doing it already says so, and that is no failure: see `LinkStatus.START_FAILED`. */
    private fun startAgain() {
        advertisedName.value?.let(link::startAdvertising)
        if (isLooking.value) link.startDiscovery()
    }
}
