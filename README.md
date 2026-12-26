<p align="center">
  <img src="docs/reclaim-icon.png" width="128" alt="Reclaim" />
</p>

<h1 align="center">Reclaim</h1>

<p align="center">
  Use your phone instead of letting it use you.<br/>
  <a href="https://github.com/eycommas/Reclaim/releases/latest">Download the latest release</a>
</p>

Reclaim is a fork of [DetoxDroid](https://github.com/flxapps/DetoxDroid) by
[flxapps](https://github.com/flxapps), an open source digital detox app for Android. Nearly
everything Reclaim does is DetoxDroid's work: it strips the attention-grabbing parts out of other
apps and makes a calm phone your default state. Fewer colors, fewer notifications, fewer
distracting apps. Instead of starting a timer and trying not to break it, the detox is always on.
You pause it deliberately when you need to, and it comes back on its own.

## What Reclaim changes

**Hide apps over Shizuku.** DetoxDroid keeps a locked app away in one of three ways: a block screen,
suspending it over Shizuku (it stays in the launcher, greyed out), or hiding it with device owner.
Device owner means removing every account from the phone and running an adb command from a
computer, which is out of reach for most people. Reclaim adds a fourth mode, **Hide (Shizuku)**.
When a lock takes hold, the app disappears from the launcher through `pm disable-user`. When you
pause, the rule ends, or you switch modes, it comes back through `pm enable` with its data intact.
No accounts to remove, no computer, no device owner: Shizuku is enough.

Safeguards:

- The list of hidden apps is saved before the command runs. If Shizuku is down when an app should
  come back, Reclaim retries every 15 minutes.
- Launchers, the active keyboard, the default phone and SMS apps, Settings, System UI and Shizuku
  are never hidden. Losing any of them would leave no way back on the phone itself.
- Apps you disabled yourself are never touched, and are not re-enabled when Reclaim releases its own.
- If Shizuku isn't running (for example after a reboot), the lock falls back to the block screen.
- Any app can always be brought back by hand with `pm enable <package.name>`.

A hidden app may lose its home screen position and widgets when it comes back. That is how
`disable-user` works; Amarok and Hail behave the same way.

**Force enable accessibility.** Some phones switch accessibility services off on their own: battery
managers, security apps, or the system after a crash. DetoxDroid already repairs a force stop and a
service that is listed but not running, but a service taken off the list cleanly looks to it like
you switching it off. Reclaim adds a switch under Settings, **Force enable accessibility**, that
remembers whether you started or stopped the service yourself and puts it back on whenever
something else turns it off. It reacts immediately while the app is alive, and the background check
catches the rest every 15 minutes. Switching it on uses Shizuku once to grant
`WRITE_SECURE_SETTINGS`; after that the repair works without Shizuku, across reboots. Stopping
Reclaim from its own first page always wins.

One thing no app can get around: when the phone force-stops an app, nothing of it may run until it
is opened again. The service then comes back the next time Reclaim starts.

**Other changes**

- New name, new icon, and its own package name, `com.reclaimapp`.
- **A design of its own.** Four pages behind a bar at the bottom: Today, Groups, Statistics and
  Settings. A group's card is filled as high as the time it has left, and its bar shows how far it
  is from turning gray and from its lock. Statistics lead with one large number and its chart, for
  today, 7, 14 or 30 days, this month, 3 months or any range you pick.
- Turkish translation.
- No premium tier: longer usage history and every other extra are always available.
- **Settings per group.** How gray looks, how a lock keeps an app away, how easily a scroll break
  kicks in, which parts of apps are hidden and the reel limit belong to each group. Where several
  groups cover an app, the strictest wins.
- **Pause by group.** You choose which groups the pause button suspends; the others keep running.
- **A new group knows about today.** Its budget starts from the use its apps already had today
  instead of from zero.
- **Usage history in backups**, if you want it there: screen time, unlocks, scrolling and reels go
  into the settings file and come back with it.
- **Pinned notification**, if you want it: swiping the ongoing notification away brings it back.
- **Update check.** Once a day Reclaim asks GitHub for the number of its latest release and tells
  you if there is a newer one. It can be switched off, and nothing is downloaded or installed for
  you. This is the only thing the internet permission is for; nothing about you, your phone or your
  use is sent.
- **Hide parts of apps**, ported from [Curbox](https://github.com/curbox-app/curbox-android)'s UI hider: covers the Instagram feed or Explore grid, the YouTube feed and more, with its script engine and element picker for your own rules. It is switched on per group, as a row on its page, and runs only while that group counts. Reclaim only listens to screen changes while an app with an enabled rule is in front, and runs rules at most every 250 ms.
- **Reels and short videos**, from Curbox: recognised and counted in Instagram, YouTube Shorts, TikTok, Facebook and Snapchat, shown under Statistics, limited in the groups you choose (a daily number you type, or every reel blocked), a counter on screen you can place and style, and a lock can close only the reels instead of the whole app.
- Color palettes (Reclaim, Sunset, Forest, Grape, Midnight, Graphite, or Auto from the wallpaper), a pure black dark theme, and six matching launcher icons.
- Shipped as an optimized release build (R8, resource shrinking), so it starts and scrolls faster and the APK is smaller.
- The settings link to this repository. The donation, premium, contact and issue links that
  pointed at the original project are gone, so nobody bothers its author about this fork.
- Every push to `master` builds an APK with GitHub Actions and publishes it as a release, with
  the notes from `RELEASE_NOTES.md`, signed with a key that is not in the repository.

## Features

1. **Make apps boring.** The apps you pick go gray, dimmed and blurred. Apps you exempt keep their
   color.
2. **Do Not Disturb by default.** On for as long as Reclaim runs.
3. **Break doom scrolling.** Notices long scrolling sessions, interrupts them and locks that feed
   for a cooldown.
4. **Lock apps.** A wait before opening, a block screen, suspension, hiding over Shizuku or hiding
   with device owner. With daily time budgets and schedules.
5. **Pause button.** From Quick Settings, the assistant or a hardware button. Resumes on its own,
   with a minimum gap between pauses.
6. **Emergency brake.** For the moment you notice you're slipping: closes the ways out for a set
   time.
7. **Force enable accessibility.** Keeps the accessibility service on when your phone turns it off.
8. **Commitment password.** Locks chosen settings behind a passphrase.
9. **Minimal launcher and screen time widgets.**

## Installation

1. Download the APK from [Releases](https://github.com/eycommas/Reclaim/releases/latest).
2. Install it and allow the accessibility service when asked.
3. For real grayscale and for hiding apps, follow the Shizuku setup wizard inside the app. No
   computer is needed, wireless debugging is enough. Shizuku has to be started again after every
   reboot.

Reclaim has its own package name, so it can be installed next to DetoxDroid. Don't run both at
once: two accessibility services enforcing different rules will fight each other. If you're moving
over from DetoxDroid, export your settings there, set its lock mode to "Block" so suspended apps are
released, uninstall it, and import the settings file in Reclaim.

Only download Reclaim from this repository's Releases page. Up to 3.9.3 the signing key was checked
into the repository. Since 3.10.0 releases are signed with a new, private key, so Android refuses to
install a 3.10.0 release over an older version: save your settings to a file, uninstall the old
version, install the new one and restore the file.

## Building

```
./gradlew assembleFossRelease
```

Without a key this gives an unsigned APK. To sign it, set `RECLAIM_KEYSTORE_FILE` and
`RECLAIM_KEYSTORE_PASSWORD` to a keystore with the alias `reclaim`. In a fork, the workflow reads the
repository secret `RECLAIM_SIGNING_KEY`: the keystore's password, a colon, and the PKCS12 file in
base64, on one line.

## License and credits

Reclaim is built on [DetoxDroid](https://github.com/flxapps/DetoxDroid) by
[flxapps](https://github.com/flxapps) and is distributed under the same [GPL-3.0](LICENSE) license.
The features, the design and nearly all of the code are theirs. If Reclaim is useful to you,
consider [supporting the original project](https://ko-fi.com/flxapps). "Hide parts of apps" and the reel recognition and counting come from
[Curbox](https://github.com/curbox-app/curbox-android) by its contributors (GPL-3.0-or-later),
used here under GPL-3.0; the ported files keep their credit. The typeface is
[Bricolage Grotesque](https://github.com/ateliertriay/bricolage) by Mathieu Triay, under the
[SIL Open Font License](licenses/BricolageGrotesque-OFL.txt). The Shizuku hiding approach
follows [Amarok](https://github.com/deltazefiro/Amarok-Hider) and
[Hail](https://github.com/aistra0528/Hail).

Please report problems with Reclaim [here](https://github.com/eycommas/Reclaim/issues), not to
the original project.
