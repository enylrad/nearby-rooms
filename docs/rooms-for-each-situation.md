# Rooms for each situation

A room created with `create(name, me, maxMembers)` suits a game by turns among friends. What follows is how to make it
behave for something else, and which call fits each moment. Why it is done with rules is in
[decision 0005](adr/0005-a-room-is-given-its-rules-and-its-host-keeps-them.md).

```kotlin
val rules = RoomRules {
    leaversMayReturn = false
}
val room = rooms.create(name = "Ana's room", me = me, maxMembers = 4, rules = rules)
```

Only the host has the rules. The guests need nothing, and can have any version of the library. The one exception is
a room that asks for a code, which a guest has to bring.

## The rules

| Rule | Unless said | What it changes |
| --- | --- | --- |
| `leaversMayReturn` | `true` | Whether a guest who left a room with the door closed can come back to it |
| `seatHoldWhileOpen` | no time | How long the seat of a member who drops with the door open waits for them |
| `guestsReach` | `EVERYONE` | Whether what a guest sends reaches any member, or the host alone |
| `entryCode` | none | A code that somebody new has to bring to come in |

## Who leaves, who drops, and who comes back

A guest is out of a room in two ways, and the host tells them apart:

- **They drop**: the connection is lost. With the door closed they stay on the list of members, as not connected, and
  their seat waits for them. With the door open it waits for as long as `seatHoldWhileOpen` says.
- **They leave**: the app called `leave()`. They are off the list at once, so no app waits for somebody who went on
  purpose.

With the door open, who left is simply gone, and comes in again as anybody would. So is who dropped, unless the rules
give their seat a time to wait. With the door closed:

| | `leaversMayReturn = true` | `leaversMayReturn = false` |
| --- | --- | --- |
| Who dropped | comes back | comes back |
| Who left | comes back, as who they were | is told `LOCKED` |
| Who left, after `forgetLeavers()` | is told `LOCKED` | is told `LOCKED` |
| Who was sent away with `kick` | is told `KICKED` | is told `KICKED` |
| Who was sent away, after `pardon(id)` | comes back, as who they were | comes back, as who they were |

The seat of who drops waits for them. The seat of who left, or was sent away, does not: it is free for whoever the
room lets in. Behind a closed door that is only another of them, so they come back unless the room is full by then,
and are told `FULL` if it is.

### A seat that waits with the door open

A room that never closes its door, or closes it late, loses whoever drops: a phone that falls asleep comes back as
somebody new, last on the list, and the app has to work out that it is who it was.

```kotlin
val rules = RoomRules { seatHoldWhileOpen = 2.minutes }
```

- Who drops stays on the list, as not connected, and comes back to their place in it.
- When the time is over they are off the list, and whoever comes then is new.
- **A full room doesn't turn a newcomer away while a seat waits**: they get the one that has waited longest, and its
  owner is off the list. So a seat that waits never keeps out somebody who is there.
- **Closing the door** makes the seats that are waiting then wait with no end, as behind any closed door.
- `Duration.INFINITE` is for as long as the room lasts, or until somebody needs the seat.

`pardon` undoes a `kick` made by mistake. It doesn't bring the member back, nor tell them: their app tries to join
again. With the door open they come in as anybody would.

A guest who comes back does it with the `Profile.id` and the `Profile.key` they had. A phone with version 0.1.0 of the
library says no goodbye when it leaves, so for the host it has dropped.

## Whom a guest reaches

Every message goes through the host. In a room as it comes, the host passes on to every guest what one of them sends
to all: with thirty guests, one answer is thirty messages, most of them for phones that do nothing with it.

```kotlin
val rules = RoomRules { guestsReach = GuestsReach.HOST_ONLY }
```

| A guest sends | `EVERYONE` | `HOST_ONLY` |
| --- | --- | --- |
| to all (`send(text)`) | the host and every other guest get it | only the host gets it |
| to the host (`send(text, to = hostId)`) | the host gets it | the host gets it |
| to another guest | that guest gets it | nobody gets it |

What the host sends reaches whom it is for in both. The guests still see the list of members. The host is who decides,
so a guest gets around it neither with an older version nor by writing its own messages.

## A code to come in

Two classrooms side by side, or two tables in a bar, each with its room: every phone finds both, and somebody joins
the wrong one. A room can ask newcomers for a code, which its host shows and each guest types.

```kotlin
// The host.
val room = rooms.create(name, me, maxMembers = 30, rules = RoomRules { entryCode = "blue fox" })

// A guest.
rooms.join(found, me, JoinOptions { entryCode = whatTheUserTyped })
```

- Who brings no code, or another, is told `LOCKED`, as when the door is closed: the app can't tell which, so it asks
  for the code again or says the room takes nobody.
- It is compared as it is written, capitals and spaces included. A room that asks for none takes whoever comes, with a
  code or without.
- Who comes back to a seat they have needs no code.
- **A phone with version 0.1.0 of the library can't bring one**, so it can't come into a room that asks for it.
- **It is not a password.** It travels as it is written, and a phone nearby can try one after another. It tells rooms
  apart; it doesn't keep out somebody who wants to get in.

## Examples

**A game among friends.** Somebody closes the app by mistake, or takes a call, and wants to go on. The rules are the
ones a room has unless said:

```kotlin
val room = rooms.create(name, me, maxMembers = 6)
room.lock()            // the game starts
```

**Another game with who is still there.** Who left during the last one is not waited for:

```kotlin
room.forgetLeavers()   // the next game starts
```

**A classroom, or a quiz for many.** The door stays open while people arrive, and a phone that locks its screen is
the same pupil when it wakes up:

```kotlin
val rules = RoomRules {
    seatHoldWhileOpen = 5.minutes
    guestsReach = GuestsReach.HOST_ONLY   // the answers are for the teacher
    entryCode = codeOnTheBoard            // and not for the classroom next door
}
val room = rooms.create(name, me, maxMembers = 30, rules = rules)
```

**A round where leaving is giving up.**

```kotlin
val room = rooms.create(name, me, maxMembers = 6, rules = RoomRules { leaversMayReturn = false })
```
