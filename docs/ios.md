# On iPhone and iPad

How an app for iOS gets the radio of its rooms. The rooms themselves are the same code on every platform: the
[README](../README.md) shows them.

The radio is `IosNearbyLink`, over Google Nearby Connections, the library that `AndroidNearbyLink` uses: that is why
an iPhone and an Android phone share a room. Google gives it to iOS as a Swift package, which the app adds to its
Xcode project. What calls it is `nearby-rooms-ios-radio`, in Kotlin, so the app writes no Swift for it.

It needs iOS 15 or later, and a Mac with Xcode to build it.

## 1. Add the library

The modules that use the rooms add `nearby-rooms`, as in the [README](../README.md#add-it). The one that Xcode gets as
a framework, and only that one, adds the radio too:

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

- **The same version as `nearby-rooms`.** They are published together.
- **The framework is static**, so that Google's classes are looked for when Xcode links the app, which is where the
  package is.
- **The module that depends on it has no tests that run on iOS.** They would have to find Google's classes too
  ([why](adr/0003-the-radio-of-ios-is-a-module-of-its-own.md)). The other modules of the app depend on `nearby-rooms`
  alone, and [test as before](#tests).

## 2. Add Google's package

In Xcode, **File › Add Package Dependencies…**:

- URL: `https://github.com/google/nearby`
- Dependency rule: **Commit**, `6d69b19feedc8111f26e1f3f12d69d15a171e50a`
- Product: `NearbyConnections`, for the target of the app

**At that commit and no other**, though no Swift of the app names the package. The radio is built against the headers of
that commit ([why](adr/0004-one-version-for-one-commit-of-googles.md)). Before its first call it asks the library the
app linked for the methods it is going to call; if one is missing it calls nothing, and the status is `START_FAILED`.

In the app it was measured in, the package took about 4.4 MB of the release binary.

## 3. Declare what iOS asks for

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

## 4. Make the link

```kotlin
import es.enylrad.nearbyrooms.iosradio.nearbyConnectionsLink

fun MainViewController(): UIViewController {
    val link = nearbyConnectionsLink(SERVICE_ID)
    val rooms = NearbyRooms(link, appVersion = 1, scope = appScope)
    // …
}
```

- **The service ID is the one of the Android app**, or the two never meet. That app uses its package name.
- **Make it once, on the main thread.** That is where iOS tells about Bluetooth, and Google's library is one for the
  whole app.
- **The scope of the rooms lives as long as the app**, such as `CoroutineScope(SupervisorJob() + Dispatchers.Main)`.

## 5. Ask for Bluetooth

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

A room created while the status was not `READY`, and a search begun then, start by themselves when it is.

Once Bluetooth is allowed, the link hears by itself when it is turned on or off.

## In a room with Android phones

It was tried between an iPad and a phone with Android 17, in a debug build: either one creating the room, on the same
Wi-Fi network and by Bluetooth alone. A room of three was tried on the same Wi-Fi network only: a phone with
Android 17, an iPad, and a simulator as the host.

- **They reach each other by Bluetooth, or by the Wi-Fi network both are on.** Google's library knows more ways, and
  the radio leaves them out: offered to an Android phone, it kept trying to move the connection to a Wi-Fi hotspot
  that iOS doesn't let the app join.
- **By Bluetooth alone, a room at times doesn't show up** on the device that looks for it. It could not be brought
  back on purpose. On the same Wi-Fi network they find each other more easily: say so to the user who finds no room.
- **Android before 15 may not find the room of an iPhone at all by Bluetooth.** The maintainers of Google's library
  say so in [its issue 1619](https://github.com/google/nearby/issues/1619); nobody has tried it here. The same Wi-Fi
  network gets around it, and so does creating the room on the Android phone.

Not tried: an iPhone, two real iOS devices with each other, more than three devices in a room, or three by Bluetooth, a
release build, and a user who says no to Bluetooth or to the local network on a real device.

## In the simulator

- It has no Bluetooth, so the radio offers Wi-Fi alone there. With Bluetooth, Google's library failed one of its own
  checks (`GNSPeripheralManager`, "Wrong peripheral manager") some seconds after a room was opened for the second time,
  and that ended the app.
- Two simulators on one Mac never meet: Google's library ignores what comes from the same computer.
- A simulator does meet a real device on the Wi-Fi network of the Mac. With an Android phone, either one created the
  room; an iPad joined the room of the simulator.

## When something goes wrong

- **The rooms of the Android app never show up, nor this one's on Android.** The service IDs differ. If it only happens
  on a Wi-Fi network, `NSBonjourServices` lacks the type of the service ID in use.
- **A room shows up at times and at times doesn't, with no Wi-Fi network in common.** Finding by Bluetooth between iOS
  and Android can fail: see [above](#in-a-room-with-android-phones).
- **An Android phone before 15 never finds the room of an iPhone.** The same. Share a Wi-Fi network, or create the room
  on the Android phone.
- **The status is `START_FAILED` as soon as a room is opened.** The Xcode project may have Google's package at another
  commit: see [step 2](#2-add-googles-package).
- **iOS doesn't ask about Bluetooth a second time.** It asks once. After a no, `requestPermission` opens the settings.
- **The app ends inside Google's library, also in a release build.** The package keeps its own checks in release
  builds, so what it finds inconsistent in itself ends the app.

## Tests

`nearby-rooms` has nothing of Google's in it for iOS: the package only reaches the app through the radio. So the
tests of any module that uses the rooms run on iOS without it, with the links of `InMemoryNetwork`, as on
[Android](android.md#tests). The one module that can't run tests on iOS is the one that depends on
[`nearby-rooms-ios-radio`](#1-add-the-library).

## A radio of your own

An app can write its own instead, and then it doesn't add `nearby-rooms-ios-radio`: it gives `IosNearbyLink` a
`NearbyRadio`. What a radio has to keep to is in the documentation of that interface. To write it in Swift, over
Google's package:

- **Export `nearby-rooms` in the framework**, with `export("io.github.enylrad:nearby-rooms:<version>")`, and depend on
  it as `api`. Then `NearbyRadio` and `NearbyRadioListener` keep their names in Swift. Otherwise Kotlin gives them a
  prefix of its own making.
- **The app makes the radio in Swift** and passes it to the function that makes the link, `IosNearbyLink(radio)`.
- **Give the rooms a scope on the main thread**, unless the radio can be called from several.
- **Offer Bluetooth and the Wi-Fi network alone, and in the simulator only the network.** With more ways the connection
  with an Android phone never settles, and with Bluetooth the simulator [ends the app](#in-the-simulator).
