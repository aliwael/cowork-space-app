#!/usr/bin/env bash
# 1. UI tests over every screen (debug build). 2. The minified release build must launch.
set -uo pipefail

app=com.gazahub.gazahub_app
activity="$app/com.gazahub.app.MainActivity"

annotate() { # level title text
  local msg=${3//'%'/'%25'}
  echo "::$1 title=$2::${msg//$'\n'/'%0A'}"
}

# Retries only when the artifact repository rate-limits the runner, never on a test failure.
run_tests() {
  for attempt in 1 2 3 4; do
    adb logcat -c
    # The tests use their own fake server; the default address must reach nobody.
    ./gradlew :app:connectedDebugAndroidTest -PapiBaseUrl=https://example.invalid 2>&1 | tee test.log && return 0
    grep -q 'status code 429' test.log || return 1
    sleep $((attempt * 60))
  done
  return 1
}

if ! run_tests; then
  results=app/build/outputs/androidTest-results
  annotate error "UI tests failed" "$( { grep -rhA12 '<failure' "$results" ||
    { grep -E '^e: |Test run failed|Tests on .* failed|INSTALL_|Exception' test.log; grep -A14 'What went wrong' test.log; tail -n 15 test.log; }; } | head -n 50)"
  annotate error "Crash log" "$(adb logcat -d -b crash | head -n 40)"
  exit 1
fi
annotate notice "UI tests" "Every screen test passed."

# The release APK is unsigned here, so sign a copy with a throwaway key.
release=$(find "$1" -name '*release*.apk' | head -n 1)
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -n 1)
keytool -genkeypair -keystore throwaway.jks -storepass android -keypass android -alias t \
  -keyalg RSA -keysize 2048 -validity 1 -dname CN=ci
"$tools/apksigner" sign --ks throwaway.jks --ks-pass pass:android --out release-test.apk "$release"

adb uninstall "$app" >/dev/null 2>&1
adb install -g release-test.apk || exit 1
adb logcat -c
adb shell am start -W -n "$activity"
sleep 15
# A notification intent with hostile extras must not crash the exported activity.
adb shell am start -n "$activity" --es type new_order --es order_id "../../x" --es notification_id "../read-all"
sleep 5
# Nor may another app steer the navigation library into an internal screen.
adb shell am start -n "$activity" --eia android-support-nav:controller:deepLinkIds 1,2 \
  -a android.intent.action.VIEW -d "android-app://androidx.navigation/finance"
sleep 3

crash=$(adb logcat -d -b crash)
if [ -n "$crash" ] || ! adb shell pidof "$app" >/dev/null; then
  annotate error "Release build crashed" "$(printf '%s' "$crash" | head -n 40)"
  exit 1
fi
annotate notice "Release smoke test" "The minified release build launched and is still running."
