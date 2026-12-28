# nearby-rooms

A Kotlin Multiplatform library that gives apps for Android and iOS rooms between nearby phones, with no internet. It
knows nothing about the apps that use it: a name, a rule or a text of one of them has no place here.

The rules that hold in any repository of the owner (working together, code, tests, git) are in
`.claude/rules/general/`. Claude Code loads both; with another assistant, read them. Before writing Kotlin, read
[.claude/rules/kotlin.md](.claude/rules/kotlin.md).

## What is particular here

- **The public API is a promise.** Everything public has KDoc and is there because an app needs it; the rest is
  `internal`. The compiler refuses a declaration that doesn't say which of the two it is, and detekt a public one
  without KDoc. What breaks an app that uses it says so in the pull request.
- **`nearby-rooms/api/` is what an app compiles against**, written by Kotlin, and `check` fails when the code no longer
  matches it. After changing the public API on purpose, run `./gradlew updateKotlinAbi` and commit what it writes: the
  pull request then shows what an app would notice. A line taken away or changed there breaks apps. The radio of iOS
  has no such file, since only a Mac builds it.
- **What travels between phones is a promise too.** `Envelope` and the types inside it are read by phones with other
  versions of the library. A change in their shape raises `Envelope.PROTOCOL` and breaks: two versions stop meeting.
  `OldPhoneTest` plays a phone with 0.1.0, letter by letter: what changes how a room behaves adds its case there.
- **The documents change with the code**, in the same pull request: the README, the guide in `docs/` that tells what
  changed, and `CHANGELOG.md` when an app would notice. A decision that is expensive to undo comes with its file in
  `docs/adr/`.
- **detekt has to be able to compile the code**, or `check` fails. It knows no compiler plugin, so it can't see what
  one generates: serialize with `Json.encodeToString<T>(value)`, and not with `T.serializer()`.
- **`sample/` is an app that uses the library**, to try it between real phones: see its
  [README](sample/README.md). It is never published, and the library knows nothing of it either.
- **The radio is the only part that touches a platform**: it is a `NearbyLink`. Rooms, members and messages are common
  code, tested with `InMemoryNetwork`.
- **`nearby-rooms-ios-radio` is only built on a Mac**, and so is `sample/ios`, which uses it. It is bound to the
  Objective-C headers of Google Nearby Connections, copied into it from one commit of `google/nearby`. They are never
  edited: to change them, copy the ones of another commit and write it in `COMMIT`, beside them.
  `tooling/bin/compare-google-headers.sh` compares both.
  [`docs/updating-google-nearby.md`](docs/updating-google-nearby.md) has every step.
- **Kotlin is not raised lightly.** An app can't use a library built with a newer Kotlin than its own.
- Branches start from `develop`: `feature/<name>`, `fix/<topic>`, `docs/<topic>`, `build/<topic>` or
  `ci/<topic>`. Pull requests into `develop` are squashed. `master` holds released versions only, and is born
  with the first one.
- **Which number a change raises** is in [docs/RELEASING.md](docs/RELEASING.md#which-number-goes-up): the last one only
  for a fix that asks nothing of an app. A change that asks for more than `VERSION_NAME` says raises it in the same pull
  request, also in `CHANGELOG.md` and in the snapshot that `README.md` names.
- The version is `VERSION_NAME` in `gradle.properties`, always a snapshot: `master` is released without that ending.
  `./gradlew publishToMavenLocal` publishes on this computer what a release would upload; only on a Mac does that
  include the radio of iOS.
- A merge into `develop` that changes the library publishes its snapshot, and a merge into `master` signs and uploads a
  release. No version is released without the owner: they merge into `master`, and they press Publish in Maven Central.
  The steps are in [docs/RELEASING.md](docs/RELEASING.md).

## Checks

`./gradlew check assemble` and `node --test "tooling/**/*.test.ts"`: the hooks run both before a push. On Windows and
Linux the code for iOS only compiles, and `nearby-rooms-ios-radio` and `sample/ios` not even that. The iOS tests run on
a Mac, in the `ios` job of every pull request, which also builds those two. When GitHub has no Mac for it,
`.github/workflows/retry.yml` starts it again up to three times; a job that failed by itself is never started again.
