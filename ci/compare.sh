#!/usr/bin/env bash
# This script uses disposable Actions emulators only. Never run it against a user's phone.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
pkg=com.axiomos.launcher
activity="$pkg/dev.vitreo.launcher.MainActivity"
mkdir -p evidence
adb shell wm size 720x1600
adb shell wm density 320
sleep 2
adb shell wm size
adb shell getprop ro.hardware.egl
adb shell grep MemTotal /proc/meminfo
adb shell input keyevent HOME
sleep 3
stock=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1 | cut -d/ -f1 | tr -d '\r')
echo "Emulator home = $stock"
collect(){
  local app=$1 label=$2
  adb shell dumpsys gfxinfo "$app" framestats > "evidence/$label.txt"
  echo "== $label =="
  grep -E 'Total frames|Janky frames:|^[0-9]+th percentile|Number Slow' "evidence/$label.txt" || true
}
drawer(){
  adb shell input swipe 360 1020 360 320 290
  sleep 1.5
  adb shell input keyevent BACK
  sleep 1.5
}
sample(){
  local app=$1 label=$2
  echo "Testing $label"
  drawer
  adb shell dumpsys gfxinfo "$app" reset >/dev/null
  for i in 1 2 3; do drawer; done
  collect "$app" "$label-drawer"
  if [[ "$app" == "$pkg" ]]; then
    adb shell am start -W -n "$activity" >/dev/null
    sleep 2
    adb shell dumpsys gfxinfo "$app" reset >/dev/null
    for i in 1 2 3; do
      adb shell input swipe 625 770 70 770 360
      sleep 1.5
      adb shell input swipe 70 770 625 770 360
      sleep 1.5
    done
    collect "$app" "$label-pages"
  fi
}
if [[ "$stock" =~ ^[a-zA-Z0-9_.]+$ && "$stock" != android && "$stock" != "$pkg" ]]; then
  sample "$stock" system
fi
if [ -f previous/AxiomOs-Launcher.apk ]; then
  (cd previous && sha256sum -c SHA256SUMS)
  adb install previous/AxiomOs-Launcher.apk
  adb shell am start -W -n "$activity" | tee evidence/baseline-startup.txt
  sleep 6
  sample "$pkg" baseline
  # This instance was created just above on the clean emulator.
  adb uninstall "$pkg"
fi
adb install out/AxiomOs-Launcher.apk
adb logcat -c
adb shell am start -W -n "$activity" | tee evidence/startup.txt
sleep 6
first=$(adb shell pidof "$pkg" | tr -d '\r')
test -n "$first"
adb exec-out screencap -p > evidence/home.png
sample "$pkg" candidate
adb shell am start -W -n "$activity" >/dev/null
sleep 2
adb shell input swipe 360 1020 360 320 290
sleep 2
adb exec-out screencap -p > evidence/drawer.png
adb shell uiautomator dump /sdcard/library.xml >/dev/null
adb shell cat /sdcard/library.xml | grep "All apps" >/dev/null
adb shell input keyevent BACK
sleep 2
python3 ci/home_ui.py
adb logcat -b crash -d > evidence/crash.txt
test "$(adb shell pidof "$pkg" | tr -d '\r')" = "$first"
if grep -q "$pkg" evidence/crash.txt; then cat evidence/crash.txt; exit 1; fi
python3 ci/frames.py evidence
