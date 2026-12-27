# Contributing

Thanks for your interest in nearby-rooms.

## Issues are welcome

If something doesn't work or you have an idea, [open an
issue](https://github.com/enylrad/nearby-rooms/issues/new/choose) with one of the two forms. Anybody who sees this
repository sees its issues: **never post data of a real person**, yours included.

Radios behave differently on each phone, so say which devices were involved and whether Wi-Fi and Bluetooth were on.

## Pull requests aren't accepted for now

One person maintains the library and tries every change on real phones, so pull requests from outside are closed
without review. If that changes, this file will say how to take part. The license lets you fork it.

## Building it

```shell
git config core.hooksPath .githooks
./gradlew check assemble
```

It needs the Android SDK and Node.js, for the checks of the commit messages. The iOS tests need a Mac:
`./gradlew iosSimulatorArm64Test`.

`./gradlew :sample:android:installDebug` puts [the sample](sample/README.md) on a phone, to try a change between real
ones: [what to try](docs/trying-on-phones.md).
