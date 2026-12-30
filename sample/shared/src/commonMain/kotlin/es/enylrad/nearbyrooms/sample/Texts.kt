package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.GuestsReach
import es.enylrad.nearbyrooms.JoinRefusal
import es.enylrad.nearbyrooms.LinkStatus
import es.enylrad.nearbyrooms.Message

/** What each answer of the library reads as. The sample speaks English only, so its texts are written here. */
internal val LinkStatus.title: String
    get() = when (this) {
        LinkStatus.READY -> "Radio ready"
        LinkStatus.MISSING_PERMISSION -> "Permission missing"
        LinkStatus.RADIO_OFF -> "Bluetooth is off"
        LinkStatus.START_FAILED -> "The radio did not start"
    }

internal val LinkStatus.advice: String
    get() = when (this) {
        LinkStatus.READY -> "Bluetooth is on and allowed."
        LinkStatus.MISSING_PERMISSION -> "Allow nearby devices, so this phone can find rooms and host them."
        LinkStatus.RADIO_OFF -> "Turn it on, then check again."
        LinkStatus.START_FAILED -> "The system refused to advertise or to look for rooms."
    }

/** What the button beside a status says: it allows what is missing, or reads the status again. */
internal val LinkStatus.remedy: String
    get() = when (this) {
        LinkStatus.READY, LinkStatus.RADIO_OFF -> "Check again"
        LinkStatus.MISSING_PERMISSION -> "Allow"
        LinkStatus.START_FAILED -> "Try again"
    }

internal val JoinRefusal.text: String
    get() = when (this) {
        JoinRefusal.FULL -> "The room is full."
        JoinRefusal.LOCKED -> "The door is closed, or the code is not the one the room asks for."
        JoinRefusal.KICKED -> "The host sent you away from that room."
        JoinRefusal.VERSION_MISMATCH -> "That phone has another version of the app or of the library."
        JoinRefusal.UNREACHABLE -> "The host did not answer."
    }

internal val ClosedReason.text: String
    get() = when (this) {
        ClosedReason.LEFT -> "You left the room."
        ClosedReason.HOST_LEFT -> "The host left, and the room closed for everyone."
        ClosedReason.KICKED -> "The host sent you away."
        ClosedReason.CONNECTION_LOST -> "The host is out of reach."
    }

/** What this phone is in a room and how the room is, under its name. A guest is not told whether the door is open. */
internal val RoomState.summary: String
    get() {
        val role = if (isHost) "You host it" else "You are a guest"
        val door = when {
            closedReason != null -> "the room is closed"
            !isHost -> null
            isLocked -> "the door is closed"
            else -> "the door is open"
        }
        return listOfNotNull(role, door).joinToString(separator = " · ")
    }

/** The name of who sent [message], as this phone knows it: one who left is on no list any more. */
internal fun RoomState.senderOf(message: Message): String =
    members.firstOrNull { it.id == message.senderId }?.name ?: "Someone who left"

internal val GuestsReach.label: String
    get() = when (this) {
        GuestsReach.EVERYONE -> "Everyone"
        GuestsReach.HOST_ONLY -> "Only the host"
    }

/** The name a room starts with in the form, which its host can change. */
internal fun roomNameOf(host: String): String = if (host.isBlank()) "Room" else "$host's room"

/** What the button that opens the form of a new room says, and the title of that form. */
internal const val CREATE_A_ROOM = "Create a room"
