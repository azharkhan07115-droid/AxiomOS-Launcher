#!/usr/bin/env bash
set -eu
# Use only in a fresh disposable CI emulator. This step never runs in the launcher.
test "${GITHUB_ACTIONS:-}" = true
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
adb shell locksettings set-pin 501846
chmod +x gradlew
./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.vitreo.launcher.SpaceDeviceTest
