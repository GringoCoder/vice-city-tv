#!/usr/bin/env bash
# Saves the TV's state before anything changes, and writes the script that puts it back.
#   scripts/backup.sh <tv-ip>[:port]
# Output: backup/<date>/ with the package lists, getprop, all settings, the current Home app, and restore.sh.
# The folder holds the TV's serial number: keep it private (it is git-ignored).
set -euo pipefail

TV="${1:?usage: scripts/backup.sh <tv-ip>[:port]}"
case "$TV" in *:*) ;; *) TV="$TV:5555" ;; esac
adb connect "$TV" >/dev/null
export ANDROID_SERIAL="$TV"

cd "$(dirname "$0")/.."
dir="backup/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$dir"

adb shell pm list packages -f > "$dir/packages.txt"
adb shell pm list packages -d > "$dir/disabled-before.txt"
adb shell getprop > "$dir/getprop.txt"
for ns in global secure system; do
  adb shell settings list "$ns" > "$dir/settings-$ns.txt"
done
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME \
  > "$dir/home-before.txt" || true
: > "$dir/disabled-by-us.txt"

cat > "$dir/restore.sh" <<'RESTORE'
#!/usr/bin/env bash
# Puts the TV back: re-enables everything scripts/disable.sh disabled, and hands Home back to the stock launcher.
#   backup/<date>/restore.sh <tv-ip>[:port]
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
TV="${1:?usage: restore.sh <tv-ip>[:port]}"
case "$TV" in *:*) ;; *) TV="$TV:5555" ;; esac
adb connect "$TV" >/dev/null
export ANDROID_SERIAL="$TV"

while IFS= read -r pkg; do
  [ -n "$pkg" ] || continue
  adb shell pm enable --user 0 "$pkg" >/dev/null && echo "enabled $pkg"
done < "$here/disabled-by-us.txt"

# Home before: the last line of home-before.txt is the component (package/activity).
home="$(tail -n 1 "$here/home-before.txt" | tr -d '\r')"
case "$home" in
  */*) adb shell cmd package set-home-activity --user 0 "$home" && echo "Home is $home again" ;;
  *) echo "Could not read the old Home app from home-before.txt; pick one in Settings > Apps > Default apps." ;;
esac
echo "Done. To remove Vice City TV as well:  adb uninstall com.gringocoder.vicecity"
RESTORE
chmod +x "$dir/restore.sh"

echo "$dir" > backup/LATEST
echo "Backup saved in $dir"
echo "Undo later with:  $dir/restore.sh $TV"
