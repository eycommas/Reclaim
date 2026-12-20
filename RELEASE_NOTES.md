## What's new in this build

**Turkish translation.** Every screen, notification and message of Reclaim is now available in Turkish. The app follows your phone's language, or pick it per app in Android's language settings (Android 13+).

**Faster, lighter app.** Reclaim is now built as an optimized release build instead of a debug build. The code is shrunk and optimized by R8, unused resources are removed, and Android can now apply the Compose libraries' baseline profiles, so screens open and scroll more smoothly and the APK is smaller. No feature was removed.

**Notes**

- Installs over Reclaim 3.3.0 (same package and signing key); your settings stay.
- This is the first minified build. If anything behaves differently from 3.3.0, please open an issue.
