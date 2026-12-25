package es.enylrad.nearbyrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** The room on the phone of its host: it does with the radio what its [door] decides. */
@OptIn(ImplementedByNearbyRooms::class)
internal class HostSession(
    link: LingeringLink,
    scope: CoroutineScope,
    override val name: String,
    private val door: Door,
) : RoomSession(link, scope),
    HostedRoom {
    override val myId = door.hostId

    override fun peers(): List<String> = door.seats.keys.toList()

    override fun onStart() {
        memberList.value = door.members
        link.startAdvertising(name)
    }

    override fun onLinkEvent(event: LinkEvent) {
        when (event) {
            is LinkEvent.Connected -> onConnected(event.endpointId)

            is LinkEvent.Received -> when (val envelope = Envelope.decode(event.bytes)) {
                is Envelope.Hello -> admit(event.endpointId, envelope)

                is Envelope.Text -> door.seats[event.endpointId]?.let { senderId ->
                    pass(envelope.copy(from = senderId))
                }

                is Envelope.Closed -> onGoodbye(event.endpointId)

                else -> Unit
            }

            is LinkEvent.Disconnected -> door.disconnect(event.endpointId)?.let { drop ->
                publish()
                drop.hold?.let(::giveUpLater)
            }

            else -> Unit
        }
    }

    override fun send(
        text: String,
        to: String?,
    ) {
        val envelope = requireFitsInAMessage(Envelope.Text(from = myId, to = to, text = text))
        post { pass(envelope) }
    }

    override fun lock() = post(door::lock)

    override fun forgetLeavers() = post(door::forgetLeavers)

    override fun kick(memberId: String) {
        require(memberId != myId) { "The host can't send itself away: leave() closes the room" }
        post { sendAway(memberId) }
    }

    override fun pardon(memberId: String) = post { door.pardon(memberId) }

    private fun sendAway(memberId: String) {
        door.kick(memberId)?.let { endpointId ->
            link.send(endpointId, Envelope.Closed(ClosedReason.KICKED).encode())
            link.disconnectSoon(endpointId)
            hangUpUnlessSeated(endpointId)
        }
        publish()
    }

    override fun leave() = postLeaving {
        link.stopAdvertising()
        val closed = Envelope.Closed(ClosedReason.HOST_LEFT).encode()
        door.seats.keys.forEach { endpointId -> link.send(endpointId, closed) }
        door.connections.endpoints.forEach(link::disconnectSoon)
        finish(ClosedReason.LEFT)
    }

    /** A phone that takes more room than it could be given is hung up on, and so is one that never says who it is. */
    private fun onConnected(endpointId: String) {
        if (door.connections.add(endpointId)) hangUpUnlessSeated(endpointId) else hangUp(endpointId)
    }

    /**
     * Nothing tells this phone that a connection it hung up on itself is gone, so whatever ends one that way goes
     * through here or through [hangUp]: a connection still counted takes the place of a phone that wants to come in.
     */
    private fun hangUpUnlessSeated(endpointId: String) {
        scope.launch {
            delay(SEATLESS_TIME)
            post { if (endpointId in door.connections && endpointId !in door.seats) hangUp(endpointId) }
        }
    }

    /**
     * Hanging up on a member who says goodbye is up to them: they may be back by the time this phone reads it, and it
     * would cut the new connection.
     */
    private fun onGoodbye(endpointId: String) {
        if (!door.leave(endpointId)) return
        publish()
        hangUpUnlessSeated(endpointId)
    }

    private fun giveUpLater(hold: Door.Hold) {
        scope.launch {
            delay(hold.time)
            post { if (door.giveUp(hold)) publish() }
        }
    }

    private fun hangUp(endpointId: String) {
        door.connections.forget(endpointId)
        link.disconnect(endpointId)
    }

    private fun admit(
        endpointId: String,
        hello: Envelope.Hello,
    ) {
        when (val answer = door.answer(endpointId, hello)) {
            Door.Answer.Ignore -> Unit

            Door.Answer.HangUp -> hangUp(endpointId)

            is Door.Answer.Refuse -> {
                link.send(endpointId, Envelope.Refused(answer.reason).encode())
                link.disconnectSoon(endpointId)
            }

            is Door.Answer.Seat -> {
                answer.oldEndpointIds.forEach(::hangUp)
                link.send(endpointId, Envelope.Welcome(door.members).encode())
                publish()
            }
        }
    }

    /** Hands a message to this phone and to the guests it is for, except the one who sent it. */
    private fun pass(text: Envelope.Text) {
        val isFromAGuest = text.from != myId
        if (isFromAGuest && (text.to == null || text.to == myId)) deliver(Message(text.from, text.text))
        // The host decides it, so no guest reaches another by writing its own messages.
        if (isFromAGuest && door.rules.guestsReach == GuestsReach.HOST_ONLY) return
        val bytes = text.encode()
        door.seats.forEach { (endpointId, memberId) ->
            if (memberId != text.from && (text.to == null || text.to == memberId)) link.send(endpointId, bytes)
        }
    }

    /** Tells this phone's app and every guest who is in the room now. */
    private fun publish() {
        memberList.value = door.members
        val bytes = Envelope.Members(door.members).encode()
        door.seats.keys.forEach { endpointId -> link.send(endpointId, bytes) }
    }

    private companion object {
        /**
         * A guest says hello as soon as it connects, and hangs up soon after its goodbye, so this is long even for a
         * slow radio.
         */
        val SEATLESS_TIME = 10.seconds
    }
}
