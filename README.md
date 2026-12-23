<p align="center">
  <img src="docs/icon.svg" width="120" alt="Threefold Launcher icon: three white panels on navy, one red dot">
</p>

<h1 align="center">Threefold Launcher</h1>

<p align="center">A minimalist, text-first Android launcher. Quiet, precise and readable at a glance.</p>

Threefold Launcher is a home screen for Android 15 and newer. It puts your favorite apps, the time and the things you check most within thumb reach, and keeps everything else one search away. There's no dock, no account and no ads.

[Get it on Google Play](https://play.google.com/store/apps/details?id=app.threefoldlauncher), or [build it from source](#build-from-source).

> **Testers wanted.** Threefold is in closed testing on Google Play and needs people with an Android 15 or newer device. To volunteer, [open an issue](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/issues/new?title=Closed%20test%20volunteer) with your country, device model and Android version, and you'll get a reply on how to join. Issues are public, so leave out your email address.

<p align="center">
  <img src="docs/screenshots/1-monday.png" width="200" alt="Main page on Monday with the Yōbi wallpaper">
  <img src="docs/screenshots/2-tuesday.png" width="200" alt="Main page on Tuesday evening, dark, with the Evening scene">
  <img src="docs/screenshots/6-saturday.png" width="200" alt="Departure board clock on Saturday">
  <img src="docs/screenshots/7-sunday.png" width="200" alt="HUD clock on Sunday evening">
</p>

More in [docs/screenshots](docs/screenshots/README.md).

## Features

- **Three pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. You can add more widget pages to the right; dots at the bottom show up once there are more than three pages.
- **Main page:**
  - A clock header with the full date and, once location is allowed, the weather (you can turn it off). Tap any of them to open its app.
  - Media controls under the clock while something plays, and for a couple of minutes after it's paused: play/pause, skip when the app allows it, and the title opens the app.
  - A widget row of narrow, half or wide spots, with swipeable stacks. It takes one slim line until you add a widget.
  - Favorites in thumb reach, a search field and an A-Z rail into the full app list, work profile and Private Space included.
  - On an open foldable or a tablet, two panes: clock and widgets on one side, favorites, the app list and search on the other. Held upright, one centred column.
  - On a new install, Android's wallpaper preview opens once with Yōbi, ready to set; go back to keep the wallpaper you have. Then a short checklist of the gestures to know. It ticks off as you go, then disappears.
- **Apps:** long-press for shortcuts, favorite, reorder, app info or uninstall. Notification dots mark apps with unread notifications. Tags group apps and show as chips in the list; tap one to see its apps.
- **Scenes:** favorites that change with the time of day, Android Auto or a place. See [docs/SCENES.md](docs/SCENES.md).
- **Widgets page:** a full-page widget stack, with a searchable picker that groups widgets by app and shows their sizes, and per-widget settings (opacity, colours).
- **News page:** a built-in RSS/Atom reader with configurable feeds and an hourly refresh.
- **Styles:** seven clock styles and six looks, Industrial by default. App icons in colour, mono (Industrial's default, with a glyph or an initial drawn for apps that have no themed icon) or off.
- **Wallpapers:** three quiet drawn designs or a photo of your own, for the home screen, the lock screen or both. A design can follow dark and light mode on the home screen. Six bold designs (Signal, Scope, Sun, Meter, Livery and Yōbi) follow it too, and fit their big shape into the space between your widgets and favorites. Yōbi changes every day: the day of the week as its Japanese kanji, in the day's own colour, with its name and the date. It can also go on the lock screen, where the launcher swaps in the new day's picture after midnight (within the hour, or as soon as you open the launcher) until you pick another lock-screen wallpaper. Long-press the clock to find them, along with the system picker. On Samsung phones, a light wallpaper gets a subtle fade behind the status bar so its icons stay readable; "Shade the status bar" in the style sheet turns it off.
- **Settings backup:** export favorites, scenes, tags, feeds, style and the wallpaper design to a file from About, and import them again, on this phone or another. Widgets aren't included.

## Permissions and privacy

Threefold has no account, no analytics and no server of its own. It only goes online for:

- **Weather:** from [Open-Meteo](https://open-meteo.com), using a coarse location. Turn it on or off with "Show weather" in the style sheet.
- **News:** the RSS/Atom feeds that are on, and their articles' pictures. A few feeds are on from the start; you can turn any of them off in the News page's feed settings.

Everything else stays on the device; the [privacy policy](PRIVACY.md) has the details. A settings export is a plain JSON file saved wherever you choose. It includes your scenes' places, so keep it somewhere private. Some features ask for a permission when you first use them:

| Permission | Used for |
| --- | --- |
| Notification access | Notification dots and media controls. Turn on "Notification dots" in the style sheet to open the system screen. |
| Approximate location | Weather. |
| Precise location | Scenes with a place rule, asked for when you add the first place. |
| Widget access | Adding a widget. Android asks when you add one, and offers to always allow it. |

## Install

Install [Threefold Launcher from Google Play](https://play.google.com/store/apps/details?id=app.threefoldlauncher) on an Android 15+ device, then press Home and pick Threefold as the default home app.

### Build from source

You need JDK 21 (Android Studio's bundled one works), the Android SDK and an Android 15+ phone with USB or wireless debugging turned on.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If `java` isn't on your PATH, point `JAVA_HOME` at Android Studio's JDK first. On macOS:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

Then press Home and pick Threefold as the default home app.

A build from source and the Play version are signed with different keys, so neither installs over the other. To switch, export your settings from About, uninstall the one you have, then install the other and import them. "Settings backup" under [Features](#features) says what the export leaves out.

## Design

Industrial minimalism: dot-matrix numerals, hairline rules, small monospace capitals and one red accent, set straight on the wallpaper.

| Colour | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background |
| Brand white | `#F2F2F2` | Icon mark |
| Accent red | `#E5322D` | Live, selected or actionable, one per control |

The icon is three panels, one for each of the three main pages (News, Main, Widgets): the centre one taller and brighter, with a red dot under it. It's an adaptive icon with a monochrome layer for themed icons; [`docs/icon.svg`](docs/icon.svg) is the same vector for this page.

Full guidelines: [docs/DESIGN.md](docs/DESIGN.md).

## Built with

Kotlin, Jetpack Compose, Material 3, DataStore and WorkManager. Min SDK 35, target SDK 37.

## Contributing

Bug reports, ideas and pull requests are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md), which covers setup, the tests every change needs and how to open a pull request. Please follow the [code of conduct](CODE_OF_CONDUCT.md), and report security problems privately as described in [SECURITY.md](SECURITY.md).

## Support

Threefold is free and has no ads. If you enjoy it, you can [sponsor its development](https://github.com/sponsors/alejandrosanchezcabana) or [buy me a coffee](https://buymeacoffee.com/alejandrosanchezcabana).

## License

[Apache License 2.0](LICENSE).
