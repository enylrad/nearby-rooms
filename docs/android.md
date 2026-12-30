# On Android

How an Android app gets the radio of its rooms. The rooms themselves are the same code on every platform: the
[README](../README.md) shows them.

The radio is `AndroidNearbyLink`, over Google Nearby Connections. That is part of Google Play services, so a phone
without them has no rooms.

## Add it

```kotlin
// In the module that uses the rooms: an Android one, or `commonMain` of a multiplatform one.
implementation("io.github.enylrad:nearby-rooms:<version>")
```

What the app has to be built with is in the [README](../README.md#what-it-needs-and-what-it-brings).

## Make the link

```kotlin
val link = AndroidNearbyLink(context, serviceId = context.packageName)
val rooms = NearbyRooms(link, appVersion = 1, scope = appScope)
```

- **Make it once**, where the app keeps what its screens share, such as its `Application`. The `scope` is one that
  lives as long as the app: a room that is cancelled with a screen ends without telling the other phones. Any dispatcher
  will do but `Dispatchers.Unconfined`, `Dispatchers.Default` too: the rooms do one thing at a time on it.
- **The service ID keeps apart the rooms of different apps.** Phones only meet with the same one. The package name does
  well; an app for iOS gives its radio the same text. A debug build with another application ID gets another service ID
  from `context.packageName`, so it never walks into the rooms of the published app.
- **A phone with no Bluetooth has no rooms.** `AndroidNearbyLink.isSupported(context)` says so before anything is made:
  leave the rooms out of the screen there.

## Permissions

The manifest of the library declares them, so the app's own needs nothing. The app asks the user for the ones that are
asked for while it runs: `AndroidNearbyLink.requiredPermissions()` gives those of the phone it is on.

| Android | What is asked |
| --- | --- |
| 8 to 11 | `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` |
| 12 | The two above, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` |
| 13 to 16 | `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `NEARBY_WIFI_DEVICES` |
| 17 on | The four above, `ACCESS_LOCAL_NETWORK` |

- **All of them are needed.** With one missing, the status is `MISSING_PERMISSION` and nothing is found.
- **The location is only asked for up to Android 12**, where a scan for phones nearby isn't allowed without it. From
  Android 13 on it isn't needed, because the manifest of the library says that the app never works out where the phone
  is from what it finds. That holds for the whole app: see [below](#an-app-that-uses-the-location-itself) if yours does.
- **Ask when the user is about to create or join a room**, after telling them why, and not when the app opens.
- **Read the status again after the answer.** The link doesn't hear it.

```kotlin
val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    rooms.refreshStatus()
}
// When the user asks for a room:
request.launch(AndroidNearbyLink.requiredPermissions().toTypedArray())
```

After a second no, Android 11 and later stop asking: the request comes back at once, and only the settings of the app
can allow it.

## The status

`rooms.status` says whether rooms can be used now, and what to tell the user when they can't.

| Status | What happened | What the user can do |
| --- | --- | --- |
| `READY` | Nothing is missing. | |
| `MISSING_PERMISSION` | One of the permissions above is not granted. | Grant it, in the request or in the settings. |
| `RADIO_OFF` | Bluetooth is off. It is needed even when the phones share a Wi-Fi network. | Turn it on. |
| `START_FAILED` | All is on and allowed, yet the system refused to advertise or to look for others. | Read it again. |

The link reads the system when it is made, when a start fails and when it is told to. It doesn't watch it: a user who
turns Bluetooth on in the settings and comes back still sees `RADIO_OFF`. So read it again when the app comes back to
the front, which is also what takes a `START_FAILED` away:

```kotlin
override fun onResume() {
    super.onResume()
    rooms.refreshStatus()
}
```

A room created while something was missing is not found, and a search begun then finds nothing. Both start by
themselves when the status goes back to `READY`: the app neither creates the room again nor collects `nearby` again.

## What the library adds to the manifest of the app

The build merges the manifest of the library into the one of the app. It brings:

- The permissions of the table above. The location ones stop at Android 12 (`android:maxSdkVersion="32"`), and
  `BLUETOOTH_SCAN` and `NEARBY_WIFI_DEVICES` carry `android:usesPermissionFlags="neverForLocation"`.
- The ones that are never asked for: `BLUETOOTH` and `BLUETOOTH_ADMIN` up to Android 11, `ACCESS_WIFI_STATE`,
  `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` and `CHANGE_NETWORK_STATE`.
- Bluetooth, Wi-Fi and location as features the app can do without (`android:required="false"`). Without that, Google
  Play takes them as required because of the permissions, and hides the app from the phones that lack one.

### An app that uses the location itself

The limits travel with the merge. An app that declares `ACCESS_FINE_LOCATION` for a map ends up with the one of the
library, which stops at Android 12: from Android 13 on, the app would never get the location. Take the limit off in the
manifest of the app:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission
        android:name="android.permission.ACCESS_FINE_LOCATION"
        tools:remove="android:maxSdkVersion" />
    <uses-permission
        android:name="android.permission.ACCESS_COARSE_LOCATION"
        tools:remove="android:maxSdkVersion" />
</manifest>
```

An app that does work out where the phone is from the Bluetooth devices it finds can't say `neverForLocation`. It takes
the flag off the same way, with `tools:remove="android:usesPermissionFlags"` on `BLUETOOTH_SCAN`. From then on, looking
for rooms needs the location on every Android, and `requiredPermissions()` doesn't list it from Android 13 on: the app
asks for it too. Without it the status stays `READY` until the first search, which fails and leaves `START_FAILED`.

### An app that needs Bluetooth to be of any use

Declare the feature as required in the manifest of the app, and that wins:

```xml
<uses-feature android:name="android.hardware.bluetooth" android:required="true" />
```

## How the phones reach each other

One host and several guests, which Nearby Connections calls the star strategy. They find each other by Bluetooth, and
between Android phones the connection moves to Wi-Fi when both can, with no network to join and no internet. By
Bluetooth alone only a few kilobytes a second get through, so keep messages small.

A room can have iPhones and iPads in it too. What changes with them is in the
[guide for iOS](ios.md#in-a-room-with-android-phones).

### A message of Android's in the middle of a room

With one phone on a Wi-Fi network and the other with its Wi-Fi off, Android once showed a message of its own over the
app, in one of five tries: "Something came up. The application has cancelled the request to choose a device."

- **Where it comes from.** To move the connection to Wi-Fi, Google's library can open a hotspot on one phone and ask
  Android to join it on the other. Android can put that question to the user, and the message is most likely what is
  left of it when the library takes the request back. In a later trial, looking for it, Android answered by itself and
  nothing was shown.
- **There is no known way around it.** `ConnectionType.NON_DISRUPTIVE`, Google's option to leave the Wi-Fi of the phone
  alone, was tried between two phones with Android 17: the library asked to join the hotspot all the same. The other
  one, `setLowPower`, was not tried: with it a room is only advertised by means such as Bluetooth Low Energy.

## With the app behind, or the phone locked

A room goes on while the process of the app is alive, and Android may stop it once nobody sees the app. What keeps it is
a foreground service of type `connectedDevice`, which is of the app and not of the library:

- **It starts with the app in front.** Since Android 12 an app that is behind can't start one by itself, so start it on
  creating the room or coming into it, and stop it on leaving.
- **It needs its own permissions** in the manifest: `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CONNECTED_DEVICE`.
- **Ask for `POST_NOTIFICATIONS` first**, from Android 13 on. If the service starts before the person answers, its
  notification is not shown even when they allow it.
- **What is said comes in `messages` as always.** Telling it with a notification is up to the app.

The [sample](../sample/README.md) does it all in `RoomService.kt` and `RoomNotifications.kt`. With it, a locked guest
that Android had put in deep sleep got what the host wrote:

| Between the phones | Locked for | The notification came |
| --- | --- | --- |
| The same Wi-Fi network | 1 minute | Almost at once |
| | 28 minutes, 27 of them with nobody writing | In about 2 seconds |
| | 60 minutes, 32 of them with nobody writing | In about 1 second |
| Airplane mode, by Bluetooth alone | 1, 10 and 25 minutes | In about 1 second |
| | 50 minutes, the last 25 with the host locked too | In about 1 second |

That was one trial of each, between two phones with Android 17. The host was unlocked to write each message. The phones
were plugged in and told by `adb` to behave as if they were not. Not tried: a phone that is really unplugged, writing
from a locked host, and what it takes from the battery.

**Airplane mode cuts the room**, also when the Bluetooth is on again right after. The locked guest was told that the
host was out of reach. The room that was open is still found, but coming into it failed: the host has to leave it and
create another once the Bluetooth is back. So turn airplane mode on first, then the Bluetooth, and then create the room.

## What it has been tried on

Real phones with Android 17, between themselves and with an iPad. Nothing older has run it yet: for those versions the
permissions follow what Android and Nearby Connections document.

## Tests

No radio is needed to test what an app does with its rooms. `InMemoryNetwork`, in the package
`es.enylrad.nearbyrooms.testing`, gives links that always reach each other, and can cut one off or silence it:

```kotlin
val network = InMemoryNetwork()
val hostRooms = NearbyRooms(network.newLink(), appVersion = 1, scope = backgroundScope)
val guestRooms = NearbyRooms(network.newLink(), appVersion = 1, scope = backgroundScope)
```
