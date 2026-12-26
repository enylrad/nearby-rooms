package es.enylrad.nearbyrooms

import kotlin.test.Test
import kotlin.test.assertEquals

/** The permissions each Android asks for, written by hand from the table of the guide for Android. */
class PermissionsTest {
    @Test
    fun upToAndroid11OnlyTheLocationIsAskedFor() {
        assertEquals(LOCATION, permissionsFor(ANDROID_8))
        assertEquals(LOCATION, permissionsFor(ANDROID_11))
    }

    @Test
    fun android12AsksForTheLocationAndBluetooth() {
        assertEquals(LOCATION + BLUETOOTH, permissionsFor(ANDROID_12))
        assertEquals(LOCATION + BLUETOOTH, permissionsFor(ANDROID_12L))
    }

    @Test
    fun fromAndroid13TheLocationIsNotAskedForAndWifiIs() {
        assertEquals(BLUETOOTH + WIFI, permissionsFor(ANDROID_13))
        assertEquals(BLUETOOTH + WIFI, permissionsFor(ANDROID_16))
    }

    @Test
    fun android17AlsoAsksForTheLocalNetwork() {
        assertEquals(BLUETOOTH + WIFI + "android.permission.ACCESS_LOCAL_NETWORK", permissionsFor(ANDROID_17))
    }

    private companion object {
        const val ANDROID_8 = 26
        const val ANDROID_11 = 30
        const val ANDROID_12 = 31
        const val ANDROID_12L = 32
        const val ANDROID_13 = 33
        const val ANDROID_16 = 36
        const val ANDROID_17 = 37

        val LOCATION = listOf(
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_FINE_LOCATION",
        )
        val BLUETOOTH = listOf(
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN",
        )
        val WIFI = listOf("android.permission.NEARBY_WIFI_DEVICES")
    }
}
