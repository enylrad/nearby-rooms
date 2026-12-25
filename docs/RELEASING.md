# Releasing

**No version is released without the owner.** They say yes to the upload and to the tag, and they press Publish. Maven
Central never deletes a version or lets it be replaced: what is wrong in one is fixed in the next.

## Snapshots

Between releases `develop` has a snapshot, `VERSION_NAME=<next version>-SNAPSHOT` in `gradle.properties`. A merge that
changes the library publishes it by itself, with `.github/workflows/snapshot.yml`: the owner said yes when they merged.
The next one takes its place, and Maven Central drops it after 90 days. To publish it again:

```shell
gh workflow run snapshot.yml --ref develop
```

It is refused once that version is released: `VERSION_NAME` has to be the next one by then. The portal takes snapshots
only while they are enabled for `io.github.enylrad`, in
[its namespaces](https://central.sonatype.com/publishing/namespaces).

## The steps

1. **Rehearse**, with `develop` still in its snapshot. `./gradlew publishToMavenLocal` leaves on this computer what a
   release would upload. Build a real app against it, with a `mavenLocal()` that is never committed: its release build
   for Android, and its iOS app on a Mac. It is the only time anybody uses the library as it will be published. Only a
   Mac leaves all of it: on any other computer `nearby-rooms-ios-radio` comes out with nothing for iOS inside.
2. **Version**, on a `release/<version>` branch from `develop`: `VERSION_NAME=<version>` in `gradle.properties`, and
   the date of the version in `CHANGELOG.md`. Commit `chore(release): <version>` and open a pull request into
   `develop`. Both jobs of CI have to pass on it, though GitHub only asks for `checks`. If it finds no Mac for `ios`,
   the steps of that job are run on another Mac, and the pull request says so.
3. **Upload**, with the owner's yes, once that pull request is merged:
   ```shell
   gh workflow run release.yml --ref develop
   ```
   The workflow refuses any other branch and any snapshot. It signs every file and uploads them to Maven Central, where
   they wait. Nothing is public yet. From here to the tag, nothing else is merged into `develop`.
4. **Look at it** in [the portal](https://central.sonatype.com/publishing/deployments) before going on:
   - The deployment says *Validated*.
   - It has the seven artifacts, with the right version: `nearby-rooms`, `nearby-rooms-android`,
     `nearby-rooms-iosarm64` and `nearby-rooms-iossimulatorarm64`, and `nearby-rooms-ios-radio`,
     `nearby-rooms-ios-radio-iosarm64` and `nearby-rooms-ios-radio-iossimulatorarm64`.
   - Each one has its `.pom`, its `.module`, its sources and its javadoc, and a signature (`.asc`) beside every file.

   If it failed, or something is missing, drop it there and fix it with a pull request like any other. There is no tag
   and no `master` to undo yet.
5. **Into `master`, then tag**, with the owner's yes:
   ```shell
   gh pr create --base master --head develop --title "chore(release): <version>"
   ```
   The owner merges it with a merge commit, and then:
   ```shell
   git fetch origin && git switch master && git pull
   git tag v<version> && git push origin v<version>
   ```
   The first release has no `master` to go to. Instead of that pull request, it is born from `develop`, and then come
   the same two lines:
   ```shell
   git fetch origin
   gh api "repos/{owner}/{repo}/git/refs" -f ref=refs/heads/master -f sha="$(git rev-parse origin/develop)"
   ```
6. **Publish.** The owner presses Publish on the deployment. From then on the version is public, for good.
7. **Back to a snapshot**: a pull request into `develop` with `VERSION_NAME=<next version>-SNAPSHOT`, and a new section
   in `CHANGELOG.md`.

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
