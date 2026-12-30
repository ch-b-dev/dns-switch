# DNS Switch

Turn Android's Private DNS on and off from a Quick Settings tile.

No root, no VPN, no ads, no analytics. The app uses the internet only to get its own updates from GitHub, and you can turn automatic updates off.

<p>
  <img src="docs/home.png" width="24%" alt="Home screen with the main switch and the provider list">
  <img src="docs/tile.png" width="24%" alt="Private DNS tile in Quick Settings, active with Cloudflare">
  <img src="docs/setup.png" width="24%" alt="Setup screen with Shizuku and the adb command">
  <img src="docs/dark.png" width="24%" alt="Home screen in the dark theme">
</p>

## Features

- **Quick Settings tile:** tap to switch between Off and On, long press to open the app. The tile shows the current provider and follows changes made in the system settings.
- **An icon for each state:** a crossed-out shield for Off, an "A" for Automatic, a filled shield for On and a "!" when nothing answers. You can tell them apart on phones that show tiles without text.
- **Locked phone:** the tile asks you to unlock before it changes anything.
- **Providers:** Cloudflare, Google, Quad9 and AdGuard, plus your own hostnames.
- **Off in chosen apps:** optionally, Private DNS switches off while a chosen app is open and back on when you leave it. Useful for games that give rewards for watching ads.
- **Warning:** the app and the tile tell you when Private DNS is on but Android can't reach the internet through it.
- **Automatic mode:** optionally, the tile can cycle through Off, Automatic and On.
- **Updates:** the app finds new versions by itself and installs them from this page.
- **Light and dark themes**, with the same look as [Cactus](https://github.com/ch-b-dev/cactus).

Requires Android 9 or later.

## Install

1. Download the APK from the [latest release](https://github.com/ch-b-dev/dns-switch/releases/latest) and open it on your phone.
2. Do the one-time setup below.

## One-time setup

Android only lets an app change Private DNS after you allow it. You do this once, in one of two ways. The app shows both on its setup screen.

### With Shizuku, no computer needed

1. Install [Shizuku](https://shizuku.rikka.app/) and start it. Its own guide explains how. Without a computer, this needs Android 11 or later.
2. Open DNS Switch, tap **Allow with Shizuku** and allow it.

DNS Switch uses Shizuku only for this step, so you can remove Shizuku afterwards.

### With a computer

1. On the phone, open **Settings > About phone** and tap **Build number** 7 times. Then turn on **USB debugging** in **Developer options**.
2. Install [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) on the computer, connect the phone and accept the prompt on the phone.
3. Run this on the computer:

   ```
   adb shell pm grant com.boufnar.dnsswitch android.permission.WRITE_SECURE_SETTINGS
   ```

The app notices the permission by itself. It survives restarts and updates, but you need to repeat the setup if you uninstall the app. You can turn USB debugging off afterwards.

If the command fails with a `SecurityException` on a Xiaomi, Redmi or POCO phone, also turn on **USB debugging (Security settings)** in Developer options.

## Add the tile

On Android 13 and later, tap **Add tile to Quick Settings** in the app. On older versions, open Quick Settings, tap the pencil and drag **Private DNS** into your tiles.

## Switch off in chosen apps

1. In DNS Switch, tap **Off in chosen apps** and choose the apps.
2. Tap **Open accessibility settings** and allow DNS Switch there.

If Android 13 or later says "Restricted setting", open the app info of DNS Switch, tap the three dots, choose **Allow restricted settings** and repeat step 2. The three dots can be missing until Android has refused once. Some phones never show them. On those, start [Shizuku](https://shizuku.rikka.app/) and tap **Allow with Shizuku** in DNS Switch, or use a computer:

```
adb shell appops set com.boufnar.dnsswitch ACCESS_RESTRICTED_SETTINGS allow
```

Then repeat step 2.

Private DNS is one setting for the whole phone, so apps in the background use the same state while a chosen app is open. If you switch Private DNS with the tile inside a chosen app, your choice stays.

## Updates

DNS Switch looks for a new version on GitHub when you open it, and shows an **Update** button when there is one. The first time, Android asks you to allow DNS Switch to install apps.

On Android 12 and later, once that is allowed, new versions also install by themselves about once a day, while the phone is on Wi-Fi and not in use. Android can still ask you to confirm an update on some phones.

Before installing, the app compares the APK with the checksum from GitHub. Android only accepts an update signed with the same key as the installed app.

To stop this, turn off **Update automatically**. The app then goes online only when you tap **Check for updates** or **Update**.

## If something doesn't work

- **"No answer" or a "!" on the tile, or no internet after switching on:** Android stops resolving names when it can't reach the chosen provider, for example on a network that blocks it or with a mistyped hostname. Switch off or choose another provider.
- **"Android refused the change":** Private DNS may be locked by a work profile or device administrator.
- **The tile says "Setup needed":** the permission is missing. Tap the tile to open the setup screen.

## Build

You need JDK 17 or later and the Android SDK with platform 37.2. Android Studio can install both.

```
git clone https://github.com/ch-b-dev/dns-switch.git
cd dns-switch
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. The debug build has its own package name, so its setup command uses `com.boufnar.dnsswitch.debug`. The setup screen always shows the right one.

Run the tests and lint with:

```
./gradlew testDebugUnitTest lintDebug
```

To sign a release build, create `AndroidKeys/dns-switch/keystore.properties` in your home folder. The keys it needs are listed in `app/build.gradle.kts`.

## Permissions

- `WRITE_SECURE_SETTINGS` changes the Private DNS setting. You give it in the one-time setup.
- `ACCESS_NETWORK_STATE` tells the app whether the network works, for the warning, and lets automatic updates wait for Wi-Fi.
- `INTERNET` is only for updates. The app connects to GitHub and to nothing else. GitHub sees your IP address, as with any download, but the app sends nothing about you or your phone.
- `REQUEST_INSTALL_PACKAGES` and `UPDATE_PACKAGES_WITHOUT_USER_ACTION` let the app install its own updates.
- The accessibility service is optional and off until you allow it. It only notices which app is open, for **Off in chosen apps**. It can't retrieve the content of the screen, and nothing about the apps you open is saved or sent.
- `moe.shizuku.manager.permission.API_V23` comes with the Shizuku library and lets the app ask Shizuku for the permission above.

## How it works

The app reads and writes two Android settings, `private_dns_mode` (`off`, `opportunistic` or `hostname`) and `private_dns_specifier` (the hostname). Android does the encrypted DNS itself. Your providers and preferences are stored only on the phone, with DataStore.

## Author

Made by [ch-b-dev](https://github.com/ch-b-dev).
