<p align="center">
  <a href="https://github.com/eycommas/Reclaim/releases/latest"><img src="docs/banner.png" alt="reclaim. Use your phone instead of letting it use you. A free and open source digital detox app for Android." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/eycommas/Reclaim/releases/latest"><img alt="Download the APK" src="https://img.shields.io/github/v/release/eycommas/Reclaim?style=for-the-badge&label=Download&labelColor=1B1B21&color=0A35B8"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-0A35B8?style=for-the-badge&labelColor=1B1B21">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-0A35B8?style=for-the-badge&labelColor=1B1B21"></a>
</p>

<p align="center">
  <a href="#features">Features</a>
  &nbsp;·&nbsp;
  <a href="#install">Install</a>
  &nbsp;·&nbsp;
  <a href="#troubleshooting">Troubleshooting</a>
  &nbsp;·&nbsp;
  <a href="RELEASE_NOTES.md">What's new</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/eycommas/Reclaim/issues">Report a problem</a>
</p>

<br>

Most detox apps ask you to start a timer and then not break it. Reclaim turns that around: a calmer
phone is the normal state, and color, feeds and games are what runs out. You put apps into groups,
say how much of them is enough, and see at a glance what is left. When you really need your phone,
you pause it on purpose, and it comes back on its own.

<p align="center">
  <img src="docs/screens.png" alt="Four screens of Reclaim: the first page, the groups, a locked group and the statistics" width="100%">
</p>

## Why Reclaim

- **It stays on your phone.** No account, no ads, no trackers. The only thing Reclaim uses the internet for is asking GitHub once a day whether there is a new version, and you can switch that off.
- **You see what is left.** A group's card is filled as high as the time it still has. No numbers to work out.
- **It does not need a computer.** Even hiding apps and real grayscale can be set up on the phone itself.
- **All of it is free.** No premium tier, no locked features. The source is open under the GPL.

## Features

### Groups

A group is a set of apps and websites with a time budget, a schedule and steps that take hold as the
time runs down. Start from a template such as *Social feeds*, *Videos and games* or *Nights off*, or
from nothing.

| Step | What it does |
| :-- | :-- |
| **Turn gray** | Takes the color out of the apps: real grayscale, extra dim, a gray wash or a blur. From the start, or after some minutes. |
| **Break up doomscrolling** | Notices a long scrolling session, interrupts it and keeps that feed closed for a while. |
| **Limit reels** | A daily number of reels and short videos, or none at all. The rest of the app keeps working. |
| **Lock** | Closes the apps once the time is up, or always. Behind a screen, suspended, or gone from the launcher. |
| **Wait before opening** | A few seconds to change your mind, each time. |
| **Hide parts of apps** | Covers the Instagram feed or the YouTube home page and leaves messages and search alone. |

Every group has its own settings for each step. Where several groups cover an app, the strictest wins.

### For the hard moments

- **Emergency brake.** For when you notice you are slipping. For a set time every group does what you picked for it, apps in no group turn gray, pausing is off and the settings are locked. Ending it early takes a ten-minute wait.
- **Pause button.** From the app, Quick Settings, the notification, the assistant or a hardware button. It ends on its own, needs a gap before the next one, and suspends only the groups you choose.
- **Commitment password.** Puts the settings you choose behind a passphrase.
- **Do Not Disturb by default.** On for as long as Reclaim runs.

### Statistics

Screen time, unlocks and reels for today, 7, 14 or 30 days, this month, 3 months or any range. Swipe
the card for the rest: your busiest hours and weekdays, app categories, what Reclaim held back, how
hard you scroll, and how far. In meters.

### Yours to arrange

<p align="center">
  <img src="docs/palettes.png" alt="Reclaim in the palettes Forest, Grape, Midnight and Sunset" width="100%">
</p>

- **The first page is yours.** Hold any card to change the order or hide what you do not need.
- **Six palettes with matching app icons**, or colors from your wallpaper. Light, dark and pure black.
- **Two widgets.** Today's screen time with what is left of your budgets, and a text-only launcher.
- **Backups.** Settings, and your usage history if you want, in one file.
- **English, Turkish and German.**

## Install

1. Download the APK from [Releases](https://github.com/eycommas/Reclaim/releases/latest) and open it.
2. Allow the accessibility service when Reclaim asks. That is how it knows which app is in front.
3. Pick a template for your first group. That is all it takes.

**Optional: real grayscale and hidden apps.** Both need [Shizuku](https://shizuku.rikka.app/). A guide
inside the app walks you through it without a computer. Real grayscale needs Shizuku once; hiding
apps needs it running, so start it again after a reboot.

Only download Reclaim from this repository.

<details>
<summary><b>Coming from DetoxDroid</b></summary>
<br>

Reclaim has its own package name and can be installed next to DetoxDroid, but do not run both at once:
two services with different rules get in each other's way. To move over, save your settings to a file
in DetoxDroid, set its lock mode to "Block" so that suspended apps are released, uninstall it, and
restore the file in Reclaim.
</details>

<details>
<summary><b>Updating from 3.9.3 or older</b></summary>
<br>

Since 3.10.0 releases are signed with a new, private key, so Android refuses to install them over an
older version. Save your settings to a file, uninstall the old version, install the new one and
restore the file. Later updates install as usual.
</details>

## Troubleshooting

**"App was denied access" or a grayed-out switch.** Android 13 and newer hold back some permissions for apps that
do not come from a store. Open Settings → Apps → Reclaim, tap the menu at the top right, choose
*Allow restricted settings* and try again.

**Reclaim stops on its own.** Some phones end background apps to save battery. Take Reclaim out of the
battery optimization and switch on *Force enable accessibility* in its settings: it puts the service
back whenever something other than you turns it off. A force stop is the exception. After that,
nothing of an app may run until you open it again.

**A hidden app did not come back.** Shizuku has to be running for that. Reclaim tries again every 15
minutes, and `pm enable <package.name>` over adb always works. A hidden app keeps its data, but may lose
its place on the home screen.

<details>
<summary><b>What can never be hidden</b></summary>
<br>

Launchers, the active keyboard, the default phone and SMS apps, Settings, System UI and Shizuku:
losing one of them would leave no way back on the phone itself. Apps you disabled yourself are never
touched. If Shizuku is not running, a lock falls back to the block screen.
</details>

## For tinkerers

The brake can be pulled from an automation app:

```
am start -a com.flx_apps.digitaldetox.ACTION_PULL_BRAKE
```

Build it yourself with `./gradlew assembleFossRelease`. Without a key this gives an unsigned APK. To
sign it, set `RECLAIM_KEYSTORE_FILE` and `RECLAIM_KEYSTORE_PASSWORD` to a keystore with the alias
`reclaim`. In a fork, the workflow reads the repository secret `RECLAIM_SIGNING_KEY`: the keystore's
password, a colon, and the PKCS12 file in base64, on one line. Every push to `master` is built and
published as a release.

## Thanks

Reclaim is a fork of **[DetoxDroid](https://github.com/flxapps/DetoxDroid)** by
[flxapps](https://github.com/flxapps), and most of what it can do was built there: groups, grayscale,
scroll breaks, locks, the pause and the brake. If Reclaim helps you, please
[support the original](https://ko-fi.com/flxapps). Reclaim adds a design of its own, hiding apps over
Shizuku, settings per group, the reel and feed blocking, the arrangeable first page and the Turkish
translation.

- **[Curbox](https://github.com/curbox-app/curbox-android)**: recognising and counting reels, and hiding parts of apps, are ported from it. The ported files keep their credit.
- **[Amarok](https://github.com/deltazefiro/Amarok-Hider)** and **[Hail](https://github.com/aistra0528/Hail)**: the way apps are hidden over Shizuku follows theirs.
- **[Bricolage Grotesque](https://github.com/ateliertriay/bricolage)** by Mathieu Triay and **[Gloock](https://github.com/duartp/gloock)** by duartp: the typefaces, both under the SIL Open Font License ([1](licenses/BricolageGrotesque-OFL.txt), [2](licenses/Gloock-OFL.txt)).

Please report problems with Reclaim [here](https://github.com/eycommas/Reclaim/issues), not to these projects.

## License

[GPL-3.0](LICENSE), like DetoxDroid. The parts ported from Curbox are GPL-3.0-or-later.
