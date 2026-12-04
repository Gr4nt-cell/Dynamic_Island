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
