# 0004. A version is for one commit of Google's

Date: 2026-12-25 · Status: accepted

## Context

On Android, Nearby Connections comes with Google Play services, at a version the library declares. On iOS it is a
Swift package that the app adds to its Xcode project, and Google gives it no versions: its repository has one tag for
iOS, from 2021, so an app chooses a commit.

The radio in Kotlin ([0002](0002-ios-radio-over-googles-objective-c.md)) is built against the headers of one commit,
copied into this repository. The app links whichever commit it chose. If they differ, nothing fails in a build: it
fails on the phone.

## Decision

- **Each version of the library names one commit of `google/nearby`**: the one its headers come from, and the one it
  was tried with.
- **It is written once**, in `COMMIT` beside the headers. The guide for iOS and the changelog repeat it, and the
  `checks` job fails when the headers are not the ones of that commit, or when either document names another.
- **An app that uses the radio in Kotlin adds Google's package at that commit**, and no other.
- **Moving to another commit is at least a minor version**, with its own trial on devices:
  [how](../updating-google-nearby.md).

## Discarded alternatives

- **Any commit, as long as it builds.** What breaks between two commits of Google's is seldom a build: it is a method
  that is gone, or one that behaves differently, found by a user in a room.

## Consequences

- **The app writes the commit by hand in Xcode.** A `Package.swift` in this repository could fix it for the app. It is
  left for later: it is one more thing to keep.
- **An app can't take a fix of Google's by itself.** It waits for a version of the library built for that commit.
- **For an app with its own radio in Swift the commit is advice**: it is the one the example was tried with.
- **The radio asks before its first call** whether the linked library has the methods it calls, so a wrong commit
  shows as a radio that fails to start. That does not see a method that is still there and does something else.
