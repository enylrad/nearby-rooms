package es.enylrad.nearbyrooms

/** Room for a UUID and more. A key is as long as an id at most. */
internal const val MAX_ID_LENGTH = 64

/** Longer than any app would let a player type. */
internal const val MAX_NAME_LENGTH = 40

/** A guest's app never sends more than this, and what a member is called goes to every phone on every change. */
internal fun Profile.fitsInARoom(): Boolean =
    id.length in 1..MAX_ID_LENGTH && name.length <= MAX_NAME_LENGTH && key.length <= MAX_ID_LENGTH

/**
 * Several times the longest message a room is meant for. Nearby delivers up to a megabyte, and without a limit a phone
 * would read all of it and the host would pass it on to everyone.
 */
internal const val MAX_MESSAGE_BYTES = 32 * 1024

/**
 * The most members whose list fits in one message, which is how every phone gets it. Each is counted with the longest
 * id and name there can be, written the longest way JSON has: `LimitsTest` does the sum.
 */
internal const val MAX_ROOM_MEMBERS = 48

/** Refuses a room with nothing to be found by: its name is all that the phones around see of it. */
internal fun requireAName(roomName: String) {
    require(roomName.isNotBlank()) { "A room has a name, which is how the phones around find it" }
}

/** Refuses a profile that a host would hang up on, saying what is wrong with it. */
internal fun requireFitsInARoom(profile: Profile) {
    val idLength = profile.id.length
    require(idLength in 1..MAX_ID_LENGTH) { "A profile id has 1 to $MAX_ID_LENGTH characters, not $idLength" }
    val nameLength = profile.name.length
    require(nameLength <= MAX_NAME_LENGTH) { "A profile name has $MAX_NAME_LENGTH characters at most, not $nameLength" }
    val keyLength = profile.key.length
    require(keyLength <= MAX_ID_LENGTH) { "A profile key has $MAX_ID_LENGTH characters at most, not $keyLength" }
}

/** Refuses a guest with no key: a host takes an empty one as proof of nothing, so they could never come back. */
internal fun requireAKey(guest: Profile) {
    require(guest.key.isNotEmpty()) { "A guest has a key: with none, no host gives them their seat back after a drop" }
}

/** Refuses a message that the phones it is for would not read. */
internal fun requireFitsInAMessage(text: Envelope.Text): Envelope.Text {
    val size = text.encode().size
    require(size <= MAX_MESSAGE_BYTES) { "A message and its envelope take $MAX_MESSAGE_BYTES bytes at most, not $size" }
    return text
}

/** As long as a key at most: it travels in the same message. */
internal const val MAX_ENTRY_CODE_LENGTH = MAX_ID_LENGTH

/** Refuses a code for a room that is longer than any room asks for. */
internal fun requireFitsInAHello(entryCode: String) {
    val length = entryCode.length
    require(length <= MAX_ENTRY_CODE_LENGTH) { "A code has $MAX_ENTRY_CODE_LENGTH characters at most, not $length" }
}
