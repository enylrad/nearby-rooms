# Changelog

What changes in each version for an app that uses the library. A version that breaks says what it breaks, and whether
its phones still meet the ones of the version before. Each one names the commit of
[`google/nearby`](https://github.com/google/nearby) it was tried with on iOS. A change that somebody else made thanks
them, by their name in GitHub.

The first section can be of a version still to come: the [tags](https://github.com/enylrad/nearby-rooms/tags) say which
ones are out, and since when.

## 0.3.1

- **The search waits while a phone joins a room.** With both phones on Bluetooth alone and both still looking, `join`
  at times took over twenty seconds or ended in `UNREACHABLE`. Now `nearby` stops looking while a call to `join` waits
  for its answer, and its list stays as it was. Then it looks anew, so the list is empty for a moment.
- **`join` works again right after a refusal.** Asking for the same room at once, such as with the right code after a
  wrong one, ended in `UNREACHABLE` on Android, because the phone was still hanging up. Now it waits up to two
  seconds before it connects. The same goes for who leaves a room and comes back at once.

## 0.3.0

- **An empty key gives no seat back.** A host took a guest who had brought no `key` for whoever came later with the
  same id and none either, and every member knows the ids of the others: any of them could take the seat of one who
  had dropped. Now a host hangs up on whoever asks for a seat that waits without the key it was taken with. A guest
  with no key still comes in as a newcomer, but not back to a seat that waits for them.
- **A guest has to have a key. This breaks** an app that gave its guests none: `join` refuses a `Profile` with an
  empty `key` with an `IllegalArgumentException`, since no host would give that guest their seat back. Give each
  phone one, made once and kept. The host of a room needs none. The phones of this version still meet the ones of
  0.2.0.
- **A room has to have a name. This breaks** an app that created one with none: `create` refuses a blank `name`
  with an `IllegalArgumentException`. The name is all that the phones around see of a room, and how a person
  chooses one. The phones of this version still meet the ones of 0.2.0.
- **Any scope will do**, also one with several threads, such as `Dispatchers.Default`. On one of those, a room created
  right after leaving another could be closed by the `leave` that came before, which ran later. Now what an app asks
  of its rooms is done in the order it was asked. Only `Dispatchers.Unconfined` is refused, when `NearbyRooms` is
  created.
- **A room never has more members than it was created for.** With the door closed, who had left, or had been sent
  away and pardoned, came back even to a room that had filled up meanwhile, and it ended with one member too many.
  Now they are told `FULL`, as anybody is, until a seat is free.
- **A room that closed is over.** What an app asked of a room right after `leave`, such as a message or sending
  somebody away, was still done, and reached phones that had already been told the room was closed. And the time a
  seat waits went on running in the scope of the app after the room had closed. Now a closed room does nothing
  more, and leaves nothing running.
- **The host is a member of its room from the start.** Right after `create`, `members` was empty for a moment,
  and an app that read it then saw a room with nobody in it. Now the host is on the list as soon as `create`
  returns.
- **Several can collect `nearby` at once**, such as a screen that lists the rooms and a call that waits for one.
  Each used to run a search of its own on the one radio: the one that stopped ended the search of the others, and
  the one that started later did not see the rooms already found. Now they share one search, which goes on until the
  last one stops, and who starts later gets at once the rooms found so far.
- **A room and a search start once the radio is ready.** A room created while a permission was missing or Bluetooth
  was off was never found, and a search begun then never found, even after `status` went back to `READY`: only
  leaving and creating again helped. Now both start by themselves when it does. And a radio that was asked to start
  what it was doing already no longer hides a `START_FAILED` that came before.
- **A phone is free the moment its call to `join` is refused.** An app that tried again as soon as the answer came,
  such as with the right code, or created a room of its own, could be told with an `IllegalStateException` that the
  phone was still joining. It happened on every try with the rooms on `Dispatchers.Main` and a screen on
  `Dispatchers.Main.immediate`, as in a `viewModelScope`. Now the room is over before the answer is given. Thanks to
  @eclyptox for the fix (#73).
- **The library is also built for the JVM**, as `nearby-rooms-jvm`. A shared module that compiles for the JVM besides
  Android and iOS, such as to run its tests there, could not depend on the library from `commonMain`. Now it can, and
  its tests use `InMemoryNetwork`. There is no radio for the JVM: a computer finds no phones.

Tried on iOS with `google/nearby` at `6d69b19feedc8111f26e1f3f12d69d15a171e50a`.

## 0.2.0

- **A room has rules**, which its host gives it when creating it: `create(name, me, maxMembers, rules)`, with
  `RoomRules { ... }`. Only the host keeps them, so they hold for guests with any version. The guide is
  [rooms for each situation](docs/rooms-for-each-situation.md).
- **A guest who leaves is off the list of members at once**, also after the door closes. Before, `Room.leave` looked
  the same as a drop, and an app waited for somebody who had gone on purpose. One who only loses the connection is
  still on the list, as not connected.
- **Who left can come back to a room with the door closed**, as in 0.1.0, unless its rules say
  `leaversMayReturn = false`.
- **A rule for the seat of who drops with the door open**: `seatHoldWhileOpen` makes it wait for a time, with the
  member on the list as not connected. It is no time unless said, as in 0.1.0.
- **A rule for whom the guests reach**: with `guestsReach = GuestsReach.HOST_ONLY`, what a guest sends reaches the
  host alone, and the host passes none of it on. For a room where many answer one.
- **A rule for a code to come in**: a room created with `entryCode` takes only newcomers who bring it, with
  `join(room, me, JoinOptions { entryCode = code })`. Any other is told `LOCKED`. For telling a room from the one next
  door. A phone with 0.1.0 can't bring a code, so it can't come into such a room.
- **`HostedRoom.forgetLeavers`**: who has left can no longer come back, for an app that starts over with who is still
  there.
- **`HostedRoom.pardon`** undoes a `kick`: the member can join again.
- **A call that could never work is refused when it is made**, with an `IllegalArgumentException` that says why:
  `create` and `join` with a `Profile` no room takes, `create` for more than 48 members, and `send` with a text of more
  than 32 kilobytes. Before, the first waited 25 seconds to be told the host was unreachable, the second made a room
  whose list of members might not reach anybody, and the third was lost without a word.
- **A phone is in one room at a time.** `create` and `join` throw `IllegalStateException` while a `NearbyRooms` is in a
  room or joining one. Before, both rooms took the messages of the other for their own. It is free as soon as `leave`
  is called, the call to `join` is cancelled or refused, or the room closes.
- **Fixed: a host ran out of connections** after members came back several times from another connection, or after
  sending away phones that didn't hang up. Nobody else could join until the room was created again.
- **Fixed: a member could change their name** by saying hello again, and make the host send the list of members to
  every phone as often as they wanted. A member now changes name only by coming back.
- **Fixed: a host could send itself away** with `kick`, which left every guest with a list of members that never
  changed again. It throws `IllegalArgumentException` now.

**Breaks:** a class of an app that implements `Room` or `HostedRoom` no longer compiles until it opts in with
`ImplementedByNearbyRooms`, and has to implement `forgetLeavers` and `pardon`. Apps that only use the rooms the
library gives them change nothing.

**Breaks:** `create` refuses more than 48 members, and `send` throws for a text that used to be dropped in silence. An
app that could send one that long has to keep it shorter, or cut it. An app that opened a second room without leaving
the first has to leave it.

Its phones meet the ones of 0.1.0: the messages are still version 2. `hello` has one field more, for the code of a
room, which 0.1.0 skips. When the host has 0.1.0, a guest who leaves still looks like one who dropped.

On iOS it is for `google/nearby` at `6d69b19feedc8111f26e1f3f12d69d15a171e50a`, as 0.1.0, and nothing of its radio
changed. It was not tried there on a device: the tests of iOS passed, and no iPhone or iPad was in a room with it.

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
