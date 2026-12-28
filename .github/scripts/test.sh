#!/bin/bash
set -x
adb install -r AutoClicker-v2.apk | tee install-result.txt
adb shell pm list packages | grep autoclicker | tee -a install-result.txt
adb shell pm grant com.reyhon.autoclicker android.permission.POST_NOTIFICATIONS
adb shell monkey -p com.reyhon.autoclicker -c android.intent.category.LAUNCHER 1
sleep 3
adb exec-out screencap -p > screenshot-v2-home.png
adb shell dumpsys window windows | grep -i mCurrentFocus | tee -a install-result.txt
