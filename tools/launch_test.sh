#!/bin/sh
# Installs the APK on the CI emulator, opens it and fails on a crash.
set -u
PKG=io.github.gc3.myourai
fail() {
    log=$(adb logcat -d -v brief | grep -A25 'FATAL EXCEPTION' | head -40 | sed ':a;N;$!ba;s/%/%25/g;s/\n/%0A/g')
    echo "::error title=Launch test::$1%0A$log"
    exit 1
}
adb install -r "$1" || fail "install failed"
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" || fail "start failed"
sleep 8
adb shell pidof "$PKG" >/dev/null || fail "app is not running"
adb logcat -d | grep -q 'FATAL EXCEPTION' && fail "crash after start"
echo "::notice title=Launch test::app opened and stayed open"
