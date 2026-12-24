import Foundation
import NearbyConnections
import NearbyCoreAdapter
// The framework that the Kotlin code of the app is built into: change it to the name of yours.
import Shared

/// Google Nearby Connections under the rooms of nearby-rooms: the `NearbyRadio` that `IosNearbyLink` works through.
/// It decides nothing. It passes on to Google's library what the link asks for, and to `listener` what that library
/// says, on the main queue.
///
/// An example to copy into the target of the app, as `docs/ios.md` tells. Nothing in this repository compiles it.
///
/// `NearbyRadio` and `NearbyRadioListener` have those names when the framework exports nearby-rooms. Otherwise Kotlin
/// puts a prefix before them: write them as the header of the framework does.
final class GoogleNearbyRadio: NearbyRadio {
    var listener: NearbyRadioListener?

    private let serviceId: String

    /// Made when the radio is first used, and not before: making them is what brings up the system's questions about
    /// Bluetooth and the local network, which belong to the moment the user opens a room.
    private lazy var connectionManager: ConnectionManager = {
        let manager = ConnectionManager(serviceID: serviceId, strategy: .star)
        manager.delegate = self
        return manager
    }()

    private lazy var advertiser: Advertiser = {
        let advertiser = Advertiser(connectionManager: connectionManager)
        advertiser.delegate = self
        return advertiser
    }()

    private lazy var discoverer: Discoverer = {
        let discoverer = Discoverer(connectionManager: connectionManager)
        discoverer.delegate = self
        return discoverer
    }()

    private var isUsed = false

    /// `serviceId` keeps apart the rooms of different apps, and has to be the one the Android app uses. Each one
    /// needs its Bonjour type in `Info.plist`, as `docs/ios.md` says.
    init(serviceId: String) {
        self.serviceId = serviceId
    }

    func startAdvertising(name: String) {
        isUsed = true
        advertiser.startAdvertising(
            using: Data(name.utf8),
            mediums: GoogleNearbyRadio.mediums,
            completionHandler: reportStartFailure
        )
    }

    func stopAdvertising() {
        if isUsed { advertiser.stopAdvertising() }
    }

    func startDiscovery() {
        isUsed = true
        discoverer.startDiscovery(mediums: GoogleNearbyRadio.mediums, completionHandler: reportStartFailure)
    }

    func stopDiscovery() {
        if isUsed { discoverer.stopDiscovery() }
    }

    func requestConnection(endpointId: String) {
        isUsed = true
        let name = Data(GoogleNearbyRadio.connectionName.utf8)
        discoverer.requestConnection(to: endpointId, using: name, mediums: GoogleNearbyRadio.mediums) {
            [weak self] error in
            guard error != nil else { return }
            DispatchQueue.main.async { self?.listener?.onDisconnected(endpointId: endpointId) }
        }
    }

    func send(endpointId: String, data: Data) {
        guard isUsed else { return }
        _ = connectionManager.send(data, to: [endpointId])
    }

    func disconnect(endpointId: String) {
        if isUsed { connectionManager.disconnect(from: endpointId) }
    }

    private func reportStartFailure(_ error: Error?) {
        guard let error else { return }
        let code = (error as? NearbyError)?.code
        let isAlreadyRunning = code == .alreadyAdvertising || code == .alreadyDiscovering
        DispatchQueue.main.async { [weak self] in
            self?.listener?.onStartFailed(isAlreadyRunning: isAlreadyRunning)
        }
    }

    /// Bluetooth, which always reaches, and the Wi-Fi network both devices are on, which is faster. The library
    /// knows more ways, but they are for other pairs of devices: offered to an Android phone, it keeps trying to
    /// move the connection to a Wi-Fi hotspot that iOS doesn't let the app join.
    #if targetEnvironment(simulator)
    // The simulator has no Bluetooth, and the library's Bluetooth code fails its own checks there and ends the app.
    private static let mediums: Set<Medium> = [.wifiLAN]
    #else
    private static let mediums: Set<Medium> = [.ble, .wifiLAN]
    #endif

    /// Rooms name the guest themselves, so the name Nearby shows the host doesn't matter.
    private static let connectionName = "guest"
}

extension GoogleNearbyRadio: AdvertiserDelegate {
    func advertiser(
        _ advertiser: Advertiser,
        didReceiveConnectionRequestFrom endpointID: EndpointID,
        with context: Data,
        connectionRequestHandler: @escaping (Bool) -> Void
    ) {
        listener?.onConnectionRequested(endpointId: endpointID)
        connectionRequestHandler(true)
    }
}

extension GoogleNearbyRadio: DiscovererDelegate {
    func discoverer(_ discoverer: Discoverer, didFind endpointID: EndpointID, with context: Data) {
        listener?.onEndpointFound(endpointId: endpointID, name: String(decoding: context, as: UTF8.self))
    }

    func discoverer(_ discoverer: Discoverer, didLose endpointID: EndpointID) {
        listener?.onEndpointLost(endpointId: endpointID)
    }
}

extension GoogleNearbyRadio: ConnectionManagerDelegate {
    func connectionManager(
        _ connectionManager: ConnectionManager,
        didReceive verificationCode: String,
        from endpointID: EndpointID,
        verificationHandler: @escaping (Bool) -> Void
    ) {
        verificationHandler(listener?.acceptsConnection(endpointId: endpointID) ?? false)
    }

    func connectionManager(
        _ connectionManager: ConnectionManager,
        didChangeTo state: ConnectionState,
        for endpointID: EndpointID
    ) {
        switch state {
        case .connecting: break
        case .connected: listener?.onConnected(endpointId: endpointID)
        case .disconnected, .rejected: listener?.onDisconnected(endpointId: endpointID)
        }
    }

    func connectionManager(
        _ connectionManager: ConnectionManager,
        didReceive data: Data,
        withID payloadID: PayloadID,
        from endpointID: EndpointID
    ) {
        listener?.onReceived(endpointId: endpointID, bytes: data)
    }

    func connectionManager(
        _ connectionManager: ConnectionManager,
        didReceiveTransferUpdate update: TransferUpdate,
        from endpointID: EndpointID,
        forPayload payloadID: PayloadID
    ) {}

    // Rooms only talk in bytes. Anything else is not theirs, and Nearby would go on receiving it to the end.
    func connectionManager(
        _ connectionManager: ConnectionManager,
        didReceive stream: InputStream,
        withID payloadID: PayloadID,
        from endpointID: EndpointID,
        cancellationToken token: CancellationToken
    ) {
        token.cancel()
    }

    func connectionManager(
        _ connectionManager: ConnectionManager,
        didStartReceivingResourceWithID payloadID: PayloadID,
        from endpointID: EndpointID,
        at localURL: URL,
        withName name: String,
        cancellationToken token: CancellationToken
    ) {
        token.cancel()
    }
}
