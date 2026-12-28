# How it is made

For whoever maintains the library. How to use it is in the [README](../README.md) and in the guides for
[Android](android.md) and [iOS](ios.md).

## The layers

```mermaid
flowchart TB
    app["The app"]
    subgraph common["Common code"]
        rooms["NearbyRooms · Room · HostedRoom"]
        sessions["HostSession · Door · GuestSession · Envelope"]
        nearbyLink(["NearbyLink"])
    end
    subgraph android["Android"]
        androidLink["AndroidNearbyLink"]
        play["Nearby Connections, in Google Play services"]
    end
    subgraph ios["iOS"]
        iosLink["IosNearbyLink"]
        radio(["NearbyRadio"])
        anyRadio["nearby-rooms-ios-radio, or a radio of the app's"]
        googlePackage["Nearby Connections, Google's Swift package"]
    end
    memory["InMemoryNetwork, for tests"]
    app --> rooms --> sessions --> nearbyLink
    nearbyLink -.-> androidLink --> play
    nearbyLink -.-> iosLink --> radio -.-> anyRadio --> googlePackage
    nearbyLink -.-> memory
```

- **A room is common code.** Who gets in, who is in, who gets each message and when a phone counts as gone are decided
  in `HostSession` and `GuestSession`, and tested with `InMemoryNetwork`. The host keeps who has a seat, and what to
  answer a phone that asks for one, in its `Door`, which talks to no phone and counts its `Connections`. The
  `RoomRules` a room was created with go there, and nowhere else: no guest ever gets them.
- **A `NearbyLink` only moves bytes** between this phone and the ones it names by their endpoint: it advertises, looks
  for others, connects, sends and hangs up. No call waits: what comes of it arrives later as a `LinkEvent`.
- **Google's part is the radio**: finding the phones, the connection, and the choice between Bluetooth and Wi-Fi.
  Nothing of Google's is in the common code, and on iOS nothing of it is in `nearby-rooms` at all.
- **On both platforms the link decides**: whom to accept, the status and the permission. A radio only passes on, so
  the tests give the link one of their own: `AndroidNearbyLinkTest` and `IosNearbyLinkTest`. What makes the calls
  to Google is tried only between real phones.
- **On Android the radio is inside**: `PlayServicesRadio`, which an app never sees. On iOS `NearbyRadio` is public,
  and where `nearby-rooms` ends.
- **On Android the radio is inside**: `PlayServicesRadio`, which an app never sees. On iOS `NearbyRadio` is public,
  and where `nearby-rooms` ends.
- **On the JVM there is only the common code**, with no link but the ones of `InMemoryNetwork`. It is there for the
  tests of apps whose shared code compiles for the JVM too. The sample is not built for it.
- **The radio is the one of `nearby-rooms-ios-radio`, unless the app writes its own.** It is in Kotlin, calls the
  Objective-C layer under Google's Swift ([why](adr/0002-ios-radio-over-googles-objective-c.md)) and is a module of
  its own ([why](adr/0003-the-radio-of-ios-is-a-module-of-its-own.md)).

## One room, one queue

A room on a phone is a `RoomSession`. The events of the link and the calls of the app go through one queue and are
handled one at a time, so the state of a room needs no lock. Its members are a `StateFlow`. Its messages are a channel:
each one goes to a single collector.

The rooms of a phone share its radio, one after another, so their queues run on a view of the app's dispatcher that
does one thing at a time. What a room does on leaving comes before what the next one does on starting, also when the
app gives a scope with several threads. `AnyScopeTest` holds it.

A room that closes drops its queue, with whatever was still waiting in it, and ends everything it had running: the
phone may be in another room by then. `ClosedRoomTest` holds it.

## Getting in

Every phone talks to the host, and to nobody else.

```mermaid
sequenceDiagram
    participant G as Guest
    participant H as Host
    participant O as The other guests
    H->>H: advertises the name of the room
    G->>H: connects
    G->>H: hello (protocol, appVersion, profile, entryCode)
    alt there is a seat
        H->>G: welcome (members)
        H->>O: members
    else there isn't
        H->>G: refused (reason)
        H->>G: hangs up, two seconds later
    end
```

The host answers the first of these that holds:

1. Another version of the library or of the app: `VERSION_MISMATCH`.
2. A member who was sent away: `KICKED`.
3. Somebody whose seat waits for them: that seat, whatever comes below. It is who dropped with the door closed, and
   who dropped with it open while [the rules](rooms-for-each-situation.md) make their seat wait.
4. Somebody new, when the door is closed, or the room asks for a code and `hello` brings none or another: `LOCKED`.
   Who left with the door closed is not new where those rules let them return, nor is who was sent away from behind
   it and pardoned.
5. The room is full, and no seat is waiting for who dropped with the door open: `FULL`. If one is, who comes gets
   the one that has waited longest.

And it says nothing, and hangs up, to a phone that does not behave as a guest: see
[the last section](#a-phone-that-is-not-a-friend).

A guest waits 25 seconds for the answer. With none, `join` returns `UNREACHABLE` and lets the connection go.

A radio takes a moment to hang up, and refuses another connection to the same phone meanwhile. So a phone that calls
`join` again right after a refusal, or after leaving, connects up to two seconds later.

## The way of a message

1. A guest calls `send`. A `text` goes to the host, with whom it is for, or for nobody in particular.
2. The host writes who sent it: the member whose connection it came through. So no guest writes in the name of another.
3. The host gives it to its own app if it is for it, and passes it on to each guest it is for, never back to the sender.
   Where [the rules](rooms-for-each-situation.md#whom-a-guest-reaches) say that guests reach only the host, it passes
   on nothing of theirs.

A message of the host takes the same way from step 3. Nothing says whether a message arrived. `send` refuses one of
more than 32 kilobytes with its envelope, and a phone drops one that reaches it anyway.

That limit is also why a room has 48 members at most: the list of them travels in one message, and that many fit
however long their ids and names are.

## Who is still there

The radio can take the best part of a minute to notice that a phone went out of range. So every four seconds each phone
sends a `ping` to the ones it talks to: a guest to the host, the host to every member. Anything that arrives from a
phone counts as a sign of it. One that has been silent for some twenty seconds counts as gone, and is hung up on.

- **A member who drops before the door closes** leaves the list, at once or when the time the rules give their seat is
  over. Meanwhile they are on it as not connected.
- **One who drops after** keeps their seat, marked as not connected, and comes back to it with the same `Profile.id`
  and `Profile.key`.
- **A guest who leaves** says so (`closed`, `LEFT`) and hangs up two seconds later, or as soon as the host does. They
  leave the list at once, with the door closed too. The host keeps their key if they may come back, until it is told
  to forget who left. A host with version 0.1.0 of the library doesn't read the message, and takes them for a member
  who dropped.
- **A guest who loses the host** is out of the room, with `CONNECTION_LOST`.
- **A host who leaves** tells every member (`closed`, `HOST_LEFT`), stops advertising, and hangs up two seconds later
  on whoever hasn't done it by themselves.
- **A member who is sent away** is told (`closed`, `KICKED`) and can't come back to that room, unless the host pardons
  them. Nothing tells them of that.

## What travels

Each message is a JSON object in UTF-8, and `type` says which one it is.

| `type` | Who sends it | Example |
| --- | --- | --- |
| `hello` | Guest | `{"type":"hello","protocol":2,"appVersion":3,"profile":{"id":"leo","name":"Leo","key":"…"}}` |
| `welcome` | Host | `{"type":"welcome","members":[{"id":"ana","name":"Ana","isHost":true}]}` |
| `refused` | Host | `{"type":"refused","reason":"FULL"}` |
| `members` | Host | `{"type":"members","members":[…]}` |
| `text` | Both | `{"type":"text","from":"leo","to":null,"text":"hi"}` |
| `closed` | Both | `{"type":"closed","reason":"HOST_LEFT"}` |
| `ping` | Both | `{"type":"ping"}` |

A `hello` for a room that asks for a code has one field more, `"entryCode":"…"`, which is left out when there is
none.

`EnvelopeTest` holds the JSON of each one, letter by letter: a change in Kotlin that changes what travels fails it.
Which changes are allowed, and what they cost, is in
[decision 0001](adr/0001-phones-meet-only-with-the-same-version.md).

The name of a room travels outside the messages, in what Nearby Connections advertises. Only the host ever gets a
`Profile.key`.

## A phone that is not a friend

Any phone nearby that knows the service ID can connect to a host. What keeps it from breaking a room is below.
`HostilePeerTest`, `HostileHostTest` and `EnvelopeTest` hold it. `OldPhoneTest` holds the other promise: that a phone
with version 0.1.0 of the library still shares a room with this one, as guest and as host.

- Bytes that are not one of the messages above are ignored, and so is any message but `hello` with a field too many.
- The host takes `maxMembers` connections and two more, and hangs up on the rest.
- A phone that connects and doesn't say `hello` in ten seconds is hung up on.
- One connection is one member, seated once: a second `hello` from a phone that has its seat is ignored, whatever it
  brings. So it can't take another `id`, nor change its name and make the host send the list to everyone again.
- A `hello` with the `id` of the host, or with the `id` of a member and another `key` or none, is hung up on. An
  empty `key` proves nothing, so the seat of a member who brought none is given back to nobody.
- So is one with an empty `id`, an `id` or a `key` of more than 64 characters, or a `name` of more than 40.
- A guest only believes a list of members with one host, itself in it as a guest, and nobody twice.
