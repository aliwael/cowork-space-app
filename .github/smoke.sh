#!/usr/bin/env bash
# Install, launch and check that the app is still alive after its first screens loaded.
set -euo pipefail

app=com.gazahub.gazahub_app
adb install -g "$1"
adb logcat -c
adb shell am start -W -n "$app/com.gazahub.app.MainActivity"
sleep 15

# A tapped-notification intent with hostile extras must not crash the exported activity.
adb shell am start -n "$app/com.gazahub.app.MainActivity" \
  --es type new_order --es order_id "../../x" --es notification_id "../read-all"
sleep 5

crash=$(adb logcat -d -b crash)
if [ -n "$crash" ] || ! adb shell pidof "$app" >/dev/null; then
  msg=$(printf '%s' "$crash" | head -n 40)
  msg=${msg//'%'/'%25'}
  echo "::error title=App crashed on the emulator::${msg//$'\n'/'%0A'}"
  exit 1
fi
echo "::notice title=Smoke test::The app launched and is still running."
