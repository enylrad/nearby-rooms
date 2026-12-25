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

Only the host has the rules. The guests need nothing, and can have any version of the library.

## The rules

| Rule | Unless said | What it changes |
| --- | --- | --- |
| `leaversMayReturn` | `true` | Whether a guest who left a room with the door closed can come back to it |

## Who leaves, who drops, and who comes back

A guest is out of a room in two ways, and the host tells them apart:

- **They drop**: the connection is lost. With the door closed they stay on the list of members, as not connected, and
  their seat waits for them.
- **They leave**: the app called `leave()`. They are off the list at once, so no app waits for somebody who went on
  purpose.

With the door open, both are simply gone, and come in again as anybody would. With the door closed:

| | `leaversMayReturn = true` | `leaversMayReturn = false` |
| --- | --- | --- |
| Who dropped | comes back | comes back |
| Who left | comes back, as who they were | is told `LOCKED` |
| Who left, after `forgetLeavers()` | is told `LOCKED` | is told `LOCKED` |
| Who was sent away with `kick` | is told `KICKED` | is told `KICKED` |

A guest who comes back does it with the `Profile.id` and the `Profile.key` they had. A phone with version 0.1.0 of the
library says no goodbye when it leaves, so for the host it has dropped.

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

**A round where leaving is giving up.**

```kotlin
val room = rooms.create(name, me, maxMembers = 6, rules = RoomRules { leaversMayReturn = false })
```
