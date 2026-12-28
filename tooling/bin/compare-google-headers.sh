#!/bin/sh
# Fails unless the headers of Google Nearby Connections that the radio of iOS is bound to are, byte by byte, the ones
# of the commit written beside them, and the documents and the Xcode project of the sample name that commit. An app
# links the package at the commit it chooses: with other headers here, what fails is the app on the phone, and not this
# build.
set -eu

copy="nearby-rooms-ios-radio/src/nativeInterop/cinterop/google-nearby"
headers="connections/swift/NearbyCoreAdapter/Sources/Public/NearbyCoreAdapter"
commit=$(cat "$copy/COMMIT")

theirs=$(mktemp -d)
trap 'rm -rf "$theirs"' EXIT
git init --quiet "$theirs"
# As Google wrote them: on Windows git would change the line endings.
git -C "$theirs" config core.autocrlf false
git -C "$theirs" remote add origin https://github.com/google/nearby
# One commit, and of it only that folder and the files of the ones above it, the license among them: the repository
# is large.
git -C "$theirs" sparse-checkout set "$headers"
git -C "$theirs" fetch --quiet --depth 1 --filter=blob:none origin "$commit"
git -C "$theirs" checkout --quiet FETCH_HEAD

failed=0
diff -r "$theirs/$headers" "$copy/NearbyCoreAdapter" || failed=1
diff "$theirs/LICENSE" "$copy/LICENSE" || failed=1
xcode="sample/iosApp/iosApp.xcodeproj"
for document in docs/ios.md CHANGELOG.md "$xcode/project.pbxproj" \
    "$xcode/project.xcworkspace/xcshareddata/swiftpm/Package.resolved"; do
    if ! grep -q "$commit" "$document"; then
        echo "$document does not name the commit of $copy/COMMIT" >&2
        failed=1
    fi
done
[ "$failed" = 0 ] || { echo "The headers of Google Nearby Connections are not the ones of $commit" >&2; exit 1; }
echo "The headers are the ones of google/nearby at $commit"
