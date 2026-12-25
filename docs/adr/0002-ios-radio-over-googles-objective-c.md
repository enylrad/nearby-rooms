# 0002. The radio of iOS calls Google's Objective-C layer

Date: 2026-12-25 · Status: accepted

## Context

Google gives Nearby Connections to iOS as a Swift package, and Kotlin can't call Swift. So the rooms reach it through
a `NearbyRadio` that each app writes in Swift. The repository has one to copy, `ios/GoogleNearbyRadio.swift`, and it
is not a file that can be taken as it is: it names the framework of the app, and the types as that framework shows
them. No build of the library compiles it, and no version of the library says which copy an app has.

Under that Swift the package has a layer in Objective-C, `NearbyCoreAdapter`, which does the work: the Swift over it
is about a thousand lines that pass calls on. Kotlin can call Objective-C.

## Decision

- **The library has a radio written in Kotlin**, in the module `nearby-rooms-ios-radio`, that calls `NearbyCoreAdapter`.
  An app gets its link from one function, `nearbyConnectionsLink(serviceId)`, and writes no Swift.
- **It is bound to headers copied into the repository**, from one commit of `google/nearby`, written beside them. The
  app still adds Google's package to its Xcode project, at that commit.
- **It does what Google's Swift layer did for it**: every answer goes to the main queue, there is one delegate for the
  connections others ask for and one for the ones this device asks for, and what is not bytes is cancelled.
- **No type of Google's is in the API.** The bindings are in a package nothing else names, and Google's enums come as
  numbers, so a value added later is read and does not end the app.
- **Before its first call it asks Google's classes** whether they have every method it is about to call. If one is
  missing, it calls nothing and the room is told that the radio failed to start.
- **`NearbyRadio` stays public.** An app can still give `IosNearbyLink` a radio of its own.

## Discarded alternatives

- **Only the Swift file.** It works today. But each app copies it and changes it by hand, the library can't build it
  or give it a version, and a change in `NearbyRadio` breaks it where only the app finds out.
- **Kotlin's import of Swift packages**, which would read Google's package with no copied headers. It is in Alpha
  since Kotlin 2.4.0, and nothing shows yet that it can import `NearbyCoreAdapter`. It is worth trying once this radio
  works.

## Consequences

- **`NearbyCoreAdapter` is a target of Google's package, not one of its products.** Nothing says it stays as it is
  from one commit to the next, so a version of the library is for one commit of `google/nearby`.
- **The headers here and the library the app links can differ**, and that fails on the phone, not in the build. The
  `checks` job compares the headers with Google's at that commit, and the radio asks before its first call. Neither
  sees a method that is still there and does something else.
- **Two places of Google's headers promise a value that is not there**: the answers to stopping to advertise and to
  look for others carry no error when all went well. The radio does not wait for those answers.
- **Kotlin's bindings to Objective-C are in Beta.** A later Kotlin can change how they are written.
- **The module is only built on a Mac**, and has no tests: they would need a double of Google's classes.
- **It was published once it had run on a device**, an iPad in a room with an Android phone. Until then the Swift file
  was the only radio an app could use. After that the file was taken out of the repository.
