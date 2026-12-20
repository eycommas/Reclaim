## What's new in this build

**"Hide parts of apps" is now a group step.** Open a group and switch on **Hide parts of apps** under "What happens". The UI hider's rules then run for that group's apps, and only while the group counts. A rule runs for an app only if both are true: a group that covers the app has the step on, and the rule itself is on in the UI hider settings. The global switch on the UI hider screen is gone; the groups are the switch now. The UI hider settings are also reachable from **Feature settings** at the bottom of a group's steps.

**Element picker (from Curbox).** On the UI hider screen, start the element picker: a "Show panel" button appears at the edge of the screen. Go to the app you want to look at, open the panel there and tap an element; walk the tree with Up and Deeper, see its details with Info, and Copy its selector. The rule editor then offers to insert a ready-to-use snippet that hides the picked element. While the panel is collapsed, touches go to the app as usual.

**Notes**

- Installs over Reclaim 3.6.0; your rules stay. If you used the UI hider in 3.6.0, switch the step on in the group that holds your apps (for example Instagram), otherwise nothing is hidden.
- Not tested on a phone yet.
