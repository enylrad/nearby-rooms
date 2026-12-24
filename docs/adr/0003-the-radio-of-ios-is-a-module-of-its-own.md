# 0003. The radio of iOS is a module of its own

Date: 2026-12-25 · Status: accepted

## Context

The radio in Kotlin ([0002](0002-ios-radio-over-googles-objective-c.md)) names Google's Objective-C classes. Kotlin
links such classes strongly: whatever binary has that code in it must find those classes when it is linked.

An app finds them in Google's package. A test binary doesn't. Every module that runs tests on iOS builds one, with all
it depends on inside: the library itself, and each module of an app that uses the rooms.

## Decision

- **Two artifacts.** `nearby-rooms` has the rooms, both links and the `NearbyRadio` they ask for on iOS, with nothing
  of Google's in its code for iOS, and every test. `nearby-rooms-ios-radio` has the radio in Kotlin and nothing else.
- **The second depends on the first** as `api`: what it gives an app is an `IosNearbyLink`.
- **Only the module of the app that makes the framework** depends on the second. The rest of the app uses the rooms
  through the first.
- **Both are published together, with the same version**, and used with the same.

## Discarded alternatives

- **One artifact.** The tests of the library for iOS would stop linking, and so would those of every module of an app
  that uses the rooms, unless each one linked Google's code into its tests.

## Consequences

- **A module that depends on `nearby-rooms-ios-radio` can't have tests that run on iOS.** In an app that is the module
  that makes the framework, which usually has none.
- **The second artifact is an addition.** It can come out in a later version than the first and break nobody, and an
  app that writes its own radio never needs it.
- **The radio has no tests in this repository**, for the same reason it is apart.
- **This was reasoned from how Kotlin links, not tried**: nobody has built a test binary with the radio in it to see it
  fail.
