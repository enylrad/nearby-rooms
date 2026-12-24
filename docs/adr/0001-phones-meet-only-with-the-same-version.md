# 0001. Phones meet only with the same version

Date: 2026-12-24 · Status: accepted

## Context

The phones in a room talk to each other with no server between them, and each one has the version of the app its owner
happened to install. Nothing can translate between two versions, and a phone that gets a message it doesn't understand
has nobody to ask.

What they say is JSON, written and read by `kotlinx.serialization` from the classes of `Envelope`
([what travels](../architecture.md#what-travels)). The messages of the app travel inside, as text the library never
reads.

Before this was written down, a guest with one field more in its first message got no answer at all: the host could
not read it, hung up ten seconds later, and the guest was told the host was unreachable
([pull request 9](https://github.com/enylrad/nearby-rooms/pull/9)).

## Decision

- **Two numbers say what a phone speaks.** `Envelope.PROTOCOL` is the version of the messages of the library, and
  `appVersion`, which the app gives `NearbyRooms`, the version of its own.
- **A guest says both first**, in `hello`. A host lets in only a guest with its own two numbers. Any other is told
  `VERSION_MISMATCH`.
- **`hello` is read by any version.** It is the only message read before knowing who wrote it, so it and the `Profile`
  inside it skip the fields they don't know.
- **Every other message is exact.** It comes after that check, from a phone with the same version. With a field too
  many or one missing it is not a message, and is ignored.
- **A change in the shape of a message raises `PROTOCOL`**, and the version of the library that carries it breaks: its
  phones no longer meet the ones before it.

## Discarded alternatives

- **Every message skips what it doesn't know.** Two versions would share a room while understanding each other in
  part, and a member list or a refusal read by halves is worse than no room. It would also let a stranger's message
  through with anything inside.
- **A host that speaks the older version of the two.** The library would carry every format it ever had, each with its
  tests, to save the users an update that the app can simply ask them for.

## Consequences

- **Phones with different versions of the messages can't share a room** until both update. The app can tell which is
  the case, because the refusal says so.
- **Three things can never change**, since every later version depends on an earlier one reading them: the fields
  `hello` has today, the shape of `refused`, and the name of `VERSION_MISMATCH`.
- **Adding a field to `hello` or to `Profile` needs no new `PROTOCOL`**, as long as it has a default. It is the one
  change that doesn't break.
- **Anything else that travels does**: a field of `Member`, a value of `JoinRefusal` or of `ClosedReason`. All three
  are public types, so a change in them is also a change in the API.
- **`EnvelopeTest` has the JSON of each message**, so a rename in Kotlin that changes what travels fails a test instead
  of reaching a phone.
- **`PROTOCOL` is 2 in the first published version.** It was 1 before a `Profile` had a `key`, and no published version
  ever spoke it.
