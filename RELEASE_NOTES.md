## What's new in this build

- **Hidden parts of apps stay hidden while you scroll.** The covers follow the screen faster, end up where the scroll ended, and all move in one frame. They also fit after the phone is turned. Ported from Curbox, with fewer looks at a screen that stands still.
- A rule that presses back no longer does it twice in a row, which could leave the next screen too.
- A broken rule shows an error instead of crashing.
- For rules you write yourself: `hasWord` finds whole words (also in Turkish letter case), `isList` and `editable` select lists and text fields, and `contains` looks into a text or a list.
