# Testing

Three layers, from fastest to slowest. The emulator checks behaviour; the phone check in [WORKFLOW.md](WORKFLOW.md#3-phone) still decides how it looks and feels on the real device.

| Layer | Where | Runs on | Command |
| --- | --- | --- | --- |
| Unit | `app/src/test` | JVM | `./gradlew testDebugUnitTest` |
| Instrumented | `app/src/androidTest` | Emulator only: CI runs the suite; locally, the tests you're writing or that cover your change (the whole suite only in the cases in [WORKFLOW.md § 2](WORKFLOW.md#2-build-and-test)) | `scripts/emulator.sh test` (see [Emulator](#emulator)) |
| Device | — | The phone | [WORKFLOW.md § 3](WORKFLOW.md#3-phone) |

## Unit tests

Pure logic lives in plain Kotlin objects (`AppIndex`, `Scenes`, `WidgetIds`, `FeedParser`, …) with a JVM test next to it. New logic goes the same way: keep it out of composables and Android classes so it can be tested here. `org.json`, `kxml2` and `kotlinx-coroutines-test` are available.

## Instrumented tests

- **`data/StoresTest`:** every DataStore store (style, tags, feeds, scenes, wallpaper and its daily lock picture, first-run steps, widget layout). Fresh-install defaults, and each edit saved and read back through a new instance, which decodes the saved values afresh. Instances share the process's DataStore, so this doesn't cover reading the file after a restart. Expected values come from the pure functions, so the test checks the wiring, not the logic twice.
- **`data/SettingsBackupTest`:** a settings export, then a change to every store, then an import brings back every carried setting and leaves the rest (the light wallpaper id) alone. Carried keys missing from the file are removed, stores missing from it are left untouched, and a deeply nested file is refused rather than overflowing Android's JSON parser. Widgets come back in their places and sizes, with the ones still there kept and the rest freed; one Android won't bind unasked waits to be set up. The launcher's own stills come back on the home and lock screens, and a picture set elsewhere is neither exported nor replaced. The widgets are the test APK's (`SampleWidgets`), bound with `appwidget grantbind`. The file format itself is tested on the JVM (`BackupTest`, `WidgetsBackupTest`, `ShownWallpaperTest`).
- **`wallpaper/StatusBarFadeTest`:** the fade behind the status bar colours the top of the screen and is gone below it, nothing is drawn without one, and it leaves as News comes in only where News's scrim is dark. A new strength eases in rather than jump. When it's needed and how strong it is are unit tests of the same name; the One UI bug behind it (#270) can't be reproduced on an emulator.
- **`wallpaper/InkedTest`:** on a wallpaper white above and near-black below, text placed at the top gets dark ink and text at the bottom light ink, with either screen-wide choice, and so does the card of a widget still to set up; without measured bands the screen-wide ink stays. The band maths is tested on the JVM (`WallpaperBandsTest`).
- **`apps/DerivedMonoMaskTest`:** Mono's glyph for icons with no monochrome layer, drawn through real drawables: an adaptive icon's foreground mark becomes the glyph even when its brightness is close to the background's, and lands where it's drawn at small and large sizes; a legacy icon's light mark on a coloured disc becomes the glyph without the disc; a mark on the background layer is kept along with the foreground's; a flat icon, and a foreground that is a plain disc, give none. A themed layer that is empty or a solid block isn't used. The monogram that stands in then is a line drawing with a gap between letter and outline, in several scripts and sizes, and every app on the device gets a one-colour icon. The derivation and the choice of letter are tested on the JVM (`MonoGlyphTest`, `MonogramTest`).
- **`about/AboutSheetTest`:** About opens with the mark, the name as its heading and the version with its build number, and the name stays on one line at 200% font size on a 320dp screen; its "Privacy policy" link opens PRIVACY.md, the privacy policy, on GitHub, and its "Sponsor on GitHub" link opens the GitHub Sponsors page (both through a stand-in `UriHandler`).
- **`ui/TouchTargetTest`:** the ⋯ handle (`MoreButton`) is at least 48×48dp, named "More options" for TalkBack, and clicks; About's › link row is at least 48dp tall at the smallest font size (0.85), where its text and padding alone fall short.
- **`style/FontScaleTest`:** at 200% font size, on a 360dp-wide screen, every clock style's date wraps between words instead of ending in an ellipsis or breaking inside a word; icons grow with the font size up to 1.3×, and never shrink below the look's size.
- **`style/StylePickerTest`:** a clock and a look are picked by tapping their previews, and an icon mode from its 48dp button group; weather and the status bar fade are 48dp switches, the fade's only where the phone needs it; the miniature clocks don't carry the header's own actions; the sheet leaves the top half of the screen free. That a look's preview shows the icons it would bring is tested on the JVM (`StylesTest`).
- **`ui/PermissionRequestTest`:** the permission request the weather switch and place rules share, with Android's answer faked: a denial that came without a dialog opens the app's page in system settings, and an interrupted request (a second tap while the dialog opens) does nothing.
- **`ui/IndustrialSwitchTest`:** an on `IndustrialSwitch` draws red, but only a small dot (well under a tenth of it), and an off one draws none, in the light and dark schemes; a switch of its own is a 48dp toggle that turns on and off. Checked on the rendered pixels and the semantics.
- **`news/ArticleRowTest`:** in Industrial, a News headline is laid out in the proportional face and its source and age in monospace; a note and a text field's error are proportional, and a status note monospace. The no-blur scrim's strength is tested on the JVM (`WallpaperScrimTest`).
- **`ui/BrandSheetTest`:** a sheet taller than the screen closes with one Back, rather than stepping down to half height, and shows the hairline drag handle (`SheetHandle`, found by its test tag). A sheet shrinks under the predictive back gesture, comes back when it's called off, and closes on release; `BackGesture` plays the gesture to the window's own back dispatcher. The theme's motion scheme is `BrandMotion`, whose damping is tested on the JVM (`BrandMotionTest`).
- **`ui/LookMenuTest`:** a menu draws a hairline between its groups (none for an empty group) with the destructive entry last, opens right under its row in line with the row's content, and closes when an entry is picked. It follows the predictive back gesture like a sheet, and opens at full size again afterwards. A touch outside it closes it on lift, and a touch the system takes away for the back gesture doesn't. The grouping itself is tested on the JVM (`MenuContentTest`).
- **`widgets/StackDotsTest`:** a stack's red dot sits part way between two dots during a swipe, and mirrors in right-to-left layouts. Checked on the rendered pixels.
- **`ui/ButtonRolesTest`:** a primary button and a destructive confirm draw the red; a quiet (navigation or secondary) button doesn't. Checked on the rendered pixels.
- **`scenes/AddPlaceDialogTest`:** in the Add place dialog, the note, the locating status, both location errors and the "Turn on location" button's text start at the same left edge as the radius line.
- **`ui/ErrorInkTest`:** Add place's two location errors and a failed feed's line are set in ink, not red, in the light and dark schemes, and a failed feed stands out from a working one's faded address. Checked on the laid-out text's colour.
- **`wallpaper/YobiDrawTest`:** Yōbi drawn on a real canvas for each day of a week, dark and light: the ground is the day's colour and the kanji is drawn in its ink. The bundled kanji font loads, and the day text reads the date, with the kanji's meaning in the app's language. Its palettes and layout are tested on the JVM (`DesignWallpaperTest`, `YobiTest`).
- **`wallpaper/FreeBandBundleTest`:** the free band survives the trip through a wallpaper command's extras, and other extras read as no band. It runs on a device because it needs a real `Bundle`; the band's geometry is tested on the JVM (`FreeBandTest`).
- **`home/SmallPhoneTest`:** on a 360×640dp screen, with every app a favorite (more than fit), the last one stays in view above the search field when the keyboard opens, and the list goes back to where it was once it's down, and the menu of a favorite long-pressed with the keyboard up, the last one or the first after scrolling up to it, outlives the keyboard, with the layout waiting for it to close. The keyboard of a field in a sheet leaves the page behind it alone. The row Enter opens is in view after the query changes, and a widget stack is still on its second widget after the keyboard has come and gone.
- **`home/WideScreenTest`:** Main on an open foldable's 841×701dp screen: clock and widgets in the start pane, favorites, rail and search in the end one, and the start pane staying put while the app list opens; then turned upright, one centred column with the rail at its edge. `ScreenSizeRule` gives the emulator that size with `wm size` and puts it back, also when the change itself fails. Keep its sizes under 1920px a side: CI's emulator has a 320×640 panel, and Android allows three times that at most. The size classes are tested on the JVM (`HomeLayoutTest`).
- **`wallpaper/RedrawStillTest`:** a still design set on a folded phone's screen is drawn again, and measured again, when the screen opens, also with the launcher in front; a wallpaper set elsewhere since is left alone.
- **`news/EmptyHintTest`:** in Industrial, News's empty hints keep their sentence case, are laid out in the proportional face, and start at the page's 24dp margin, left-aligned.
- **`widgets/WidgetPickerTest`:** an app in the widget picker unfolds to its widgets, each with its size, also one that declares none; its header stays at the top of the list, opaque, and folds the group from there; search results are unfolded. It uses five sample widgets the test APK declares in its own manifest (`SampleWidgets`). The sizing rule is tested on the JVM (`WidgetSizeTest`).
- **`widgets/UnavailableWidgetTest`:** in Industrial, the placeholder for a widget that can't load starts its title and hint at the same left edge, keeps the hint in sentence case and the proportional face, and draws both at 60–85% of the content colour.
- **`home/HomeScreenTest`:** the home screen driven like a user would, through `MainActivity`: start state (the checklist and a slim empty widget row), the first-run checklist ticking off and going away for good without the weather, weather as a switch in the style sheet and not a prompt in the header, search (the row Enter opens is marked, the rail is hidden) and its left-aligned empty state, the last favorite staying in view when the keyboard opens, the A-Z rail, Back, the Home button, paging to News and to Widgets (whose content starts at the top, with no title), a physical keyboard's first Enter (in a sheet) or Tab staying on the page shown, adding a favorite, the scene explanations and pausing a scene (until a date, through the date picker), tags, style changes surviving activity recreation, the status and navigation bar icons following the text on News's no-blur scrim rather than the picture under it, and the wallpaper target dialog (bold designs offer Follow theme only, and Yōbi also the daily lock screen). It uses the Settings app, which every emulator has.
- **`home/AppLanguageTest`:** with Spanish picked in Android's per-app language settings, the launcher shows Spanish, and the weather's unit still follows the phone's language; that list offers exactly the languages the app is translated into. Add yours to the test with a new translation.
- **`home/ImportedWidgetTest`:** an imported widget that waits to be set up shows a card with its name in its place on Main, and a tap there turns it into the widget, also when Android no longer knows its id. A double tap opens Android's permission dialog (faked) once.
- **`home/FirstWallpaperTest`:** a new install opens Android's live wallpaper preview with Yōbi once, not again when the launcher is recreated or reopened, and an update never does. An activity monitor keeps the preview itself from opening. Every other test that starts `MainActivity` uses `WallpaperOfferTakenRule`, or the preview would cover the launcher.

How they run:

- **Fresh install per test.** The Android Test Orchestrator clears the app's data before every test, so tests don't depend on each other or on order.
- **Emulator only.** Clearing data, and AGP uninstalling the app after a run, would wipe the launcher on the phone. Two guards stop that: `connected*AndroidTest` fails unless `ANDROID_SERIAL` is an `emulator-NNNN` serial, and `EmulatorOnlyRunner` refuses to start on anything but an emulator (covers Android Studio's run button).
- **System dialogs.** A freshly booted emulator often shows "app isn't responding" for some system app, which takes input focus. The runner hides such dialogs (`hide_error_dialogs`) before the tests start.
- **Failures in CI.** When the emulator job fails, its "List the failed tests" step prints each failed test's class, method and message in the log, and in the run's summary (`scripts/failed-tests.py`, which reads the JUnit XML under `app/build/outputs/androidTest-results/connected`). Stack traces, the HTML report and each test's logcat are in the `android-test-reports` artifact.
- **Compose rule.** Use the v2 rule, `androidx.compose.ui.test.junit4.v2.createAndroidComposeRule`, not the deprecated one in `junit4`. The old rule lets the launcher's coroutines carry on on a worker thread after `withContext(Dispatchers.Default)` (icon loading does this), where they can lay out the screen while the main thread draws it, and the launcher crashes with "performMeasureAndLayout called during measure layout" (#160). The v2 rule brings them back to the main thread, as the app does, but only when the test waits through Compose (`waitUntil`, `waitForIdle`, or an assertion or action): after a plain `SystemClock.sleep`, wait through Compose before checking anything a launcher coroutine changes.
- **Finding elements.** Match on text from `strings.xml` with `ignoreCase = true`, since the default Industrial look capitalises everything. Where there is no text (the search field, the A-Z rail, the pager), use the tags in `ui/TestTags.kt`. Wait for async state (DataStore, the app list) with `waitUntil…` helpers rather than asserting right away.

## Regression tests

Every bug fix comes with a test that fails without the fix and passes with it, so the bug can't come back unnoticed.

- **Fastest layer that shows the bug.** A unit test if the bug is in logic or a library call that runs on the JVM; an instrumented test if it needs the app, a store or the UI. Leave it to the phone check only when neither can reproduce it, and say why in the PR. A JVM regression test is enough for a bug fix, even one a user would notice; it doesn't also need an instrumented test.
- **Make it fail first.** Write the test before the fix, or revert the fix (or pin the old dependency version) and run it, and check it fails for the bug's reason (the same exception or wrong value), not some other one. Then restore the fix and check it passes.
- **Name the issue.** Start the test's KDoc with `Regression test for #N.` and say in a sentence what went wrong, so a later reader knows why it's there.
- **Check it fails at the bug.** The failure should come from the call that broke, not an earlier one in the same test. Give each case its own test if one call could fail before the next is reached.
- **Dependency bugs count.** When a library fix is the cure (a version bump or pin), test the behaviour the app relies on, so a later downgrade or a resolution change fails the build. Example: `ui/BackGestureTest` (#147) sends each back event to a `NavigationEventInput` with no dispatcher, one test per event. On navigationevent 1.1.x each test fails in its own dispatch method; the progress one fails where the launcher crashed. On 1.2.0 they pass.

## Emulator

`scripts/emulator.sh` boots a local AVD headless and read-only, so the AVD itself is never changed and several runs can boot it at once. It only ever talks to `emulator-NNNN` serials.

```bash
scripts/emulator.sh test
```

Boots an emulator of its own on a free port, runs every instrumented test there and shuts it down, even when the run fails or is interrupted. It never reuses a running emulator, because another session's run would clear and uninstall the app under it. The report is at `app/build/reports/androidTests/connected/debug/index.html`. Gradle arguments pass through, e.g. one class:

```bash
scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=app.threefoldlauncher.home.HomeScreenTest
```

```bash
scripts/emulator.sh run
```

Builds, installs and opens the launcher on a running emulator, booting one if none is up, and leaves it running. `run`, `shot` and `stop` never touch an emulator a `test` run booted (those use ports 5600 and up). Then `scripts/emulator.sh shot` takes a screenshot (to `$TMPDIR/emulator.png`), and `scripts/emulator.sh stop emulator-NNNN` shuts it down.

- `AVD=Pixel_9_Pro_XL` picks the AVD (default: the first in `emulator -list-avds`). Use API 35 or newer.
- `WINDOW=1` shows the emulator window.
- In Claude Code, run it outside the sandbox (`dangerouslyDisableSandbox`), like adb.

### Gradle managed device

For a reproducible run on an emulator the build downloads and manages itself (no local AVD needed; the first run downloads the system image):

```bash
./gradlew pixel9Api36DebugAndroidTest
```

It's defined under `testOptions.managedDevices` in `app/build.gradle.kts`.

- **Cached.** Gradle skips the task when nothing changed; add `--rerun` to run it anyway.
- **Check the report.** If the emulator drops out mid-run, the build can still say successful while a test never ran. The report (`app/build/reports/androidTests/managedDevice/`) shows it as `testRunFailed`.
