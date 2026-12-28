# nearby-rooms

Rooms between phones close to each other, with no internet: a Kotlin Multiplatform library for Android and iOS. It
doesn't know about any game, so any app can use it.

**It is in alpha.** Until `1.0.0`, the API can change each time the middle number goes up, and so can what phones say to
each other. The [tags](https://github.com/enylrad/nearby-rooms/tags) are the versions that are out.

## What it is

- **One phone creates a room, and the ones around find it and join.** Everyone sees who is in, and sends text to all
  or to one member.
- **No internet, no server, no account.** The phones talk by Bluetooth and Wi-Fi.
- **An Android phone and an iPhone share a room.**
- **The host keeps the door.** It can close it, and send a member away. A member who drops after the door closes
  keeps their seat and comes back to it.
- **A room has rules.** Its host says how it behaves when creating it: whether who left can come back, for one. See
  [rooms for each situation](docs/rooms-for-each-situation.md).

## What it isn't

- **For phones that are far apart.** They reach each other by radio, or not at all.
- **For files, sound or a lot of data.** Messages are small text: by Bluetooth alone only a few kilobytes a second get
  through, and `send` refuses a message of more than 32 kilobytes.
- **For a crowd.** A room has 48 members at most, and nobody has tried one that full.
- **A guard at the door.** While the door is open, any phone nearby with the same app can find the room, and join it
  unless the room asks for a code. A code tells a room from the one next door: it is not there to keep a secret.
- **The rules of the app.** It passes text on. What the text means, and whose turn it is, is up to the app.

## Add it

```kotlin
// In `commonMain` of a multiplatform module, or in an Android one.
implementation("io.github.enylrad:nearby-rooms:<version>")
```

An app for iOS adds a second piece, the radio: see [below](#the-radio-of-each-platform).

To try what comes in the next version, use its snapshot, such as `0.4.0-SNAPSHOT`. It changes with no notice and is
gone after 90 days, so it is not for an app that people use:

```kotlin
// In `dependencyResolutionManagement` of settings.gradle.kts.
repositories {
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
        content { includeGroup("io.github.enylrad") }
    }
}
```

## Use it

```kotlin
val rooms = NearbyRooms(link, appVersion = 3, scope)

// One phone creates the room.
val room = rooms.create(name = "Ana's room", me = Profile(id = myId, name = "Ana"), maxMembers = 4)

// The others find it and join.
rooms.nearby.collect { openRooms -> /* show them */ }
when (val result = rooms.join(openRooms.first(), me = Profile(id = myId, name = "Leo", key = myKey))) {
    is JoinResult.Joined -> result.room
    is JoinResult.Refused -> result.reason // FULL, LOCKED, KICKED, VERSION_MISMATCH, UNREACHABLE
}
// A room can ask for a code: rooms.join(room, me, JoinOptions { entryCode = code })

// Everyone, host or guest.
room.members        // who is in, and who has dropped
room.messages       // what arrives, with its sender
room.send(text)     // to everyone, or to one member with `to`
room.leave()        // on purpose: a guest is off the list at once

// Only the host.
room.lock()         // closes the door: nobody new comes in
room.kick(memberId)
room.pardon(memberId) // undoes a kick: they can join again
room.forgetLeavers() // who left can no longer come back
```

- **`scope` is where the rooms do their work.** Give them one that lives as long as the app uses rooms: cancelling it
  stops a room without telling the other phones.
- **A phone is in one room at a time.** Leave it before creating or joining another.
- **Every phone talks to the host**, which passes the messages on. When the host leaves, the room closes for everyone.
- **Keep the same `Profile.id` and `Profile.key` between sessions.** The `id` is who a member is, and everyone in the
  room sees it. The `key` is what proves that a phone coming back is the one that dropped: only the host gets it, so
  make it impossible to guess. A guest has to have one: `join` refuses a `Profile` without it.
- **Messages are text**: send JSON, for example. Nothing says whether one arrived.
- **`rooms.status` says whether rooms can be used now**, and what is missing when they can't: a permission, or
  Bluetooth turned on.

## The radio of each platform

`link` is a `NearbyLink`, the radio. There is one for each platform, and the rest is common code.

**On Android** it is `AndroidNearbyLink`, over Google Nearby Connections:

```kotlin
val link = AndroidNearbyLink(context, serviceId = context.packageName)
```

The app asks the user for `AndroidNearbyLink.requiredPermissions()` before a room is created or joined. The
[guide for Android](docs/android.md) has the permissions of each version, what the library adds to the manifest of the
app, and what to do when the app uses the location itself.

**On iPhone and iPad** it is `IosNearbyLink`, over the same library of Google's:

```kotlin
val link = nearbyConnectionsLink(serviceId = "com.example.app") // The one of the Android app.
```

That function is in a second artifact, `nearby-rooms-ios-radio`. Google gives its library to iOS as a Swift package,
and the app adds it to its Xcode project. The [guide for iOS](docs/ios.md) goes step by step, and says what is known
about a room shared with Android phones.

**In tests** it is one of the links of `InMemoryNetwork`, in the package `es.enylrad.nearbyrooms.testing`. They always
reach each other, with no radio, and one can be cut off or silenced.

**The JVM has no radio.** The library is built for it so that a shared module that also compiles for the JVM can depend
on it from `commonMain`, and run its tests there with `InMemoryNetwork`. A program on a computer finds no phones.

## What it needs, and what it brings

- An app built with Kotlin 2.4.20 or later.
- Android 8 (API 26) or later, in an app that compiles against Android 12 (API 31) or later. The phone needs Google
  Play services.
- The code for Android and for the JVM is built for JVM 11.
- iOS 15 or later.
- `kotlinx-coroutines-core` and `kotlinx-serialization-core` come with it, because their types are in its API: an
  app that declares them too ends up with the higher version of the two.
- Nothing else does. To read or write a `Member` in your own messages, add `kotlinx-serialization-json` to your app.

## Versions

- **Going from `0.3.0` to `0.3.1` is safe**: the last number goes up only for fixes that ask nothing of an app. Until
  `1.0.0`, one that raises the middle number can break. The [changelog](CHANGELOG.md) says what each one changes, and
  [here](docs/RELEASING.md#which-number-goes-up) is what raises each number.
- **Phones meet only with the same version of the messages**, so that all of them understand what is said. A phone
  with another one is refused with `VERSION_MISMATCH`: tell the user to update the app.
  - The messages of the app are yours: raise `appVersion` when an older version of the app wouldn't understand them.
  - The messages of the library have their own number. A version of the library that raises it says so in the
    changelog: its phones no longer meet the ones of the version before.
- **The Kotlin it is built with is not raised lightly**, since an app can't use a library built with a later Kotlin
  than its own. Raising it always raises the middle number at least.
- **Each version names the commit of Google's package it was tried with** on iOS.

## More

- [How it is made](docs/architecture.md), and [the decisions](docs/adr/README.md) behind it.
- [The sample](sample/README.md): an app to try the library between real phones, and
  [what to try with it](docs/trying-on-phones.md).
- [How to take part](CONTRIBUTING.md): issues are welcome.
- [How a version is released](docs/RELEASING.md).

## License

[Apache License 2.0](LICENSE).
