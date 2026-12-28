package es.enylrad.nearbyrooms

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope

internal class GuestSession(
    link: LingeringLink,
    scope: CoroutineScope,
    room: FoundRoom,
    me: Profile,
    appVersion: Int,
    options: JoinOptions,
) : RoomSession(link, scope, firstMembers = emptyList()) {
    private val answer = CompletableDeferred<JoinResult>()
    private val hostId = room.endpointId
    private val hello = Envelope.Hello(Envelope.PROTOCOL, appVersion, me, options.entryCode)

    override val name = room.name
    override val myId = me.id

    suspend fun awaitAnswer(): JoinResult = answer.await()

    /** Nobody until the host lets this phone in: joining has its own time limit. */
    override fun peers(): List<String> = if (answer.isCompleted) listOf(hostId) else emptyList()

    override fun onStart() = link.connect(hostId)

    override fun onLinkEvent(event: LinkEvent) {
        if (event.endpointId != hostId) return
        when (event) {
            is LinkEvent.Connected -> link.send(hostId, hello.encode())
            is LinkEvent.Received -> Envelope.decode(event.bytes)?.let(::onEnvelope)
            is LinkEvent.Disconnected -> close(ClosedReason.CONNECTION_LOST, JoinRefusal.UNREACHABLE)
            else -> Unit
        }
    }

    override fun send(
        text: String,
        to: String?,
    ) {
        val bytes = requireFitsInAMessage(Envelope.Text(from = myId, to = to, text = text)).encode()
        post { link.send(hostId, bytes) }
    }

    /** Tells the host, so that it doesn't keep the seat as it does for a phone that drops. */
    override fun leave() = postLeaving {
        link.send(hostId, Envelope.Closed(ClosedReason.LEFT).encode())
        link.disconnectSoon(hostId)
        close(ClosedReason.LEFT, JoinRefusal.UNREACHABLE)
    }

    /** Stops trying to join. It says no goodbye: a member who couldn't come back this time may still try again. */
    fun giveUp() = postLeaving {
        link.disconnect(hostId)
        close(ClosedReason.LEFT, JoinRefusal.UNREACHABLE)
    }

    private fun onEnvelope(envelope: Envelope) {
        when (envelope) {
            is Envelope.Welcome -> if (envelope.members.isMyRoom()) {
                memberList.value = envelope.members
                answer.complete(JoinResult.Joined(this))
            } else {
                link.disconnect(hostId)
                close(ClosedReason.LEFT, JoinRefusal.UNREACHABLE)
            }

            is Envelope.Members -> if (envelope.members.isMyRoom()) memberList.value = envelope.members

            is Envelope.Text -> deliver(Message(envelope.from, envelope.text))

            is Envelope.Refused -> {
                link.disconnect(hostId)
                close(ClosedReason.LEFT, envelope.reason)
            }

            is Envelope.Closed -> {
                link.disconnect(hostId)
                close(envelope.reason, JoinRefusal.UNREACHABLE)
            }

            is Envelope.Hello, is Envelope.Ping -> Unit
        }
    }

    /** Whether the list is one a host would send this phone: with one host, this phone as a guest and nobody twice. */
    private fun List<Member>.isMyRoom(): Boolean =
        count { it.isHost } == 1 && any { it.id == myId && !it.isHost } && distinctBy { it.id }.size == size

    /** Ends the session, answering [refusal] if the host hadn't let this phone in yet. */
    private fun close(
        reason: ClosedReason,
        refusal: JoinRefusal,
    ) {
        // Closed first: whoever waits for the answer may go on inside this call, and open another room there.
        finish(reason)
        answer.complete(JoinResult.Refused(refusal))
    }
}
