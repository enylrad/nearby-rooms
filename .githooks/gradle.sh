# Shared by the hooks: runs Gradle from the repository root with a JDK.
# Android Studio's JDK is used when JAVA_HOME isn't set.
cd "$(git rev-parse --show-toplevel)" || exit 1
if [ -z "$JAVA_HOME" ]; then
    for jdk in "/c/Program Files/Android/Android Studio/jbr" \
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
        "/opt/android-studio/jbr"; do
        if [ -d "$jdk" ]; then
            export JAVA_HOME="$jdk"
            break
        fi
    done
fi

# Git ignores local.properties, so a worktree or another clone does not have the one that says where the SDK is.
if [ -z "$ANDROID_HOME" ] && [ ! -f local.properties ]; then
    for sdk in "$LOCALAPPDATA/Android/Sdk" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
        if [ -d "$sdk" ]; then
            export ANDROID_HOME="$sdk"
            break
        fi
    done
fi

gradle() {
    sh ./gradlew --quiet "$@"
}
