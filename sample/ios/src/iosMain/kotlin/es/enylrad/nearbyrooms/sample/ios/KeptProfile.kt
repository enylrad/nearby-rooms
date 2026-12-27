package es.enylrad.nearbyrooms.sample.ios

import es.enylrad.nearbyrooms.Profile
import es.enylrad.nearbyrooms.sample.KeptName
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIDevice

private const val ID = "id"
private const val KEY = "key"
private const val NAME = "name"

/**
 * Who this device is in a room. Its id and its key are made up the first time and kept, since a room gives a seat back
 * only to the same ones. Until its person gives it a name in the sample, it has the one of the model, and not the one
 * its owner gave the device, which may say who they are.
 */
internal fun keptProfile(): Profile = Profile(id = kept(ID), name = UIDevice.currentDevice.model, key = kept(KEY))

private fun kept(name: String): String {
    val defaults = NSUserDefaults.standardUserDefaults
    return defaults.stringForKey(name) ?: NSUUID().UUIDString.also { defaults.setObject(it, forKey = name) }
}

/** The name a person gave this device at the start of the sample, kept beside its id. */
internal object NameOnDevice : KeptName {
    override fun read(): String? = NSUserDefaults.standardUserDefaults.stringForKey(NAME)

    override fun write(name: String) {
        NSUserDefaults.standardUserDefaults.setObject(name, forKey = NAME)
    }
}
