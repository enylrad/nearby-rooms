# On iPhone and iPad

How an app for iOS gets the radio of its rooms. The rooms themselves are the same code on every platform: the
[README](../README.md) shows them.

The radio is `IosNearbyLink`, over Google Nearby Connections, the library that `AndroidNearbyLink` uses: that is why
an iPhone and an Android phone share a room. Google gives it to iOS as a Swift package, which Kotlin can't call. So
the app adds that package and one Swift file, the `NearbyRadio`, which passes the calls on to Google and the events
back. Every decision stays in `IosNearbyLink`, in Kotlin, where it is tested.

It needs iOS 15 or later, and a Mac with Xcode to build it.

## 1. Add the library

In the module that Xcode gets as a framework, as `api` and exported:

```kotlin
kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            export("io.github.enylrad:nearby-rooms:<version>")
        }
    }
    sourceSets.commonMain.dependencies {
        api("io.github.enylrad:nearby-rooms:<version>")
    }
}
```

The export is for Swift, which has to name `NearbyRadio` and `NearbyRadioListener`. Kotlin gives the types of a
library that is not exported a prefix of its own making. Exported, they keep their names.

## 2. Add Google's package

In Xcode, **File › Add Package Dependencies…**:

- URL: `https://github.com/google/nearby`
- Dependency rule: **Commit**, `6d69b19feedc8111f26e1f3f12d69d15a171e50a`
- Product: `NearbyConnections`, for the target of the app

The commit is the one the library was tried with. Any other may work, and nobody has run it.

In the app it was measured in, the package took about 4.4 MB of the release binary.

## 3. Add the radio

Copy [`ios/GoogleNearbyRadio.swift`](../ios/GoogleNearbyRadio.swift) into the target of the app, and change its
`import Shared` to the name of your framework. Without the export of step 1, change `NearbyRadio` and
`NearbyRadioListener` too, to the names that the header of your framework gives them.

It is an example: nothing in this repository compiles it. An app can also write a radio of its own. What a radio has
to keep to is in the documentation of `NearbyRadio`.

## 4. Declare what iOS asks for

In `Info.plist`:

```xml
<key>NSBluetoothAlwaysUsageDescription</key>
<string>Bluetooth is how the app finds the phones around you, with no internet.</string>
<key>NSLocalNetworkUsageDescription</key>
<string>On the same Wi-Fi network, the phones connect faster.</string>
<key>NSBonjourServices</key>
<array>
    <string>_8A464E05BF03._tcp</string>
</array>
```

The two texts are what the user reads when iOS asks them: write your own.

The Bonjour type is how the phones find each other on a Wi-Fi network, and it comes from the service ID: `_`, the
first six bytes of its SHA-256 as upper-case hexadecimal, and `._tcp`. The one above is the type of `com.example.app`:

```shell
printf '%s' "com.example.app" | shasum -a 256 | cut -c1-12 | tr a-f A-F
```

An app with two service IDs, such as one for debug builds, declares both types.

## 5. Make the link

The framework takes the radio from Swift, which is the only place where it can be made:

```kotlin
fun MainViewController(radio: (serviceId: String) -> NearbyRadio): UIViewController {
    val link = IosNearbyLink(radio(SERVICE_ID))
    val rooms = NearbyRooms(link, appVersion = 1, scope = appScope)
    // …
}
```

```swift
MainViewControllerKt.MainViewController(radio: { serviceId in GoogleNearbyRadio(serviceId: serviceId) })
```

- **The service ID is the one of the Android app**, or the two never meet. That app uses its package name.
- **Make it once, on the main thread.** That is where iOS tells about Bluetooth. A radio serves one link.
- **The scope of the rooms is on the main thread too**, such as `CoroutineScope(SupervisorJob() + Dispatchers.Main)`,
  and lives as long as the app. The link calls the radio on the thread it is called on, and the radio of the example
  is not safe to call from several.

## 6. Ask for Bluetooth

Before the user creates or joins a room, and after telling them why:

```kotlin
IosNearbyLink.requestPermission { rooms.refreshStatus() }
```

- **iOS asks only once.** After a no, the same call opens the settings of the app, the one place where it can still be
  allowed.
- **The local network is asked for by iOS itself**, the first time the radio advertises or looks for others. Nothing
  touches Google's library before that, so an app that never opens a room never asks for anything.
- **The library doesn't see the answer about the local network.** The status only knows about Bluetooth.

`rooms.status` reads the same on both platforms:

| Status | On iOS |
| --- | --- |
| `READY` | Bluetooth is allowed and on. Also in the simulator, which has none. |
| `MISSING_PERMISSION` | The user hasn't allowed Bluetooth, or hasn't been asked yet. |
| `RADIO_OFF` | Bluetooth is off. |
| `START_FAILED` | Google's library refused to advertise or to look for others. `refreshStatus()` takes it away. |

Once Bluetooth is allowed, the link hears by itself when it is turned on or off.

## The radio in Kotlin

It was tried in rooms shared by an iPad and an Android phone, in a debug build. It did the same as the Swift file,
rooms that at times don't show up [by Bluetooth alone](#in-a-room-with-android-phones) included. In the simulator, a
room was created twice and the app went on. Not tried: an iPhone, and a release build.

The module `nearby-rooms-ios-radio` has a radio written in Kotlin, which calls the Objective-C layer that Google's
package has under its Swift ([why](adr/0002-ios-radio-over-googles-objective-c.md)). With it the app copies no file,
and steps 3 and 5 become these.

In the module that Xcode gets as a framework, and only in that one:

```kotlin
kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    sourceSets.iosMain.dependencies {
        implementation("io.github.enylrad:nearby-rooms-ios-radio:<version>")
    }
}
```

```kotlin
import es.enylrad.nearbyrooms.iosradio.nearbyConnectionsLink

fun MainViewController(): UIViewController {
    val link = nearbyConnectionsLink(SERVICE_ID)
    val rooms = NearbyRooms(link, appVersion = 1, scope = appScope)
    // …
}
```

- **The rest of step 5 holds**: one link, made on the main thread, with the service ID of the Android app.
- **Google's package is still added**, as in step 2, though no Swift of the app names it: the classes the radio calls
  are in it.
- **At the commit of step 2 and no other.** The radio is built against the headers of that commit
  ([why](adr/0004-one-version-for-one-commit-of-googles.md)). Before its first call it asks the library the app
  linked for the methods it is going to call; if one is missing it calls nothing, and the status is `START_FAILED`.
- **The framework is static**, so that Google's classes are looked for when Xcode links the app, which is where the
  package is.
- **The module that depends on it has no tests that run on iOS.** They would have to find Google's classes too
  ([why](adr/0003-the-radio-of-ios-is-a-module-of-its-own.md)). The other modules of the app depend on `nearby-rooms`
  alone, and test as before.
- **The same version as `nearby-rooms`.** They are published together.
- **Nothing is exported for Swift**: it names no type of the library any more.
- **It offers the same ways as the Swift file**: Bluetooth and the shared Wi-Fi network on a device, and the network
  alone in the simulator.

## In a room with Android phones

It was tried between an iPad and phones with Android 17: either one creating the room, on the same Wi-Fi network and
by Bluetooth alone, and three devices in a room.

- **They reach each other by Bluetooth, or by the Wi-Fi network both are on.** Google's library knows more ways, and
  the radio of the example leaves them out: offered to an Android phone, it kept trying to move the connection to a
  Wi-Fi hotspot that iOS doesn't let the app join.
- **By Bluetooth alone, a room at times doesn't show up** on the device that looks for it. It could not be brought
  back on purpose. On the same Wi-Fi network they find each other more easily: say so to the user who finds no room.
- **Android before 15 may not find the room of an iPhone at all by Bluetooth.** The maintainers of Google's library
  say so in [its issue 1619](https://github.com/google/nearby/issues/1619); nobody has tried it here. The same Wi-Fi
  network gets around it, and so does creating the room on the Android phone.

Not tried: an iPhone, two iOS devices with each other, and a user who says no to Bluetooth or to the local network on
a real device.

## In the simulator

- It has no Bluetooth, so the radio of the example offers Wi-Fi alone there. With Bluetooth, Google's library failed
  one of its own checks (`GNSPeripheralManager`, "Wrong peripheral manager") some seconds after a room was opened for
  the second time, and that ended the app.
- Two simulators on one Mac never meet: Google's library ignores what comes from the same computer.

## When something goes wrong

- **The rooms of the Android app never show up, nor this one's on Android.** The service IDs differ. If it only happens
  on a Wi-Fi network, `NSBonjourServices` lacks the type of the service ID in use.
- **A room shows up at times and at times doesn't, with no Wi-Fi network in common.** Finding by Bluetooth between iOS
  and Android can fail: see [above](#in-a-room-with-android-phones).
- **An Android phone before 15 never finds the room of an iPhone.** The same. Share a Wi-Fi network, or create the room
  on the Android phone.
- **The connection with an Android phone never settles.** The radio offers more ways than Bluetooth and the Wi-Fi
  network: see [above](#in-a-room-with-android-phones).
- **The app ends in the simulator some seconds after a room is opened again.** The radio offers Bluetooth there.
- **iOS doesn't ask about Bluetooth a second time.** It asks once. After a no, `requestPermission` opens the settings.
- **The app ends inside Google's library, also in a release build.** The package keeps its own checks in release
  builds, so what it finds inconsistent in itself ends the app.

## Tests

`nearby-rooms` has nothing of Google's in it for iOS: the package only reaches the app through the radio. So the
tests of any module that uses the rooms run on iOS without it, with the links of `InMemoryNetwork`, as on
[Android](android.md#tests). The one module that can't run tests on iOS is the one that depends on
[`nearby-rooms-ios-radio`](#the-radio-in-kotlin).
