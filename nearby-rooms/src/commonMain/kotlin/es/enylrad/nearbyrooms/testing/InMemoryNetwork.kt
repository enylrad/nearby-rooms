package es.enylrad.nearbyrooms.testing

import es.enylrad.nearbyrooms.LinkEvent
import es.enylrad.nearbyrooms.LinkStatus
import es.enylrad.nearbyrooms.NearbyLink
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Phones that always reach each other, for tests: each link made here sees the others at once. It is not safe to use
 * from several threads.
 *
 * What it does to a link, it only does to one of its own: any other is refused with an [IllegalArgumentException].
 */
public class InMemoryNetwork {
    private val links = mutableListOf<InMemoryLink>()

    /** A phone more in the network. Its endpoint is `phone-1` for the first link made, `phone-2` for the next. */
    public fun newLink(): NearbyLink = InMemoryLink(network = this, endpointId = "phone-${links.size + 1}").also {
        links += it
    }

    /** Cuts every connection of [link], as when its phone goes out of range. */
    public fun cut(link: NearbyLink) {
        val cutLink = own(link)
        cutLink.connections.toList().forEach { endpointId ->
            cutLink.disconnect(endpointId)
            cutLink.emit(LinkEvent.Disconnected(endpointId))
        }
    }

    /** Loses all that [link] sends and receives without telling anyone, as when its radio goes off. */
    public fun mute(link: NearbyLink) {
        own(link).isMuted = true
    }

    /** Makes [link] fail to advertise and to look for others, or work again. */
    public fun refuseStarts(
        link: NearbyLink,
        isRefusing: Boolean,
    ) {
        own(link).isRefusingStarts = isRefusing
    }

    private fun own(link: NearbyLink): InMemoryLink {
        require(link is InMemoryLink && link in links) {
            "This network did not make that link: pass one that its newLink() returned"
        }
        return link
    }

    internal fun link(endpointId: String): InMemoryLink = links.first { it.endpointId == endpointId }

    internal fun others(link: InMemoryLink): List<InMemoryLink> = links.filter { it !== link }
}

internal class InMemoryLink(
    private val network: InMemoryNetwork,
    val endpointId: String,
) : NearbyLink {
    private val sharedEvents = MutableSharedFlow<LinkEvent>(extraBufferCapacity = Channel.UNLIMITED)
    private var advertisedName: String? = null
    private var isDiscovering = false
    val connections = mutableSetOf<String>()
    var isMuted = false
    var isRefusingStarts = false

    override val status = MutableStateFlow(LinkStatus.READY)
    override val events = sharedEvents.asSharedFlow()

    override fun refreshStatus() {
        status.value = LinkStatus.READY
    }

    override fun startAdvertising(name: String) {
        if (isRefusingStarts) return failToStart()
        advertisedName = name
        network.others(this).filter { it.isDiscovering }.forEach { it.emit(LinkEvent.Found(endpointId, name)) }
    }

    override fun stopAdvertising() {
        advertisedName = null
        network.others(this).filter { it.isDiscovering }.forEach { it.emit(LinkEvent.Lost(endpointId)) }
    }

    override fun startDiscovery() {
        if (isRefusingStarts) return failToStart()
        isDiscovering = true
        network.others(this).forEach { other ->
            other.advertisedName?.let { name -> emit(LinkEvent.Found(other.endpointId, name)) }
        }
    }

    override fun stopDiscovery() {
        isDiscovering = false
    }

    override fun connect(endpointId: String) {
        val other = network.link(endpointId)
        if (other.advertisedName == null) return emit(LinkEvent.Disconnected(endpointId))
        connections += endpointId
        other.connections += this.endpointId
        emit(LinkEvent.Connected(endpointId))
        other.emit(LinkEvent.Connected(this.endpointId))
    }

    override fun send(
        endpointId: String,
        bytes: ByteArray,
    ) {
        val other = network.link(endpointId)
        if (endpointId !in connections || isMuted || other.isMuted) return
        other.emit(LinkEvent.Received(this.endpointId, bytes))
    }

    override fun disconnect(endpointId: String) {
        if (!connections.remove(endpointId)) return
        val other = network.link(endpointId)
        other.connections -= this.endpointId
        other.emit(LinkEvent.Disconnected(this.endpointId))
    }

    private fun failToStart() {
        status.value = LinkStatus.START_FAILED
    }

    fun emit(event: LinkEvent) {
        sharedEvents.tryEmit(event)
    }
}
