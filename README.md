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
3. **The video wallpaper takes over** and loops quietly behind Home, forever.

And everything around it is cleaned up:

<table>
<tr>
<td width="50%"><img src="docs/images/home.jpg" alt="Home screen: clock top left, five white logos"><br><sub><b>Home</b>: thin clock, white logo-only apps, a soft spotlight on whatever you focus. Nothing else.</sub></td>
<td width="50%"><img src="docs/images/screensaver.jpg" alt="Screensaver: the clock over a rotating wallpaper"><br><sub><b>Screensaver</b>: every wallpaper in the pack, a new one every 10 seconds, clock pinned top left. <kbd>→</kbd> skips to the next picture, <kbd>Back</kbd> leaves.</sub></td>
</tr>
<tr>
<td width="50%"><img src="docs/images/tray.jpg" alt="Quick tray opened with the remote's Settings button"><br><sub><b>The quick tray</b> (the Settings button on your remote): Screensaver, Network, Accounts, Bluetooth, Sound, Picture, Apps, Launcher settings, plus your TV's notifications with <i>Clear all</i>. The old Google TV tray, back from the dead.</sub></td>
<td width="50%"><img src="docs/images/sound-panel.jpg" alt="TCL Sound panel opened straight from the tray"><br><sub><b>Straight to the page you want.</b> Sound opens the sound panel, Bluetooth opens Remotes &amp; accessories, Accounts opens Accounts &amp; sign-in. <kbd>Back</kbd> and you are home.</sub></td>
</tr>
</table>

### The full list

- **Wake sequence**: intro video → random photo (3 s) → looping background video, joined with crossfades, so there are no hard cuts.
- **32 wallpapers in 4K**, shuffled. A different picture every time the TV turns on.
- **White logos only**: every app icon is turned into a clean white mark, all sized to look the same (YouTube, Netflix, Prime Video, Spotify and Google Play ship with proper brand marks).
- **Clock screensaver** with the whole wallpaper pack, clock top left, keys that make sense.
- **Quick tray** on the remote's Settings button, with real notifications.
- **Faster volume**: hold Volume +/- and it speeds up, instead of crawling a step at a time.
- **A real debloat**: manufacturer telemetry, ad rows and junk services switched off safely, with a **full backup and a one-command restore** made *before* anything changes. Nothing is uninstalled.
- **ADB closed at the end**, so your TV is not left open to anyone on your Wi-Fi.

## Install: one paste

1. **On the TV:** Settings → Device Preferences → About → press OK on *Build* 7 times → back → Developer options → turn on **USB debugging** (and *Network / ADB debugging* if your TV has it). Keep the TV on.
2. **On a computer on the same Wi-Fi**, open [Claude Code](https://claude.com/claude-code) (or any coding assistant that can run shell commands).
3. **Paste the prompt from [`PROMPT.md`](PROMPT.md)**, fill in your TV's model, and answer its questions. Accept the *Allow USB debugging?* popup on the TV when it appears.

That is all. The assistant backs your TV up, debloats it, builds and installs the launcher, pushes the theme and the videos, checks every step with screenshots from your TV, and closes debugging when it is done.

> **Works on** Android TV and Google TV sets (TCL, Xiaomi, Hisense, Sony, Philips, Nvidia Shield and most others).
> **Does not work on** Samsung Tizen, LG webOS, Roku or Fire TV.
> The Sound and Picture tray tiles use TCL's own settings panels; on other brands they open the stock Sound and Display pages instead.

## Undo everything

The backup is made first and kept in `backup/` on your computer (it contains your TV's serial number, so it is git-ignored, and you should not share it).

```
tools/restore.sh      # or tools/restore.ps1 on Windows
```

re-enables everything that was disabled. To go back to your old launcher, re-enable it from the same restore script and uninstall *Clean Your TV* from the TV.

## Make it yours

Everything lives in [`theme/config.json`](theme/config.json):

| Key | What it does |
|---|---|
| `wake_video` | The file played full screen when the TV wakes (`intro.mp4`). Remove the key to skip the intro. |
| `background_video` | The video that loops, muted, behind Home after the photo (`background.mp4`). |
| `screensaver_seconds` | How long each picture shows in the screensaver (10). |
| `wallpaper_dim` | How dark the wallpaper photo is (0 to 90). |
| `dock_apps` | The five apps on the row. Use your own package names. |
| `settings_key_panel` | The Settings button opens the quick tray (`true`). |

Drop your own 4K JPEGs in `theme/wallpapers/` and your own MP4 files next to the config, and push the theme again. Pictures should be 3840 × 2160; videos AV1 or H.264/H.265 that your TV can decode (check before you ship a huge file).

## What is in this repo

```
vice-city-tv/
├── PROMPT.md        the paste-in prompt: backup → debloat → launcher → theme → verify
├── launcher/        the launcher source (Clean Your TV, plus the GTA VI additions) and a prebuilt APK
├── theme/           config.json, 32 wallpapers, intro.mp4, background.mp4
├── tools/           ADB helpers: theme push, disable, restore, close-ADB check
└── docs/images/     the pictures above
```

### How it is built

This is a fork-in-spirit of **[Clean Your TV](https://github.com/Gathin23/cleanyourtv)** by Gathin (MIT), which does the hard part: the safe debloat lists, the backup and restore, and the Apple TV-style launcher. Vice City TV adds, on top of its launcher: the wake sequence (intro → photo → background video), white and evenly sized logos, the quick tray with notifications, a screensaver that plays the whole pack, remote-friendly screensaver keys, and a faster volume repeat. All of it is in `launcher/` and fully readable; nothing is downloaded at install time.

## Legal, credits, and a note about the media

This is an unofficial fan project. It is **not** made by, affiliated with, or endorsed by Rockstar Games, Take-Two Interactive or any artist.

- *Grand Theft Auto*, *Vice City*, *Leonida* and the GTA VI artwork, intro and related marks belong to **Rockstar Games / Take-Two Interactive**. The wallpapers and intro video in `theme/` are their promotional material, included here for personal, non-commercial use. The background video is the *Go Easy* music video by **Dua Lipa** from *Grand Theft Auto VI: The Album*, and belongs to its owners.
- If you fork or redistribute this, **swap in your own media** or remove it. Rights holders can and do ask for such files to be taken down.
- The launcher code is MIT licensed (see [`LICENSE`](LICENSE)); the MIT licence covers the code only, not the media.
- Brand logos (YouTube, Netflix, Prime Video, Spotify, Google Play) are from [Simple Icons](https://simpleicons.org/) (CC0) and belong to their owners.
- Clean Your TV © Gathin, MIT.

Made with a lot of neon and a little patience. Enjoy the ride back to Leonida. 🌴
