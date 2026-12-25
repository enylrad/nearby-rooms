# Changelog

What changes in each version for an app that uses the library. A version that breaks says what it breaks, and whether
its phones still meet the ones of the version before. Each one names the commit of
[`google/nearby`](https://github.com/google/nearby) it was tried with on iOS.

The first section can be of a version still to come: the [tags](https://github.com/enylrad/nearby-rooms/tags) say which
ones are out, and since when.

## 0.2.0

- **A guest who leaves gives up their seat**, also after the door closes: `Room.leave` takes them off the list of
  members, and they can't come back to a closed room. Before, their seat waited for them as if they had dropped. One
  who only loses the connection still keeps it.

- **Fixed: a host ran out of connections** after members came back several times from another connection, or after
  sending away phones that didn't hang up. Nobody else could join until the room was created again.
- **Fixed: a member could change their name** by saying hello again, and make the host send the list of members to
  every phone as often as they wanted. A member now changes name only by coming back.
- **Fixed: a host could send itself away** with `kick`, which left every guest with a list of members that never
  changed again. It throws `IllegalArgumentException` now.

Its phones meet the ones of 0.1.0. When the host has 0.1.0, a guest who leaves still keeps their seat.

## 0.1.0

The first version.

- **Rooms** between phones close to each other, with no internet: one phone creates a room, and the others find it and
  join. Everyone sees who is in, and sends text to all or to one member.
- **The host** can close the door and send a member away. A member who drops after the door closes keeps their seat,
  and comes back to it.
- **Android**, from Android 8: `AndroidNearbyLink`, over Google Nearby Connections.
- **iPhone and iPad**, from iOS 15: `IosNearbyLink`, over the same library, so both kinds of phone share a room. The
  app makes it with `nearbyConnectionsLink`, from a second artifact, `nearby-rooms-ios-radio`, and adds Google's Swift
  package at the commit named below, and no other. It can also give the link a `NearbyRadio` of its own.
- **Tests** with no radio: `InMemoryNetwork`.

The messages between phones are version 2 (`Envelope.PROTOCOL`).

Tried on iOS with `google/nearby` at `6d69b19feedc8111f26e1f3f12d69d15a171e50a`.
