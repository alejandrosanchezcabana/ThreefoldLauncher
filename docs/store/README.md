# Play Store listing

The text, graphics and form answers for Threefold's Google Play page. Change them here first, then in Play Console. Anything that changes a permission, network use, or data the app keeps or sends changes the [form answers](#app-content-answers) too.

Invitations for the closed test are in [testers.md](testers.md).

## Main store listing

**App name** (30 characters at most)

```text
Threefold Launcher
```

**Short description** (80 characters at most)

```text
A quiet, text-first home screen. Your apps, the time, and nothing in the way.
```

**Full description** (4,000 characters at most)

```text
Threefold is a home screen for people who want less on it. Your favorite apps are a short list in thumb reach, the time is easy to read, and everything else is one search away. No dock, no ads, no account.

THREE PAGES
• Main: the clock, your widgets, your favorites and search.
• News: headlines from the RSS and Atom feeds you choose.
• Widgets: a full page for the widgets you like to see big. Add more pages if you need them.
Home always brings you back to Main.

FIND ANY APP
• Slide along the A-Z rail, or type a few letters.
• Long-press an app for its shortcuts, to make it a favorite or to tag it.
• Tags group apps your way: work, travel, music.
• Your work profile and Private Space are included.

SCENES
Favorites that change with your day. Show work apps on weekday mornings, music and maps while Android Auto is connected, or your gym app at the gym. Each scene follows the rules you set, or you can pick one by hand.

MAKE IT YOURS
• Seven clocks, from a dot-matrix display to a departure board.
• Six looks for text, icons and spacing.
• App icons in colour, in one tone, or none at all.
• Quiet or bold wallpapers that follow dark and light mode, or a photo of your own.
• Yōbi, a wallpaper that changes every day with the Japanese character for the day of the week.

ALSO THERE WHEN YOU NEED IT
• Notification dots and media controls, once you turn them on.
• The current weather, if you want it.
• Room to grow: two panes on tablets and open foldables.
• Your settings in one file, to back up or move to another phone.

PRIVATE BY DESIGN
Threefold has no account, no analytics and no server of its own. It goes online for the weather and the news. For the weather, it sends Open-Meteo your location rounded to about 11 km, and only if you allow it. Places you add to scenes are checked on your phone, and Threefold never sends them anywhere.

OPEN SOURCE
The code is public under the Apache License 2.0. Read it, report a problem or suggest an idea at github.com/alejandrosanchezcabana/ThreefoldLauncher

Threefold needs Android 15 or newer.
```

**Release notes** (500 characters at most) are in [`whatsnew/whatsnew-en-US`](whatsnew/whatsnew-en-US), always for the next release or, right after one, the latest. The Release workflow sends them to Play with the bundle, so update them before tagging.

## Store settings

| Field | Value |
| --- | --- |
| App or game | App |
| Free or paid | Free. An app published as free can't be made paid later. |
| Category | Personalization |
| Website | `https://github.com/alejandrosanchezcabana/ThreefoldLauncher` |
| Email | Required, and shown on the store page. The maintainer picks it in Play Console. |
| Phone | Optional; leave it empty. |

## Graphics

| Asset | File | Play asks for |
| --- | --- | --- |
| App icon | [`icon-512.png`](icon-512.png) | 512×512, 32-bit PNG |
| Feature graphic | [`feature-graphic.png`](feature-graphic.png), drawn from [`feature-graphic.svg`](feature-graphic.svg) | 1024×500, 24-bit PNG with no alpha |
| Phone screenshots | [`docs/screenshots/`](../screenshots/README.md), all seven, in this order: 1, 2, 5, 3, 6, 4, 7 | 2 to 8, 24-bit PNG with no alpha, the long side at most 2.3 times the short one |

The icon is [`docs/icon.svg`](../icon.svg) with square corners, because Play rounds them itself.

Leave News out of the screenshots: its headlines and pictures belong to their publishers.

**Alt text** (140 characters at most)

| Image | Alt text |
| --- | --- |
| Feature graphic | Three white panels and a red dot on navy, beside the name Threefold in dots and the words "A quiet home screen". |
| 1 | Home screen on a Monday morning: dot-matrix clock, weather, world clocks and a short list of work apps. |
| 2 | The same home screen in the evening, dark, with a different list of favorite apps. |
| 5 | The Scenes sheet, with a Work scene on weekdays and an Evening scene every night. |
| 3 | The app list in alphabetical order, with tags beside some apps and an A-Z rail on the right. |
| 6 | Home screen with the Departure board clock and the Yōbi wallpaper for Saturday. |
| 4 | Dark home screen with the Transit clock and the Yōbi wallpaper for Thursday. |
| 7 | Dark home screen with the HUD clock and the Yōbi wallpaper for Sunday. |

## App content answers

Answers for the forms under **App content** in Play Console. If the wording there differs, go by what the app does, not by this table.

| Form | Answer |
| --- | --- |
| Privacy policy | `https://github.com/alejandrosanchezcabana/ThreefoldLauncher/blob/main/PRIVACY.md` |
| Ads | No ads |
| App access | Everything works without a login or special access |
| Target audience | 13 and over; not designed for children |
| News app | No. Threefold is a launcher with a feed reader, and publishes no news of its own. |
| Advertising ID | Not used |
| Government, financial, health | None |

### Content rating

Category: utility, productivity, communication or other. Answer **No** to violence, sexual content, language, drugs, gambling, purchases, contact between users, and sharing the user's location with other users. If it asks about content from the internet, say yes: News shows headlines and pictures from the feeds that are on.

### Data safety

| Question | Answer |
| --- | --- |
| Does the app collect or share any of the listed data types? | Yes |
| Is all collected data encrypted in transit? | Yes. The app only connects over HTTPS. |
| Can people create an account? | No |
| Can people ask for their data to be deleted? | No. The developer holds none. |

One data type, **Location → Approximate location**:

| Question | Answer |
| --- | --- |
| Collected or shared? | Both. It's sent to Open-Meteo, a third party. |
| Processed ephemerally? | No. [Open-Meteo's terms](https://open-meteo.com/en/terms) say its server logs may hold coordinates, and are deleted after 90 days. |
| Required or optional? | Optional. The app works without it. |
| Purpose | App functionality |

What stays out, and why:

- **Precise location:** scenes check it on the phone and never send it. The weather request rounds it to one decimal, about 11 km, which is approximate by Play's definition (3 km² or more).
- **Installed apps, notifications, what's playing:** only read on the phone.
- **Web searches:** handed to the browser when the user asks for one.
- **News:** the requests for feeds and pictures carry no data about the user beyond what any web request does.
