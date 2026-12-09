#!/usr/bin/env bash
set -euo pipefail
diagnose() {
    adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' || true
    adb shell run-as com.termux ls -ld files/home files/usr/bin/login || true
    adb shell cat /sdcard/termux-ui.xml | head -c 12000 || true
    adb logcat -d -b crash | tail -100 || true
    adb logcat -d -s TermuxInstaller TermuxActivity TermuxService AndroidRuntime | tail -120 || true
}
trap diagnose ERR
apk=dist/Termux-X-x86_64.apk
adb install "$apk"
adb shell am start -W -n com.termux/com.termux.app.TermuxActivity
for attempt in {1..35}; do
    if adb shell run-as com.termux test -x files/usr/bin/login &&
       adb shell uiautomator dump /sdcard/termux-ui.xml >/dev/null &&
       adb shell cat /sdcard/termux-ui.xml | grep -q '终端'; then
        break
    fi
    sleep 2
done
adb shell run-as com.termux test -x files/usr/bin/login
adb shell cat /sdcard/termux-ui.xml | grep -q '终端'
adb shell cat /sdcard/termux-ui.xml > "$RUNNER_TEMP/termux-ui.xml"
coords=$(python3 - "$RUNNER_TEMP/termux-ui.xml" <<'PYCODE'
import re, sys
from xml.etree import ElementTree
nodes = ElementTree.parse(sys.argv[1]).iter("node")
terminal = next(n for n in nodes if n.get("resource-id") == "com.termux:id/terminal_view" or n.get("class") == "com.termux.view.TerminalView")
x, y, right, bottom = map(int, re.findall(r"\d+", terminal.get("bounds")))
print((x + right) // 2, (y + bottom) // 2)
PYCODE
)
read -r x y <<< "$coords"
adb shell input tap "$x" "$y"
sleep 1
adb shell dumpsys input_method | grep -m1 mServedView || true
# Send physical key events separately: shell metacharacters and IME escaping cannot alter the command.
adb shell input keyevent KEYCODE_T KEYCODE_O KEYCODE_U KEYCODE_C KEYCODE_H KEYCODE_SPACE KEYCODE_A KEYCODE_L KEYCODE_I KEYCODE_V KEYCODE_E
adb shell input keyevent KEYCODE_ENTER
for attempt in {1..10}; do
    if adb shell run-as com.termux test -f files/home/alive; then
        python3 .github/scripts/test-storage-navigation.py
        exit 0
    fi
    sleep 1
done
adb shell run-as com.termux ls -la files/home
adb shell ps -A | grep -E 'com.termux|bash|login' || true
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
adb shell uiautomator dump /sdcard/termux-ui.xml >/dev/null || true
diagnose
exit 1
