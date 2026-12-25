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
  app adds Google's Swift package, and a radio over it: the one below, or its own in Swift, which the repository has an
  example of.
- **A radio for iOS written in Kotlin**, `nearbyConnectionsLink`, in a second artifact: `nearby-rooms-ios-radio`. With
  it the app needs no Swift file. It is for the commit of Google's package named below, and no other.
- **Tests** with no radio: `InMemoryNetwork`.

The messages between phones are version 2 (`Envelope.PROTOCOL`).

Tried on iOS with `google/nearby` at `6d69b19feedc8111f26e1f3f12d69d15a171e50a`.
