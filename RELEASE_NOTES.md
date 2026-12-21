## What's new in this build

**Reels and short videos (from Curbox).** Reclaim now recognises reels and short videos in Instagram, Instagram Lite, YouTube Shorts, TikTok, Facebook and Snapchat, counts each one once (ads and friends' stories do not count) and tracks the time spent on them. It uses Curbox's per-app detectors and counting logic.

- **App usage** has a new card: reels watched, time on reels, a daily average and a line per app, for the period you pick.
- **In a group** that covers an app with reels, a new row under "What happens": **Limit reels**, a number of reels a day for the group's apps together. Past it, reels close (Reclaim goes back) and the rest of the app stays usable.
- **Feature settings → Reels and short videos**: switch counting on or off, show today's count on screen while watching, keep reels sent in Instagram messages open, and choose what a group's **lock** does to an app with reels: lock the whole app, or close only its reels.
- Instagram's Home screen that opens on reels is only closed once you scroll to another reel, so opening the app is not watching reels.
- The group sentence at the top now mentions the reel limit, a lock that closes only reels, and hidden parts of apps.

Counts are kept in a small file of their own, not in the usage database, so nothing about the screen time history changes.

**Report an issue** is back on the About screen and opens this repository's issues.

**Notes**

- Installs over Reclaim 3.7.x; your settings stay.
- Recognition reads the app's screen while one of those apps is in front, which costs a little battery there and nothing elsewhere.
- Not tested on a phone yet.
