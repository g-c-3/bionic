#!/bin/sh
# Runs the tests that need a phone, on the CI emulator. A failure stops the release.
# The release build is removed first: the test build is signed with another key.
fail() {
    echo "::error title=Device test::$1"
    exit 1
}
adb uninstall io.github.gc3.myourai >/dev/null
if ! gradle ${VERIFY_EXTRA:-} connectedSideloadDebugAndroidTest --stacktrace >device.log 2>&1; then
    fail "$( (grep -E 'FAILED|Exception|Error:' device.log; grep -A20 'What went wrong' device.log) | head -40 | sed ':a;N;$!ba;s/%/%25/g;s/\n/%0A/g')"
fi
# A run that found no test also ends well, so the tests are counted.
ran=$(find app/build/outputs -path '*androidTest-results*' -name '*.xml' -exec cat {} + | grep -c '<testcase ')
[ "$ran" -gt 0 ] || fail "no device test ran"
echo "::notice title=Device test::$ran passed: an old database updates and keeps the chat"
