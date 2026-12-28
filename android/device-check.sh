#!/usr/bin/env bash
set -euo pipefail
if [[ ! -c /dev/kvm ]]; then
  echo '::warning::No KVM on this runner. Device testing skipped.'
  exit 0
fi
if [[ ! -w /dev/kvm ]]; then
  sudo setfacl -m "u:$(id -un):rw" /dev/kvm
fi
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
image='system-images;android-35;google_apis;x86_64'
sdkmanager "emulator" "$image"
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd --force --name football --package "$image" --device pixel_4
avd=$(find "$HOME" -name football.ini -print -quit)
test -s "$avd"
export ANDROID_AVD_HOME="$(dirname "$avd")"
emulator -list-avds
emulator -avd football -no-window -no-snapshot -no-audio -no-boot-anim -gpu swiftshader_indirect -cores 2 >"$RUNNER_TEMP/football-emulator.log" 2>&1 &
pid=$!
trap 'adb emu kill || true' EXIT
gradle -p android --no-daemon :app:assembleDebugAndroidTest
for n in {1..120}; do
  if ! kill -0 "$pid"; then tail -40 "$RUNNER_TEMP/football-emulator.log"; exit 1; fi
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]]; then break; fi
  sleep 2
done
adb shell input keyevent 82
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pkg=com.eshettahel.footballchampionship3d
check_game() {
  adb shell am instrument -w -e network "$1" "$pkg.test/$pkg.DeviceSmoke" | tee "$RUNNER_TEMP/football-test.txt"
  grep -q "$2" "$RUNNER_TEMP/football-test.txt" || {
    adb logcat -d -s AndroidRuntime:E chromium:E | tail -50
    exit 1
  }
}
adb shell svc wifi disable
adb shell svc data disable
adb shell cmd connectivity airplane-mode enable
sleep 3
adb shell settings get global airplane_mode_on | grep -q 1
check_game no OFFLINE_GAME_OK
adb shell cmd connectivity airplane-mode disable
adb shell svc wifi enable
adb shell svc data enable
sleep 8
check_game yes ONLINE_ROOM_OK
