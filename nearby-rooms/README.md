# localrooms

Rooms between phones close to each other, with no internet. It doesn't know about any game, so other apps can use it.

```kotlin
val rooms = LocalRooms(link, appVersion = 3, scope)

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
// Ask for AndroidNearbyLink.requiredPermissions() first; location is among them, even on Android 17.
// Call link.refreshStatus() when the app comes back to the front.
```

`NearbyLink` is the radio, one for each platform. `InMemoryNetwork` gives links that always reach each other, for
tests.
