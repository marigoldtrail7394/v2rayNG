#!/usr/bin/env bash
set -x
APK=$(find V2rayNG/app/build/outputs/apk -name '*x86_64*.apk' | head -n 1)
echo "APK=$APK"
adb install -r "$APK" || exit 1
TESTAPK=$(find V2rayNG/app/build/outputs/apk -path '*androidTest*' -name '*.apk' | head -n 1)
echo "TESTAPK=$TESTAPK"
adb install -r "$TESTAPK" || exit 1
adb shell am instrument -w -e class com.v2ray.ang.SeedScreenshotTest com.v2ray.ang.x.test/androidx.test.runner.AndroidJUnitRunner
adb shell pm grant com.v2ray.ang.x android.permission.POST_NOTIFICATIONS || true
adb shell monkey -p com.v2ray.ang.x -c android.intent.category.LAUNCHER 1
sleep 8
adb shell screencap -p /sdcard/home.png
adb pull /sdcard/home.png screenshot-v11-home.png
# Tap Servers tab via uiautomator bounds
adb shell uiautomator dump /sdcard/ui.xml
adb pull /sdcard/ui.xml /tmp/ui.xml
python3 - <<'PY'
import re, subprocess
xml = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
m = re.search(r'text="Servers"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
if not m:
    m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"[^>]*text="Servers"', xml)
if m:
    x = (int(m.group(1))+int(m.group(3)))//2
    y = (int(m.group(2))+int(m.group(4)))//2
else:
    x, y = 540, 2280
print("tap", x, y)
subprocess.run(["adb","shell","input","tap",str(x),str(y)])
PY
sleep 5
adb shell screencap -p /sdcard/servers.png
adb pull /sdcard/servers.png screenshot-v11-servers.png
adb logcat -d > logcat-v11.txt || true
grep -iE "v2ray|import|exception|error" logcat-v11.txt | tail -n 200 > logcat-tail.txt || true
ls -la screenshot-v11-*.png
file screenshot-v11-*.png
