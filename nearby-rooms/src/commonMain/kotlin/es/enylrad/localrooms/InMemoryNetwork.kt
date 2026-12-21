package es.enylrad.localrooms

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Phones that always reach each other, for tests: each link made here sees the others at once. It is not safe to use
 * from several threads.
 */
class InMemoryNetwork {
    private val links = mutableListOf<InMemoryLink>()

    fun newLink(): NearbyLink = InMemoryLink(network = this, endpointId = "phone-${links.size + 1}").also {
        links += it
    }

    /** Cuts every connection of [link], as when its phone goes out of range. */
    fun cut(link: NearbyLink) {
        val cutLink = link as InMemoryLink
        cutLink.connections.toList().forEach { endpointId ->
            cutLink.disconnect(endpointId)
            cutLink.emit(LinkEvent.Disconnected(endpointId))
        }
    }

    /** Loses all that [link] sends and receives without telling anyone, as when its radio goes off. */
    fun mute(link: NearbyLink) {
        (link as InMemoryLink).isMuted = true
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

    override val status = MutableStateFlow(LinkStatus.READY)
    override val events = sharedEvents.asSharedFlow()

    override fun startAdvertising(name: String) {
        advertisedName = name
        network.others(this).filter { it.isDiscovering }.forEach { it.emit(LinkEvent.Found(endpointId, name)) }
    }

    override fun stopAdvertising() {
        advertisedName = null
        network.others(this).filter { it.isDiscovering }.forEach { it.emit(LinkEvent.Lost(endpointId)) }
    }

    override fun startDiscovery() {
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

    override fun stopAll() {
        stopAdvertising()
        stopDiscovery()
        connections.toList().forEach(::disconnect)
    }

    fun emit(event: LinkEvent) {
        sharedEvents.tryEmit(event)
    }
}
