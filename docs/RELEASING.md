# Releasing

**No version is released without the owner.** They merge into `master`, which signs it and uploads it, and they press
Publish. Maven Central never deletes a version or lets it be replaced: what is wrong in one is fixed in the next.

| What is merged | What is published |
| --- | --- |
| A change of the library, into `develop` | `<version>-SNAPSHOT`, at once |
| `develop`, into `master` | `<version>`, which waits in Maven Central until the owner presses Publish |

`VERSION_NAME` in `gradle.properties` is always a snapshot, on both branches: a release takes that ending off by
itself. So whoever builds the tag of a version gets its snapshot, unless they add `-PVERSION_NAME=<version>`.

## Which number goes up

**The last number is safe to take without reading anything**: an app that goes from `0.3.0` to `0.3.1` changes nothing
in its code or its build, and its phones still meet the ones that have `0.3.0`. Whatever asks for more than that raises
the middle one. A version takes the highest number that any of its changes asks for.

| What changes | Until `1.0.0` | From `1.0.0` on |
| --- | --- | --- |
| A fix, also of how the radio behaves, that leaves the public API as it was | Last | Last |
| Something public that is new or deprecated, or one more platform | Middle | Middle |
| A later Kotlin, commit of `google/nearby` or `play-services-nearby` | Middle | Middle |
| Something that breaks an app, or leaves its phones without meeting the ones of the version before | Middle | First |

**What breaks an app** is whatever makes it change its code to go on working as it did:

- A line taken away or changed in `nearby-rooms/api/`. The radio of iOS has no such file, so there it is seen in the
  code.
- A function without a body added to an interface that apps implement, such as `NearbyLink`. Or a value added to an
  enum, or a type to a sealed interface such as `JoinResult`, that they go through with `when`. In `nearby-rooms/api/`
  all of these look like something new. `Room` and `HostedRoom` don't count:
  [only the library implements them](adr/0005-a-room-is-given-its-rules-and-its-host-keeps-them.md).
- A call that is refused and was not before, a new permission, or a later Android or iOS as the oldest one. No line
  there changes: `0.3.0` broke apps, and what Android and iOS have in `nearby-rooms/api/` stayed the same.

Apart from a call that is now refused, an app that counted on a fault is not broken by its fix, as long as the documents
never promised what the fault did.

**Phones stop meeting** when `Envelope.PROTOCOL` goes up ([why](adr/0001-phones-meet-only-with-the-same-version.md)),
and also when the radio looks for others in a way that the version before does not see, such as with another `Strategy`.

**`1.0.0` comes when the owner decides**, and no change asks for it. It is a promise: from then on, what breaks comes
only with a new first number. It is [Semantic Versioning](https://semver.org/spec/v2.0.0.html), which leaves open what
the numbers mean before `1.0.0`: until then, what is said here is the promise.

## Snapshots

A merge into `develop` that changes the library publishes it by itself, with `.github/workflows/snapshot.yml`: the owner
said yes when they merged. The next one takes its place, and Maven Central drops it after 90 days. To publish it again:

```shell
gh workflow run snapshot.yml --ref develop
```

It is refused once that version is released: `VERSION_NAME` has to be the next one by then. The portal takes snapshots
only while they are enabled for `io.github.enylrad`, in
[its namespaces](https://central.sonatype.com/publishing/namespaces).

## A release

1. **Rehearse** with the snapshot of `develop`, in a real app: its release build for Android, and its iOS app on a
   device. It is the same that will be released, and the last time that something wrong costs nothing.
   [What to try between phones](trying-on-phones.md) has the steps, with the sample.
2. **Into `master`.** `CHANGELOG.md` has to have the section of the version, `## <version>`, and the section has to
   name the commit of `google/nearby` it was tried with on iOS in the rehearsal.
   ```shell
   gh pr create --base master --head develop --title "chore(release): <version>"
   ```
   The owner merges it with a merge commit, and with that says yes to the upload. Nothing else goes into `master`.
3. **The upload** is `.github/workflows/release.yml`. It runs every check and the tests of iOS, signs and uploads.
   Once Maven Central says that what it got is valid, it puts the tag `v<version>` and drafts the release in GitHub,
   with what `CHANGELOG.md` says of the version. Nothing is public yet.
4. **Look at it** in [the portal](https://central.sonatype.com/publishing/deployments):
   - The deployment says *Validated*.
   - It has the eight artifacts, with the right version: `nearby-rooms`, `nearby-rooms-android`, `nearby-rooms-jvm`,
     `nearby-rooms-iosarm64` and `nearby-rooms-iossimulatorarm64`, and `nearby-rooms-ios-radio`,
     `nearby-rooms-ios-radio-iosarm64` and `nearby-rooms-ios-radio-iossimulatorarm64`.
   - Each one has its `.pom`, its `.module`, its sources and its javadoc, and a signature (`.asc`) beside every file.
5. **Publish.** The owner presses Publish on the deployment. From then on the version is public, for good. Then
   they publish the draft among [the releases](https://github.com/enylrad/nearby-rooms/releases), which tells whoever
   watches the repository.
6. **The next one**: a pull request into `develop` with `VERSION_NAME=<next version>-SNAPSHOT`, its section in
   `CHANGELOG.md`, and the snapshot that `README.md` names. Until then no snapshot is published, because the version is
   already released. The next version is the one with the last number raised. The first pull request that
   [asks for more](#which-number-goes-up) raises it, in the three places.

When the portal refuses what was uploaded, the run fails with what it found wrong, and neither is put.

### When something is wrong before Publish

Nothing is public. Drop the deployment in the portal, and take the draft and the tag away if they were put:

```shell
gh release delete "v<version>" --yes
gh api -X DELETE "repos/{owner}/{repo}/git/refs/tags/v<version>"
```

Fix it with a pull request into `develop`, and go back to step 2. When there was nothing to fix, upload it again:

```shell
gh workflow run release.yml --ref master
```

### The first one

There is no `master` to merge into: it is born from `develop`, with the owner's yes, and that starts the upload. Then
the rules of the branch are turned on:

```shell
git fetch origin
gh api "repos/{owner}/{repo}/git/refs" -f ref=refs/heads/master -f sha="$(git rev-parse origin/develop)"
gh api "repos/{owner}/{repo}/rulesets" --input .github/rulesets/master.json
```

## The keys

The owner creates them and types them. An AI assistant never sees their values. They are secrets of the repository,
set with `gh secret set <name>`, which asks for the value.

- **`MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD`** are a user token of the portal. If it leaks, anybody can
  upload as `io.github.enylrad`: revoke it in the portal and make another.
- **`SIGNING_KEY` and `SIGNING_KEY_PASSWORD`** are the private GPG key, in ASCII armor, and its passphrase. If it leaks,
  anybody can sign as the library: revoke the key on the key servers and sign with a new one.

The public half of the GPG key is on a public key server, where Maven Central looks for it to check each signature.
Keep a copy of the private half and of its revocation certificate somewhere safe.

A new secret gets its line here. None is ever in the repository, not even in a test.
