# Moving to another commit of Google's

Each version of the library is for one commit of [`google/nearby`](https://github.com/google/nearby)
([why](adr/0004-one-version-for-one-commit-of-googles.md)). This is how to move to another. It is done on a Mac, in
one pull request, and it ends with rooms opened on real devices: no check here can tell whether the new commit works.

Everything below is under `nearby-rooms-ios-radio/src/nativeInterop/cinterop/google-nearby/`, and `<new>` is the full
hash of the commit.

## 1. Copy the headers

From `connections/swift/NearbyCoreAdapter/Sources/Public/NearbyCoreAdapter/` of Google's repository at `<new>`:

- Replace every file of `NearbyCoreAdapter/` with Google's, with none added or left behind. They are never edited.
- Replace `LICENSE` with the one at the root of Google's repository.
- Write `<new>` in `COMMIT`.
- Write it too where the old one is in [`docs/ios.md`](ios.md) and in [`CHANGELOG.md`](../CHANGELOG.md).
- In the [sample](../sample/README.md), write it in `sample/iosApp/iosApp.xcodeproj/project.pbxproj` and open the
  project in Xcode, which writes it in `Package.resolved`.

Then `sh tooling/bin/compare-google-headers.sh` says whether all of it matches. The `checks` job runs the same.

## 2. Read what changed

Two diffs between the old commit and the new one, in Google's repository:

- **The headers.** For each method the radio calls that changed its name or what it takes, change the call in
  `NearbyConnectionsRadio.kt` and its line in `LinkedLibrary.kt`. That table is what the radio asks Google's classes
  for before its first call: a line left behind makes every room fail to start.
- **`connections/swift/NearbyConnections/Sources/`**, Google's Swift layer. The radio does by itself what that layer
  does over the same classes, so a change there may be one the radio needs too: which queue an answer comes on, what
  is accepted or refused and when, what a new option is set to.

A new value in one of Google's enums needs nothing: they come to Kotlin as numbers.

## 3. Build

`./gradlew :nearby-rooms-ios-radio:assemble`, on a Mac. The `ios` job of the pull request runs it too.

## 4. Try it on devices

With the [sample](../sample/README.md#on-an-iphone-or-an-ipad), which has Google's package at `<new>` since step 1:

- The app links, and a release build starts.
- In the simulator, a room is created and closed twice without the app ending.
- On an iPhone or iPad, with an Android phone:
  - iOS asks about Bluetooth and the local network when the first room is opened, not when the app starts.
  - A room is created and joined in both directions, by Bluetooth alone and on the same Wi-Fi network.
  - A guest that gives up while joining can join again.
  - Messages go both ways until the room is closed.
  - A member that loses the connection comes back.
  - The app goes to the background and returns.

Write in the pull request which devices it was tried on, and what was not tried.

## 5. Say so

In [`CHANGELOG.md`](../CHANGELOG.md), under a version that is at least a minor one: the commit, and that an app using
the radio has to move its Xcode project to it.
