## What's new in this build

**Hide parts of apps (from Curbox).** A new screen under Settings → Hide parts of apps covers parts of other apps while they are in front, and leaves the rest of the app working. It is Curbox's UI hider, ported with its script engine and its ready-made rules:

- Instagram: hide the home feed, keep Following
- Instagram: hide the Explore grid, keep search
- YouTube: hide the feed, keep search results; or hide everything but the video
- X: hide For You, keep Following
- Snapchat: hide stories
- Pinterest: hide the home feed

Any rule can be copied and adjusted, and you can write your own for any app.

Tuned for battery compared to Curbox: Reclaim only listens to screen changes while an app with an enabled rule is in front, and a rule runs at most every 250 ms (Curbox: 80 ms), with fewer retries after a screen change. A pause stops it as well.

Apps change their layouts with updates, so a rule can stop working until it is adjusted. Credit and thanks to Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0.

**Notes**

- Installs over Reclaim 3.5.x; your settings stay.
- This is a large new piece of code that has not been tested on a phone yet. If something misbehaves, switch the feature off at the top of its screen.
