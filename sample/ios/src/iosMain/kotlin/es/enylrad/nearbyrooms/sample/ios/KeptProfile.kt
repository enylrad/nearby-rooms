package es.enylrad.nearbyrooms.sample.ios

import es.enylrad.nearbyrooms.Profile
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIDevice

private const val ID = "id"
private const val KEY = "key"

/**
 * Who this device is in a room. Its id and its key are made up the first time and kept, since a room gives a seat back
 * only to the same ones. It starts with the name of the model, and not with the one its owner gave it, which may say
 * who they are.
 */
internal fun keptProfile(): Profile = Profile(id = kept(ID), name = UIDevice.currentDevice.model, key = kept(KEY))

private fun kept(name: String): String {
    val defaults = NSUserDefaults.standardUserDefaults
    return defaults.stringForKey(name) ?: NSUUID().UUIDString.also { defaults.setObject(it, forKey = name) }
}
