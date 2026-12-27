package es.enylrad.nearbyrooms.sample

/**
 * Where a phone keeps the name its person gave it at the start, so that it is there the next time the app opens.
 * Each platform has its own place for it.
 */
interface KeptName {
    /** The name kept the last time, or null when none ever was. */
    fun read(): String?

    /** Keeps [name] in the place of the one before. */
    fun write(name: String)
}
