# The prompt

Paste this into Claude Code (or another coding assistant with shell access) on a computer that is on
the same Wi-Fi as the TV. It works on Android TV / Google TV sets (TCL, Xiaomi, Hisense, Sony, Philips,
Nvidia Shield and most others). It will not work on Samsung Tizen, LG webOS, Roku or Fire TV.

**Before you start, on the TV:** Settings → Device Preferences → About → press OK on "Build" 7 times,
then go back → Developer options → turn on USB debugging (and Network/ADB debugging if your TV shows
it). Keep the TV on until the end. Some boxes cut power to their USB port while USB debugging is on, so
a USB drive or Ethernet adapter on that port can drop until you switch debugging off again.

**Before you paste:** fill in your TV's model. The repo is private: the computer you paste into must be
signed in to GitHub (`gh auth login`) with access to it, or the clone in the prompt will fail.

---

I want to debloat my Android TV / Google TV and turn it into "Vice City TV", the GTA VI home screen from
https://github.com/GringoCoder/vice-city-tv. My TV model is: <MODEL NAME HERE>.

Work on the real device, step by step, and verify what you do with screenshots pulled from the TV
(`adb exec-out screencap -p`). Ask me before anything that depends on my preferences. Clone the repo
first (`git clone https://github.com/GringoCoder/vice-city-tv`) and work from it: `tools/`,
`launcher/` and `theme/` have everything you need, and you must not write your own versions of them.
The debloat rules come from the upstream project, Clean Your TV: read
https://github.com/Gathin23/cleanyourtv/blob/main/PROMPT.md (the sections Connect, Back up first and
Debloat) and follow them exactly, including the lists of packages that must never be disabled.
`tools/disable.*` and `tools/restore.*` in this repo keep those safety checks: use them, and don't
bypass them.

Read the whole of this prompt before you touch the TV.

## Connect
- Find the TV on my network (hostname, ARP table, or ask me for the IP) and connect over ADB on port
  5555. If the TV only offers Wireless debugging, pair it (`adb pair`, `adb connect`, `adb tcpip 5555`).
  If the TV is in another home, I will give you a Tailscale address (`tools/relay.md`).
- If the TV is not Android TV / Google TV (no ADB port, or it says Tizen, webOS, Roku OS, VIDAA,
  SmartCast), stop and tell me, and point me to https://cleanyour.tv/not-android.
- Tell me when the "Allow USB debugging?" prompt will show on the TV so I can accept it.
- If `adb install` hangs on Android 14 it is waiting for an on-screen confirmation: push the APK and run
  `pm install -r` through the shell instead. If your own commands cannot reach the TV, ask me to run
  `tools/relay.py <tv ip>` and use `TV_HOST=127.0.0.1 TV_PORT=15555`.

## Back up first (before anything changes)
- Save the full package list, the disabled-package list, `getprop`, and all settings into a `backup/`
  folder, and write a restore script that re-enables everything you disable (`tools/disable.*` does
  this). Tell me the backup folder holds my TV's serial number and must not be shared or committed.
- Ask what is plugged into the TV's USB ports, and separately whether its network comes through a USB
  Ethernet adapter. Finish the whole job in one sitting if so.

## Debloat
- Follow Clean Your TV's Debloat section: sort packages into telemetry, ads and content services,
  background services, preloaded apps and streaming apps. Disable with `pm disable-user --user 0` in small
  batches, one `pm` command per shell call, with a screenshot between batches. Never uninstall system
  packages, never touch the protected lists, and ask me with a checklist before disabling streaming
  apps, the voice assistant, Chromecast, Miracast or the update service.
- Wait about 15 seconds after the last batch, reboot once, and compare `pm list packages -d` with what
  you disabled. Offer me ad-blocking DNS as an optional extra, and ask first whether my router already
  filters DNS.

## Install the launcher (Vice City TV)
- Check that the TV accepts APKs before building anything (some China-market sets refuse sideloads, and
  some refuse any package that declares the HOME category). If it does not, say so plainly, finish the
  debloat, and stop: the theme cannot be installed there.
- Build `launcher/` from source if a JDK 17 and the Android SDK are available (`launcher/build-and-install.sh`
  or `.ps1`); otherwise use the prebuilt `launcher/prebuilt/ViceCityTV-launcher.apk`, after checking its
  SHA-256 against `ViceCityTV-launcher.apk.sha256`. To use the prebuilt file with the install script, put it
  at `launcher/app/build/outputs/apk/release/app-release.apk` and run the script with `SKIP_BUILD=1`.
- Install with the key helpers on: `launcheruild-and-install.ps1 -TvHost <ip> -InputKeyService -HomeKeyService`
  (PowerShell) or `TV_HOST=<ip> INPUT_KEY_SERVICE=1 HOME_KEY_SERVICE=1 launcher/build-and-install.sh` (shell). The script makes this launcher Home and keeps a
  fallback so the TV always has a Home screen. If the stock launcher's Home is the only Home the TV
  accepts, explain it to me before replacing it.
- Never leave the TV without a working Home. If Home goes black, re-enable the stock launcher first.

## Apply the theme, exactly
1. Look at `theme/config.json` and adapt only the device-specific keys, asking me about each:
   `dock_apps` (the five apps on the row, by package name: check what is installed with
   `pm list packages`), `hidden_apps` and `live_tv_package` (the example is for a TCL TV: remove them
   or put in my TV's own, found with `dumpsys package`), `app_keys` (the remote's Netflix / Prime /
   YouTube buttons: the numbers are TCL keycodes; find mine with `getevent` or drop the key),
   `settings_key_keycodes` (83 is the Settings key on TCL remotes; find the right code for my remote),
   and `consume_volume_keys` (turn it on only if a single press moves the volume two steps).
   Do not change anything else: the look, the wake sequence and the screensaver are the theme.
2. Push the theme and its 32 wallpapers: `tools/theme.ps1 -TvHost <ip> theme` (PowerShell) or
   `TV_HOST=<ip> tools/theme.sh theme` (shell).
3. Push the two videos, which `theme.*` does not handle. Copy `theme/intro.mp4` and
   `theme/background.mp4` to `/data/local/tmp/`, then `cp` them to
   `/sdcard/Android/data/com.gathin.tvhome/files/` and check the md5 on the TV against the file here.
   They are large (about 69 MB together): push each in one piece, and do not run other pushes at the
   same time.
4. Let the tray list notifications:
   `cmd notification allow_listener com.gathin.tvhome/com.gathin.tvhome.TrayNotifications`.
5. Make the screensaver the Vice City one:
   `settings put secure screensaver_components com.gathin.tvhome/.ClockDream` and
   `settings put secure screensaver_enabled 1`.
6. Restart Home (`am force-stop com.gathin.tvhome`, then start `com.gathin.tvhome/.MainActivity`).

## Verify (with screenshots, not guesses)
- After the restart the intro should play (about 15 s), then a random photo for 3 s, then the video
  behind Home. Screenshots cannot capture video: confirm it with
  `dumpsys activity top | grep -E "IntroView|BackgroundVideo"` and with the codec log. If a video does
  not play, check its codec against what the TV decodes (`dumpsys media.codec`), then tell me.
- White logos in a single row, the clock top left, and the app name under the focused logo.
- The remote's Settings button (or `input keyevent 83`) opens the tray: tiles for Screensaver, Network,
  Accounts, Bluetooth, Sound, Picture, Apps and Launcher, and the notification list.
  Check that each tile opens the right page, and that **Back** closes the Sound panel straight to Home.
- The screensaver (`am start -n com.android.systemui/.Somnambulator`) shows the clock over a changing
  wallpaper; the Right arrow changes the picture and Back leaves.
- Do not press Home or Back during the intro while testing: it ends the intro on purpose.
- Test one thing at a time and tell me what you saw. If something looks wrong on the TV, I will tell
  you; do not assume a screenshot proves a video is playing.

## Finish
- Close network ADB: switch Wireless debugging and Network/ADB debugging off on the TV, USB debugging too
  unless I ask to keep it, revoke the USB debugging authorisations, reboot, and check with
  `tools/adb-closed.py <tv ip>` that port 5555 refuses connections. Only that tool saying it is closed
  counts. If the TV's network was a USB Ethernet adapter, replug it after debugging is off.
- Summarize what you disabled, what you installed, where the backup is, and how to undo it
  (`tools/restore.sh` / `tools/restore.ps1`, and re-enabling the stock launcher).
- Tell me plainly what you could not verify, and anything I should check by eye on the TV.
