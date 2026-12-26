# The sample

An app that uses `nearby-rooms` as any other would, to try the library between real phones. It is not published, and
nothing of it reaches an app that uses the library.

| Here | What it is |
| --- | --- |
| `shared/` | The screens, in Compose Multiplatform, and what they show. The same code on every platform |
| `android/` | The Android app: one activity that shows the shared screens |

For now it only opens: what it does with a room comes in the next pull requests, and the app of the iPhone after them.

## Running it

On a phone or an emulator with Android 8 or later:

```shell
./gradlew :sample:android:installDebug
```

An emulator has no radio that reaches another phone, so it shows the screens and nothing more. Rooms need two real
phones.

## What is particular here

- **It draws with the Compose made for the Kotlin of the library**, so that raising one does not force the other.
  `gradle/libs.versions.toml` says which.
- **It compiles against a later Android than the library**, which Compose asks for. The library still asks an app for
  the one it always did.
- **What it does with a room is apart from its screens.** `SampleModel` and `RoomModel` ask the library and keep
  what the screens show. Their tests try them with `InMemoryNetwork`, with no phone and no screen, as an app can try
  its own.
- **It has no `api/` folder and no KDoc on everything**: it promises nothing to anybody. Its code keeps every other
  rule.
