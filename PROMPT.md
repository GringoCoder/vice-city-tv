# The prompt

Paste this into Claude Code (or another coding assistant with shell access) on a computer that is on the
same Wi-Fi as the TV. It works on Android TV / Google TV sets (TCL, Xiaomi, Hisense, Sony, Philips,
Nvidia Shield and most others). It will not work on Samsung Tizen, LG webOS, Roku or Fire TV.

**Before you start, on the TV:** Settings → Device Preferences → About → press OK on "Build" 7 times, then go
back → Developer options → turn on USB debugging (and Network/ADB debugging if your TV shows it). Keep the
TV on until the end.

**On the computer:** `adb` (Android platform-tools), `git` and a shell that runs bash (Git Bash on Windows).
To build from source you also need JDK 17 and the Android SDK (platform 34); otherwise use the prebuilt APK.

---

I want to debloat my Android TV / Google TV and turn it into "Vice City TV", the GTA VI home screen from
https://github.com/GringoCoder/vice-city-tv. My TV model is: <MODEL NAME HERE>.

Work on the real device, step by step, and check what you do with screenshots from the TV
(`adb exec-out screencap -p`). Ask me before anything that depends on my preferences. Clone the repo first
(`git clone https://github.com/GringoCoder/vice-city-tv`) and work from it: `scripts/` has the backup,
disable and install scripts, `theme/` has the pictures and videos, `app/` is the launcher source. Use those
scripts; don't write your own versions. Read this whole prompt before you touch the TV.

## 1. Connect
- Find the TV on my network (hostname, ARP table, or ask me for the IP) and connect with
  `adb connect <ip>:5555`. If port 5555 is closed, the TV may only offer Wireless debugging: ask me for the
  pairing code and port and use `adb pair`, `adb connect`, then `adb tcpip 5555`.
- If the TV is not Android TV / Google TV (no ADB port, or it says Tizen, webOS, Roku OS, VIDAA, SmartCast),
  stop and tell me: this does not apply to it.
- Tell me when the "Allow USB debugging?" prompt will appear on the TV so I can accept it.
- Ask what is plugged into the TV's USB ports and whether its network comes through a USB Ethernet adapter:
  some boxes lose that port while USB debugging is on, so finish everything in one sitting.

## 2. Back up first, before anything changes
- Run `scripts/backup.sh <ip>`. It saves the package lists, getprop, all settings and the current Home app
  into `backup/<date>/` and writes `restore.sh` there. Tell me the folder holds the TV's serial number and
  must not be shared or committed.

## 3. Debloat
- List the installed packages (`adb shell pm list packages -f`) and sort them into: manufacturer telemetry
  and analytics; manufacturer ads, recommendation rows and content services; background services I probably
  don't need (duplicate cast/share services, cleaners); preloaded apps; and streaming apps.
- Look at what a package does before disabling it (`adb shell dumpsys package <name>`), because names
  often say nothing. Never launch a package whose name says factory, production or fac menu, even
  read-only: on some boards opening one flips a flag that breaks the TV.
- Disable only with `scripts/disable.sh <ip> <package>...`, which uses `pm disable-user` (never uninstall),
  one package per call, records each one so the backup can undo it, and refuses a list of packages the TV
  cannot work without (core Android, Play, the remote and input handling, the TV middleware).
  Do it in small batches and take a screenshot between batches.
- Before touching streaming apps, the voice assistant, Chromecast, Miracast or the update service, ask me
  which ones I use with a checklist and disable only what I don't tick.
- After the last batch wait about 15 seconds, reboot once, then compare `adb shell pm list packages -d` with
  what you disabled: some firmware re-enables packages at boot; note those instead of fighting them.
- Offer ad-blocking DNS as an optional extra (Android 9+: `settings put global private_dns_specifier
  dns.adguard-dns.com` then `settings put global private_dns_mode hostname`). Tell me it does not block
  YouTube ads, check an app still plays afterwards, and give me the undo
  (`private_dns_mode opportunistic`). Ask first whether my router already filters DNS.

## 4. Install Vice City TV
- First check that the TV accepts sideloaded APKs. Some China-market sets refuse every sideload, and some
  refuse any app that declares itself a Home app. If this TV does, say so plainly, stop after the debloat,
  and tell me the theme cannot be installed here.
- Look at `theme/config.json` and adapt only the TV-specific parts, asking me about each: `apps` (the
  five apps on the row, by package name: check what is installed with `pm list packages`), `app_keys` (the
  remote's Netflix / Prime / YouTube buttons: the numbers are TCL keycodes; find mine with `adb shell getevent`
  or remove the entry), and `settings_keycode` (83 is the Settings key on TCL remotes; find the right code
  for my remote). Leave the rest alone: the look, the wake sequence and the screensaver are the theme.
- Build with `./gradlew assembleRelease` in the repo root if a JDK 17 and the Android SDK are present;
  otherwise use `prebuilt/ViceCityTV.apk` after checking its SHA-256 against `prebuilt/ViceCityTV.apk.sha256`.
- Run `scripts/install.sh <ip>`. It installs the launcher, pushes the theme (config, 32 wallpapers, both
  videos) with an md5 check on the videos, turns on the remote-key service and the notification access,
  sets the Vice City screensaver, and makes the launcher Home. Read its output: do not go on if it says a
  video file mismatched, or if the Home line does not name `com.gringocoder.vicecity`.
- If the stock launcher still takes the Home button, disable it with `scripts/disable.sh` (one package) only
  after the Home line above names Vice City TV. Never leave the TV without a working Home: if Home goes
  black, re-enable the stock launcher first (`adb shell pm enable --user 0 <package>`).

## 5. Verify, with screenshots and not guesses
- After a restart the intro should play (about 15 s), then a random photo for 3 s with the clock and logos
  over it, then the video behind Home. Screenshots cannot capture video: confirm it with
  `adb shell dumpsys activity top | grep -E "Intro|VideoView"` and the codec log. If a video does not play,
  check its codec against what the TV decodes and tell me.
- White logos in a single row, the clock top left, the app name under the focused logo.
- The remote's Settings button (or `adb shell input keyevent 83`) opens the quick tray: Screensaver, Network,
  Accounts, Bluetooth, Sound, Picture, Apps, Settings, and the notification list. Check that each tile opens
  the right page and that Back from the Sound panel returns straight to Home.
- The screensaver (`adb shell am start -n com.android.systemui/.Somnambulator`) shows the clock over a changing
  wallpaper; the Right arrow changes the picture and Back leaves.
- Don't press Home or Back during the intro while testing: it ends the intro on purpose. Test one thing at a
  time and tell me what you saw.

## 6. Finish
- Close network ADB: switch Wireless debugging and Network/ADB debugging off on the TV, USB debugging too
  unless I ask to keep it, revoke the USB debugging authorisations, reboot, and check that port 5555 now
  refuses connections (`adb connect <ip>:5555` must fail). If the TV's network was a USB Ethernet adapter,
  replug it after debugging is off.
- Summarize what you disabled, what you installed, where the backup is, and how to undo it
  (`backup/<date>/restore.sh <ip>`, then `adb uninstall com.gringocoder.vicecity`).
- Tell me plainly what you could not verify and what I should check by eye on the TV.
