package es.enylrad.nearbyrooms

/** Room for a UUID and more. A key is as long as an id at most. */
internal const val MAX_ID_LENGTH = 64

/** Longer than any app would let a player type. */
internal const val MAX_NAME_LENGTH = 40

/** A guest's app never sends more than this, and what a member is called goes to every phone on every change. */
internal fun Profile.fitsInARoom(): Boolean =
    id.length in 1..MAX_ID_LENGTH && name.length <= MAX_NAME_LENGTH && key.length <= MAX_ID_LENGTH
