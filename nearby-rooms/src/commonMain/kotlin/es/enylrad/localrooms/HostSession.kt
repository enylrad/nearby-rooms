package es.enylrad.localrooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal class HostSession(
    link: NearbyLink,
    scope: CoroutineScope,
    override val name: String,
    private val me: Profile,
    private val maxMembers: Int,
    private val appVersion: Int,
) : RoomSession(link, scope),
    HostedRoom {
    private val memberIds = mutableMapOf<String, String>()

    /** Every phone connected to this one, let into the room or not. */
    private val connectedEndpoints = mutableSetOf<String>()
    private val kickedIds = mutableSetOf<String>()
    private var isLocked = false

    override val myId = me.id

    override fun peers(): List<String> = memberIds.keys.toList()

    override fun onStart() {
        memberList.value = listOf(Member(me.id, me.name, isHost = true))
        link.startAdvertising(name)
    }

    override fun onLinkEvent(event: LinkEvent) {
        when (event) {
            is LinkEvent.Connected -> connectedEndpoints += event.endpointId

            is LinkEvent.Received -> when (val envelope = Envelope.decode(event.bytes)) {
                is Envelope.Hello -> admit(event.endpointId, envelope)

                is Envelope.Text -> memberIds[event.endpointId]?.let { senderId ->
                    pass(envelope.copy(from = senderId))
                }

                else -> Unit
            }

            is LinkEvent.Disconnected -> {
                connectedEndpoints -= event.endpointId
                val memberId = memberIds.remove(event.endpointId) ?: return
                // Before the door closes a member who drops just leaves; after, their place waits for them.
                publish(
                    if (isLocked) {
                        memberList.value.map { if (it.id == memberId) it.copy(isConnected = false) else it }
                    } else {
                        memberList.value.filterNot { it.id == memberId }
                    },
                )
            }

            else -> Unit
        }
    }

    override fun send(
        text: String,
        to: String?,
    ) = post { pass(Envelope.Text(from = myId, to = to, text = text)) }

    override fun lock() = post { isLocked = true }

    override fun kick(memberId: String) = post {
        kickedIds += memberId
        memberIds.entries.firstOrNull { it.value == memberId }?.key?.let { endpointId ->
            memberIds.remove(endpointId)
            link.send(endpointId, Envelope.Closed(ClosedReason.KICKED).encode())
            hangUpSoon(setOf(endpointId))
        }
        publish(memberList.value.filterNot { it.id == memberId })
    }

    override fun leave() = post {
        link.stopAdvertising()
        val closed = Envelope.Closed(ClosedReason.HOST_LEFT).encode()
        memberIds.keys.forEach { endpointId -> link.send(endpointId, closed) }
        hangUpSoon(connectedEndpoints.toSet())
        finish(ClosedReason.LEFT)
    }

    private fun admit(
        endpointId: String,
        hello: Envelope.Hello,
    ) {
        val profile = hello.profile
        val isReturning = memberList.value.any { it.id == profile.id }
        val refusal = when {
            hello.protocol != Envelope.PROTOCOL || hello.appVersion != appVersion -> JoinRefusal.VERSION_MISMATCH
            profile.id in kickedIds -> JoinRefusal.KICKED
            isReturning -> null
            isLocked -> JoinRefusal.LOCKED
            memberList.value.size >= maxMembers -> JoinRefusal.FULL
            else -> null
        }
        if (refusal != null) {
            link.send(endpointId, Envelope.Refused(refusal).encode())
            hangUpSoon(setOf(endpointId))
            return
        }
        // They may be back before the host notices the drop. Forgetting the old endpoint keeps its late goodbye from
        // counting as a new drop.
        memberIds.filterValues { it == profile.id }.keys.forEach { oldEndpointId ->
            memberIds.remove(oldEndpointId)
            if (oldEndpointId != endpointId) link.disconnect(oldEndpointId)
        }
        memberIds[endpointId] = profile.id
        val member = Member(profile.id, profile.name, isHost = false)
        val members = if (isReturning) {
            memberList.value.map { if (it.id == profile.id) member else it }
        } else {
            memberList.value + member
        }
        link.send(endpointId, Envelope.Welcome(members).encode())
        publish(members)
    }

    /** Hands a message to this phone and to the guests it is for, except the one who sent it. */
    private fun pass(text: Envelope.Text) {
        if (text.from != myId && (text.to == null || text.to == myId)) deliver(Message(text.from, text.text))
        val bytes = text.encode()
        memberIds.forEach { (endpointId, memberId) ->
            if (memberId != text.from && (text.to == null || text.to == memberId)) link.send(endpointId, bytes)
        }
    }

    private fun publish(members: List<Member>) {
        memberList.value = members
        val bytes = Envelope.Members(members).encode()
        memberIds.keys.forEach { endpointId -> link.send(endpointId, bytes) }
    }

    /**
     * Leaves time for the last message to arrive, then hangs up on whoever hasn't done it by themselves. Only on them:
     * by then this phone may be in another room, and a phone that hung up may be back in it.
     */
    private fun hangUpSoon(endpointIds: Set<String>) {
        // Undispatched, so that it hears every hang-up from now on.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val stillConnected = endpointIds.toMutableSet()
            withTimeoutOrNull(GOODBYE_TIME) {
                link.events.collect { event ->
                    if (event is LinkEvent.Disconnected) stillConnected -= event.endpointId
                }
            }
            stillConnected.forEach(link::disconnect)
        }
    }

    private companion object {
        val GOODBYE_TIME = 2.seconds
    }
}
