#!/bin/sh
# Runs the tests that need a phone, on the CI emulator. A failure stops the release.
# The release build is removed first: the test build is signed with another key.
adb uninstall io.github.gc3.myourai >/dev/null
if ! gradle ${VERIFY_EXTRA:-} connectedSideloadDebugAndroidTest --stacktrace >device.log 2>&1; then
    log=$( (grep -E 'FAILED|Exception|Error:' device.log; grep -A20 'What went wrong' device.log) | head -40 | sed ':a;N;$!ba;s/%/%25/g;s/\n/%0A/g')
    echo "::error title=Device test::$log"
    exit 1
fi
echo "::notice title=Device test::an old database updates and keeps the chat"
