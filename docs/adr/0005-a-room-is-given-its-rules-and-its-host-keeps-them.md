# 0005. A room is given its rules, and its host keeps them

Date: 2026-12-25 · Status: accepted

## Context

Version 0.1.0 decided how a room behaves with one kind of app in mind: a game by turns among friends. One of those
decisions was that a guest who leaves a room with the door closed can't come back. On the first try with two phones
it was wrong for that very game, and it would be right for another: a round where leaving is giving up.

A library is used in situations its author didn't think of. Each fixed decision of this kind is a version to come, and
every one of them changing a signature would break the apps that use it.

Two things limit how a room can be made to behave differently:

- **Phones with other versions are in the room** ([0001](0001-phones-meet-only-with-the-same-version.md)). What a guest
  has to know or do differently changes what travels, and stops versions from meeting.
- **A room does its work in one queue**, which also sends the beats that say a phone is still there. What takes long
  in it makes the others think this phone is gone.

## Decision

- **A room is given its rules when it is created**, as a `RoomRules`: `create(name, me, maxMembers, rules)`. A room
  created without them behaves as one always did.
- **`RoomRules` is made with a builder**, through the function of the same name: `RoomRules { leaversMayReturn = false
  }`. It has no public constructor. A rule more is a property more, with the value that keeps a room as it was, and no
  signature changes.
- **Only the host keeps the rules.** A guest never gets them: it sees what comes of them in the messages it already
  reads. So a rule needs no change in what travels, `Envelope.PROTOCOL` stays, and it holds for a guest with any
  version.
- **What a rule needs a guest to bring is a `JoinOptions`**, given to `join` and made as `RoomRules` is. It travels
  in `hello`, as a field with a default: the one change [0001](0001-phones-meet-only-with-the-same-version.md) allows
  without a new `PROTOCOL`. The code of a room is the only one so far.
- **Rules are values**, never functions of the app: a yes or no, a time, a word. No code of an app runs in the queue of
  a room.
- **What a host decides while the room is open is a call on `HostedRoom`**, such as `lock`, `kick` and `forgetLeavers`,
  and not a rule.
- **`Room` and `HostedRoom` are implemented by the library alone.** A class of an app that implements one has to opt
  in with `ImplementedByNearbyRooms`: each version may add a call to them.
- **Some things are not rules, and won't be**: how often a phone says it is there, the longest message, the limits of
  a `Profile`, the order of the answers at the door, and that a room closes when its host leaves. They are what lets
  two versions meet, or what keeps a phone that is not a friend from breaking a room.

## Discarded alternatives

- **A parameter more on each call** (`lock(leaversMayReturn = false)`). Each one changes a signature that apps compile
  against, and from Swift a default value doesn't exist: the call stops compiling.
- **A data class with a constructor.** Adding a property changes its constructor and its `copy`, which breaks apps
  already compiled.
- **Functions the app gives the room** (`onJoinRequest = { profile -> ... }`). They would decide anything, but they
  run in the queue of the room, and a slow one stops its beats. They also can't be tested from here.
- **Named kinds of room** (`RoomRules.classroom()`). They would fix in the library what one kind of app needs, which
  is what this decision undoes. The guide shows them as examples instead.
- **Sending the rules to the guests.** It would let a guest explain a refusal better, at the price of a new version
  of what travels for every rule.

## Consequences

- A host with version 0.1.0 has no rules: its guests get the room 0.1.0 always made.
- A guest can't ask a room for its rules. An app that needs its guests to know one tells them in a message of its own.
- A rule that would need a guest to do something differently is not a rule: it waits for a new `PROTOCOL`, or is
  refused. One that only needs a guest to bring something keeps out the phones with a version that can't bring it,
  and says so where it is described.
- A fake `Room` in the tests of an app needs the opt-in, and breaks when a version adds a call. `InMemoryNetwork`
  gives real rooms with no radio.
- Each rule has its case in `OldPhoneTest`, which shows that a phone with 0.1.0 still gets in.
