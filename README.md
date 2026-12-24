# nearby-rooms

Rooms between phones close to each other, with no internet: a Kotlin Multiplatform library for Android and iOS. It
doesn't know about any game, so any app can use it.

**It is in alpha.** Its first version is being prepared and isn't on Maven Central yet. Until `1.0.0`, the API can
change from one version to the next, and so can what phones say to each other.

```kotlin
val rooms = NearbyRooms(link, appVersion = 3, scope)

// One phone creates the room.
val room = rooms.create(name = "Ana's room", me = Profile(id = myId, name = "Ana"), maxMembers = 4)

// The others find it and join.
rooms.nearby.collect { openRooms -> /* show them */ }
when (val result = rooms.join(openRooms.first(), me = Profile(id = myId, name = "Leo"))) {
    is JoinResult.Joined -> result.room
    is JoinResult.Refused -> result.reason // FULL, LOCKED, KICKED, VERSION_MISMATCH, UNREACHABLE
}

// Everyone, host or guest.
room.members        // who is in, and who has dropped
room.messages       // what arrives, with its sender
room.send(text)     // to everyone, or to one member with `to`
room.leave()

// Only the host.
room.lock()         // closes the door: only members already in can come back
room.kick(memberId)
```

- Every phone talks to the host, which passes the messages on.
- Keep the same `Profile.id` between sessions: a member who drops after the door closes keeps their place and comes
  back with it.
- Only apps with the same `appVersion` meet, so they all understand the same messages.
- Messages are text: send JSON, for example. Keep them small, because over Bluetooth alone only a few kilobytes a
  second get through.

On Android the radio is `AndroidNearbyLink`, over Google Nearby Connections:

```kotlin
val link = AndroidNearbyLink(context, serviceId = context.packageName)
// Ask for AndroidNearbyLink.requiredPermissions() first; up to Android 12, location is among them.
// Call link.refreshStatus() when the app comes back to the front.
```

The [guide for Android](docs/android.md) has the permissions, what the library adds to the manifest of the app, and
what to do when the app uses the location itself.

On iPhone and iPad it is `IosNearbyLink`, over the same library, so both kinds of phone share a room:

```kotlin
val link = IosNearbyLink(radio) // radio: a NearbyRadio, which the app writes in Swift
// Call IosNearbyLink.requestPermission { link.refreshStatus() } first: it asks for Bluetooth.
```

- Google Nearby Connections for iOS is a Swift package, which Kotlin can't call. The app adds it, and its
  `NearbyRadio` only passes the calls on to it and the events back: every decision stays in `IosNearbyLink`.
- Give the radio the service ID the Android app uses, and declare in `Info.plist` what the system asks for:
  `NSBluetoothAlwaysUsageDescription`, `NSLocalNetworkUsageDescription`, and under `NSBonjourServices` the type that
  comes from the service ID: `_`, the first six bytes of its SHA-256 as upper-case hexadecimal, and `._tcp`.
- With an Android phone it goes by Bluetooth, or by Wi-Fi when both are on the same network.

The [guide for iOS](docs/ios.md) goes step by step, with the radio to copy and what is known to fail.

`NearbyLink` is the radio, one for each platform. `InMemoryNetwork`, in the package `es.enylrad.nearbyrooms.testing`,
gives links that always reach each other, for tests.

## What it needs, and what it brings

- An app built with Kotlin 2.4.20 or later.
- Android 8 (API 26) or later, in an app that compiles against Android 12 (API 31) or later. The Android code is built
  for JVM 11.
- `kotlinx-coroutines-core` and `kotlinx-serialization-core` come with it, because their types are in its API: an
  app that declares them too ends up with the higher version of the two.
- Nothing else does. To read or write a `Profile` or a `Member` in your own messages, add `kotlinx-serialization-json`
  to your app.

## License

[Apache License 2.0](LICENSE).
