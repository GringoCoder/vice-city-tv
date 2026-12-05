#!/usr/bin/env bash
# Installs Vice City TV on the TV: the launcher, the theme (config, wallpapers, videos), and the services.
#   scripts/install.sh <tv-ip>[:port] [path/to/ViceCityTV.apk]
# Without an APK it uses a fresh build (app/build/outputs/apk/release/app-release.apk) or prebuilt/ViceCityTV.apk.
# Run scripts/backup.sh first.
set -euo pipefail

TV="${1:?usage: scripts/install.sh <tv-ip>[:port] [apk]}"
case "$TV" in *:*) ;; *) TV="$TV:5555" ;; esac
adb connect "$TV" >/dev/null
export ANDROID_SERIAL="$TV"

cd "$(dirname "$0")/.."
PKG=com.gringocoder.vicecity
APK="${2:-app/build/outputs/apk/release/app-release.apk}"
[ -f "$APK" ] || APK=prebuilt/ViceCityTV.apk
[ -f "$APK" ] || { echo "no APK: build with gradle assembleRelease, or use prebuilt/ViceCityTV.apk" >&2; exit 1; }

echo "== install $APK"
adb install -r "$APK"

echo "== create the app folder"
adb shell am start -n "$PKG/.HomeActivity" >/dev/null
sleep 2
DEST="/sdcard/Android/data/$PKG/files"

echo "== push the theme"
adb shell "rm -rf /data/local/tmp/vicecity && mkdir -p /data/local/tmp/vicecity"
adb push theme/. /data/local/tmp/vicecity/
adb shell "mkdir -p $DEST && cp -r /data/local/tmp/vicecity/. $DEST/"
for f in intro.mp4 background.mp4; do
  [ -f "theme/$f" ] || continue
  local_md5="$(md5sum "theme/$f" | cut -d' ' -f1)"
  tv_md5="$(adb shell md5sum "$DEST/$f" | cut -d' ' -f1 | tr -d '\r')"
  [ "$local_md5" = "$tv_md5" ] && echo "ok   $f" || { echo "MISMATCH $f ($local_md5 vs $tv_md5)" >&2; exit 1; }
done
adb shell "rm -rf /data/local/tmp/vicecity"

echo "== services and screensaver"
adb shell cmd notification allow_listener "$PKG/$PKG.TrayNotifications" || true
current="$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')"
service="$PKG/$PKG.KeyService"
case "$current" in
  *"$service"*) ;;
  null|"") adb shell settings put secure enabled_accessibility_services "$service" ;;
  *) adb shell settings put secure enabled_accessibility_services "$current:$service" ;;
esac
adb shell settings put secure accessibility_enabled 1
adb shell settings put secure screensaver_components "$PKG/$PKG.Saver"
adb shell settings put secure screensaver_enabled 1

echo "== make it Home"
adb shell cmd package set-home-activity --user 0 "$PKG/.HomeActivity"
home="$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1 | tr -d '\r')"
echo "Home now resolves to: $home"

adb shell am start -n "$PKG/.HomeActivity" >/dev/null
echo "Done. If the stock launcher still takes the Home button, disable it (one package at a time) only after checking the line above names $PKG."
