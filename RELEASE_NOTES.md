## What's new in this build

**Lighter reel limit check.** With a daily reel limit on, every recognised reel used to ask the system, app by app, whether the group's reel apps were installed, on the main thread and several times a second while scrolling. Reclaim now just sums the stored counts of the group's reel apps; an app that is not installed has none, so the result is the same without the system calls.

Recognition and counting are unchanged.

**Notes**

- Installs over 3.9.x; your counts and settings stay.
- Not tested on a phone yet.
