#!/usr/bin/env bash
set -euo pipefail
apk=$(find upstream/termux-app/app/build/outputs/apk/debug -name '*x86_64*.apk' -print -quit)
adb install "$apk"
adb shell am start -W -n com.termux/com.termux.app.TermuxActivity
for attempt in {1..120}; do
    if adb shell run-as com.termux test -x files/usr/bin/login &&
       adb shell uiautomator dump /sdcard/termux-ui.xml >/dev/null &&
       adb shell cat /sdcard/termux-ui.xml | grep -q '终端'; then
        break
    fi
    sleep 2
done
adb shell run-as com.termux test -x files/usr/bin/login
adb shell cat /sdcard/termux-ui.xml | grep -q '终端'
adb shell input text 'touch%s~/termux-x-shell-test'
adb shell input keyevent KEYCODE_ENTER
for attempt in {1..10}; do
    if adb shell run-as com.termux test -f files/home/termux-x-shell-test; then exit 0; fi
    sleep 1
done
adb logcat -d -b crash
exit 1
