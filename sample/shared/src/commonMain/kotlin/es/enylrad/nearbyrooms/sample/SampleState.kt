package es.enylrad.nearbyrooms.sample

import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.FoundRoom
import es.enylrad.nearbyrooms.GuestsReach
import es.enylrad.nearbyrooms.JoinRefusal
import es.enylrad.nearbyrooms.LinkStatus
import es.enylrad.nearbyrooms.Member
import kotlin.time.Duration

/**
 * What the start of the sample shows. [nearby] is only kept up to date while this phone is in no room. [joining] is
 * the room it has asked to come into and waits for, and [refusal] what the last one it asked answered. [problem] is
 * what the library said when it refused to do the last thing it was asked, in its own words.
 */
internal data class SampleState(
    val status: LinkStatus,
    val myName: String,
    val nearby: List<FoundRoom> = emptyList(),
    val joining: FoundRoom? = null,
    val refusal: JoinRefusal? = null,
    val problem: String? = null,
)

/** What a room shows: who is in it, and why this phone no longer is once it closes. */
internal data class RoomState(
    val name: String,
    val myId: String,
    val isHost: Boolean,
    val members: List<Member>,
    val closedReason: ClosedReason? = null,
)

/** A room to create, as a person fills it in: every rule starts as in a room created without rules. */
internal data class RoomDraft(
    val name: String,
    val maxMembers: Int = USUAL_MEMBERS,
    val leaversMayReturn: Boolean = true,
    val seatHoldWhileOpen: Duration = Duration.ZERO,
    val guestsReach: GuestsReach = GuestsReach.EVERYONE,
    val entryCode: String = "",
) {
    private companion object {
        /** Enough for a table of friends, and easy to fill when trying what a full room does. */
        const val USUAL_MEMBERS = 4
    }
}
