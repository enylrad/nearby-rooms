# The sample

An app that uses `nearby-rooms` as any other would, to try the library between real phones. It is not published, and
nothing of it reaches an app that uses the library.

| Here | What it is |
| --- | --- |
| `shared/` | The screens, in Compose Multiplatform, and what they show. The same code on every platform |
| `android/` | The Android app: one activity that shows the shared screens |
| `ios/` | The framework that Xcode gets: the shared screens over the radio of iOS. Only a Mac builds it |
| `iosApp/` | The app for iPhone and iPad: the Xcode project, with Google's package and one Swift file |

It finds the rooms around, creates one with each of its rules and joins one. Inside a room it talks, to everyone or to
one member, and does what a host can: close the door, send a guest away and let them back, forget who left. A phone of
each platform can be in the same room.

## Running it

### On Android

On a phone or an emulator with Android 8 or later:

```shell
./gradlew :sample:android:installDebug
```

An emulator has no radio that reaches another phone: it shows the screens, and a room with nobody else in it. Rooms
need two real phones: [what to try between them](../docs/trying-on-phones.md).

### On an iPhone or an iPad

On a Mac with Xcode, for iOS 15 or later: open `sample/iosApp/iosApp.xcodeproj` and run `iosApp`. The first time, Xcode
downloads and builds Google's package, which takes some minutes. The simulator needs nothing else. It has
no Bluetooth, but it meets a real phone on the Wi-Fi network of the Mac. Two simulators on one Mac never meet.

A real device needs somebody to sign the app. Write who in `sample/iosApp/Configuration/Local.xcconfig`, which git
ignores, and not in Xcode, which would write it in the project:

```
DEVELOPMENT_TEAM = <the ID of your team>
```

Apple gives an identifier to one team only. With another team, change it in `Config.xcconfig`, and with it the Bonjour
type in `Info.plist`: [how](../docs/ios.md#3-declare-what-ios-asks-for). It is the service ID too, so the Android app
needs the same `applicationId`, or the two never meet.

## What is particular here

- **It draws with the Compose made for the Kotlin of the library**, so that raising one does not force the other.
  `gradle/libs.versions.toml` says which.
- **It compiles against a later Android than the library**, which Compose asks for. The library still asks an app for
  the one it always did.
- **What it does with a room is apart from its screens.** `SampleModel` and `RoomModel` ask the library and keep
  what the screens show. Their tests try them with `InMemoryNetwork`, with no phone and no screen, as an app can try
  its own.
- **A screen only draws.** Each one takes what it shows and what a person can ask for, so its previews need no room.
- **The rooms outlive a screen.** Android keeps them in its `Application`, and iOS beside the function that makes its
  screen: turning the phone, or going to another app, leaves no room. Closing the app does, and so does going back
  inside a room with the key or the gesture of Android: it does what the arrow of the room does.
- **A room is meant to go on with the app behind, or the phone locked**, and what is said in it comes as a
  notification. On Android `RoomService` does it, a foreground service that lasts as long as the room. On iOS it is
  the two Bluetooth modes of `Info.plist`: iOS stops the app, and wakes it up when something comes by Bluetooth. Over
  Wi-Fi nothing wakes it, so the others may see its phone drop until it comes back.
- **A phone makes up who it is once**: an id and a key, kept, since a room gives a seat back only to the same ones. Its
  name starts as the model of the phone, and a change at the start is kept too.
  Android leaves all three out of its backups. iOS doesn't: a backup restored on another device makes two with the
  same id.
- **It has no `api/` folder and no KDoc on everything**: it promises nothing to anybody. Its code keeps every other
  rule.
