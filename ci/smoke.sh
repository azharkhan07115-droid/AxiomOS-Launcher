#!/usr/bin/env bash
set -euo pipefail
pkg=com.axiomos.launcher
mkdir -p evidence
adb install -r out/AxiomOs-Launcher.apk
adb logcat -c
adb shell am start -W -n "$pkg/dev.vitreo.launcher.MainActivity" | tee evidence/startup.txt
sleep 6
first=$(adb shell pidof "$pkg" | tr -d '\r')
test -n "$first"
adb exec-out screencap -p > evidence/home.png
adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
for i in 1 2 3; do
  adb shell input swipe 850 1100 85 1100 360
  sleep 1
  adb shell input swipe 85 1100 850 1100 360
  sleep 1
done
adb shell am start -W -n "$pkg/dev.vitreo.launcher.MainActivity" >/dev/null
sleep 2
adb shell input swipe 540 1500 540 400 290
sleep 2
adb exec-out screencap -p > evidence/drawer.png
adb shell uiautomator dump /sdcard/library.xml >/dev/null
adb shell cat /sdcard/library.xml | grep 'All apps' >/dev/null || { echo 'Missing All apps after swipe up'; exit 1; }
adb shell input keyevent BACK
sleep 2
adb shell dumpsys gfxinfo "$pkg" > evidence/frames.txt
grep -E 'Total frames|Janky frames|percentile' evidence/frames.txt || true
adb logcat -b crash -d > evidence/crash.txt
test "$(adb shell pidof "$pkg" | tr -d '\r')" = "$first"
if grep -q "$pkg" evidence/crash.txt; then cat evidence/crash.txt; exit 1; fi
