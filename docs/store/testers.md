# Inviting testers

Play lets a new personal developer account apply for production only after a closed test with at least 12 testers opted in for 14 days in a row. These are the invitations for that test. Aim for 15 to 20 people, so a few dropping out doesn't matter. Google also looks at whether testers use the app, not only at whether they opted in.

Before sending one, replace the placeholders:

- `<GROUP LINK>`: the Google Group added to the closed test's **Testers** tab. Anyone with the link must be able to join it, and its member list should be hidden from members.
- `<TEST LINK>`: the "join on the web" link from the same tab. It works once the closed test release is published, which can take a few hours. The internal test's link is a different one, and its testers don't count: anyone in the internal test has to leave it before joining this one.

In the closed test's country settings, select every country your testers are in: people elsewhere can't install the app.

Keep a note of who you asked, what they said and what changed because of it: the production application asks.

## Friends and family

```text
Hi! I've made an Android app and I need a few people to try it before Google lets me publish it. Would you help?

It's called Threefold Launcher. It replaces your phone's home screen with a quieter one: the time, a short list of your favorite apps, and search for the rest. It's free, with no ads and no account.

You need a phone with Android 15 or newer (look in Settings > About phone; on a Samsung, tap Software information there).

1. Join this group with the Google account you use on your phone: <GROUP LINK>
2. Open this link on your phone, accept, and install the app from Google Play: <TEST LINK>
3. Open it, tap "Set as default home", and use it as your home screen for at least a few days, longer if you like it.

Please stay in the test and keep the app installed for at least 14 days, and open it now and then even if you go back to your usual home screen. You can switch back at any time in Settings, under default apps, and none of your apps or photos are touched.

Then tell me what you think, above all what confused or annoyed you. Thank you!
```

## Reddit and other communities

Read the community's rules on self-promotion first, and add the screenshots from [`docs/screenshots/`](../screenshots/README.md).

**Title**

```text
Looking for testers: Threefold, a quiet, text-first launcher (Android 15+, free, source on GitHub)
```

**Post**

```text
I'm the developer of Threefold, a minimalist launcher, and I'm looking for people to try it in a closed test before it goes on Google Play.

What it is:
• Three pages: News (RSS feeds you choose), Main, and Widgets
• Main has the clock, your widgets, a short list of favorites in thumb reach, and search
• Scenes: favorites that change with the time of day, Android Auto or a place
• Seven clock styles, six looks and a set of drawn wallpapers
• No ads, no account, no analytics. It goes online only for the weather and for news feeds. A few feeds are on from the start, and you can turn them off.

What you need: a phone, foldable or tablet with Android 15 or newer.

How to join:
1. Join the Google Group with the Google account you use in Google Play on your phone: <GROUP LINK>
2. Opt in with the same account and install from Play: <TEST LINK>
If you already installed a build from GitHub, export your settings from About and uninstall it first. Update to the latest build before you export: older ones leave your widgets and wallpaper out.

Google asks for 14 days in a row of testing, so please stay opted in for at least that long and open it now and then, even if it doesn't become your daily launcher.

I'd most like to hear about: setting it up for the first time, anything that looks wrong on your phone (tell me the model), and what made you switch back, if you did. Comment here or open an issue: https://github.com/alejandrosanchezcabana/ThreefoldLauncher/issues

The source is on GitHub: https://github.com/alejandrosanchezcabana/ThreefoldLauncher
```

## README

The [README](../../README.md) has a note under the introduction that asks volunteers to open an issue. Reply to each one with everything from "How to join" to the 14 days in the post above, with both links filled in. Once anyone can use both links, this version can replace the note. Either one comes out when the test ends.

```markdown
> **Testers wanted.** Threefold is in closed testing on Google Play and needs people with an Android 15 or newer device. [Join the group](<GROUP LINK>) with the Google account you use in Google Play, then [opt in and install it from Play](<TEST LINK>) with the same account. If you installed a build from source, update it to the latest source, export your settings from About and uninstall it first; exports from older builds leave widgets and the wallpaper out. Please stay opted in and use it now and then for at least 14 days, and [open an issue](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/issues) with anything you notice.
```
