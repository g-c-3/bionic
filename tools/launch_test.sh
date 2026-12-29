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

# The database: made on the first start, unreadable as plain SQLite, and opened again on the next start.
adb root >/dev/null && adb wait-for-device || fail "no root on the emulator"
DB=/data/data/$PKG/databases/chat.db
head=$(adb shell "head -c 15 $DB") || fail "no database was made"
[ -n "$head" ] || fail "the database is empty"
[ "$head" != "SQLite format 3" ] || fail "the database is not encrypted"
adb shell am force-stop "$PKG"
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" || fail "second start failed"
sleep 8
adb shell pidof "$PKG" >/dev/null || fail "app is not running after the second start"
adb logcat -d | grep -q 'FATAL EXCEPTION' && fail "crash on the second start"
adb logcat -d | grep -q 'MyourStore' && fail "the database did not open: $(adb logcat -d -s MyourStore | tail -3)"
echo "::notice title=Launch test::database is encrypted and reopens"
