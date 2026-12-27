#!/usr/bin/env bash
set -x
APK=$(find V2rayNG/app/build/outputs/apk -name '*x86_64*.apk' | head -n 1)
echo "APK=$APK"
adb install -r "$APK" || exit 1
adb shell pm grant com.v2ray.ang.x android.permission.POST_NOTIFICATIONS || true
adb shell monkey -p com.v2ray.ang.x -c android.intent.category.LAUNCHER 1
sleep 8
# Import three dummy configs so the servers list shows names/rows.
python3 - <<'PY'
import subprocess, urllib.parse, time
cfgs = [
 "vless://11111111-1111-4111-8111-111111111111@nl1.example.com:443?encryption=none&security=tls&sni=nl1.example.com&type=tcp#Netherlands-Amsterdam-01",
 "vless://22222222-2222-4222-8222-222222222222@de1.example.com:443?encryption=none&security=tls&sni=de1.example.com&type=ws&path=%2Fws#Germany-Frankfurt-02",
 "trojan://dummy-password@fi1.example.com:443?security=tls&sni=fi1.example.com&type=tcp#Finland-Helsinki-03",
]
for c in cfgs:
    url = "v2rayng://install-config?url=" + urllib.parse.quote(c, safe="")
    # adb shell re-parses the command; escape & so the query survives.
    subprocess.run(["adb","shell","am","start","-a","android.intent.action.VIEW","-d","'" + url + "'"])
    time.sleep(4)
PY
sleep 5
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
