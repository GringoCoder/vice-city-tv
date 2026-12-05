<p align="center">
  <img src="docs/images/banner.jpg" alt="VICE CITY TV: a GTA VI home screen for your Google TV" width="100%">
</p>

<h3 align="center">Debloat your Google TV. Then drop it into Leonida.</h3>

<p align="center">
  One paste. A clean, ad-free Google TV with a neon-soaked GTA&nbsp;VI home screen:<br>
  cinematic intro on wake, a looping video wallpaper, white logo-only apps, and a Google&nbsp;TV-style quick tray.
</p>

---

## What you get

Your TV wakes up like a console boot screen:

1. **The GTA VI intro plays**, full screen, in 4K.
2. **A random Vice City photo fades in** and holds for three seconds, with the clock and your apps over it.
3. **The video wallpaper takes over** and loops quietly behind Home.

And everything around it is cleaned up:

<table>
<tr>
<td width="50%"><img src="docs/images/home.jpg" alt="Home screen: clock top left, five white logos"><br><sub><b>Home</b>: a thin clock, white logo-only apps, a soft spotlight on whatever you focus. Nothing else.</sub></td>
<td width="50%"><img src="docs/images/screensaver.jpg" alt="Screensaver: the clock over a rotating wallpaper"><br><sub><b>Screensaver</b>: every wallpaper in the pack, a new one every 10 seconds, clock top left. <kbd>→</kbd> skips to the next picture, <kbd>Back</kbd> leaves.</sub></td>
</tr>
<tr>
<td width="50%"><img src="docs/images/picture-panel.jpg" alt="Picture panel opened straight from the quick tray"><br><sub><b>The quick tray</b> (the Settings button on your remote): Screensaver, Network, Accounts, Bluetooth, Sound, Picture, Apps and Settings, plus your TV's notifications with <i>Clear all</i>. Picture opens the TV's own picture panel.</sub></td>
<td width="50%"><img src="docs/images/sound-panel.jpg" alt="Sound panel opened straight from the tray"><br><sub><b>Straight to the page you want.</b> Sound and Picture open the TV's own panels, Bluetooth opens Remotes &amp; accessories, Accounts opens Accounts &amp; sign-in. <kbd>Back</kbd> and you are home.</sub></td>
</tr>
</table>

### The full list

- **Wake sequence**: intro video → random photo (3 s) → looping background video, joined with crossfades.
- **32 wallpapers in 4K**, a different one every time the TV turns on.
- **White logos only**: every app icon becomes a clean white mark, all at the same visual size (YouTube,
  Netflix, Prime Video, Spotify and Google Play use proper brand marks).
- **Clock screensaver** that plays the whole wallpaper pack, with remote keys that make sense.
- **Quick tray** on the remote's Settings button, with the TV's notifications.
- **Faster volume**: hold Volume +/- and it speeds up instead of crawling.
- **Remote app buttons** (Netflix, Prime, YouTube…) open their apps.
- **A safe debloat**: telemetry, ad rows and junk services switched off with `pm disable-user`, never
  uninstalled, with a **full backup and a one-command restore** made before anything changes.
- **ADB closed at the end**, so the TV is not left open to anyone on your Wi-Fi.
- **Tiny**: the launcher is a 40 KB APK with no third-party libraries.

## Install: one paste

1. **On the TV:** Settings → Device Preferences → About → press OK on *Build* 7 times → back → Developer
   options → turn on **USB debugging** (and *Network / ADB debugging* if your TV has it). Keep the TV on.
2. **On a computer on the same Wi-Fi**, open [Claude Code](https://claude.com/claude-code) (or any coding
   assistant that can run shell commands).
3. **Paste the prompt from [`PROMPT.md`](PROMPT.md)**, fill in your TV's model, and answer its questions.
   Accept the *Allow USB debugging?* popup on the TV when it appears.

The assistant backs the TV up, debloats it, installs the launcher, pushes the theme and the videos, checks
every step with screenshots from the TV, and closes debugging when it is done.

> **Works on** Android TV and Google TV sets (TCL, Xiaomi, Hisense, Sony, Philips, Nvidia Shield and most others).
> **Does not work on** Samsung Tizen, LG webOS, Roku or Fire TV.
> The Sound and Picture tiles open TCL's own panels; on other brands they open the stock Display & Sound page.

## Do it by hand

```bash
scripts/backup.sh 192.168.1.50            # backup/<date>/ with restore.sh
scripts/disable.sh 192.168.1.50 <pkg> …   # safe, recorded, one package per call
./gradlew assembleRelease                 # or use prebuilt/ViceCityTV.apk
scripts/install.sh 192.168.1.50           # launcher + theme + services + Home
```

## Undo everything

```bash
backup/<date>/restore.sh 192.168.1.50     # re-enables what was disabled, gives Home back
adb uninstall com.gringocoder.vicecity    # removes the launcher
```

The `backup/` folder holds your TV's serial number: it is git-ignored, and you should not share it.

## Make it yours

Everything is in [`theme/config.json`](theme/config.json):

| Key | What it does |
|---|---|
| `apps` | The apps on the row, by package name, in order. |
| `app_keys` | Remote button → app, e.g. `"4062": "com.netflix.ninja"` (TCL keycodes; find yours with `adb shell getevent`). |
| `settings_keycode` | The remote key that opens the quick tray (83 on TCL remotes). |
| `intro` | The video played full screen when the TV wakes. Remove it to skip the intro. |
| `background_video` | The muted video that loops behind Home after the photo. |
| `photo_seconds` | How long the photo holds before the video (3). |
| `photo_dim` | How much darker the photos are drawn, 0 to 90 (15). |
| `screensaver_seconds` | How long each picture shows in the screensaver (10). |
| `faster_volume` | Speed up a held Volume button (`true`). |

Drop your own JPEGs (3840 × 2160 looks best) into `theme/wallpapers/` and your own MP4s next to the config,
then run `scripts/install.sh` again. Check that your TV decodes a video's codec before you ship a big file.

## What is in this repo

```
vice-city-tv/
├── PROMPT.md        the paste-in prompt: backup → debloat → install → verify → close ADB
├── app/             the launcher (Java, Android framework only)
├── scripts/         backup.sh, disable.sh, install.sh
├── theme/           config.json, 32 wallpapers, intro.mp4, background.mp4
├── prebuilt/        ViceCityTV.apk and its SHA-256
└── docs/images/     the pictures above
```

### How the launcher works

- `HomeActivity`: the home screen and the wake sequence. Layers, bottom to top: background video, photo,
  clock and logos, and during the intro the intro video plus a copy of the photo that fades in over its
  last moments.
- `Logos`: turns app icons into evenly sized white marks.
- `TrayActivity` + `TrayNotifications`: the quick tray and its notification list.
- `KeyService`: the remote's Settings key, app buttons and the faster volume, as an accessibility key filter.
- `Saver`: the screensaver.
- `ThemeProvider`: lets `adb` write theme files on TVs where the shell cannot reach the app's folder.

## Legal

Unofficial fan project, **not** made by, affiliated with, or endorsed by Rockstar Games, Take-Two
Interactive, TCL or Google.

- The code is MIT licensed, © GringoCoder (see [`LICENSE`](LICENSE)).
- The pictures and videos in `theme/` are **not** covered by that licence: they belong to Rockstar Games /
  Take-Two Interactive and, for the background video, to Dua Lipa and its owners. See [`NOTICE.md`](NOTICE.md).
  If you fork or redistribute this, swap in your own media.
- Brand marks are from [Simple Icons](https://simpleicons.org/) (CC0) and belong to their owners.

Made with a lot of neon and a little patience. Enjoy the ride back to Leonida. 🌴
