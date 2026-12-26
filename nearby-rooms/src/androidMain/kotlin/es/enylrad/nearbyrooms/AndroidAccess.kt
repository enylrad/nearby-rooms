package es.enylrad.nearbyrooms

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** What the system says of the radio now: whether the app may use it, and whether it is on. */
internal fun interface AndroidAccess {
    fun status(): LinkStatus
}

/** Reads it from the phone. */
internal class SystemAccess(
    private val appContext: Context,
) : AndroidAccess {
    override fun status(): LinkStatus {
        val isMissingPermission = permissionsFor(Build.VERSION.SDK_INT).any { permission ->
            appContext.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        }
        val isBluetoothOn = appContext.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        return when {
            isMissingPermission -> LinkStatus.MISSING_PERMISSION
            !isBluetoothOn -> LinkStatus.RADIO_OFF
            else -> LinkStatus.READY
        }
    }
}

private const val ANDROID_17 = 37
private const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

/**
 * The runtime permissions a phone with the Android of [sdkVersion] asks for, all of them needed. Location is one of
 * them only up to Android 12, where a scan for phones nearby isn't allowed without it; since that version the system
 * may ignore a request for the precise location that doesn't come with the approximate one.
 */
// Lint only follows a check of the version of the phone itself, and here the version is given so that a test can say
// which. Each name is used only for the versions that know it, and is no more than a text.
@SuppressLint("InlinedApi")
internal fun permissionsFor(sdkVersion: Int): List<String> = buildList {
    if (sdkVersion <= Build.VERSION_CODES.S_V2) {
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    if (sdkVersion >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.BLUETOOTH_SCAN)
    }
    if (sdkVersion >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.NEARBY_WIFI_DEVICES)
    if (sdkVersion >= ANDROID_17) add(PERMISSION_ACCESS_LOCAL_NETWORK)
}
