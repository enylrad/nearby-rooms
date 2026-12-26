# The sample

An app that uses `nearby-rooms` as any other would, to try the library between real phones. It is not published, and
nothing of it reaches an app that uses the library.

| Here | What it is |
| --- | --- |
| `shared/` | The screens, in Compose Multiplatform, and what they show. The same code on every platform |
| `android/` | The Android app: one activity that shows the shared screens |

It finds the rooms around, creates one with each of its rules and joins one. Inside a room it talks, to everyone or to
one member, and does what a host can: close the door, send a guest away and let them back, forget who left. The app of
the iPhone comes after.

## Running it

On a phone or an emulator with Android 8 or later:

```shell
./gradlew :sample:android:installDebug
```

An emulator has no radio that reaches another phone: it shows the screens, and a room with nobody else in it. Rooms
need two real phones.

## What is particular here

- **It draws with the Compose made for the Kotlin of the library**, so that raising one does not force the other.
  `gradle/libs.versions.toml` says which.
- **It compiles against a later Android than the library**, which Compose asks for. The library still asks an app for
  the one it always did.
- **What it does with a room is apart from its screens.** `SampleModel` and `RoomModel` ask the library and keep
  what the screens show. Their tests try them with `InMemoryNetwork`, with no phone and no screen, as an app can try
  its own.
- **A screen only draws.** Each one takes what it shows and what a person can ask for, so its previews need no room.
- **The rooms outlive a screen.** Android keeps them in its `Application`: turning the phone, or going to another app,
  leaves no room. Closing the app does.
- **A phone makes up who it is once**: an id and a key, kept, since a room gives a seat back only to the same ones. Its
  name starts as the model of the phone, and a change at the start lasts until the app closes.
- **It has no `api/` folder and no KDoc on everything**: it promises nothing to anybody. Its code keeps every other
  rule.
