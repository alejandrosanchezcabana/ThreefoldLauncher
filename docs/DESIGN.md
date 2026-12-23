# Design guidelines

Threefold is a minimalist launcher. The design goal is a home screen that feels like a well-made instrument: quiet, precise and readable at a glance, with the wallpaper doing most of the colour work.

The style is **industrial minimalism**, in the tradition of Dieter Rams-era Braun and of current Nothing and Teenage Engineering hardware. It uses dot-matrix numerals, hairline technical rules, small monospace capitals and a single red accent. In code it is the **Industrial** look and clock (`style/Styles.kt`), and it's the default.

## Principles

1. **Wallpaper first.** The launcher draws no background of its own. Text and marks sit directly on the wallpaper. There are four exceptions. The Default, Compact and Large looks tint a pill behind the search field (`SearchStyle.Pill`); Light, Serif and Industrial use an underline instead (Industrial's has end ticks). The News page blurs the wallpaper behind its headlines and lays a contrasting scrim over it (dark under light text, light under dark text) as it swipes in (`wallpaper/WallpaperBlur.kt`), so long text stays readable. The scrim is 30% over the blur, and 80% where there is no blur (a phone that doesn't support it, battery saver, some accessibility settings), so a wallpaper's lines don't show through the headlines. On a wallpaper the launcher can't see, the clock header sits on a plate, and on Samsung phones a light wallpaper gets a subtle fade behind the status bar (see **Text colour** under Wallpapers for both). Otherwise text is light on dark wallpapers, dark on light ones: the wallpaper decides, through its own colour hint (`WallpaperColors.HINT_SUPPORTS_DARK_TEXT`), or stretch by stretch when the launcher set the picture itself. When the wallpaper and legibility conflict, legibility wins.
2. **One accent.** Red is the only colour the launcher's interface adds. It marks what's live (the clock's dot, or its colon or current hour in the Transit, HUD and Departure board styles, an app's notification dot), what's selected (the current stack dot, the touched letter, radio buttons) and the one main action on a screen (its primary button, a focused text field, which come from Material `primary`). Each control has at most one red mark, and each sheet or dialog at most one red button. Back, secondary actions and a Delete that asks first are ink, not red. Red is never decoration in the interface. The bundled wallpapers are artwork, not interface, and follow their own rule (see Wallpapers).
3. **Instrument, not app.** Information looks measured: dot-matrix digits, tick-marked rules, aligned columns, no ornament.
4. **Less, but better.** Each element earns its place. When in doubt, leave it out or make it smaller.
5. **One hand.** Primary actions sit low: search, favorites and the A-Z rail are in thumb reach. The top of the screen is for reading.
6. **Every surface the same.** The look reaches the clock, lists, menus, sheets, hints and buttons alike, through `LookTheme` and `cased()`.

## Name and mark

- **Name:** Threefold Launcher in full (store listing, README title), Threefold for short (the home-screen label and running text). Threefold is one word with a capital T. In the Industrial UI it's set in capitals: THREEFOLD.
- **Mark:** **three panels**, one for each page: News, Main and Widgets. The centre panel is taller and full white; the side panels are shorter and dimmed. One red dot sits under the centre panel.
- **App icon:** an adaptive icon.
  - **Background:** brand navy.
  - **Foreground:** the mark, 42.5×47.5dp, centred in the 66dp safe zone of the 108dp canvas: panels 10dp wide with 3.75dp corners and 6.25dp gaps, the sides 25dp tall at 55% white, the centre 37.5dp tall, and a red dot of radius 2.5dp under it, with a 5dp gap. These are the original mark's proportions (8dp panels, 3dp corners, 20dp and 30dp tall) scaled by 1.25: when the icon changes size, it scales as a whole, so its shape stays the same. Panels and dot together are centred vertically.
  - **One definition:** `BrandMark` (`ui/theme/BrandMark.kt`) holds these numbers. The Signal wallpaper and About draw it too, and `BrandMarkTest` checks that the icon's drawables and `docs/icon.svg` draw it.
  - **Monochrome layer:** the same panels and dot for Android's themed icons, the side panels kept at 55% alpha.
  - **Files:** `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `res/mipmap-anydpi/ic_launcher.xml`, and `docs/icon.svg` for the README.
- **Store graphic:** `docs/store/feature-graphic.svg` sets the mark on brand navy beside the name in the clock's 5×7 dots, unlit dots included, over a tick rule and a tagline in monospace capitals. The mark's dot is its only red.
- **In the app:** About opens with the mark in the sheet's ink (side panels at 55%, the dot red) beside the name, with "Version 0.1.0 (build 1)" under it, in place of a sheet title. The mark is the icon's size, 42.5×47.5dp, and grows with the font size like icons do; when the text no longer fits beside it, the text moves under it.
- **Don't:** add a frame, outline, gradient, shadow or second colour to the mark, or set it in a typeface. It's always the three panels and the dot.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| Brand navy | `#0B1020` | Icon background, ink on light wallpapers, and the base of the dark sheets, menus and dialogs. The launcher itself stays transparent. |
| Brand white (paper) | `#F2F2F2` | The icon mark, ink on dark wallpapers, and the base of the light menus and dialogs. |
| Sheet paper | `#F2F0EA` | The base of the light sheets (`Brand.SheetPaper`), a warmer paper. In code only. |
| Faint | content colour (`onBackground`) at 12% (9% below a 7dp dot pitch) | Unlit dot-matrix dots |
| Secondary text | content colour at 60–85% | Date, weather, section letters, hints |
| Hairline | content colour at about 18–50% (section-letter rules ≈18%, search and scene line underlines and default `TickRule` 50%) | Tick rules, search and scene line underlines |
| Day bar | content colour for past hours, 18% for later ones | The HUD clock's hour segments |
| Accent red | `#E5322D` | Live, selected or actionable: the clock's dot (or its colon or current hour, per style), the active A-Z letter, the current stack dot, selected radio buttons, and Material `primary`: a screen's one main action and focused text fields |

- The palette is defined in `res/values/colors.xml`, and in code as `Brand` (`ui/theme/BrandColors.kt`; `IndustrialRed` is `Brand.Red`).
- **One scheme, never the wallpaper's.** `brandColorScheme` sets every Material colour role, in a light scheme (navy ink, paper surfaces) for light wallpapers and a dark one (paper ink, navy surfaces) for dark ones. Every look uses it; the wallpaper only decides light or dark. There is no dynamic (Material You) colour.
  - `primary` is the red: the main action, selected radios, focused fields.
  - `secondary` and `tertiary` are ink. Their containers are a muted ink tone (a slider's unfilled track, the time picker's AM/PM), so they never outweigh the red.
  - `error` is the red too, kept for destructive confirmations. Inline error messages (a text field's, Add place's location errors, a feed that failed to load) are ink instead, in the sheet's or dialog's own text colour rather than faded like a note, and their words say what went wrong.
  - `surfaceContainer` roles are navy or paper tones, so menus and dialogs never take a wallpaper tint. Sheets set their own surface (`BrandSheet`): brand navy in the dark scheme, sheet paper in the light one, with no tonal tint.
- **Button roles** (`ui/Buttons.kt`), one red button per sheet or dialog at most:

  | Role | Looks | Examples |
  | --- | --- | --- |
  | Primary | `PrimaryButton`, `primary` (red) | Add or Save in a dialog, Set as default home |
  | Quiet | `QuietButton`, ink at 85% | Add or Save at a text field's end (the focused line is that control's red mark), Back (‹ Scenes, ‹ About), Cancel, Add time, Add place, Start, End, Edit scenes, Feeds, Add page, Delete scene. The ⋯ handle is `MoreButton`, the same ink in a 48dp square |
  | Destructive | `DestructiveButton`, `error` (red), only in the confirmation dialog | Delete when confirming a scene's deletion, Replace when confirming a settings import |

  A Delete always asks first, and only the confirming button is red. A disabled button of any role, and a disabled text field's text, is ink at 60% (`DISABLED_ALPHA`), at least 3:1 on sheets and dialogs, not Material's fainter 38%. A disabled field shows it's off by its line or outline, which fades to 20%, and its pill tint, which halves. Every action has a 48dp touch target (`MIN_TARGET`): buttons by Material, the ⋯ handle by `MoreButton`, and rows (the › rows that open another sheet or a link, a scene's app, time and place rows) by their minimum height. Selected chips are filled with the ink colour, with their text in the surface colour (`inverseSurface` and `inverseOnSurface`), not red.
- Status and system bars never get a scrim, except the status bar on Samsung phones, which gets a subtle fade over a light wallpaper (see **Text colour** under Wallpapers). Their icons follow the text: light (`SystemBarStyle.dark`) on dark wallpapers, dark (`SystemBarStyle.light`) on light ones. On a picture the launcher measured, each bar follows its own end of the picture, except under News's no-blur scrim, which contrasts with the screen-wide ink.
- Widgets bring their own colours. Encourage matching them through **Widget settings** (opacity, colours) rather than painting over them.

## Type

- **UI labels:** monospace capitals with letter spacing (1.5sp for lists, 2sp for the clock's date and weather). The source strings stay in sentence case, and `cased()` uppercases them per locale.
- **Long reading:** News headlines, News's empty hints, the hint of a widget that can't load, notes, text field and location errors, the text of a confirmation and license texts use the look's prose typeface (`Look.proseFamily`): the system sans in Industrial, the look's own typeface in the others. A headline's source and age, notes that only report a status, and a failed feed's line (a status and its address) stay in the label typeface.
- **Clock numerals:** the 5×7 dot matrix (`clock/DotMatrix.kt`), never a font. Dots have a radius of 0.36 of the pitch. Unlit dots are 12%, or 9% below a 7dp pitch, where a denser grid would crowd the digits.
- **Other clock styles:** Classic, Centered and Compact set the time in the look's typeface rather than the matrix, with the date and weather at 18sp (16sp for Centered and Compact). They suit the non-Industrial looks.
- **Dot-matrix clock styles:** all share the matrix, hairlines and one red mark, and differ in size and layout.

  | Style | Pitch | Height | Layout | Red mark |
  | --- | --- | --- | --- | --- |
  | Industrial | 9dp | ≈135dp | Time, tick rule, date, weather | The dot before the date |
  | Transit | 6dp | ≈62dp | Time, a hairline, then weekday, date and weather on three lines; tick rule under | The colon's lower dot |
  | HUD | 6dp, square pixels | ≈96dp | Time in viewfinder corner brackets, the same readout beside it; a 24-segment day bar under, past hours solid | The current hour on the day bar |
  | Departure board | 5dp | ≈59dp | Time and temperature on one matrix row, joined by a leader of unlit panel dots (only when there is a temperature); date and conditions under | The colon's lower dot |
- **Looks:** Default, Light (`TextOnly`), Compact, Large, Serif and Industrial (`LookStyle`). Each sets the typefaces, favorite and list text sizes, icon size, row spacing and search field. Industrial adds the monospace capitals, the red accent, square corners and tick rules.
- **Font size:** text follows the system font size, up to 200%. Icons grow with it, as much as the text up to 1.3× (`Look.iconScale`, applied by `LookTheme`), so every row's icon slot follows. The dot-matrix clocks keep their size, drawn in dp; the A–Z rail keeps its width, and its letters grow with the font size until they fill their slots. When the Transit and HUD readout's longest word no longer fits beside the clock, the readout moves under it. Board's weather condition moves under its date whenever both don't fit on one row, which a long date can cause at any font size.
- **Sizes in the Industrial look:** favorites, the search field and search results 18sp, list rows 15sp, the dot-matrix clocks' date and weather 14sp (12sp on a 14sp line in the Transit, HUD and Departure board readouts, and 9sp for the HUD's hour labels), rail letters up to 11sp (they shrink to fit; the touched letter is 1.45× and bold, capped at its slot).
- **Numbers:** short and unit-honest, such as `17°`. No decimals the eye doesn't need.
- **Dates:** written out in full, such as `SATURDAY 14TH OF NOVEMBER`. Only the Compact clock style shortens the date, to keep its one row; when time, date and weather don't fit on it, the date and then the weather move down to a row of their own. A date is never cut off: one that doesn't fit on a line (at a large font size, or a long one in some languages) wraps between words.

## Shape and line

- **Widget cards:** 20dp rounded corners (`WIDGET_SHAPE`), in every look. This matches most phone makers' widgets.
- **News thumbnails:** 2dp, in every look.
- **Menus, sheets and buttons:** near-square, 2dp (`LookTheme`'s `SQUARE_SHAPES`).
- **Sheets:** every bottom sheet is a `BrandSheet` (`ui/Sheets.kt`): the brand surface (see Colour), a drag handle that's a 32dp hairline in ink at 50% in a 48dp touch square (`SheetHandle`, not Material's pill), and its title cased like a label (`SheetTitle`), wrapping at large font sizes. About has the mark and the name in place of a title. Like the look's other rules, the handle's end ticks and the `TickRule` under the title come with Industrial (`Look.rules`); the other looks keep the plain hairline and no rule. A sheet opens all the way, with no half-height stop, so one Back or one drag down closes it. The style sheet's content is capped so the sheet takes half the window and scrolls inside, leaving the home screen in view above it as it changes; in a window under 480dp tall it takes what it needs.
- **Menus:** every menu is a `LookMenu` (`ui/Menus.kt`): the brand surface with a 1dp edge in ink at 50%, no shadow, and a hairline (ink at 18%) between groups of related entries. An entry that removes something (Remove widget, Uninstall) comes last, behind a hairline of its own, in ink rather than red. A row's menu opens right under the row, or over it when there's no room below, in line with the row's content (24dp in). An app's menu starts with up to four of the app's own shortcuts.
- **Widget picker:** apps that have widgets, one row each, folded: the app's icon (as the icon setting has it), its name, how many widgets it has and a ▾ that turns to ▴ when it's unfolded. Each widget shows its preview, name and default size in cells (`4×2`), worked out from its smallest size when it doesn't declare one. The app's row stays at the top while its widgets scroll under it, filled with the sheet's colour. A search shows its matches unfolded, with no arrow.
- **Previews:** the style sheet shows each clock and look as a picture of itself (`style/StylePreviews.kt`), in two rows that scroll sideways, with a 2dp-cornered hairline frame and the full name under it. The picked one has a 2dp edge in full ink rather than a red mark, since a clock's picture can hold its own. A preview is the real thing laid out small, not a drawing of it: the clock header at a 410dp width with the current time and weather, and the first favorite (or the first app) as a row in each look, with the icons that look would show. Previews follow the system font size only below 100%, since larger text wouldn't fit the tile; their names always follow it.
- **Button group:** a choice of a few short words (the icon modes) is a row of joined buttons, 48dp tall with a hairline edge and dividers, the picked one filled with ink like a selected chip (`ButtonGroup`). A name shrinks to its button at large font sizes.
- **Scene line:** a small cased label at 60% that ends in ▾, over a hairline underline in ink at 50% as wide as its text, in a 48dp touch target. It wraps rather than truncate.
- **Lines:** 1dp hairlines. Technical rules have end ticks and a short slash (`TickRule`). In Industrial, the search field is an underline with end ticks, not a filled pill.
- **Text fields:** one component, `LookTextField` (`ui/`), drawn in the look's search style: the search field and every field in a sheet or dialog (New scene, a scene's name, New tag, Add place's name, Feed URL, widget search) look alike. A label sits above as a small cased caption at 60%; a hint shows inside while empty. The line is ink at 50% and turns red while the field has focus. In a sheet or dialog the pill is the content colour at 8% with a 1dp outline that does the same, so its edge keeps 3:1. The home screen's search field is the exception: its pill is the wallpaper tint with no outline (principle 1), and its line stays ink, since it takes focus each time the launcher opens. In a field with its own Add or Save, the keyboard's action submits, and the button shows at the field's end only once there's something to submit; a field in a dialog (Add place's name) leaves submitting to the dialog's buttons. An error is a line of prose under the field, in ink.
- **Weather:** the clock header shows it only once it's on and loaded, with no prompt or gap in its place before that. **Show weather**, a switch under the clocks in the style sheet, turns it on and off. Turning it on asks for the location permission if it's missing, or opens the app's page in system settings once Android no longer asks. Until the switch is used it follows the permission, and it shows off whenever the permission is missing.
- **Switches:** one component, `IndustrialSwitch` (`ui/`), never Material's `Switch`: a 36×20dp track drawn as a 1dp outline in ink at 85%, with a 12dp ink thumb that slides to the end when on (a critically damped spring) and leaves one 5dp red dot in the track behind it, the control's one red mark. Corners are 2dp in looks with square corners, round in the others. A switch row is toggleable as a whole (`Role.Switch`) and at least 48dp tall; a switch of its own (a feed's) keeps a 48dp touch target.
- **Dots:** the accent dot is 7dp, stack position dots are 5dp, and notification dots are 6dp, after the app's label.

## Wallpapers

The launcher ships a set of wallpapers (`wallpaper/DesignWallpaper.kt`), and they're the one place it paints a background.

- **Drawn, not shipped:** each design is drawn in code, in fractions of the screen's width, height or short side, at the panel's full resolution. The quiet designs' margin marks are the exception: they're in dp, so they stay inside the 24dp side padding on any screen. The same drawing makes its thumbnail. The one thing shipped is Yōbi's kanji: 17 kanji of Noto Sans JP Black (`res/font/yobi_kanji.otf`, 5 KB, SIL Open Font License, credited under About › Open-source licenses), so they look the same on every phone.
- **Quiet designs:** Horizon, Ruler and Dial, all neutral. They draw on hardware references: a horizon, a ruler's edge and a dial (on the left edge, its pointer at twelve in the margin). Flat colour, no gradients, shadows or photos. A saved choice of a design that's no longer shipped falls back to Horizon.
- **Bold designs:** Signal (the three-panel mark, poster-sized: white on cobalt in dark mode, cobalt on pale blue in light), Scope (an oscilloscope trace over a faint graticule), Sun (a signal-orange disc over a horizon), Meter (a level meter in big dots), Livery (three diagonal racing stripes) and Yōbi (曜日, the day of the week, below). Each puts one large shape on the **stage** and nothing else outside it, apart from Scope's graticule at 9% ink.
  - **The stage** is the home screen's free band: below the widget row, above the favorites (or the scene line, or the first-run checklist) and beside the A-Z rail, on whichever side it is, less a margin of 3% of the screen's short side. With two panes it's the rest of the start pane, under the widget row, so it stays while the list or search is open. Bold shapes are sized from the short side too, so they look the same when the screen turns. `HomeScreen` measures it and sends it to the live wallpaper with `WallpaperManager.sendWallpaperCommand` (`FreeBand.COMMAND`) once it settles (never mid-swipe), and again each time the launcher resumes on the main page. With the app list, search, the keyboard or a tag open over it (one column), it sends an empty band. On the other pages it holds the last one, so the shape stays put while you swipe to News or Widgets and back.
  - **Fitting:** each design shrinks with the stage. Signal scales down, then drops its side panels; Scope's trace flattens; Sun's disc sinks behind the horizon; Meter loses rows from the top; Livery's stripes narrow, then go to two; Yōbi's kanji shrinks until its reading would go under 8dp; then the name, reading and date leave together, and the kanji grows back into the room they leave. Below about 96dp (23% of the screen's short side), nothing shows but the ground (and Scope's graticule). While the latest band doesn't fit the screen (the screen just turned), the typical band stands in.
  - **Yōbi** changes every day (`DesignWallpaper.daily`). It shows the kanji Japanese uses for the day, 月 火 水 木 金 土 日 (moon, fire, water, wood, gold, earth, sun), with a disc at its top right. Under it are the weekday's name in the phone's language (sans, heavy) and its reading and meaning (`GETSU · MOON`, monospace capitals), and the date in kanji (十二月十三日) runs down the stage's left edge, away from the disc, in every language. Each day has its own hue (`YobiDay`): a deep ground in the dark version and a pale one in the light version, both within the readability rule. The live wallpaper redraws it at midnight, when the clock or time zone is set, when it comes back into view on a new day, and when the phone's language or layout direction changes. Every design redraws when the screen's size or density changes, as when a foldable opens.
  - **Follow theme only:** a still picture can't follow the band, so on the home screen the bold tiles offer Follow theme alone. Yōbi also offers the daily lock screen, below. Thumbnails and Android's preview use a typical band (`FreeBand.typical`).
- **Dark and light:** every design has a dark and a light version (a `Palette` each), the same drawing in two sets of colours. A still wallpaper gets the version for the theme that's on when it's set, and the thumbnails show that version too.
- **Foldables:** a still is drawn for the screen held its natural way. When a foldable opens or closes, the launcher draws its home-screen design again for the new shape, at once if it's in front or the next time it comes there (`WallpaperRepository.redrawStill`), in the version it was set in, and keeps the lock screen sharing it if it did. Turning the screen doesn't redraw it. A photo, and a picture on the lock screen alone, keep the shape they were set for.
- **Follow theme:** the `ThemeWallpaperService` live wallpaper shows the chosen design (kept in `WallpaperStore`) and switches versions as the system theme changes. It reports its colours with explicit hints: dark text for the light version, dark theme for the dark one. So launcher text and bar icons flip with it. It's home screen only, because some lock screens can't show a live wallpaper.
- **Daily lock screen:** a daily design (Yōbi) can go on the lock screen as a still picture of the day (`DailyLock`). The launcher draws it in the version for the current theme, in a fixed band across the middle of the screen (`FreeBand.lock`, 34–80% of the height: below lock-screen clocks, above the shortcuts; notifications can still cover it), and sets it with `FLAG_LOCK`. It draws the next day from an inexact alarm a minute after midnight (`DailyLockReceiver`, no special permission, so Android may deliver it up to an hour late), and again whenever the launcher comes to the front on a new day, in the other theme or in another language, which also re-arms the alarm after a restart. It remembers Android's id for the picture it set: once another picture has taken the lock screen (from the picker here or anywhere else), it stops.
- **Always readable:** launcher text is only ever light or dark, so each version keeps to one side of it. `DesignWallpaperTest` checks this.
  - **Dark versions:** the ground and the fills (tonal areas) have a relative luminance of 0.12 or less, which gives light text 4.5:1 or better.
  - **Light versions:** the ground is 0.8 or more and the fills are 0.55 or more. This usually gets Android's dark-text hint for a still wallpaper too, and the launcher covers the cases where it doesn't (see **Text colour**).
  - **Ink:** hairlines and ticks are free to contrast in the margins, because a letter only crosses them for a pixel or two. Ruler's ticks, which are bolder, stay in the left margin (at most 16dp), outside the text column.
  - **Text on the stage only:** a wallpaper may carry words as artwork (Yōbi's kanji, weekday and date), but only on the stage, where launcher text never sits. Elsewhere text lives in the interface.
- **Content zones:** a still design can't be told where the text is, so the quiet designs keep out of where it can be (`ContentZones`). The zones are the text column (from the 24dp side padding to the 28dp A-Z rail, between about 12% and 88% of the height, where the favorites, the scene line and the scrolled app list sit) and the search band below it.
  - Line art crossing a zone (Horizon's line, Dial's ticks and ring) fades there to 40% of its alpha.
  - Accents never enter a zone. Horizon's sun, Ruler's dot and Dial's pointer all sit in the left margin. `DesignWallpaperTest` checks this at 9:20, 9:16 and 4:3, and on a large tablet.
  - The zones assume the rail is on the right; a right-to-left layout isn't mirrored yet.
- **Text colour:** one wallpaper can be white at the top and near-black at the bottom, which a single light/dark choice can't serve (#177).
  - **Screen-wide:** launcher text and bar icons go dark when Android's hint (`HINT_SUPPORTS_DARK_TEXT`) says the home wallpaper suits dark text, or when it's still a light design version the launcher set itself. When the launcher sets a still design on the home screen, it records the wallpaper id (`WallpaperStore.lightStillId`) if the version is light. `MainActivity` compares that with `getWallpaperId(FLAG_SYSTEM)`. Setting a dark version or a photo clears the id. A wallpaper set anywhere else gets a new id, so it stops matching.
  - **Stretch by stretch:** when the launcher sets a still on the home screen (a design or a photo), it measures it first (`WallpaperBands`): the darkest and lightest luminance in each of 32 bands down the screen, from the 24dp side padding to the far edge (the text column and the rail; mirrored for a right-to-left layout), on a small copy, stored with the wallpaper id (`WallpaperStore.stillBands`). While that id is showing and the screen has the picture's shape (`WallpaperBands.fits`), each piece of text (the clock header, the now-playing strip, the scene line, each favorite, list and search row, each section header, each rail letter, the search field, the empty widget row's line, the card that stands in for a widget (unavailable, or still to set up), each line of the first-run checklist, the text of an empty-state hint, and the set-as-default button) picks the ink with the better worst-case contrast over the bands it covers on the screen (`Inked`), and the status and navigation bars follow the top and bottom bands. On News without blur, the bars take the screen-wide ink instead, since its 80% scrim, not the picture, is behind them. A row scrolling in stays invisible for the one frame before it knows where it is, unless every band wants the same ink. On a cold start, text waits until the stored bands are read rather than show the screen-wide ink first. On a screen of another shape (a phone on its side, a foldable opened since a photo was set), which shows another crop, everything keeps the screen-wide choice; split screen on a portrait phone still uses the bands. A wallpaper set by an older version has no bands until it's set again.
  - **Header plate:** a wallpaper set elsewhere can't be measured, so the clock header sits on a plate with 2dp corners: brand navy at 60% under light text, paper at 70% under dark text (`HeaderPlate`). The launcher's own live wallpaper and a light still design it set need none, since each design keeps to one side of the text. The plate is drawn behind the header without moving it. The rest of the screen keeps the screen-wide choice.
  - **Status bar fade (Samsung only):** after a swipe home, One UI can keep drawing white status bar icons though the launcher asks for dark ones, and the launcher can't tell when it does (#270). So on Samsung phones, whenever it asks for dark ones, it draws a fade behind the bar (`StatusBarFade`): a deeper shade of the wallpaper's own hue, strongest at the top edge and gone about half a bar's height below the bar, behind the pages. It's just strong enough to give white icons 2.2:1 on the lightest part of the picture behind the bar, or on white when the launcher can't tell. That's under the 3:1 for controls on purpose: more would show as a band across the wallpaper. Dark icons, a dark grey on One UI, keep 4:1 or better on the launcher's light designs. On a busy photo they come first: the fade stops where they'd drop under 3:1 on its darkest part, so white ones can get less than 2.2:1 there. On News, under dark text, white icons also get a little less, since the 30% scrim over the blur lightens the picture; under light text the scrim is dark and does the job itself, so the fade leaves as News comes in. A change in strength eases in rather than jump. A picture that already gives white icons 2.2:1 gets no fade, and neither do other phones. **Shade the status bar**, a switch under the wallpapers in the style sheet, turns it off for people who prefer the clean wallpaper (#272). It's on by default and shown only on Samsung phones, with a note that it's for light wallpapers, since it changes nothing on a dark one.
- **One mark:** at most one accent mark per design: Ruler's red dot, Horizon's red sun, Signal's dot, Meter's peak dot or Livery's red stripe. Dial's pointer and Sun's disc are signal orange (`#F26B1D`), the only other accent colour, and only inside a wallpaper. Accents keep their colour in both versions. Yōbi's disc is the exception to both: it takes the day's colour, violet on Monday, signal orange on Tuesday, red on Wednesday and Thursday, gold on Friday, terracotta on Saturday and coral on Sunday, with a lighter or deeper shade between versions on Monday, Friday, Saturday and Sunday (vermilion in Sunday's light version). Its ink, the kanji and all its text at full strength, keeps 4.5:1 on its ground (`YobiTest`). Bold designs may also take one hue for their ground or shape: cobalt (Signal), phosphor green (Scope) or Livery's slate third stripe.
- **Keep the top and the right edge clear:** marks stay out of the clock and status-bar area and away from the A-Z rail, so a wallpaper mark is never mistaken for the clock's dot or a selected letter. A red mark in the lower half also stays out of the favorites column (in the left margin, before the icons), where it would read as a notification dot. The bold designs are the exception: their red marks stay on the stage, which keeps a margin above the favorites, and are several times the size of a notification dot.
- **Picker:** a row of near-square (2dp) thumbnails in the style sheet, 80dp wide and wider at large font sizes so names show in full: Photo first, the quiet designs, a hairline, the bold designs, then System.
  - Tapping a tile opens a small dialog with the design's picture (Photo has none yet, and a window under 480dp tall has no room for one) and one row per place it can go. A quiet design offers **Follow theme (home screen)**, then home screen, lock screen, or both as a still picture. A bold design offers Follow theme only, and a daily one (Yōbi) also **Lock screen, changes daily**. Tapping Photo offers the last three.
  - Follow theme opens Android's live wallpaper preview the first time, since only the user can turn a live wallpaper on. After that it just switches design.
  - A new install opens that same preview once, with Yōbi, the first time the launcher is in front (`WallpaperRepository.offer`). Backing out keeps the wallpaper that was there, and it never opens by itself again. An update doesn't open it. If the preview can't open, nothing is said, since nobody asked for it.
  - A settings import puts back the launcher's own designs, home and lock screen, a still in the version it was exported in (`ShownWallpaper`). Follow theme opens the same preview unless it's already on. A photo or another app's wallpaper isn't in the file, and the screen it was on is left alone.
  - System opens the system wallpaper screen, which asks for itself.

## Layout

- **Side padding:** 24dp for list and header text. A dialog has its own margin, so notes and messages in it add none (`Note(…, inset = 0.dp)`). Widgets and the search field (pill or underline) sit inset 16dp from the screen edges.
- **Main page, top to bottom:** clock header, the now-playing strip (only while something plays, or for a couple of minutes after it's paused), widget row (short, medium or tall: 96, 128 or 168dp, tall by default, from any row widget's long-press menu; one 48dp line while it's empty), favorites (bottom-aligned, with the scene line on top when scenes exist, and the first-run checklist above both until it's done; see [SCENES.md](SCENES.md)), search field. The A-Z rail runs down the right edge.
- **Search:** results stack up from the field, the best match at the bottom, then one row that searches the web. A red tick, 2×16dp in the 24dp margin, marks the row Enter opens: the best match, or the web row when no app matches (a tag's #, the web row's ↗ and an app's notification dot turn to ink on a marked row, so it has one red mark). "No apps found" is left-aligned at the bottom, above the web row. The rail goes while the field's keyboard is up or there's something in the field, and its room stays empty, so nothing beside it moves. In one column, the clock, now-playing strip and widget row make way for the keyboard and come back once it's down, so the favorites keep their room; when they still don't all fit, the last ones stay in view, next to the field. A favorite's menu puts the keyboard down for good as it opens; the clock and widgets wait for it to close.
- **Window size:** Main is laid out by the window's size class (`HomeLayout`), so split screen and a phone on its side count too.
  - **Compact** (under 600dp, a phone upright): the one column above.
  - **Medium** (600–839dp, a foldable or tablet upright): the same column, at most 560dp wide and centred, with the rail at its edge.
  - **Expanded** (840dp and up, an open foldable or a tablet on its side; also 600dp and up when under 480dp tall, a small phone on its side): two equal panes, at most 1120dp together and centred. Clock, now-playing strip and widget row at the start; favorites, the list, search results, the rail and the search field at the end. The start pane stays as it is while the list, search or the keyboard is open, and scrolls if the window is too short for it.
- **Widget row:** spots are narrow, half or wide (weights 3, 5 and 7), with 8dp between them. Every spot keeps the dots line, so heights stay equal. With no widgets, the row folds to its "+ Add widget" label and a hairline (a tick rule in Industrial). An empty widget page keeps a full-page outlined tile, since there's nothing else on it. An imported widget that needs Android's permission or its own setup screen keeps its place as an outlined card, "Set up" and its name (`SetUpWidget`): a tap finishes it, a long-press opens its menu. An import never opens a dialog per widget.
- **First-run checklist:** four short left-aligned lines of prose (see all apps, add a favorite, change the style, add weather), each with a hairline box in ink that ticks off once it's been done. It sits above the favorites and goes away for good when the first three are ticked; weather is only an offer, so it doesn't wait for that one. Updating from a version without it, with favorites already there, skips it.
- **App icons:** favorites and the app list show icons in one of three ways, chosen in the style sheet whatever the look: Colour, Mono or Off. Mono is the Industrial-friendly one, and Industrial's default until a mode is picked; the other looks default to Colour. It draws each app's themed-icon shape (its monochrome layer) in the content colour, so it follows light or dark text. An app with no such layer, or whose layer is empty or a solid block, gets a glyph derived from its icon: from an adaptive icon's foreground when it's a mark apart from its background (together with any part of the mark on the background layer, such as a shield behind a tick, but not a two-tone or gradient background, nor a solid shape the mark would be lost in; the mark on it when it's a filled plate, a disc or rounded square, carrying one, like a letter on a disc; otherwise its whole outline, so a plate of another shape, such as a map pin, shows as its outline without its mark), and otherwise, when one brightness holds most of the icon, the parts clearly lighter or darker than it (but not the corners a square icon shows around a rounded plate). A legacy icon that is a bare logo on nothing gives its outline. When brightness shows no crisp mark, colour is tried the same way, for a mark that is only a change of hue and has a crisp edge, unlike the end of a gradient. An icon with no clear mark (a many-coloured or smoothly shaded picture that fills its shape, one whose only mark is a plain filled plate such as a disc, or a square icon whose mark runs into the corners around its plate) gets a **monogram** instead (`monogramMask`): the first letter or digit of the app's name, in bold monospace capitals, inside an outline of the system's icon shape. No app icon is greyed out, which would read as disabled; only the shortcut icons in the long-press menu are, in Mono. Sizes come from the look, 28dp in Industrial.
- **Pages:** News on the left, Main in the middle, Widgets on the right. Home and Back always return to Main. News carries its name at the top left, at 28sp, in the row with its Feeds button. Widget pages have no title, on purpose: it would only take room from the widgets. Added widget pages follow on the right. Only an empty added page can be removed, so a slip never deletes widgets.
- **Page indicator:** 5dp dots at the bottom, the current one in the accent, shown only with more than three pages. Every page then leaves 16dp for it.
- **Stability:** content never moves under a finger. For example, the header stays put while the A-Z rail is held.

## Motion and feedback

- Motion is short and functional: page swipes, list jumps, the now-playing strip folding in and out, and the News page's blur fading with the swipe. There are no decorative animations, bounces or parallax.
- **Springs:** critically damped (damping 1.0), so nothing overshoots. `BrandMotion` (`ui/theme/BrandMotion.kt`) is the motion scheme of every Material component, sheets and menus included: Material's standard stiffness without its slight overshoot. The launcher's own springs use the same damping.
- **Stack dots:** the marked dot moves with the swipe between a stack's widgets and settles with it, rather than jumping at the end.
- **Predictive back:** a sheet or menu shrinks by up to 10% as the finger moves in from the edge (a sheet towards its bottom edge), closes on release, and grows back if the gesture is called off (`BackShrink`). A touch outside a menu closes it when the finger lifts, not when it lands, since the back gesture starts outside it.
- Haptics are reserved for long-press (from `combinedClickable`, or `HapticFeedbackConstants.LONG_PRESS` on widget host views) and letter changes on the rail.

## Copy

- Copy is short, plain and specific. Labels are verbs: "Add beside", "Make wide", "Widget settings".
- Write sentence case in `strings.xml`. Capitalisation is the look's job.
- **What gets cased:** it goes by the kind of text, not its length. Titles, labels, controls (chips, buttons, menu items), values and short status lines ("No widgets match", "Widget unavailable") go through `cased()`. Prose stays in sentence case, which reads faster: notes that explain something, error messages, tips and News headlines, even when one fits on a line. A note that only reports a state ("No places", "Settings exported") is a status line, cased and without a full stop (`Note(…, status = true)`). The header's date and weather are values too, so the Classic, Centered and Compact clocks show them in the look's casing (the dot-matrix styles always use capitals). URLs and other literal values (addresses, codes) keep their own casing, since uppercasing would change them.
- **Other languages** follow the same rules. Spanish speaks to the reader as *tú* and gives actions in the infinitive ("Añadir widget"), and instructions in notes in the imperative ("Toca para…"). Quotes are «».
- Avoid "please", exclamation marks, "successfully" and filler. Errors say what happened: "Can't open Calendar".

## Do and don't

These are the rules every change to the UI is written and reviewed against (see [WORKFLOW.md](WORKFLOW.md)). Many come from the December 2026 design review (#201); each such rule cites the issue for its finding. Where the app doesn't meet a rule yet, the rule is listed under [Known gaps](#known-gaps).

- **No new breaks.** A change never adds a new break of a rule, not even one listed as a gap elsewhere. Copying an existing gap (another stock `Switch`, say) is a new break.
- **Gaps close, they don't grow.** A change that fixes a gap removes its line. A new line is added only for a break found in code that's already on `main`, with an issue.
- **Bending a rule** means editing the rule here, with the reason, in the same PR, so the next change follows the new rule rather than the old one.

**Wallpaper and legibility**

| Do | Don't |
| --- | --- |
| Let the wallpaper show through | Add panels or scrims behind content (News's blur, the search pill in some looks, the header plate on unknown wallpapers and the status bar fade on Samsung phones are the exceptions) |
| Choose ink for the stretch of wallpaper each piece of text sits on, where the launcher knows the picture, while the screen has the picture's shape (turned, it shows another crop, so it keeps the screen-wide choice) (#177) | Trust one light or dark choice for a whole wallpaper: photos and gradients are often light in one place and dark in another |
| Keep text at 4.5:1 or better, and the clock and control edges at 3:1 (WCAG 2.2 AA), on the launcher's own designs. On a still it measured, text takes the ink with the better worst-case contrast, only while the screen has the picture's shape, which a busy photo can still defeat. On a wallpaper it can't see, text follows the wallpaper's hint and only the clock header gets a plate | Let "wallpaper first" win over legibility |
| Keep a still design's accents out of the content zones, and fade line art inside them; bold designs keep theirs on the stage (#178) | Draw text or labels in a wallpaper, or accents or bold strokes where favorites, the list or search sit |

**Colour and red**

| Do | Don't |
| --- | --- |
| Use red for live, selected or actionable, one per control and one red button per sheet or dialog (#179) | Use red for decoration or emphasis, or for Back, Cancel, secondary actions, a Delete that hasn't asked yet, or error messages (`error` is for destructive confirmations) |
| Set every Material role in `brandColorScheme` (#180) | Turn on dynamic colour, or leave any role (`secondaryContainer`, `surfaceContainer*`, `outline`, `tertiary`…) at a Material default |
| Fill selected chips with ink. A selected radio, a checked checkbox's box, or a slider's thumb with its filled track counts as one red mark | Fill a chip, switch track or whole control with red |

**Components**

| Do | Don't |
| --- | --- |
| Build every surface from the brand: navy or paper tones, hairlines, tick rules (#181) | Leave a stock Material look: a grey slab, a pill drag handle, a floating label |
| Use one text-field style per look, the same as its search field (in Industrial, the underline with end ticks), red only while focused (#182) | Use `OutlinedTextField`, or a field style the look's search field doesn't use |
| Keep switches in the industrial language, with one small red mark at most when on (#185) | Use the stock Material switch, whose filled red pill breaks the one-red-mark rule |
| Give menus a 1dp hairline edge, group items, and put a destructive item last after a divider (#188) | Let a menu float with no edge over the wallpaper, or put Remove right after a routine action |
| Show a visual choice (a clock, a look, a wallpaper) as a preview of itself (#187) | Offer visual choices as a list of text radios, truncate their names, or open a picker over the row it came from |
| Group the widget picker by app, with the app's icon, and show every widget's size (#196) | Let headers or rows clip or show through under the search field |

**Type, copy and casing**

| Do | Don't |
| --- | --- |
| Route every title, label, chip, control, value and short status line through `cased()` (#183) | Leave a label in sentence case under the Industrial look, or uppercase prose or a literal value such as a URL |
| Use dot matrix for digits | Use a "digital" font to imitate it |
| In the Industrial look, keep monospace for labels, figures, sources and times (#184) | Set long reading (headlines, notes) in monospace |
| Left-align blocks of text: paragraphs, empty states, hints and tips. A button or tile label, a rail letter and the Centered clock style may be centred (#191, #195) | Centre paragraphs, or set them in capitals |
| Label a control with a verb or a question that says what it does (#194) | Show a control as a plain label, or a checkbox whose name only makes sense if you know the model |
| Keep the top of the screen for reading (#200) | Put a settings prompt ("Show weather") in the clock header: offer it in the first-run checklist, and keep its switch in the style sheet |

**Shape, line and brand**

| Do | Don't |
| --- | --- |
| Use hairlines and ticks; in the Industrial look, 2dp corners everywhere but widgets (20dp), app icons (the system's mask), dots and the icon mark | Use shadows, glows or gradients (the status bar fade is the one exception, since a hard edge would show as a band, #270), or rounder corners in the Industrial look (thumbnails included) (#184) |
| Check the app icon at 24, 48 and 72dp, in colour and themed modes (#190) | Let the mark sit small in the disc, or the red dot shrink until it vanishes at launcher size |
| Show the mark and the name (THREEFOLD in Industrial) where the app speaks for itself, such as About (#193) | Ship a screen about the app that carries no brand |
| Give every app a crisp icon in Mono (#189) | Show an app as a grey disc: it reads as disabled |

**Layout, size and touch**

| Do | Don't |
| --- | --- |
| Keep the layout still under a finger | Hide or resize content mid-gesture, or let focusing a field hide a favorite (#195). When the favorites can't all fit above the keyboard, even with the clock and widgets out of the way, the last ones stay in view, since they're the ones by the field, and the list goes back afterwards. The predictive back shrink of a sheet or menu is the exception: it scales the whole surface without moving anything inside it, and shows where the gesture will go (#199) |
| Hide a control that does nothing in the current state, such as the rail during search (#195) | Leave a control on screen that does nothing, unless a hint says why |
| Keep empty placeholders small, a hairline line at most (#191) | Let an empty slot be the largest thing on the screen |
| Design for any window size with window size classes (#192) | Pin a phone column to one edge on a tablet or unfolded screen, or assume portrait |
| Let information wrap at 200% font scale, and scale icons with their labels (#197) | Truncate a date or a value at large font scale |
| Give every action a 48dp target; show a disabled action only with a hint that says why (#198) | Ship small or faint targets |

**Motion and Back**

| Do | Don't |
| --- | --- |
| Use critically damped springs (no overshoot), and follow the predictive back gesture (#199) | Add bounces, parallax or decorative motion |
| Close a sheet or menu with one Back (#181, #199) | Step an expanded sheet down to half height on Back |

**Widgets**

| Do | Don't |
| --- | --- |
| Match widgets through their own settings | Paint over a widget's background |

## Known gaps

Where the app still breaks the rules above, with the issue that fixes each. Close the gap and remove its line in the same PR.

None right now.
