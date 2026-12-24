# Changelog

What changes in each version for an app that uses the library. A version that breaks says what it breaks, and whether
its phones still meet the ones of the version before. Each one names the commit of
[`google/nearby`](https://github.com/google/nearby) it was tried with on iOS.

## 0.1.0 (not released yet)

The first version.

- **Rooms** between phones close to each other, with no internet: one phone creates a room, and the others find it and
  join. Everyone sees who is in, and sends text to all or to one member.
- **The host** can close the door and send a member away. A member who drops after the door closes keeps their seat,
  and comes back to it.
- **Android**, from Android 8: `AndroidNearbyLink`, over Google Nearby Connections.
- **iPhone and iPad**, from iOS 15: `IosNearbyLink`, over the same library, so both kinds of phone share a room. The
  app adds Google's Swift package and a radio in Swift, which the repository has as an example.
- **Tests** with no radio: `InMemoryNetwork`.

Not in this version yet: `nearby-rooms-ios-radio`, a radio for iOS written in Kotlin, so that an app needs no Swift
file. It is in the repository and builds, and has never run on a device.

The messages between phones are version 2 (`Envelope.PROTOCOL`).

Tried on iOS with `google/nearby` at `6d69b19feedc8111f26e1f3f12d69d15a171e50a`.
