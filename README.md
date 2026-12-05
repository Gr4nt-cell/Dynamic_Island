# Island

A minimal dynamic island for Android, rebuilt from scratch using the island sizes, spring
animations and events from Dynamic Island 2.6.0. No control center, status bar or notification
center. Nothing forces a refresh rate.

**Events (all of the original's cards):** music, calls, notifications, timer, stopwatch, voice and
screen recording, Maps navigation, ride/delivery, downloads, Quick Share (AirDrop card), Siri/Gemini,
VPN, hotspot, wireless debugging, Wi-Fi, Bluetooth, headphones (with battery), charging, low battery
(with Low Power Mode), ring/silent, Do Not Disturb, flashlight, lock and the Face ID scan.
Two ongoing activities show as island + bubble. Every activity has its own iOS colour, glow and border.

Your Liquid Clock / recorder apps can keep using the `com.liquidisland.api.UPDATE_*` broadcasts.

**Root (optional)**
- Block system notification popups while the island runs (restored when turned off).
- Outgoing calls: the timer starts when the other person answers, read from the precise call state.
  Without root it starts when the dialer's call timer appears on screen.

**Setup:** enable the accessibility service and notification access, grant phone permissions
from the app. On Android 13+ allow restricted settings in App info first.

**Screenshots:** `./gradlew testDebugUnitTest` renders every card and the settings to `app/build/shots/`.

**HyperOS Super Island (root + LSPosed, optional)**
Island is also an LSPosed module. Enable it in LSPosed with **System UI** and **Island** in its
scope, restart System UI, then turn on *Root → Replace Super Island*. Super Island keeps running
but its window becomes invisible and lets touches through, and its activities (anything apps send
as `miui.focus.param` focus notifications: taxi, delivery, pickup codes…) appear in Island instead.
It comes back automatically whenever Island isn't running. Built against System UI 17.03.260226.r
and plugin 18.3.2.57.0; the hooks match the island window by its title and class, so other builds
should work, and if they don't, Super Island simply stays visible.

**Build:** `./gradlew assembleRelease`. GitHub Actions builds every push to `main` (APK under the
run's artifacts) and publishes a release when you push a `v*` tag.

**Signing:** no key is stored in this repo. CI signs with the repository secrets
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`.
Locally, put a git-ignored `keystore.properties` next to `settings.gradle.kts`:

```
storeFile=/path/to/your.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Without either, release builds use the debug key.
