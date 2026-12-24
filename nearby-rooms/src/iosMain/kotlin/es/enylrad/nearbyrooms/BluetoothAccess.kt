package es.enylrad.nearbyrooms

import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationAllowedAlways
import platform.CoreBluetooth.CBManagerAuthorizationNotDetermined
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject

/** What the system says about Bluetooth, the one radio a room can't do without. */
internal interface BluetoothAccess {
    /** Called on the main queue when [status] may have changed. */
    var onChange: () -> Unit

    /** [LinkStatus.READY], [LinkStatus.MISSING_PERMISSION] or [LinkStatus.RADIO_OFF]. */
    fun status(): LinkStatus
}

/** The Bluetooth of this device. Only the main queue uses it. */
internal object SystemBluetooth : BluetoothAccess {
    override var onChange: () -> Unit = {}
    private var onAnswered: (() -> Unit)? = null

    /** Tells whether Bluetooth is on. Creating it is what makes iOS ask the user, so it waits until it may. */
    private var central: CBCentralManager? = null

    private val delegate = object : NSObject(), CBCentralManagerDelegateProtocol {
        override fun centralManagerDidUpdateState(central: CBCentralManager) {
            onAnswered?.invoke()
            onAnswered = null
            onChange()
        }
    }

    override fun status(): LinkStatus {
        val isAllowed = CBManager.authorization == CBManagerAuthorizationAllowedAlways
        val state = (if (isAllowed) watchedCentral() else central)?.state
        return when {
            // No Bluetooth at all, as in the simulator: the rooms go by Wi-Fi alone, which asks for nothing here.
            state == CBManagerStateUnsupported -> LinkStatus.READY

            !isAllowed -> LinkStatus.MISSING_PERMISSION

            state == CBManagerStatePoweredOff -> LinkStatus.RADIO_OFF

            else -> LinkStatus.READY
        }
    }

    fun request(onAnswered: () -> Unit) {
        val isAsking = this.onAnswered != null
        val isFirstTime = CBManager.authorization == CBManagerAuthorizationNotDetermined && central == null
        when {
            // A second press while the system is still asking waits for the same answer.
            isAsking || isFirstTime -> {
                this.onAnswered = onAnswered
                watchedCentral()
            }

            status() == LinkStatus.MISSING_PERMISSION -> {
                openAppSettings()
                onAnswered()
            }

            else -> onAnswered()
        }
    }

    private fun watchedCentral(): CBCentralManager = central ?: CBCentralManager(
        delegate = delegate,
        queue = null,
        // The room's own screen says that Bluetooth is off, so the system doesn't have to.
        options = mapOf(CBCentralManagerOptionShowPowerAlertKey to false),
    ).also { central = it }

    private fun openAppSettings() {
        val settings = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(settings, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}
