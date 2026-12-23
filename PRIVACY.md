# Privacy policy

Last updated: 23 December 2026

Threefold Launcher ("Threefold") is an open-source Android home screen, published at [github.com/alejandrosanchezcabana/ThreefoldLauncher](https://github.com/alejandrosanchezcabana/ThreefoldLauncher). This policy covers the app.

## In short

Threefold has no account, no analytics, no ads and no server of its own. Its developer receives no data from it. What it shows is worked out on your phone, and it only goes online to fetch weather and news.

## What leaves your phone

- **Weather.** With your permission, and unless you turn off "Show weather" in the style sheet, Threefold reads your location (approximate is enough) and asks [Open-Meteo](https://open-meteo.com) for the current weather there. It sends the coordinates rounded to one decimal (about 11 km) and your temperature unit. Like any web request, it also carries your IP address and Android's standard user agent (Android version and phone model). Open-Meteo's own [terms and privacy policy](https://open-meteo.com/en/terms) apply to that request.
- **News.** Threefold fetches the RSS or Atom feeds that are on: about once an hour in the background, and when you open the News page, pull to refresh, or add or turn on a feed. A few are on from the start (The Verge, Ars Technica, Hacker News and Android Police); you can turn any feed on or off in the News page's feed settings. It also fetches the articles' pictures and, for an article that comes without a picture, the start of its page to find its preview image. These go to wherever the articles and pictures are hosted, which can be sites other than the feed's publisher (Hacker News links anywhere) and image servers. Like a browser's, these requests carry your IP address, but nothing else about you.
- **Web search.** When you search the web from the search field, Threefold hands your search to your browser, which sends it to your search engine (Google, when your browser doesn't take searches itself). Threefold doesn't send or keep it.

## What stays on your phone

- **Your apps, favorites, tags, scenes, widgets, feeds and style,** which first-run tips you've done, and whether the first wallpaper is still to be offered. Stored in the app's private storage.
- **Precise location,** if you add a place to a scene: the place is stored on the phone, and your location is checked against it there. Threefold never sends either anywhere, though Android's backup, below, can include the places.
- **Notification access,** if you turn on notification dots: Threefold reads which apps have notifications, and what is playing for the media controls, to show them on the home screen. It doesn't store or send notifications.
- **Settings exports.** An export is a file saved where you choose. It includes your scenes' places and lists the apps and widgets you use, so keep it somewhere private.

Android's own backup can copy Threefold's settings to your Google account, as it does for most apps; you control that in your phone's settings.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Weather and news. |
| Network state | Checking for a connection before fetching news. |
| Run at startup, keep awake, foreground service | Keeping the hourly news refresh scheduled and running; added by Android's WorkManager library. |
| Approximate location | Weather. |
| Precise location | Scenes with a place rule; asked for when you add the first place. |
| Notification access | Notification dots and media controls; you turn it on in the system settings. |
| Widget access | Adding a widget; Android asks when you add one. |
| Hidden profiles | Showing your Private Space apps when Threefold is the default home. |
| Request package deletion | Opening the system's uninstall dialog from an app's menu. |
| Set wallpaper | Applying the wallpapers you pick, Yōbi included if you accept it when Threefold first opens. |

## Children

Threefold isn't directed at children. It doesn't ask anyone's age, so it treats everyone the same: what it sends is listed under [What leaves your phone](#what-leaves-your-phone).

## Changes

Changes to this policy are made in this file, and its history is public in the repository.

## Contact

Ask questions in the repository's [issues](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/issues). For anything you'd rather not post publicly, use [private vulnerability reporting](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/security/advisories/new).
