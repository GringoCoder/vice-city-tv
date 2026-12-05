#!/usr/bin/env bash
# Disables packages the safe way (never uninstalls) and records each one so restore.sh can undo it.
#   scripts/disable.sh <tv-ip>[:port] <package> [<package> ...]
# Run scripts/backup.sh first. One package per `pm` call, because a chained call can stop after the first.
#
# The guard below refuses what a TV cannot boot or work without. It is a safety net, not a substitute for
# looking at what a package does first (`adb shell dumpsys package <name>`), and for ASKING the owner about
# apps they might use (streaming apps, voice assistant, Chromecast, Miracast, the update service).
set -euo pipefail

TV="${1:?usage: scripts/disable.sh <tv-ip>[:port] <package> [<package> ...]}"
shift
[ "$#" -gt 0 ] || { echo "no packages given" >&2; exit 2; }
case "$TV" in *:*) ;; *) TV="$TV:5555" ;; esac
adb connect "$TV" >/dev/null
export ANDROID_SERIAL="$TV"

cd "$(dirname "$0")/.."
dir="$(cat backup/LATEST 2>/dev/null || true)"
[ -n "$dir" ] && [ -d "$dir" ] || { echo "no backup yet: run scripts/backup.sh first" >&2; exit 1; }

# Core Android, the TV's own middleware, input and remote handling, Play, and this launcher.
PROTECTED='^(android|android\.ext\..*|com\.android\.(systemui|settings|shell|phone|providers\..*|permissioncontroller|packageinstaller|tv\.settings|tv\..*|inputdevices|bluetooth|nfc|server\.telecom|externalstorage|documentsui|location|certinstaller|keychain|vpndialogs|networkstack.*|wifi.*|ext\..*|modulemetadata|vending)|com\.google\.android\.(gms|gsf|ext\..*|permissioncontroller|packageinstaller|modulemetadata|overlay\..*|webview|inputmethod\..*|tv\.remote.*|tvrecommendations)|com\.mediatek\.(tis|tv\..*)|com\.cltv\.mal|com\.gringocoder\.vicecity)$'
# Factory and production menus can flip flags that break the TV for good: never even launch these.
RISKY='factory|fac\.menu|\.fac\.|hkcfac'

home="$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1 | tr -d '\r')"
home_pkg="${home%%/*}"

for pkg in "$@"; do
  if printf '%s' "$pkg" | grep -Eq "$PROTECTED" || printf '%s' "$pkg" | grep -Eiq "$RISKY"; then
    echo "REFUSED (protected): $pkg"
    continue
  fi
  if [ "$pkg" = "$home_pkg" ]; then
    echo "REFUSED (it is the current Home app): $pkg"
    continue
  fi
  out="$(adb shell pm disable-user --user 0 "$pkg" 2>&1 | tr -d '\r')"
  echo "$pkg: $out"
  case "$out" in
    *"new state: disabled-user"*) echo "$pkg" >> "$dir/disabled-by-us.txt" ;;
  esac
done

echo "Recorded in $dir/disabled-by-us.txt. Wait ~15 s before rebooting: Android writes package state about 10 s after a change."
